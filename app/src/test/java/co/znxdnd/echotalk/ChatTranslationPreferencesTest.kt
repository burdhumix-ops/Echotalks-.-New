package co.znxdnd.echotalk

import co.znxdnd.echotalk.translation.ChatTranslationPreferences
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatTranslationPreferencesTest {

    @After
    fun tearDown() {
        ChatTranslationPreferences.clearForTesting()
    }

    @Test
    fun remembersAutoTranslatePerAccountAndConversation() {
        assertFalse(ChatTranslationPreferences.isEnabled(null, "acct-a", "partner-1"))

        ChatTranslationPreferences.setEnabled(null, "acct-a", "partner-1", true)
        assertTrue(ChatTranslationPreferences.isEnabled(null, "acct-a", "partner-1"))
        assertFalse(ChatTranslationPreferences.isEnabled(null, "acct-a", "partner-2"))
        assertFalse(ChatTranslationPreferences.isEnabled(null, "acct-b", "partner-1"))

        ChatTranslationPreferences.setEnabled(null, "acct-a", "partner-1", false)
        assertFalse(ChatTranslationPreferences.isEnabled(null, "acct-a", "partner-1"))
    }
}
