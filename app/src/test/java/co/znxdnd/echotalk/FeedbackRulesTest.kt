package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.feedback.FeedbackRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackRulesTest {

    @Test
    fun referenceCodeValidation() {
        assertTrue(FeedbackRules.isValidReferenceCode("EC-1A2B3C4D"))
        assertFalse(FeedbackRules.isValidReferenceCode("EC-abc"))
    }

    @Test
    fun fourCharacterTitleIsRefused() {
        assertFalse(FeedbackRules.isValidTitle("abcd"))
        assertTrue(FeedbackRules.isValidTitle("abcde"))
    }

    @Test
    fun deviceInfoKeepsOnlyAllowedFourKeys() {
        val raw = mapOf(
            "app_version_name" to "1.0.0",
            "android_version" to "14",
            "device_model" to "Pixel",
            "screen_density" to "420dpi",
            "user_id" to "secret-uid",
            "token" to "secret-token",
            "message_text" to "private"
        )
        val clean = FeedbackRules.sanitizeDeviceInfo(raw)
        assertEquals(
            setOf("app_version_name", "android_version", "device_model", "screen_density"),
            clean.keys
        )
    }
}
