package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.data.personalization.CustomThemeContrastRules
import co.znxdnd.echotalk.data.personalization.SemanticColorRoles
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomThemeEditorTest {

    @Test
    fun lowContrastPaletteIsRejectedWithNamedFailingPairs() {
        val broken = SemanticColorRoles.defaultPalette().copy(
            mainBackground = Color(0xFFF8FAFC),
            cardSurface = Color(0xFFFFFFFF),
            primaryText = Color(0xFFE2E8F0), // too faint on white
            secondaryText = Color(0xFFE2E8F0),
            primary = Color(0xFF767C85) // true mid-slate dead-zone: 4.21:1 white, 4.24:1 dark (< 4.5:1)
        )
        val result = CustomThemeContrastRules.validateWcagAa(broken)
        assertFalse(result.isPassing)
        assertTrue(result.failures.any { it.pairName == "Primary Text on Background" })
        assertTrue(result.failures.any { it.pairName == "Primary Text on Card Surface" })
        assertTrue(result.failures.any { it.pairName == "Button Label on Primary" })
        assertTrue(result.failures.all { it.formatSummary().contains("< 4.5:1") })
    }

    @Test
    fun autoFixRepairsBrokenPaletteToPassWcagAa() {
        val broken = SemanticColorRoles.defaultPalette().copy(
            mainBackground = Color(0xFF0A0F18),
            cardSurface = Color(0xFF1A263C),
            primaryText = Color(0xFF1E293B),
            secondaryText = Color(0xFF334155),
            primary = Color(0xFFEAB308), // bright yellow fails with white and passes poorly depending on luminance
            personalDmBubble = Color(0xFF94A3B8)
        )
        assertFalse(CustomThemeContrastRules.validateWcagAa(broken).isPassing)
        val fixed = CustomThemeContrastRules.autoFixForWcagAa(broken)
        val recheck = CustomThemeContrastRules.validateWcagAa(fixed)
        assertTrue("Expected autoFix to pass AA, failures=${recheck.failures}", recheck.isPassing)
    }
}
