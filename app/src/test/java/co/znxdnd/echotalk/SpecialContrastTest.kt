package co.znxdnd.echotalk

import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.theme.compositeOver
import co.znxdnd.echotalk.ui.theme.contrastRatio
import co.znxdnd.echotalk.ui.theme.relativeLuminance
import co.znxdnd.echotalk.ui.theme.specialPaletteFor
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SpecialContrastTest {

    private data class ThemeBackdropSpec(
        val theme: AppTheme,
        val veilTop: Color,
        val veilBottom: Color,
        val worstCaseBackdrop: Color
    )

    private val specs = listOf(
        ThemeBackdropSpec(
            theme = AppTheme.SPECIAL_AIKO,
            veilTop = Color(0xD9FBF4F6),
            veilBottom = Color(0xC7FBF4F6),
            worstCaseBackdrop = Color(0xFF9E6B7B) // mid-rose artwork area
        ),
        ThemeBackdropSpec(
            theme = AppTheme.SPECIAL_WEB,
            veilTop = Color(0x99080410),
            veilBottom = Color(0xD9080410),
            worstCaseBackdrop = Color(0xFF4A3366) // brighter violet artwork highlight
        )
    )

    @Test
    fun textPrimaryOnGlassIsAtLeast7To1AndSecondaryAtLeast4_5To1() {
        for (spec in specs) {
            val palette = specialPaletteFor(spec.theme)!!
            val glassSurfaces = listOf(
                "card" to compositeOver(palette.card, spec.worstCaseBackdrop),
                "glassTop" to compositeOver(palette.glassTop, spec.worstCaseBackdrop),
                "glassBottom" to compositeOver(palette.glassBottom, spec.worstCaseBackdrop),
                "veilTop" to compositeOver(spec.veilTop, spec.worstCaseBackdrop),
                "veilBottom" to compositeOver(spec.veilBottom, spec.worstCaseBackdrop)
            )
            for ((name, bg) in glassSurfaces) {
                val pRatio = contrastRatio(palette.textPrimary, bg)
                val sRatio = contrastRatio(palette.textSecondary, bg)
                assertTrue("${spec.theme} textPrimary on $name ratio=$pRatio < 7.0", pRatio >= 7.0f)
                assertTrue("${spec.theme} textSecondary on $name ratio=$sRatio < 4.5", sRatio >= 4.5f)
            }
        }
    }

    @Test
    fun textOnAccentPassesWcagAA() {
        for (spec in specs) {
            val palette = specialPaletteFor(spec.theme)!!
            val ratioStart = contrastRatio(palette.textOnAccent, palette.accent)
            val ratioEnd = contrastRatio(palette.textOnAccent, palette.accentEnd)
            assertTrue("${spec.theme} textOnAccent on accent ratio=$ratioStart < 4.5", ratioStart >= 4.5f)
            assertTrue("${spec.theme} textOnAccent on accentEnd ratio=$ratioEnd < 4.5", ratioEnd >= 4.5f)
        }
    }

    @Test
    fun navLabelOnNavGradientPassesWcagAA() {
        for (spec in specs) {
            val palette = specialPaletteFor(spec.theme)!!
            val navTop = compositeOver(palette.glassTop, spec.worstCaseBackdrop)
            val navBottom = compositeOver(palette.glassBottom, spec.worstCaseBackdrop)
            val ratioTop = contrastRatio(palette.textPrimary, navTop)
            val ratioBottom = contrastRatio(palette.textPrimary, navBottom)
            assertTrue("${spec.theme} nav label on top ratio=$ratioTop < 4.5", ratioTop >= 4.5f)
            assertTrue("${spec.theme} nav label on bottom ratio=$ratioBottom < 4.5", ratioBottom >= 4.5f)
        }
    }

    @Test
    fun textAndSurfaceLuminanceDifferSignificantly() {
        for (spec in specs) {
            val palette = specialPaletteFor(spec.theme)!!
            val cardBg = compositeOver(palette.card, spec.worstCaseBackdrop)
            val diff = abs(relativeLuminance(palette.textPrimary) - relativeLuminance(cardBg))
            assertTrue("${spec.theme} luminance diff=$diff too small", diff >= 0.45f)
        }
    }
}
