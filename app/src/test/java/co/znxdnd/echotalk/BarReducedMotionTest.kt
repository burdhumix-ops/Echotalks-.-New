package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.BottomBarStateSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarReducedMotionTest {
    @Test
    fun reducedMotionAndIconRevealTimingsMatchSpecification() {
        assertEquals(120, BottomBarStateSpecs.REDUCED_MOTION_WIDTH_MS)
        assertEquals(120, BottomBarStateSpecs.REVEAL_ICON_FADE_MS)
        assertEquals(16, BottomBarStateSpecs.REVEAL_ICON_STAGGER_MS)
        assertEquals(12f, BottomBarStateSpecs.HIDE_RISE_OFFSET_DP, 0.001f)
        val anchorsCompact = BottomBarStateSpecs.anchorsForWidth(184f)
        val anchorsExpanded = BottomBarStateSpecs.anchorsForWidth(352f)
        assertTrue(anchorsCompact.any { it.id == "nav_open_chevron" })
        assertTrue(anchorsExpanded.any { it.id == "nav_open_chevron" })
    }
}
