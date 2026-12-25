package co.znxdnd.echotalk

import co.znxdnd.echotalk.core.cache.MessageWindow
import co.znxdnd.echotalk.data.model.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageWindowTest {

    private fun fakeMessage(index: Int): ChatMessage = ChatMessage(
        id = "msg_$index",
        sender = "Tester",
        text = "Message #$index",
        timestamp = "12:00",
        timestampMillis = 1_700_000_000_000L + index
    )

    @Test
    fun capLatestLimitsActiveBufferTo300WhileRecordingOldestCursor() {
        val allMessages = (0 until 550).map { fakeMessage(it) }
        val slice = MessageWindow.capLatest(allMessages)

        assertEquals(MessageWindow.MAX_WINDOW_SIZE, slice.visibleMessages.size)
        assertEquals("msg_250", slice.visibleMessages.first().id)
        assertEquals("msg_549", slice.visibleMessages.last().id)
        assertEquals(1_700_000_000_250L, slice.oldestTimestampMillis)
        assertTrue(slice.hasOlderMessages)
        assertEquals(550, slice.totalKnownCount)
    }

    @Test
    fun appendMessageDeduplicatesAndKeepsWindowBounded() {
        val initial = (0 until 300).map { fakeMessage(it) }
        val updated = MessageWindow.appendMessage(initial, fakeMessage(300))

        assertEquals(300, updated.visibleMessages.size)
        assertEquals("msg_1", updated.visibleMessages.first().id)
        assertEquals("msg_300", updated.visibleMessages.last().id)

        val edited = updated.visibleMessages.last().copy(text = "Edited text")
        val deduped = MessageWindow.appendMessage(updated.visibleMessages, edited)
        assertEquals(300, deduped.visibleMessages.size)
        assertEquals("Edited text", deduped.visibleMessages.last().text)
    }

    @Test
    fun prependOlderPageKeepsRequestedOlderWindowBounded() {
        val current = (200 until 350).map { fakeMessage(it) }
        val older = (0 until 200).map { fakeMessage(it) }
        val merged = MessageWindow.prependOlderPage(current, older, maxCount = 300)

        assertEquals(300, merged.size)
        assertEquals("msg_0", merged.first().id)
        assertEquals("msg_299", merged.last().id)
        assertFalse(merged.groupBy { it.id }.any { it.value.size > 1 })
    }
}
