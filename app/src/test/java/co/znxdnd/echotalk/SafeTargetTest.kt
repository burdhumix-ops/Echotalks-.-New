package co.znxdnd.echotalk

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import co.znxdnd.echotalk.companion.weather.pickReachTarget
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeTargetTest {
    @Test
    fun avoidsBlockedRectanglesAndReturnsNullWhenEntireAreaBlocked() {
        val screen = Size(400f, 800f)
        val blocked = listOf(Rect(0f, 0f, 200f, 440f))
        val target = pickReachTarget(screen, blocked)
        assertNotNull(target)
        assertTrue(blocked.none { it.contains(target!!) })

        val fullyBlocked = listOf(Rect(0f, 0f, 400f, 800f))
        assertNull(pickReachTarget(screen, fullyBlocked))
    }
}
