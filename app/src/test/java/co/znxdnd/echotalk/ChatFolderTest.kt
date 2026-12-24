package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.ChatFolder
import co.znxdnd.echotalk.data.chat.ChatSummary
import co.znxdnd.echotalk.data.chat.countByFolder
import co.znxdnd.echotalk.data.chat.matches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatFolderTest {
    @Test
    fun filtersAndCountsFoldersExcludingArchived() {
        val friend = ChatSummary("f1", isFriend = true, isIncomingRequest = false, isAcceptedRequest = false, unreadCount = 2, markedUnread = false, archived = false)
        val personal = ChatSummary("p1", isFriend = false, isIncomingRequest = false, isAcceptedRequest = true, unreadCount = 0, markedUnread = true, archived = false)
        val req = ChatSummary("r1", isFriend = false, isIncomingRequest = true, isAcceptedRequest = false, unreadCount = 0, markedUnread = false, archived = false)
        val archived = ChatSummary("a1", isFriend = true, isIncomingRequest = false, isAcceptedRequest = false, unreadCount = 5, markedUnread = true, archived = true)
        val list = listOf(friend, personal, req, archived)

        assertTrue(ChatFolder.FRIENDS.matches(friend))
        assertTrue(ChatFolder.PERSONAL.matches(personal))
        assertTrue(ChatFolder.REQUESTS.matches(req))
        assertFalse(ChatFolder.ALL.matches(archived))

        val counts = countByFolder(list)
        assertEquals(3, counts[ChatFolder.ALL])
        assertEquals(1, counts[ChatFolder.FRIENDS])
        assertEquals(1, counts[ChatFolder.PERSONAL])
        assertEquals(1, counts[ChatFolder.REQUESTS])
        assertEquals(2, counts[ChatFolder.UNREAD])
    }
}
