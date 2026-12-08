package com.dailydiary.ai

import kotlinx.coroutines.flow.Flow

enum class RewriteStyle(val instruction: String) {
    WARM_AND_POETIC("Rewrite warmly in first-person literary prose while keeping every fact accurate."),
    FIX_GRAMMAR("Fix grammar, spelling, and sentence clarity without changing tone or meaning."),
    CONCISE("Summarize into crisp, concise bullet points preserving key events and people."),
    FORMAT_MARKDOWN("Organize into clean headings, bullet points, and a short reflection quote.")
}

data class JournalSnippet(
    val id: String,
    val dateLabel: String,
    val title: String,
    val body: String,
    val mood: String = "",
    val location: String = "",
    val people: List<String> = emptyList()
)

data class AiTelemetry(
    val backendUsed: String,
    val initTimeMs: Long,
    val firstTokenMs: Long,
    val totalLatencyMs: Long,
    val peakPssMb: Int,
    val approxInputTokens: Int
)

data class AiResponse(
    val text: String,
    val telemetry: AiTelemetry
)

data class AiInitMetrics(
    val backendUsed: String,
    val initTimeMs: Long,
    val peakPssMb: Int
)

sealed class AiError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class DisabledByUser : AiError("On-device AI is turned off in App Settings.")
    class ModelAssetMissing(path: String) : AiError("Bundled Gemma model asset not found: $path")
    class InsufficientMemory(availMb: Long, requiredMb: Long) :
        AiError("Low device memory (${availMb}MB free; ${requiredMb}MB recommended). Close background apps and retry.")
    class InferenceFailed(detail: String, cause: Throwable? = null) : AiError(detail, cause)
}

/**
 * Decoupled AI contract for all journal features.
 * Implementations must run strictly locally when using LocalGemmaService and respect AiPreferences.isAiEnabled.
 */
interface AIService {
    val isAiEnabled: Flow<Boolean>
    suspend fun setAiEnabled(enabled: Boolean)
    fun hasGemmaWeights(): Boolean

    suspend fun warmUp(): Result<AiInitMetrics>
    suspend fun releaseModel()

    suspend fun rewriteEntry(text: String, style: RewriteStyle): Result<AiResponse>
    suspend fun summarizeDay(entries: List<JournalSnippet>): Result<AiResponse>
    suspend fun generateWeeklyRecap(entries: List<JournalSnippet>, completedTasks: Int): Result<AiResponse>
    suspend fun reflectMood(entries: List<JournalSnippet>): Result<AiResponse>
    suspend fun askJournal(question: String, corpus: List<JournalSnippet>): Result<AiResponse>

    fun streamAskJournal(question: String, corpus: List<JournalSnippet>): Flow<String>
}
