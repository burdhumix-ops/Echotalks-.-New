package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.BottomBarWidthState
import co.znxdnd.echotalk.ui.components.NavBarVisibility
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtendedUseTest {
    @Test
    fun repeatedBarCyclesAndScrollDeltasRemainConsistentWithoutStateDrift() {
        var now = 0L
        val widthState = BottomBarWidthState(initialExpanded = false, clockMs = { now })
        val visibility = NavBarVisibility(initialVisible = true)

        repeat(200) { i ->
            now += 300L
            widthState.open(nowMs = now)
            assertTrue(widthState.isExpanded)
            now += 2_600L
            assertTrue(widthState.shouldAutoClose(nowMs = now))
            widthState.close(nowMs = now)
            assertFalse(widthState.isExpanded)

            if (i % 2 == 0) {
                visibility.consumeScrollDelta(-40f)
                assertFalse(visibility.isVisible)
            } else {
                visibility.consumeScrollDelta(20f)
                assertTrue(visibility.isVisible)
            }
        }
    }
}
