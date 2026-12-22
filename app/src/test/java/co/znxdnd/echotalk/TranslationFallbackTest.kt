package co.znxdnd.echotalk

import co.znxdnd.echotalk.translation.OfflineTranslationManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationFallbackTest {

    @Test
    fun fallsBackToCloudWhenOnlineAndOfflineEngineReturnsNull() = runTest {
        var offlineAttempts = 0
        var onlineAttempts = 0
        val manager = OfflineTranslationManager(
            offlineTranslator = { _, _, _ ->
                offlineAttempts++
                null
            },
            onlineFallbackTranslator = { _, _ ->
                onlineAttempts++
                "Good morning"
            },
            isOnlineProvider = { true }
        )

        val result = manager.translate(
            text = "Buenos dias",
            targetLanguageCode = "en",
            sourceLanguageCode = "es"
        )

        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()
        assertEquals(1, offlineAttempts)
        assertEquals(1, onlineAttempts)
        assertFalse(payload.usedOfflineEngine)
        assertEquals("Good morning", payload.translatedText)
    }

    @Test
    fun prefersPerCallOnlineFallbackOverDefaultFallback() = runTest {
        var defaultUsed = false
        val manager = OfflineTranslationManager(
            offlineTranslator = { _, _, _ -> null },
            onlineFallbackTranslator = { _, _ ->
                defaultUsed = true
                "default"
            },
            isOnlineProvider = { true }
        )

        val result = manager.translate(
            text = "Danke",
            targetLanguageCode = "en",
            sourceLanguageCode = "de",
            onlineFallback = { _, _ -> "Thank you" }
        )

        assertTrue(result.isSuccess)
        assertEquals("Thank you", result.getOrThrow().translatedText)
        assertFalse(defaultUsed)
    }
}
