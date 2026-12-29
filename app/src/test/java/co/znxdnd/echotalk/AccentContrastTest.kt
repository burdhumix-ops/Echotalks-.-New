package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.ui.screens.profile.ProfileAccentPalette
import co.znxdnd.echotalk.ui.theme.LiveThemePalettes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentContrastTest {

    @Test
    fun allEightAccentsMeetMinimumContrastAcrossDefaultAndAllLiveThemes() {
        assertEquals(8, ProfileAccentPalette.options.size)
        val backgrounds = listOf(Color(0xFF0A0A0A)) + LiveThemePalettes.all.map { it.base }
        ProfileAccentPalette.options.forEach { accent ->
            backgrounds.forEach { bg ->
                assertTrue(
                    "Accent ${accent.id} failed >= 4.5:1 contrast",
                    ProfileAccentPalette.meetsAccentContrast(accent.color, bg)
                )
            }
        }
    }
}
