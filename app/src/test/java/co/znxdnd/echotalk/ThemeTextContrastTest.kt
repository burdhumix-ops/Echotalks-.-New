package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.components.part2.CustomThemeSpec
import co.znxdnd.echotalk.ui.components.part2.contrastRatio
import co.znxdnd.echotalk.ui.components.part2.unreadableColour
import co.znxdnd.echotalk.ui.theme.contrastRatio as themeContrastRatio
import co.znxdnd.echotalk.ui.theme.specialPaletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTextContrastTest {
    @Test
    fun allSpecialPalettesHaveHighContrastBetweenTextAndCard() {
        listOf(AppTheme.SPECIAL_AIKO, AppTheme.SPECIAL_WEB).forEach { theme ->
            val palette = specialPaletteFor(theme)
            if (palette != null) {
                val ratio = themeContrastRatio(palette.textPrimary, palette.card)
                assertTrue("Expected contrast >= 4.5:1 for $theme, got $ratio", ratio >= 4.5f)
            }
        }
    }

    @Test
    fun unreadableColourNamesFailingSurfaceAndAcceptsAccessibleTheme() {
        val good = CustomThemeSpec(
            name = "Clean Dark",
            background = 0xFF101218,
            card = 0xFF1A1E28,
            accent = 0xFF60A5FA,
            text = 0xFFF8FAFC
        )
        assertNull(unreadableColour(good))

        val badBg = good.copy(background = 0xFFEEEEEE)
        assertEquals("background", unreadableColour(badBg))

        val badCard = good.copy(card = 0xFFE5E7EB)
        assertEquals("card", unreadableColour(badCard))

        assertTrue(contrastRatio(Color.White, Color(0xD9000000.toInt())) >= 4.5f || contrastRatio(Color.White, Color(0xFF262626)) >= 4.5f)
    }
}
