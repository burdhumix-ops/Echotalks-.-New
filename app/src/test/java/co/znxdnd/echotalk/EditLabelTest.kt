package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.formatEditedLabel
import co.znxdnd.echotalk.data.model.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class EditLabelTest {
    @Test
    fun appendsEditedLabelWhenEditedAtIsPresent() {
        val plain = ChatMessage(id = "1", sender = "A", text = "hi", timestamp = "10:00 AM")
        val edited = plain.copy(editedAt = "2026-12-24T10:05:00Z")
        assertEquals("10:00 AM", formatEditedLabel(plain.timestamp, plain.editedAt))
        assertEquals("10:00 AM · edited", formatEditedLabel(edited.timestamp, edited.editedAt))
    }
}
