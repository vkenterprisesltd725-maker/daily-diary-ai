package com.dailydiary.ai

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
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
 * Offline LiteRT-LM implementation backed strictly by an app-bundled Gemma 3 1B INT4 (.litertlm) model.
 * - Zero cloud AI calls, zero API keys, zero Gemini Nano / AICore fallback.
 * - Respects user AI opt-out (AiPreferences.isAiEnabled): 0 MB loaded when disabled.
 * - Enforces 4 GB device memory guardrails and releases native memory on trim/close.
 */
class LocalGemmaService(
    private val context: Context,
    private val preferences: AiPreferences,
    private val retriever: LocalJournalRetriever = LocalJournalRetriever(),
    private val assetModelName: String = DEFAULT_MODEL_ASSET
) : AIService, ComponentCallbacks2 {

    companion object {
        const val DEFAULT_MODEL_ASSET = "gemma3-1b-it-int4.litertlm"
        // Minimum free OS memory recommended before mapping ~529MB weights + LiteRT-LM runtime (~1.0-1.2GB peak)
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
        return runSingleInference(prompt)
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
        return runSingleInference(prompt)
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
        return runSingleInference(prompt)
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
        return runSingleInference(prompt)
    }

    override suspend fun askJournal(question: String, corpus: List<JournalSnippet>): Result<AiResponse> {
        val relevant = retriever.retrieve(question, corpus)
        val prompt = buildAskPrompt(question, relevant)
        return runSingleInference(prompt)
    }

    override fun streamAskJournal(question: String, corpus: List<JournalSnippet>): Flow<String> = flow {
        ensureEnabledOrThrow()
        val relevant = retriever.retrieve(question, corpus)
        val prompt = buildAskPrompt(question, relevant)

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
                    backendUsed = activeBackend,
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

        // Try GPU first for lower latency; cleanly fall back to CPU on unsupported 4GB GPUs.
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

    /**
     * Resolves the bundled .litertlm file without holding an extra in-memory copy.
     * Streams once from APK/PAD assets to app-private filesDir using a 64 KB buffer if not already unpacked.
     */
    private fun resolveBundledModelFile(): File {
        val targetDir = File(context.filesDir, "litertlm_models").apply { mkdirs() }
        val outFile = File(targetDir, assetModelName)
        if (outFile.exists() && outFile.length() > 0L) {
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
