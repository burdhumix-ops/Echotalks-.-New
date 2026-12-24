package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.estimateChatStorageBytes
import co.znxdnd.echotalk.data.model.ChatMessage
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatStorageTest {
    @Test
    fun estimatesStorageUsedPerChatIncludingMedia() {
        val textOnly = listOf(ChatMessage(id = "1", sender = "A", text = "hello"))
        val withMedia = listOf(ChatMessage(id = "2", sender = "A", text = "photo", mediaUrl = "https://cdn.example/p.jpg"))
        assertTrue(estimateChatStorageBytes(textOnly) > 0L)
        assertTrue(estimateChatStorageBytes(withMedia) > estimateChatStorageBytes(textOnly))
    }
}
