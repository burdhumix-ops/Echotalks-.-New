package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RubySpecTest {
    @Test
    fun `identity label age and prefs key match specification`() {
        assertEquals("Ruby", RubySpec.NAME)
        assertEquals("Companion", RubySpec.LABEL)
        assertEquals(24, RubySpec.AGE_YEARS)
        assertEquals("companion_ruby", RubySpec.PREFS_KEY)
        assertEquals(490, RubySpec.REF_WIDTH)
        assertEquals(450, RubySpec.REF_HEIGHT)
    }

    @Test
    fun `palette and adult non uniform outfit match exact section 1 hex codes`() {
        assertEquals(0xFFC23C3AL, RubySpec.Palette.HAIR_PRIMARY)
        assertEquals(0xFF78222BL, RubySpec.Palette.HAIR_SHADOW)
        assertEquals(0xFF4D1517L, RubySpec.Palette.HAIR_DEEP_SHADOW)
        assertEquals(0xFFE68179L, RubySpec.Palette.MOUTH_TONGUE)
        assertEquals(0xFF966941L, RubySpec.Palette.EAR_BASE)
        assertEquals(0xFF956746L, RubySpec.Palette.EAR_TIP)
        assertEquals(0xFFF3E0DAL, RubySpec.Palette.SKIN_BASE)
        assertEquals(0xFF828182L, RubySpec.Palette.EYE_IRIS_LIGHT)
        assertEquals(0xFF545251L, RubySpec.Palette.EYE_IRIS_DARK)
        assertEquals(0xFF080404L, RubySpec.Palette.OUTLINE)
        assertEquals(0xFF262728L, RubySpec.Palette.TOP_BASE)
        assertEquals(0xFF545251L, RubySpec.Palette.TOP_BAND)
        assertEquals(0xFF010202L, RubySpec.Palette.BOTTOMS)
        assertEquals(0xFF080404L, RubySpec.Palette.SHOES)
        assertTrue(RubySpec.isAdultNonUniformOutfit())
    }

    @Test
    fun `mesh and render thresholds match specification`() {
        assertEquals(40_000, RubySpec.MIN_TRIANGLES)
        assertEquals(70_000, RubySpec.MAX_TRIANGLES)
        assertEquals(40, RubySpec.MIN_FRONT_CURLS)
        assertEquals(60, RubySpec.MIN_BACK_CURLS)
        assertEquals(0.92f, RubySpec.MIN_SILHOUETTE_IOU, 0.0001f)
        assertEquals(4.0f, RubySpec.MAX_COLOR_DELTA_E2000, 0.0001f)
        assertEquals(0.015f, RubySpec.MAX_KEY_POSITION_ERROR_RATIO, 0.0001f)
        assertEquals(listOf(1.0f, 0.78f, 0.55f), RubySpec.TOON_RAMP_LEVELS)
    }
}
