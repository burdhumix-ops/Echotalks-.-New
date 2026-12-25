package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.AiQuotaDto
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumFeature
import co.znxdnd.echotalk.premium.PremiumStatusDto
import co.znxdnd.echotalk.premium.unlocks
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumGateTest {
    @Test
    fun unlocksFeaturesOnlyWhenPremiumIsActive() {
        val premium = Entitlements(
            status = PremiumStatusDto(active = true),
            limits = Entitlements.PREMIUM_DEFAULT_LIMITS,
            quota = AiQuotaDto(cap = 100, used = 0)
        )
        PremiumFeature.entries.forEach { feature ->
            assertFalse(Entitlements.FREE.unlocks(feature))
            assertTrue(premium.unlocks(feature))
        }
    }
}
