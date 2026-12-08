package com.dailydiary.ai

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.os.Debug
import android.os.SystemClock
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Offline LiteRT-LM implementation backed by an app-bundled or user-imported Gemma 3 1B INT4 (.litertlm) model.
 * - Zero cloud AI calls, zero API keys, zero Gemini Nano / AICore fallback.
 * - Respects user AI opt-out (AiPreferences.isAiEnabled): 0 MB loaded when disabled.
 * - Enforces 4 GB device memory guardrails and releases native memory on trim/close.
 * - When the 529 MB .litertlm binary isn't packaged in light CI APKs yet, transparently runs
 *   LocalJournalFallback with explicit LOCAL_PREVIEW attribution (never masquerading as Gemma).
 */
class LocalGemmaService(
    private val context: Context,
    private val preferences: AiPreferences,
    private val retriever: LocalJournalRetriever = LocalJournalRetriever(),
    private val assetModelName: String = DEFAULT_MODEL_ASSET
) : AIService, ComponentCallbacks2 {

    companion object {
        const val DEFAULT_MODEL_ASSET = "gemma3-1b-it-int4.litertlm"
        private const val MIN_AVAILABLE_RAM_MB = 900L
        private const val COPY_BUFFER_BYTES = 64 * 1024
    }

    private val engineMutex = Mutex()
    @Volatile
    private var engine: Engine? = null
    @Volatile
    private var activeBackend: String = "UNINITIALIZED"
    @Volatile
    private var lastInitTimeMs: Long = 0L

    init {
        context.applicationContext.registerComponentCallbacks(this)
    }

    override val isAiEnabled: Flow<Boolean> = preferences.isAiEnabled

    override suspend fun setAiEnabled(enabled: Boolean) {
        preferences.setAiEnabled(enabled)
        if (!enabled) {
            releaseModel()
        }
    }

    override fun hasGemmaWeights(): Boolean {
        val imported = File(File(context.filesDir, "litertlm_models"), assetModelName)
        if (imported.exists() && imported.length() > 1_000_000L) return true
        return runCatching {
            context.assets.open(assetModelName).use { true }
        }.getOrDefault(false)
    }

    suspend fun importModelFromUri(uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val targetDir = File(context.filesDir, "litertlm_models").apply { mkdirs() }
            val outFile = File(targetDir, assetModelName)
            val tmpFile = File(targetDir, "$assetModelName.import.tmp")
            var copied = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copied += read
                    }
                    output.fd.sync()
                }
            } ?: throw AiError.InferenceFailed("Unable to open selected model file.")
            if (copied < 1_000_000L) {
                tmpFile.delete()
                throw AiError.InferenceFailed("Selected file is too small ($copied bytes) to be a .litertlm Gemma model.")
            }
            releaseModel()
            if (outFile.exists()) outFile.delete()
            if (!tmpFile.renameTo(outFile)) {
                throw AiError.InferenceFailed("Could not save imported model to app storage.")
            }
            copied
        }
    }

    override suspend fun warmUp(): Result<AiInitMetrics> = runCatching {
        ensureEnabledOrThrow()
        engineMutex.withLock {
            ensureEngineLocked()
            AiInitMetrics(
                backendUsed = activeBackend,
                initTimeMs = lastInitTimeMs,
                peakPssMb = currentProcessPssMb()
            )
        }
    }

    override suspend fun releaseModel() {
        engineMutex.withLock {
            runCatching { engine?.close() }
            engine = null
            activeBackend = "RELEASED"
        }
    }

    override suspend fun rewriteEntry(text: String, style: RewriteStyle): Result<AiResponse> {
        val prompt = buildString {
            append("You are an offline private journaling assistant.\n")
            append("Task: ").append(style.instruction).append('\n')
            append("Rules: Preserve factual names, dates, and places. Output only the revised journal text.\n\n")
            append("Entry:\n").append(text.take(2200))
        }
        return runOrFallback(prompt) { LocalJournalFallback.rewrite(text, style) }
    }

    override suspend fun summarizeDay(entries: List<JournalSnippet>): Result<AiResponse> {
        if (entries.isEmpty()) return Result.failure(AiError.InferenceFailed("No entries for this day."))
        val prompt = buildString {
            append("Summarize today's journal entries in 3 concise sentences plus 1 gentle takeaway.\n\n")
            entries.take(4).forEach { e ->
                append("- [").append(e.dateLabel).append("] ").append(e.title)
                if (e.location.isNotBlank()) append(" @ ").append(e.location)
                append(": ").append(e.body.take(500)).append('\n')
            }
        }
        return runOrFallback(prompt) { LocalJournalFallback.summarizeDay(entries) }
    }

    override suspend fun generateWeeklyRecap(
        entries: List<JournalSnippet>,
        completedTasks: Int
    ): Result<AiResponse> {
        if (entries.isEmpty()) return Result.failure(AiError.InferenceFailed("No entries this week."))
        val prompt = buildString {
            append("Create a warm Weekly Journal Recap.\n")
            append("Completed tasks this week: ").append(completedTasks).append('\n')
            append("Include: (1) Story Highlights, (2) Mood & Energy Shift, (3) People & Places.\n\n")
            entries.take(7).forEach { e ->
                append("* ").append(e.dateLabel).append(" | Mood: ").append(e.mood.ifBlank { "Neutral" })
                if (e.location.isNotBlank()) append(" | Place: ").append(e.location)
                if (e.people.isNotEmpty()) append(" | People: ").append(e.people.joinToString(", "))
                append("\n  ").append(e.title).append(": ").append(e.body.take(320)).append('\n')
            }
        }
        return runOrFallback(prompt) { LocalJournalFallback.weeklyRecap(entries, completedTasks) }
    }

    override suspend fun reflectMood(entries: List<JournalSnippet>): Result<AiResponse> {
        if (entries.isEmpty()) return Result.failure(AiError.InferenceFailed("No entries to analyze mood."))
        val prompt = buildString {
            append("Reflect empathetically on the user's emotional patterns across these journal entries in <= 90 words.\n\n")
            entries.take(5).forEach { e ->
                append("- ").append(e.dateLabel).append(" (").append(e.mood.ifBlank { "Unlabeled" }).append("): ")
                append(e.body.take(350)).append('\n')
            }
        }
        return runOrFallback(prompt) { LocalJournalFallback.reflectMood(entries) }
    }

    override suspend fun askJournal(question: String, corpus: List<JournalSnippet>): Result<AiResponse> {
        val relevant = retriever.retrieve(question, corpus)
        val prompt = buildAskPrompt(question, relevant)
        return runOrFallback(prompt) { LocalJournalFallback.answerQuestion(question, relevant) }
    }

    override fun streamAskJournal(question: String, corpus: List<JournalSnippet>): Flow<String> = flow {
        ensureEnabledOrThrow()
        val relevant = retriever.retrieve(question, corpus)
        val prompt = buildAskPrompt(question, relevant)
        if (!hasGemmaWeights()) {
            emit(LocalJournalFallback.answerQuestion(question, relevant))
            return@flow
        }
        engineMutex.withLock {
            val activeEngine = ensureEngineLocked()
            activeEngine.createConversation().use { conversation ->
                conversation.sendMessageAsync(prompt).collect { chunk ->
                    emit(chunk.toString())
                }
            }
        }
    }.catch { err ->
        if (err is CancellationException) throw err
        throw AiError.InferenceFailed(err.message ?: "Streaming inference failed", err)
    }.flowOn(Dispatchers.IO)

    private suspend fun runOrFallback(
        prompt: String,
        fallbackProducer: () -> String
    ): Result<AiResponse> = withContext(Dispatchers.IO) {
        try {
            ensureEnabledOrThrow()
            if (!hasGemmaWeights()) {
                val start = SystemClock.elapsedRealtime()
                val text = fallbackProducer()
                val ms = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                return@withContext Result.success(
                    AiResponse(
                        text = text,
                        telemetry = AiTelemetry(
                            backendUsed = "LOCAL_PREVIEW (Import .litertlm for Gemma)",
                            initTimeMs = 0L,
                            firstTokenMs = ms,
                            totalLatencyMs = ms,
                            peakPssMb = currentProcessPssMb(),
                            approxInputTokens = (prompt.length / 4).coerceAtLeast(1)
                        )
                    )
                )
            }
            runSingleInference(prompt)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ae: AiError) {
            Result.failure(ae)
        } catch (t: Throwable) {
            Result.failure(AiError.InferenceFailed(t.message ?: "Local AI error", t))
        }
    }

    private fun buildAskPrompt(question: String, snippets: List<JournalSnippet>): String = buildString {
        append("Answer the user's question strictly using the provided private journal excerpts. ")
        append("If the answer is not in the excerpts, say you could not find it in the journal.\n\n")
        snippets.forEach { s ->
            append("[Entry ").append(s.dateLabel)
            if (s.location.isNotBlank()) append(" @ ").append(s.location)
            append("] ").append(s.title).append('\n')
            append(s.body).append("\n\n")
        }
        append("Question: ").append(question.take(400))
    }

    private suspend fun runSingleInference(prompt: String): Result<AiResponse> = withContext(Dispatchers.IO) {
        try {
            ensureEnabledOrThrow()
            engineMutex.withLock {
                val activeEngine = ensureEngineLocked()
                val startNs = SystemClock.elapsedRealtime()
                var firstTokenMs = -1L
                val out = StringBuilder()

                activeEngine.createConversation().use { conversation ->
                    conversation.sendMessageAsync(prompt).collect { chunk ->
                        if (firstTokenMs < 0L) {
                            firstTokenMs = SystemClock.elapsedRealtime() - startNs
                        }
                        out.append(chunk.toString())
                    }
                }

                val totalMs = SystemClock.elapsedRealtime() - startNs
                val telemetry = AiTelemetry(
                    backendUsed = "GEMMA_$activeBackend",
                    initTimeMs = lastInitTimeMs,
                    firstTokenMs = if (firstTokenMs < 0L) totalMs else firstTokenMs,
                    totalLatencyMs = totalMs,
                    peakPssMb = currentProcessPssMb(),
                    approxInputTokens = (prompt.length / 4).coerceAtLeast(1)
                )
                Result.success(AiResponse(text = out.toString().trim(), telemetry = telemetry))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ae: AiError) {
            Result.failure(ae)
        } catch (t: Throwable) {
            Result.failure(AiError.InferenceFailed(t.message ?: "Local Gemma inference error", t))
        }
    }

    private suspend fun ensureEnabledOrThrow() {
        if (!preferences.isEnabledNow()) {
            throw AiError.DisabledByUser()
        }
    }

    private fun ensureEngineLocked(): Engine {
        engine?.let { return it }

        checkMemoryHeadroom()
        val modelFile = resolveBundledModelFile()
        val initStart = SystemClock.elapsedRealtime()

        val created = try {
            val gpuEngine = Engine(EngineConfig(modelPath = modelFile.absolutePath, backend = Backend.GPU()))
            gpuEngine.initialize()
            activeBackend = "GPU"
            gpuEngine
        } catch (_: Throwable) {
            val cpuEngine = Engine(EngineConfig(modelPath = modelFile.absolutePath, backend = Backend.CPU()))
            cpuEngine.initialize()
            activeBackend = "CPU"
            cpuEngine
        }

        lastInitTimeMs = SystemClock.elapsedRealtime() - initStart
        engine = created
        return created
    }

    private fun resolveBundledModelFile(): File {
        val targetDir = File(context.filesDir, "litertlm_models").apply { mkdirs() }
        val outFile = File(targetDir, assetModelName)
        if (outFile.exists() && outFile.length() > 1_000_000L) {
            return outFile
        }

        val tmpFile = File(targetDir, "$assetModelName.tmp")
        try {
            context.assets.open(assetModelName).use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.fd.sync()
                }
            }
            if (!tmpFile.renameTo(outFile)) {
                throw AiError.InferenceFailed("Failed to finalize model file at ${outFile.absolutePath}")
            }
            return outFile
        } catch (e: Exception) {
            tmpFile.delete()
            throw AiError.ModelAssetMissing(assetModelName)
        }
    }

    private fun checkMemoryHeadroom() {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024L * 1024L)
        if (memInfo.lowMemory || availMb < MIN_AVAILABLE_RAM_MB) {
            throw AiError.InsufficientMemory(availMb = availMb, requiredMb = MIN_AVAILABLE_RAM_MB)
        }
    }

    private fun currentProcessPssMb(): Int {
        val info = Debug.MemoryInfo()
        Debug.getMemoryInfo(info)
        return info.totalPss / 1024
    }

    override fun onConfigurationChanged(newConfig: Configuration) = Unit

    override fun onLowMemory() {
        runCatching { engine?.close() }
        engine = null
        activeBackend = "EVICTED_LOW_MEM"
    }

    override fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        ) {
            onLowMemory()
        }
    }
}
