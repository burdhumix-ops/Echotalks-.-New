package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RubySpriteAnchorTest {
    @Test
    fun measured490x450SpriteAnchorsMatchSpecificationBounds() {
        assertEquals(490, RubySpec.REF_WIDTH)
        assertEquals(450, RubySpec.REF_HEIGHT)
        assertEquals(0.013f, RubySpec.HAIR_TOP_Y, 0.001f)
        assertEquals(0.984f, RubySpec.FEET_BOTTOM_Y, 0.001f)
        assertEquals(0.984f, RubySpec.BACK_HAIR_BOTTOM_Y, 0.001f)
        assertEquals(0.280f, RubySpec.LEFT_EYE_X, 0.001f)
        assertEquals(0.504f, RubySpec.RIGHT_EYE_X, 0.001f)
        assertEquals(0.424f, RubySpec.EYE_Y, 0.001f)
        assertEquals(0.092f, RubySpec.EYE_WIDTH_W_RATIO, 0.001f)
        assertEquals(0.371f, RubySpec.NOSE_X, 0.001f)
        assertEquals(0.493f, RubySpec.NOSE_Y, 0.001f)
        assertEquals(0.524f, RubySpec.MOUTH_Y, 0.001f)
        assertEquals(0.235f, RubySpec.LEFT_BLUSH_X, 0.001f)
        assertEquals(0.561f, RubySpec.RIGHT_BLUSH_X, 0.001f)
        assertEquals(0.511f, RubySpec.BLUSH_Y, 0.001f)
        assertEquals(0.045f, RubySpec.LEFT_EAR_TIP_X, 0.001f)
        assertEquals(0.974f, RubySpec.RIGHT_EAR_TIP_X, 0.001f)
        assertEquals(0.280f, RubySpec.EAR_TIP_Y, 0.001f)
        assertTrue(RubySpec.LEFT_EYE_X < RubySpec.RIGHT_EYE_X)
    }
}
