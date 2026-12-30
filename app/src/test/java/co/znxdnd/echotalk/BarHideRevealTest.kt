package co.znxdnd.echotalk

import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.NavBarVisibility
import co.znxdnd.echotalk.ui.components.NavBarVisibilitySpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarHideRevealTest {
    @Test
    fun scrollDownHidesAndScrollUpOrBoundsRevealWithSpecifiedHandleDimensions() {
        val visibility = NavBarVisibility(initialVisible = true)
        visibility.consumeScrollDelta(-30f)
        assertFalse(visibility.isVisible)

        visibility.consumeScrollDelta(16f)
        assertTrue(visibility.isVisible)

        visibility.hide()
        assertFalse(visibility.isVisible)
        visibility.onScrollBounds(atTop = false, atEnd = true)
        assertTrue(visibility.isVisible)

        assertEquals(40.dp, NavBarVisibilitySpecs.HANDLE_WIDTH)
        assertEquals(24.dp, NavBarVisibilitySpecs.HANDLE_HEIGHT)
        assertEquals(6.dp, NavBarVisibilitySpecs.UNREAD_DOT_SIZE)
    }
}
