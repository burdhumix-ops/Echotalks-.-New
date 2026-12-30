package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.BottomBarStateSpecs
import co.znxdnd.echotalk.ui.components.BottomBarWidthState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarAutoCloseTest {
    @Test
    fun autoCloseTriggersAfter2500msAndPausesWhileFingerDown() {
        var now = 0L
        val state = BottomBarWidthState(initialExpanded = false, clockMs = { now })
        assertEquals(2_500L, BottomBarStateSpecs.AUTO_CLOSE_DELAY_MS)

        state.open(nowMs = now)
        now = 2_499L
        assertFalse(state.shouldAutoClose(nowMs = now))

        state.recordTouchDown(nowMs = now)
        now = 6_000L
        assertFalse("Auto-close must pause while finger is down", state.shouldAutoClose(nowMs = now))

        state.recordTouchUp(nowMs = now)
        now = 8_499L
        assertFalse(state.shouldAutoClose(nowMs = now))
        now = 8_500L
        assertTrue(state.shouldAutoClose(nowMs = now))
    }
}
