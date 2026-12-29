package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.ui.theme.LiveThemePalettes
import co.znxdnd.echotalk.ui.theme.LiveThemeSpecs
import co.znxdnd.echotalk.ui.theme.meetsBodyTextContrast
import co.znxdnd.echotalk.ui.theme.themeContrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveThemeContrastTest {

    @Test
    fun allFiveLiveThemesMatchExactHexPalettes() {
        assertEquals(5, LiveThemePalettes.all.size)

        assertEquals(Color(0xFF0B0604), LiveThemePalettes.EmberSmoke.base)
        assertEquals(Color(0xFF3A1A0E), LiveThemePalettes.EmberSmoke.smoke1)
        assertEquals(Color(0xFF7A2E12), LiveThemePalettes.EmberSmoke.smoke2)
        assertEquals(Color(0xFFD9642B), LiveThemePalettes.EmberSmoke.smoke3)

        assertEquals(Color(0xFF04101C), LiveThemePalettes.OceanHaze.base)
        assertEquals(Color(0xFF0E3B5C), LiveThemePalettes.OceanHaze.smoke1)
        assertEquals(Color(0xFF1F6F8B), LiveThemePalettes.OceanHaze.smoke2)
        assertEquals(Color(0xFF7FD1E6), LiveThemePalettes.OceanHaze.smoke3)

        assertEquals(Color(0xFF0A0614), LiveThemePalettes.VioletDusk.base)
        assertEquals(Color(0xFF2B1A4D), LiveThemePalettes.VioletDusk.smoke1)
        assertEquals(Color(0xFF5B2A86), LiveThemePalettes.VioletDusk.smoke2)
        assertEquals(Color(0xFFC084FC), LiveThemePalettes.VioletDusk.smoke3)

        assertEquals(Color(0xFF05100A), LiveThemePalettes.ForestMist.base)
        assertEquals(Color(0xFF123B26), LiveThemePalettes.ForestMist.smoke1)
        assertEquals(Color(0xFF2F6B4A), LiveThemePalettes.ForestMist.smoke2)
        assertEquals(Color(0xFF9BD5B0), LiveThemePalettes.ForestMist.smoke3)

        assertEquals(Color(0xFF120609), LiveThemePalettes.RoseCloud.base)
        assertEquals(Color(0xFF4A1B2E), LiveThemePalettes.RoseCloud.smoke1)
        assertEquals(Color(0xFF8C2F55), LiveThemePalettes.RoseCloud.smoke2)
        assertEquals(Color(0xFFF5A3C2), LiveThemePalettes.RoseCloud.smoke3)
    }

    @Test
    fun allLiveThemesMeetBodyTextContrastRatio() {
        LiveThemePalettes.all.forEach { palette ->
            val ratio = themeContrastRatio(palette.onBackground, palette.base)
            assertTrue(
                "${palette.name} body text contrast ($ratio) must be >= 4.5:1",
                meetsBodyTextContrast(palette.onBackground, palette.base)
            )
            assertEquals(0.85f, palette.surface.alpha, 0.001f)
        }
        assertEquals(0.30f, LiveThemeSpecs.SCRIM_ALPHA, 0.001f)
    }
}
