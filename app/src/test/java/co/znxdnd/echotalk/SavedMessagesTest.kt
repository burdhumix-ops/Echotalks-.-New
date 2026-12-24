package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.SavedMessageDto
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class SavedMessagesTest {
    @Test
    fun decodesSavedMessageDtoFromServerPayload() {
        val json = """{"id":"sm-1","user_id":"u-1","message_type":"text","body":"Remember this link","media_url":null,"created_at":"2026-12-24T10:00:00Z"}"""
        val item = SupabaseClientProvider.json.decodeFromString<SavedMessageDto>(json)
        assertEquals("sm-1", item.id)
        assertEquals("text", item.messageType)
        assertEquals("Remember this link", item.body)
    }
}
