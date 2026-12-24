package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.ChatFolder
import co.znxdnd.echotalk.data.chat.ChatSummary
import co.znxdnd.echotalk.data.chat.matches
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkUnreadTest {
    @Test
    fun markedUnreadIncludesChatInUnreadFolder() {
        val readChat = ChatSummary("u1", true, false, false, unreadCount = 0, markedUnread = false, archived = false)
        val markedChat = readChat.copy(markedUnread = true)
        assertFalse(ChatFolder.UNREAD.matches(readChat))
        assertTrue(ChatFolder.UNREAD.matches(markedChat))
    }
}
