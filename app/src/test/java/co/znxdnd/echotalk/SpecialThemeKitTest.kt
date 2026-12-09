package co.znxdnd.echotalk

import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.layout.AdaptiveNavigationMode
import co.znxdnd.echotalk.ui.layout.computeAdaptiveLayoutState
import co.znxdnd.echotalk.ui.theme.isAikoThemeActive
import co.znxdnd.echotalk.ui.theme.resolveSpecialArtworkResId
import co.znxdnd.echotalk.ui.theme.specialPaletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecialThemeKitTest {

    @Test
    fun `normal themes have no special palette`() {
        AppTheme.entries
            .filter { it != AppTheme.SPECIAL_AIKO && it != AppTheme.SPECIAL_WEB }
            .forEach { assertNull("${it.name} must not have a palette", specialPaletteFor(it)) }
    }

    @Test
    fun `aiko is a light palette with a face and a paper texture and no spider`() {
        val palette = specialPaletteFor(AppTheme.SPECIAL_AIKO)
        assertNotNull(palette)
        assertFalse(palette!!.isDark)
        assertNotNull(palette.textureRes)
        assertNull(palette.spiderRes)
        assertEquals(AppTheme.SPECIAL_AIKO, palette.theme)
    }

    @Test
    fun `ichiro is a dark palette with a face, a web texture and a spider`() {
        val palette = specialPaletteFor(AppTheme.SPECIAL_WEB)
        assertNotNull(palette)
        assertTrue(palette!!.isDark)
        assertNotNull(palette.spiderRes)
        assertEquals(AppTheme.SPECIAL_WEB, palette.theme)
    }

    @Test
    fun `flip cover switches aiko background to wide cover artwork only on flip cover screens`() {
        val flipState = computeAdaptiveLayoutState(widthDp = 280.dp, heightDp = 320.dp)
        val phoneState = computeAdaptiveLayoutState(widthDp = 390.dp, heightDp = 844.dp)
        val tabletState = computeAdaptiveLayoutState(widthDp = 900.dp, heightDp = 1200.dp)

        assertTrue(flipState.isShortAndNarrow)
        assertEquals(AdaptiveNavigationMode.FLIP_SIDE_RAIL, flipState.navigationMode)

        assertEquals(
            R.drawable.special_aiko_cover,
            resolveSpecialArtworkResId(AppTheme.SPECIAL_AIKO, R.drawable.theme_special_aiko, flipState.isShortAndNarrow)
        )
        assertEquals(
            R.drawable.theme_special_aiko,
            resolveSpecialArtworkResId(AppTheme.SPECIAL_AIKO, R.drawable.theme_special_aiko, phoneState.isShortAndNarrow)
        )
        assertEquals(
            R.drawable.theme_special_aiko,
            resolveSpecialArtworkResId(AppTheme.SPECIAL_AIKO, R.drawable.theme_special_aiko, tabletState.isShortAndNarrow)
        )
    }

    @Test
    fun `flip cover artwork never applies to ichiro or normal themes`() {
        assertEquals(
            R.drawable.theme_special_web,
            resolveSpecialArtworkResId(AppTheme.SPECIAL_WEB, R.drawable.theme_special_web, isFlipCoverScreen = true)
        )
        AppTheme.entries
            .filter { it != AppTheme.SPECIAL_AIKO && it != AppTheme.SPECIAL_WEB }
            .forEach { theme ->
                assertNull(resolveSpecialArtworkResId(theme, null, isFlipCoverScreen = true))
            }
    }

    @Test
    fun `aiko surface gating activates exclusively for SPECIAL_AIKO`() {
        assertTrue(isAikoThemeActive(AppTheme.SPECIAL_AIKO))
        AppTheme.entries
            .filter { it != AppTheme.SPECIAL_AIKO }
            .forEach { theme ->
                assertFalse("${theme.name} must not activate Aiko surfaces", isAikoThemeActive(theme))
            }
    }
}
