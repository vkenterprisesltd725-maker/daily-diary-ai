package com.dailydiary.ai

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalJournalRetrieverAndSwitchTest {

    @Test
    fun `retriever ranks matching people and location within character budget`() {
        val retriever = LocalJournalRetriever(maxSnippets = 2, maxTotalChars = 1000)
        val corpus = listOf(
            JournalSnippet("1", "Dec 1", "Grocery Run", "Bought beans and bread.", location = "Market"),
            JournalSnippet("2", "Dec 6", "Coffee Sketch", "Met Rohan to review Liquid Glass.", location = "Hearthstone Cafe", people = listOf("Rohan Mehta")),
            JournalSnippet("3", "Dec 5", "Rainy Walk", "Walked with Ananya along Marine Drive.", location = "Marine Drive", people = listOf("Ananya"))
        )

        val hits = retriever.retrieve("Where did I meet Rohan?", corpus)
        assertEquals(2, hits.size)
        assertEquals("2", hits.first().id)
    }

    @Test
    fun `ai preferences toggle defaults enabled and flips cleanly`() = runTest {
        val prefs = InMemoryAiPreferences(initialEnabled = true)
        assertTrue(prefs.isEnabledNow())
        prefs.setAiEnabled(false)
        assertFalse(prefs.isEnabledNow())
    }
}
