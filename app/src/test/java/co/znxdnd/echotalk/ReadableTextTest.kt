package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.theme.contrastRatio
import co.znxdnd.echotalk.ui.theme.readableTextOn
import co.znxdnd.echotalk.ui.theme.specialPaletteFor
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadableTextTest {

    @Test
    fun readableTextOnAlwaysMeets4_5To1AndNeverMatchesBackground() {
        val midGrey = Color(0xFF808080)
        val aiko = specialPaletteFor(AppTheme.SPECIAL_AIKO)!!
        val ichiro = specialPaletteFor(AppTheme.SPECIAL_WEB)!!

        val pairs = listOf(
            Triple(aiko.card, aiko.textPrimary, aiko),
            Triple(aiko.accent, Color.White, aiko),
            Triple(ichiro.card, ichiro.textPrimary, ichiro),
            Triple(ichiro.accent, Color.White, ichiro),
            Triple(midGrey, midGrey, null),
            Triple(Color(0xFFEEEEEE), Color(0xFFCCCCCC), aiko),
            Triple(Color(0xFF1A1A1A), Color(0xFF333333), ichiro)
        )
        for ((bg, preferred, palette) in pairs) {
            val chosen = readableTextOn(bg, preferred, palette)
            val ratio = contrastRatio(chosen, bg)
            assertNotEquals("Chosen text must never equal background", bg, chosen)
            assertTrue("Expected ratio >= 4.5 for bg=$bg chosen=$chosen got $ratio", ratio >= 4.5f)
        }
    }
}
