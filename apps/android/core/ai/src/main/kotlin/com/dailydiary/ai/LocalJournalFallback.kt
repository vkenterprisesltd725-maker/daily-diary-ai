package com.dailydiary.ai

/**
 * Pure Kotlin, zero-cloud, zero-RAM deterministic journaling assistant used ONLY when the optional
 * ~529 MB gemma3-1b-it-int4.litertlm asset has not been bundled or imported yet.
 * Always surfaces explicit preview attribution (never masquerades as Gemma 3 1B or cloud AI).
 */
object LocalJournalFallback {

    fun rewrite(text: String, style: RewriteStyle): String {
        val cleaned = text.trim()
            .replace(Regex("\\s+\\n"), "\n")
            .replace(Regex("[ \\t]{2,}"), " ")
        if (cleaned.isBlank()) {
            return "Today's page is a quiet canvas. Take a deep breath and jot down one honest moment, place, or feeling from today."
        }
        val sentences = cleaned.split(Regex("(?<=[.!?\\n])\\s+")).filter { it.isNotBlank() }
        return when (style) {
            RewriteStyle.WARM_AND_POETIC -> buildString {
                append("A quiet moment worth remembering:\n\n")
                append(sentences.joinToString(" ") { s ->
                    s.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                })
                if (!endsWith(".") && !endsWith("!") && !endsWith("?")) append(".")
                append("\n\n— Held safely in your private pages.")
            }
            RewriteStyle.FIX_GRAMMAR -> sentences.joinToString(" ") { s ->
                val t = s.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                if (t.endsWith(".") || t.endsWith("!") || t.endsWith("?") || t.startsWith("•") || t.startsWith("#")) t else "$t."
            }
            RewriteStyle.CONCISE -> buildString {
                append("# Key Moments\n")
                sentences.take(5).forEach { s ->
                    append("• ").append(s.trim().removePrefix("•").trim()).append('\n')
                }
            }.trim()
            RewriteStyle.FORMAT_MARKDOWN -> buildString {
                append("## Daily Reflection\n\n")
                sentences.forEach { s ->
                    val line = s.trim()
                    if (line.startsWith("•") || line.startsWith("#") || line.startsWith(">")) {
                        append(line).append('\n')
                    } else {
                        append("• ").append(line.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }).append('\n')
                    }
                }
                append("\n> \"Small honest notes build a clearer life.\"")
            }
        }
    }

    fun summarizeDay(entries: List<JournalSnippet>): String {
        val lead = entries.first()
        val places = entries.mapNotNull { it.location.takeIf(String::isNotBlank) }.distinct()
        val people = entries.flatMap { it.people }.distinct()
        val firstLine = lead.body.trim().lineSequence().firstOrNull()?.take(140).orEmpty()
        return buildString {
            append("On ${lead.dateLabel}, your entry \"${lead.title}\" captured a ${lead.mood.ifBlank { "reflective" }.lowercase()} mood")
            if (places.isNotEmpty()) append(" at ${places.joinToString(", ")}")
            append(". ")
            if (firstLine.isNotBlank()) append("Core note: $firstLine ")
            if (people.isNotEmpty()) append("Mentioned: ${people.joinToString(", ")}. ")
            append("Takeaway: Notice what gave you calm energy today and carry one piece into tomorrow.")
        }.trim()
    }

    fun weeklyRecap(entries: List<JournalSnippet>, completedTasks: Int): String {
        val moods = entries.mapNotNull { it.mood.takeIf(String::isNotBlank) }.groupingBy { it }.eachCount()
        val topMood = moods.maxByOrNull { it.value }?.key ?: "Balanced"
        val places = entries.mapNotNull { it.location.takeIf(String::isNotBlank) }.distinct()
        val people = entries.flatMap { it.people }.distinct()
        return buildString {
            append("1. Story Highlights: You recorded ${entries.size} journal pages and completed $completedTasks tasks this week, anchored by \"${entries.first().title}\".\n")
            append("2. Mood & Energy Shift: Dominant emotional tone was $topMood across your recent notes.\n")
            append("3. People & Places: ")
            append(if (people.isNotEmpty()) "Connected with ${people.joinToString(", ")}" else "Quiet solo reflections")
            if (places.isNotEmpty()) append(" across ${places.joinToString(", ")}")
            append(".")
        }
    }

    fun reflectMood(entries: List<JournalSnippet>): String {
        val moods = entries.map { it.mood.ifBlank { "Calm" } }.distinct()
        val places = entries.mapNotNull { it.location.takeIf(String::isNotBlank) }.distinct().take(2)
        return buildString {
            append("Across ${entries.size} recent pages, your emotional rhythm moved through ${moods.joinToString(", ").lowercase()}. ")
            if (places.isNotEmpty()) {
                append("Writing around ${places.joinToString(" and ")} aligns with your most grounded reflections. ")
            }
            append("Keep honoring slow, unhurried check-ins.")
        }
    }

    fun answerQuestion(question: String, relevant: List<JournalSnippet>): String {
        if (relevant.isEmpty()) {
            return "I could not find a matching note in your current journal entries for \"$question\"."
        }
        val top = relevant.first()
        val extra = relevant.drop(1).take(2)
        return buildString {
            append("From your ${top.dateLabel} entry \"${top.title}\"")
            if (top.location.isNotBlank()) append(" (${top.location})")
            append(":\n${top.body.take(260).trim()}")
            if (top.people.isNotEmpty()) {
                append("\nPeople tagged: ${top.people.joinToString(", ")}.")
            }
            if (extra.isNotEmpty()) {
                append("\n\nRelated pages: ${extra.joinToString("; ") { "${it.dateLabel} — ${it.title}" }}.")
            }
        }
    }
}
