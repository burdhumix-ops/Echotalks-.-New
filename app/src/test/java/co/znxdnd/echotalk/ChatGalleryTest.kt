package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.ChatGalleryCategory
import co.znxdnd.echotalk.data.chat.filterChatGallery
import co.znxdnd.echotalk.data.model.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatGalleryTest {
    @Test
    fun groupsChatMessagesIntoMediaLinksAndMusicCategories() {
        val msgs = listOf(
            ChatMessage(id = "p", sender = "A", text = "", mediaUrl = "https://cdn.example/a.jpg"),
            ChatMessage(id = "v", sender = "A", text = "", mediaUrl = "https://cdn.example/b.mp4"),
            ChatMessage(id = "l", sender = "A", text = "Check https://example.org"),
            ChatMessage(id = "m", sender = "A", text = "Track", isMusic = true)
        )
        assertEquals(listOf("p"), filterChatGallery(msgs, ChatGalleryCategory.PHOTOS).map { it.id })
        assertEquals(listOf("v"), filterChatGallery(msgs, ChatGalleryCategory.VIDEOS).map { it.id })
        assertEquals(listOf("l"), filterChatGallery(msgs, ChatGalleryCategory.LINKS).map { it.id })
        assertEquals(listOf("m"), filterChatGallery(msgs, ChatGalleryCategory.MUSIC).map { it.id })
    }
}
