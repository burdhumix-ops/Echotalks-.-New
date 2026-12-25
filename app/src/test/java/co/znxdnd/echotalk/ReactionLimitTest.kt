package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.AiQuotaDto
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumCatalog
import co.znxdnd.echotalk.premium.PremiumStatusDto
import org.junit.Assert.assertEquals
import org.junit.Test

class ReactionLimitTest {
    @Test
    fun freeGetsSixReactionsAndPremiumGetsTwenty() {
        val premium = Entitlements(
            status = PremiumStatusDto(active = true),
            limits = Entitlements.PREMIUM_DEFAULT_LIMITS,
            quota = AiQuotaDto(cap = 100, used = 0)
        )
        assertEquals(6, PremiumCatalog.availableReactions(Entitlements.FREE).size)
        assertEquals(20, PremiumCatalog.availableReactions(premium).size)
    }
}
