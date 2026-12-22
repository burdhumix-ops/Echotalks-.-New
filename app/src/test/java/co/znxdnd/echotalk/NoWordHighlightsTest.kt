package co.znxdnd.echotalk

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoWordHighlightsTest {

    @Test
    fun chatBubbleHasNoWordHighlightsOrInlineTranslateAndMenuUsesPlainLabels() {
        val bubbleFile = File("src/main/java/co/znxdnd/echotalk/ui/components/TelegramChatBubble.kt")
        val menuFile = File("src/main/java/co/znxdnd/echotalk/ui/components/MessengerFloatingTray.kt")
        assertTrue("TelegramChatBubble.kt must exist", bubbleFile.exists())
        assertTrue("MessengerFloatingTray.kt must exist", menuFile.exists())

        val bubbleContent = bubbleFile.readText()
        val menuContent = menuFile.readText()

        assertFalse(bubbleContent.contains("TextDecoration.Underline"))
        assertFalse(bubbleContent.contains("ClickableText("))
        assertFalse(bubbleContent.contains("message_translate_button_"))
        assertFalse(bubbleContent.contains("Translate with AI"))
        assertFalse(bubbleContent.contains("AI Translate"))

        assertTrue(menuContent.contains("\"Translate\""))
        assertTrue(menuContent.contains("\"Show original\""))
        assertFalse(menuContent.contains("Translate with AI"))
        assertFalse(menuContent.contains("AI Translate"))
    }
}
