package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.AiQuotaDto
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumCatalog
import co.znxdnd.echotalk.premium.PremiumStatusDto
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeLimitTest {
    @Test
    fun customThemeLimitComesFromEntitlements() {
        val premium = Entitlements(
            status = PremiumStatusDto(active = true),
            limits = Entitlements.PREMIUM_DEFAULT_LIMITS,
            quota = AiQuotaDto(cap = 100, used = 0)
        )
        assertEquals(3, PremiumCatalog.allowedCustomThemes(Entitlements.FREE))
        assertEquals(10, PremiumCatalog.allowedCustomThemes(premium))
    }
}
