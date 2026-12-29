package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.theme.LiveThemeSpecs
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.getColorSchemeForTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultThemeTest {

    @Test
    fun defaultThemeIsBlackWithWhiteText() {
        assertEquals(AppTheme.BLACK, LiveThemeSpecs.DEFAULT_THEME)
        val scheme = getColorSchemeForTheme(AppTheme.BLACK)
        assertEquals(Color(0xFF000000), scheme.background)
        assertEquals(Color(0xFFFFFFFF), scheme.onBackground)
        assertTrue(ThemeManager.isDark(AppTheme.BLACK))
    }
}
