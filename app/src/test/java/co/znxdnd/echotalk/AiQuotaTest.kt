package co.znxdnd.echotalk

import co.znxdnd.echotalk.translation.AI_QUOTA_EXHAUSTED_MESSAGE
import co.znxdnd.echotalk.translation.AiConsumeDto
import co.znxdnd.echotalk.translation.TranslationRoute
import co.znxdnd.echotalk.translation.chooseRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AiQuotaTest {
    @Test
    fun routePrefersCacheThenOnDeviceThenAiThenUnavailable() {
        assertEquals(TranslationRoute.CACHED, chooseRoute(cached = true, sourceLanguageDownloaded = true, online = true))
        assertEquals(TranslationRoute.ON_DEVICE, chooseRoute(cached = false, sourceLanguageDownloaded = true, online = true))
        assertEquals(TranslationRoute.AI, chooseRoute(cached = false, sourceLanguageDownloaded = false, online = true))
        assertEquals(TranslationRoute.UNAVAILABLE, chooseRoute(cached = false, sourceLanguageDownloaded = false, online = false))
    }

    @Test
    fun exhaustedQuotaUsesExactPromptMessage() {
        val dto = AiConsumeDto(allowed = false, cap = 5, remaining = 0)
        assertFalse(dto.allowed)
        assertEquals(
            "You've used today's free AI translations. Premium gives you 100 a day.",
            AI_QUOTA_EXHAUSTED_MESSAGE
        )
    }
}
