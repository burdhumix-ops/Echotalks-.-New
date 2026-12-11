package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.theme.MAX_TILT_RAD
import co.znxdnd.echotalk.ui.theme.normalizeTilt
import co.znxdnd.echotalk.ui.theme.specialBubbleBorder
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
    fun `aiko is a light palette and ichiro is a dark palette`() {
        assertFalse(specialPaletteFor(AppTheme.SPECIAL_AIKO)!!.isDark)
        assertTrue(specialPaletteFor(AppTheme.SPECIAL_WEB)!!.isDark)
    }

    @Test
    fun `each artwork theme has its face and texture, and only ichiro has a spider`() {
        val aiko = specialPaletteFor(AppTheme.SPECIAL_AIKO)!!
        val ichiro = specialPaletteFor(AppTheme.SPECIAL_WEB)!!
        assertNotNull(aiko.faceRes)
        assertNotNull(aiko.textureRes)
        assertNull(aiko.spiderRes)
        assertNotNull(ichiro.faceRes)
        assertNotNull(ichiro.textureRes)
        assertNotNull(ichiro.spiderRes)
    }

    @Test
    fun `glass cards are translucent enough to show the artwork but readable`() {
        assertTrue(specialPaletteFor(AppTheme.SPECIAL_AIKO)!!.card.alpha in 0.6f..0.85f)
        assertTrue(specialPaletteFor(AppTheme.SPECIAL_WEB)!!.card.alpha in 0.6f..0.85f)
    }

    @Test
    fun `chat bubbles have no border for either artwork theme`() {
        assertNull(specialBubbleBorder(isMine = true))
        assertNull(specialBubbleBorder(isMine = false))
    }

    @Test
    fun `tilt is limited to one unit at the maximum angle`() {
        assertEquals(1.0, normalizeTilt(MAX_TILT_RAD).toDouble(), 0.0001)
        assertEquals(-1.0, normalizeTilt(-10f).toDouble(), 0.0001)
    }
}
