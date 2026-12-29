package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.SharedMediaItem
import co.znxdnd.echotalk.ui.screens.profile.SharedMediaToolRules
import org.junit.Assert.assertEquals
import org.junit.Test

class SharedMediaSearchTest {
    private val sampleItems = listOf(
        SharedMediaItem(id = "1", kind = "links", url = "https://example.com/guide", title = "Study Guide"),
        SharedMediaItem(id = "2", kind = "links", url = "https://music.example.org/track", title = "Evening Mix"),
        SharedMediaItem(id = "3", kind = "audio", url = "https://cdn.example.com/voice-note.m4a", title = "Check-in")
    )

    @Test
    fun filterMatchesTitleAndUrlCaseInsensitively() {
        assertEquals(listOf("1"), SharedMediaToolRules.filterByQuery(sampleItems, "study").map { it.id })
        assertEquals(listOf("2"), SharedMediaToolRules.filterByQuery(sampleItems, "MUSIC.EXAMPLE").map { it.id })
    }

    @Test
    fun blankQueryRestoresAllItems() {
        assertEquals(3, SharedMediaToolRules.filterByQuery(sampleItems, "   ").size)
        assertEquals(3, SharedMediaToolRules.filterByQuery(sampleItems, "").size)
    }
}
