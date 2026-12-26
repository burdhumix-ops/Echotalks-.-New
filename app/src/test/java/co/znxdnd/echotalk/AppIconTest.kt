package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.AppIconChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconTest {
    @Test
    fun definesDefaultAndPremiumIconAliasesWithExpectedFlags() {
        assertEquals(
            listOf("IconDefault", "IconGold", "IconNight", "IconRose", "IconAurora", "IconObsidian"),
            AppIconChoice.entries.map { it.alias }
        )
        assertFalse(AppIconChoice.DEFAULT.requiresPremium)
        assertTrue(AppIconChoice.GOLD.requiresPremium)
        assertTrue(AppIconChoice.NIGHT.requiresPremium)
        assertTrue(AppIconChoice.ROSE.requiresPremium)
        assertTrue(AppIconChoice.AURORA.requiresPremium)
        assertTrue(AppIconChoice.OBSIDIAN.requiresPremium)
    }
}
