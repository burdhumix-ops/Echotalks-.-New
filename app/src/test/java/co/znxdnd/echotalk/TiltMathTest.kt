package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.theme.MAX_TILT_RAD_CALM
import co.znxdnd.echotalk.ui.theme.MAX_TILT_RAD_WIDE
import co.znxdnd.echotalk.ui.theme.SpecialMotionMode
import co.znxdnd.echotalk.ui.theme.applyDeadzone
import co.znxdnd.echotalk.ui.theme.normalizeTilt
import org.junit.Assert.assertEquals
import org.junit.Test

class TiltMathTest {

    @Test
    fun normalizeMatchesWideAndCalmModes() {
        assertEquals(0.50f, MAX_TILT_RAD_WIDE, 0.0001f)
        assertEquals(0.28f, MAX_TILT_RAD_CALM, 0.0001f)
        assertEquals(1.0f, normalizeTilt(0.50f, SpecialMotionMode.WIDE), 0.0001f)
        assertEquals(1.0f, normalizeTilt(0.28f, SpecialMotionMode.CALM), 0.0001f)
        assertEquals(0.0f, normalizeTilt(0.50f, SpecialMotionMode.OFF), 0.0001f)
    }

    @Test
    fun normalizeClampsBeyondMax() {
        assertEquals(1.0f, normalizeTilt(2.5f, SpecialMotionMode.WIDE), 0.0001f)
        assertEquals(-1.0f, normalizeTilt(-2.5f, SpecialMotionMode.WIDE), 0.0001f)
        assertEquals(1.0f, normalizeTilt(1.2f, SpecialMotionMode.CALM), 0.0001f)
        assertEquals(-1.0f, normalizeTilt(-1.2f, SpecialMotionMode.CALM), 0.0001f)
    }

    @Test
    fun deadzoneRemovesTremorUnderPoint004() {
        assertEquals(0.0f, applyDeadzone(0.003f), 0.0001f)
        assertEquals(0.0f, applyDeadzone(-0.0039f), 0.0001f)
        assertEquals(0.005f, applyDeadzone(0.005f), 0.0001f)
    }
}
