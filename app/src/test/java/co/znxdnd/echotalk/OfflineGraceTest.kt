package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.AiQuotaDto
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumStatusDto
import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineGraceTest {
    @Test
    fun cachedPremiumStaysValidUntilEndsAtAndExpiresAfter() {
        val endsAt = "2027-01-10T12:00:00Z"
        val endsMs = Instant.parse(endsAt).toEpochMilli()
        val cached = Entitlements(
            status = PremiumStatusDto(active = true, plan = "yearly", endsAt = endsAt),
            limits = Entitlements.PREMIUM_DEFAULT_LIMITS,
            quota = AiQuotaDto(cap = 100, used = 0)
        )

        assertTrue(cached.effective(endsMs - 1_000L).isPremium)
        assertTrue(cached.effective(endsMs).isPremium)
        assertFalse(cached.effective(endsMs + 1_000L).isPremium)
    }
}
