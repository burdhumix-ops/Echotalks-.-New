package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.NavBarVisibility
import co.znxdnd.echotalk.ui.components.NavBarVisibilitySpecs
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarHideOnScrollTest {

    @Test
    fun hidesOnlyAfterDownwardRunExceedsThreshold() {
        val visibility = NavBarVisibility()
        assertTrue(visibility.isVisible)

        visibility.consumeScrollDelta(-NavBarVisibilitySpecs.HIDE_DOWN_THRESHOLD)
        assertTrue("Bar stays visible at exact threshold", visibility.isVisible)

        visibility.consumeScrollDelta(-1f)
        assertFalse("Bar hides once downward scroll exceeds 24 px", visibility.isVisible)
    }

    @Test
    fun upwardMovementResetsDownwardRun() {
        val visibility = NavBarVisibility()
        visibility.consumeScrollDelta(-20f)
        visibility.consumeScrollDelta(4f)
        visibility.consumeScrollDelta(-10f)
        assertTrue("Reset downward run should not hide bar at 10 px", visibility.isVisible)
    }
}
