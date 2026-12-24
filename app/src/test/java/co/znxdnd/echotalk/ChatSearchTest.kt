package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.searchMessagesInRange
import co.znxdnd.echotalk.data.model.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatSearchTest {
    @Test
    fun searchesInsideChatWithinDateRange() {
        val msgs = listOf(
            ChatMessage(id = "1", sender = "A", text = "coffee plan", timestampMillis = 100L),
            ChatMessage(id = "2", sender = "A", text = "coffee plan", timestampMillis = 500L),
            ChatMessage(id = "3", sender = "B", text = "movie night", timestampMillis = 500L)
        )
        val found = searchMessagesInRange(msgs, query = "coffee", fromMillis = 200L, toMillis = 600L)
        assertEquals(listOf("2"), found.map { it.id })
    }
}
