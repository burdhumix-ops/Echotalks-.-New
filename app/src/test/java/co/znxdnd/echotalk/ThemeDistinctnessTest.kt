package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.ui.theme.AuroraLightMainBackground
import co.znxdnd.echotalk.ui.theme.AuroraLightPrimary
import co.znxdnd.echotalk.ui.theme.EmeraldAccent
import co.znxdnd.echotalk.ui.theme.EmeraldBg
import co.znxdnd.echotalk.ui.theme.IosGlassAccent
import co.znxdnd.echotalk.ui.theme.IosGlassBg
import co.znxdnd.echotalk.ui.theme.ObsidianAccent
import co.znxdnd.echotalk.ui.theme.ObsidianBg
import co.znxdnd.echotalk.ui.theme.PinkBlushBg
import co.znxdnd.echotalk.ui.theme.PinkBlushPrimary
import co.znxdnd.echotalk.ui.theme.VelvetMidnightSlateBg
import co.znxdnd.echotalk.ui.theme.VelvetRoseGoldPrimary
import co.znxdnd.echotalk.ui.theme.WarmSandAccent
import co.znxdnd.echotalk.ui.theme.WarmSandBg
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.sqrt

class ThemeDistinctnessTest {

    private data class Identity(val name: String, val background: Color, val primary: Color)

    private val identities = listOf(
        Identity("Frost", IosGlassBg, IosGlassAccent),
        Identity("Sand", WarmSandBg, WarmSandAccent),
        Identity("Forest", EmeraldBg, EmeraldAccent),
        Identity("Carbon", ObsidianBg, ObsidianAccent),
        Identity("Rose Velvet", VelvetMidnightSlateBg, VelvetRoseGoldPrimary),
        Identity("Blush", PinkBlushBg, PinkBlushPrimary),
        Identity("Aurora Bloom", AuroraLightMainBackground, AuroraLightPrimary)
    )

    private fun distance(a: Color, b: Color): Double = sqrt(
        ((a.red - b.red) * 255.0).pow(2) +
            ((a.green - b.green) * 255.0).pow(2) +
            ((a.blue - b.blue) * 255.0).pow(2)
    )

    @Test
    fun `every pair of themes has a clearly different background`() {
        for (i in identities.indices) for (j in i + 1 until identities.size) {
            val d = distance(identities[i].background, identities[j].background)
            assertTrue("${identities[i].name} and ${identities[j].name} backgrounds are too similar: $d", d >= 15.0)
        }
    }

    @Test
    fun `every pair of themes has a clearly different accent colour`() {
        for (i in identities.indices) for (j in i + 1 until identities.size) {
            val d = distance(identities[i].primary, identities[j].primary)
            assertTrue("${identities[i].name} and ${identities[j].name} accents are too similar: $d", d >= 80.0)
        }
    }
}
