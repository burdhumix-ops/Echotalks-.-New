package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.NavBarVisibility
import co.znxdnd.echotalk.ui.components.NavBarVisibilitySpecs
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarShowOnScrollUpTest {

    @Test
    fun showsOnlyAfterUpwardRunExceedsThreshold() {
        val visibility = NavBarVisibility(initialVisible = false)

        visibility.consumeScrollDelta(NavBarVisibilitySpecs.SHOW_UP_THRESHOLD)
        assertFalse("Bar stays hidden at exact 12 px threshold", visibility.isVisible)

        visibility.consumeScrollDelta(1f)
        assertTrue("Bar shows once upward scroll exceeds 12 px", visibility.isVisible)
    }

    @Test
    fun showsAtTopOrEndOfList() {
        val topVis = NavBarVisibility(initialVisible = false)
        topVis.onScrollBounds(atTop = true, atEnd = false)
        assertTrue(topVis.isVisible)

        val endVis = NavBarVisibility(initialVisible = false)
        endVis.onScrollBounds(atTop = false, atEnd = true)
        assertTrue(endVis.isVisible)
    }
}
