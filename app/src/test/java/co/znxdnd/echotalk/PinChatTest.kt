package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.ChatSummary
import co.znxdnd.echotalk.data.chat.sortPinnedFirst
import org.junit.Assert.assertEquals
import org.junit.Test

class PinChatTest {
    @Test
    fun keepsPinnedChatsAtTopInChosenOrder() {
        val chats = listOf(
            ChatSummary("a", true, false, false, 0, false, false),
            ChatSummary("b", true, false, false, 0, false, false),
            ChatSummary("c", true, false, false, 0, false, false)
        )
        val ordered = sortPinnedFirst(chats, pinnedOrder = listOf("c", "a"))
        assertEquals(listOf("c", "a", "b"), ordered.map { it.id })
    }
}
