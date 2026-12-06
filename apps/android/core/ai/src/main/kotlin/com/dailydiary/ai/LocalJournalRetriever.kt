package com.dailydiary.ai

/**
 * 100% local keyword + recency + entity retriever for "Ask My Journal".
 * Keeps prompt context compact (<= maxChars) so Gemma 3 1B stays within tight 4 GB RAM KV-cache budgets.
 */
class LocalJournalRetriever(
    private val maxSnippets: Int = 4,
    private val maxTotalChars: Int = 2600
) {
    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "what", "when", "where",
        "who", "how", "did", "was", "were", "have", "had", "about", "from", "into"
    )

    fun retrieve(question: String, corpus: List<JournalSnippet>): List<JournalSnippet> {
        if (corpus.isEmpty()) return emptyList()
        val terms = question.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in stopWords }
            .toSet()

        val scored = corpus.mapIndexed { index, entry ->
            val searchable = buildString {
                append(entry.dateLabel).append(' ')
                append(entry.title).append(' ')
                append(entry.body).append(' ')
                append(entry.location).append(' ')
                append(entry.mood).append(' ')
                append(entry.people.joinToString(" "))
            }.lowercase()

            var score = 0
            for (term in terms) {
                if (searchable.contains(term)) score += 10
                if (entry.people.any { it.lowercase().contains(term) }) score += 8
                if (entry.location.lowercase().contains(term)) score += 6
            }
            // Slight recency tie-breaker assuming newer entries appear earlier or in index order
            val recencyBonus = (corpus.size - index).coerceAtLeast(0)
            Triple(entry, score, recencyBonus)
        }

        val ranked = scored
            .sortedWith(compareByDescending<Triple<JournalSnippet, Int, Int>> { it.second }.thenByDescending { it.third })
            .map { it.first }

        val selected = mutableListOf<JournalSnippet>()
        var charBudget = 0
        for (item in ranked) {
            if (selected.size >= maxSnippets) break
            val compactLen = item.title.length + item.body.take(600).length + 80
            if (selected.isNotEmpty() && charBudget + compactLen > maxTotalChars) break
            selected += item.copy(body = item.body.take(600))
            charBudget += compactLen
        }
        return selected
    }
}
