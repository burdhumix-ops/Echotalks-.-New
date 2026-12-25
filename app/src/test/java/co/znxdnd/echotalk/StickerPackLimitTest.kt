package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.AiQuotaDto
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumCatalog
import co.znxdnd.echotalk.premium.PremiumStatusDto
import org.junit.Assert.assertTrue
import org.junit.Test

class StickerPackLimitTest {
    @Test
    fun premiumUnlocksMoreBundledStickerPacksThanFree() {
        val premium = Entitlements(
            status = PremiumStatusDto(active = true),
            limits = Entitlements.PREMIUM_DEFAULT_LIMITS,
            quota = AiQuotaDto(cap = 100, used = 0)
        )
        val freePacks = PremiumCatalog.availableStickerPacks(Entitlements.FREE)
        val premiumPacks = PremiumCatalog.availableStickerPacks(premium)
        assertTrue(freePacks.none { it.isPremium })
        assertTrue(premiumPacks.size > freePacks.size)
    }
}
