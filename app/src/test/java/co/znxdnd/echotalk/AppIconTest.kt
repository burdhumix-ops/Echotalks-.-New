package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.AppIconChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconTest {
    @Test
    fun definesDefaultGoldAndNightAliasesWithExpectedPremiumFlags() {
        assertEquals(listOf("IconDefault", "IconGold", "IconNight"), AppIconChoice.entries.map { it.alias })
        assertFalse(AppIconChoice.DEFAULT.requiresPremium)
        assertTrue(AppIconChoice.GOLD.requiresPremium)
        assertTrue(AppIconChoice.NIGHT.requiresPremium)
    }
}
