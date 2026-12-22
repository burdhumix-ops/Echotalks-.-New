package co.znxdnd.echotalk

import co.znxdnd.echotalk.translation.OfflineTranslationManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineTranslationTest {

    @Test
    fun translatesOfflineFirstWithoutCallingCloudFallback() = runTest {
        var cloudCalled = false
        val manager = OfflineTranslationManager(
            offlineTranslator = { text, src, tgt ->
                if (text == "Hola amigo" && tgt == "en") "Hello friend ($src)" else null
            },
            onlineFallbackTranslator = { _, _ ->
                cloudCalled = true
                "Should not be used"
            },
            isOnlineProvider = { false }
        )

        val result = manager.translate(
            text = "Hola amigo",
            targetLanguageCode = "en",
            sourceLanguageCode = "es"
        )

        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()
        assertTrue(payload.usedOfflineEngine)
        assertEquals("Hello friend (es)", payload.translatedText)
        assertFalse(cloudCalled)
    }

    @Test
    fun failsGracefullyWhenOfflineAndPackMissing() = runTest {
        val manager = OfflineTranslationManager(
            offlineTranslator = { _, _, _ -> null },
            onlineFallbackTranslator = { _, _ -> "Cloud translation" },
            isOnlineProvider = { false }
        )

        val result = manager.translate(
            text = "Bonjour",
            targetLanguageCode = "en",
            sourceLanguageCode = "fr"
        )

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("offline", ignoreCase = true) == true)
    }
}
