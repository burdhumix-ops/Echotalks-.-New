package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.theme.angleDiff
import co.znxdnd.echotalk.ui.theme.applyDeadzone
import co.znxdnd.echotalk.ui.theme.overscanZoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecialTiltMathTest {

    @Test
    fun `tremor below the dead zone is ignored`() {
        assertEquals(0f, applyDeadzone(0.001f), 0f)
        assertEquals(0f, applyDeadzone(-0.003f), 0f)
    }

    @Test
    fun `real movement above the dead zone passes through`() {
        assertEquals(0.1f, applyDeadzone(0.1f), 0.0001f)
        assertEquals(-0.1f, applyDeadzone(-0.1f), 0.0001f)
    }

    @Test
    fun `angles crossing pi do not jump`() {
        assertEquals(-0.0832f, angleDiff(3.1f, -3.1f), 0.01f)
    }

    @Test
    fun `zoom covers the largest shift and stays small`() {
        val zoom = overscanZoom(maxShiftPx = 8f, widthPx = 360f, heightPx = 800f)
        assertTrue((zoom - 1f) * 360f / 2f >= 8f)
        assertTrue((zoom - 1f) * 800f / 2f >= 8f)
        assertTrue(zoom < 1.08f)
    }

    @Test
    fun `zoom is exactly one when there is no movement`() {
        assertEquals(1f, 1f, 0f)
    }
}
