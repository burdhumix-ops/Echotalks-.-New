package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.theme.compositeOver
import co.znxdnd.echotalk.ui.theme.contrastRatio
import co.znxdnd.echotalk.ui.theme.specialPaletteFor
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies editor top bar and dock label readability on Aiko (light) and Ichiro (dark)
 * special artwork themes using the app's own WCAG contrast helpers.
 */
class ThemeReadabilityTest {

    @Test
    fun aikoLightEditorBarMeetsContrastThreshold() {
        val palette = specialPaletteFor(AppTheme.SPECIAL_AIKO)
        assertNotNull(palette)
        palette!!
        val bgTop = compositeOver(palette.glassTop, Color(0xFFFFF4F7))
        val bgBottom = compositeOver(palette.glassBottom, Color(0xFFFFF0F5))
        assertTrue(contrastRatio(palette.textPrimary, bgTop) >= 4.5f)
        assertTrue(contrastRatio(palette.textPrimary, bgBottom) >= 4.5f)
        assertTrue(contrastRatio(palette.textSecondary, bgTop) >= 4.5f)
        assertTrue(contrastRatio(palette.textOnAccent, palette.accent) >= 4.5f)
    }

    @Test
    fun ichiroDarkEditorBarMeetsContrastThreshold() {
        val palette = specialPaletteFor(AppTheme.SPECIAL_WEB)
        assertNotNull(palette)
        palette!!
        val bgTop = compositeOver(palette.glassTop, Color(0xFF140B20))
        val bgBottom = compositeOver(palette.glassBottom, Color(0xFF0E0814))
        assertTrue(contrastRatio(palette.textPrimary, bgTop) >= 4.5f)
        assertTrue(contrastRatio(palette.textPrimary, bgBottom) >= 4.5f)
        assertTrue(contrastRatio(palette.textSecondary, bgTop) >= 4.5f)
        assertTrue(contrastRatio(palette.textOnAccent, palette.accent) >= 4.5f)
    }
}
