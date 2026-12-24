package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.ChatExportHelper
import co.znxdnd.echotalk.data.model.ChatMessage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatExportTest {
    @Test
    fun exportsOnlyChosenConversationMessages() {
        val chosen = listOf(ChatMessage(id = "m1", sender = "Self", text = "Only this chat", timestampMillis = 1234L))
        val json = ChatExportHelper.buildJson("conv-1", chosen, nowMillis = 2000L)
        assertTrue(json.contains("conv-1"))
        assertTrue(json.contains("Only this chat"))
        assertFalse(json.contains("conv-2"))
    }
}
