package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.BottomBarStateSpecs
import co.znxdnd.echotalk.ui.components.BottomBarWidthState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarFlingTest {
    @Test
    fun horizontalFlingPast800DpPerSecOpensOrClosesBar() {
        var now = 1_000L
        val state = BottomBarWidthState(initialExpanded = false, clockMs = { now })

        assertEquals(800f, BottomBarStateSpecs.FLING_VELOCITY_THRESHOLD_DP_PER_SEC, 0.001f)
        assertTrue(state.finishDragOrFling(velocityX_DpPerSec = 920f, nowMs = now))
        assertTrue(state.isExpanded)

        now += 200L
        assertFalse(state.finishDragOrFling(velocityX_DpPerSec = -850f, nowMs = now))
        assertFalse(state.isExpanded)

        // Slow release uses 0.5 midpoint instead of fling threshold.
        state.onDragDelta(deltaDp = 120f, screenWidthDp = 412f, nowMs = now)
        assertTrue(state.finishDragOrFling(velocityX_DpPerSec = 100f, nowMs = now))
        assertTrue(state.isExpanded)
    }
}
