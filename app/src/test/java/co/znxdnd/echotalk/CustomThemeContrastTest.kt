package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.data.personalization.ContrastProtector
import co.znxdnd.echotalk.data.personalization.CustomTheme
import co.znxdnd.echotalk.data.personalization.CustomThemeContrastRules
import co.znxdnd.echotalk.data.personalization.SemanticColorRoles
import co.znxdnd.echotalk.ui.theme.ThemeManager
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomThemeContrastTest {

    @Test
    fun defaultPalettePassesWcagAaAcrossAllPairs() {
        val result = CustomThemeContrastRules.validateWcagAa(SemanticColorRoles.defaultPalette())
        assertTrue("Default palette failed AA: ${result.failures}", result.isPassing)
        assertTrue(result.minRatio >= 4.5f)
    }

    @Test
    fun customThemeColorSchemeGuaranteesLegibleOnPrimaryRegardlessOfPrimaryTextColor() {
        val lightThemeWithDarkTextAndDarkPrimary = CustomTheme(
            id = "custom_test_1",
            name = "Dark Primary Light Surface",
            colors = SemanticColorRoles.defaultPalette().copy(
                mainBackground = Color(0xFFF8FAFC),
                cardSurface = Color(0xFFFFFFFF),
                primaryText = Color(0xFF0F172A),
                secondaryText = Color(0xFF334155),
                primary = Color(0xFF1E3A8A),
                secondary = Color(0xFF0F766E)
            ),
            isDark = false
        )
        val scheme = ThemeManager.getColorSchemeForCustomTheme(lightThemeWithDarkTextAndDarkPrimary)
        val onPrimaryRatio = ContrastProtector.getContrastRatio(scheme.onPrimary, scheme.primary)
        val onSecondaryRatio = ContrastProtector.getContrastRatio(scheme.onSecondary, scheme.secondary)
        assertTrue("Expected onPrimary >= 4.5:1, got $onPrimaryRatio", onPrimaryRatio >= 4.5f)
        assertTrue("Expected onSecondary >= 4.5:1, got $onSecondaryRatio", onSecondaryRatio >= 4.5f)
    }
}
