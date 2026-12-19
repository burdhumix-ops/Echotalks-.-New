package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.experience.SeasonKind
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.contrastRatio
import co.znxdnd.echotalk.ui.theme.getColorSchemeForTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    private val requiredThemes = listOf(
        AppTheme.IOS_GLASS,         // Frost
        AppTheme.WARM_SAND,         // Sand
        AppTheme.MIDNIGHT_EMERALD,  // Forest
        AppTheme.OBSIDIAN,          // Carbon
        AppTheme.VELVET_ROSE_GOLD,  // Rose Velvet
        AppTheme.PINK_BLUSH,        // Blush
        AppTheme.AURORA_BLOOM,      // Aurora Bloom
        AppTheme.SPECIAL_AIKO,      // Aiko
        AppTheme.SPECIAL_WEB        // Ichiro
    )

    @Test
    fun bodyTextOnBackgroundAndSurfacePassesWcagAA() {
        for (theme in requiredThemes) {
            val scheme = getColorSchemeForTheme(theme)
            val bgRatio = contrastRatio(scheme.onBackground, scheme.background)
            val surfRatio = contrastRatio(scheme.onSurface, scheme.surface)
            val variantRatio = contrastRatio(scheme.onSurfaceVariant, scheme.surface)
            assertTrue("$theme onBackground/background ratio=$bgRatio < 4.5", bgRatio >= 4.5f)
            assertTrue("$theme onSurface/surface ratio=$surfRatio < 4.5", surfRatio >= 4.5f)
            assertTrue("$theme onSurfaceVariant/surface ratio=$variantRatio < 4.5", variantRatio >= 4.5f)
        }
    }

    @Test
    fun primaryButtonLabelPassesLargeTextOrBetter() {
        for (theme in requiredThemes) {
            val scheme = getColorSchemeForTheme(theme)
            val btnRatio = contrastRatio(scheme.onPrimary, scheme.primary)
            assertTrue("$theme onPrimary/primary ratio=$btnRatio < 3.0", btnRatio >= 3.0f)
        }
    }

    @Test
    fun seasonalAccentShiftPreservesContrastAndLeavesArtworkThemesUntouched() {
        for (theme in requiredThemes) {
            val baseScheme = getColorSchemeForTheme(theme)
            val baseCustom = ThemeManager.getCustomColors(theme)
            for (season in SeasonKind.entries) {
                val (shiftedScheme, shiftedCustom) = ThemeManager.applySeasonalAccentShift(
                    theme = theme,
                    scheme = baseScheme,
                    custom = baseCustom,
                    enabled = true,
                    season = season
                )
                val btnRatio = contrastRatio(shiftedScheme.onPrimary, shiftedScheme.primary)
                assertTrue(
                    "$theme ($season) onPrimary/primary ratio=$btnRatio < 3.0",
                    btnRatio >= 3.0f
                )
                if (theme == AppTheme.SPECIAL_AIKO || theme == AppTheme.SPECIAL_WEB) {
                    assertEquals(baseScheme.primary, shiftedScheme.primary)
                    assertEquals(baseCustom.primaryAccent, shiftedCustom.primaryAccent)
                }
            }
        }
    }
}
