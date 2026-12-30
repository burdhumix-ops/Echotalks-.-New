package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.BottomBarLayoutMath
import co.znxdnd.echotalk.ui.components.BottomBarStateSpecs
import org.junit.Assert.assertEquals
import org.junit.Test

class BarNoUpwardGrowthTest {
    @Test
    fun barHeightRemainsFixedAt56dpAcrossCompactAndExpandedStates() {
        assertEquals(56f, BottomBarStateSpecs.FIXED_HEIGHT_DP, 0.001f)
        assertEquals(56f, BottomBarLayoutMath.COMPACT_BAR_HEIGHT_DP, 0.001f)
        assertEquals(56f, BottomBarLayoutMath.EXPANDED_BAR_HEIGHT_DP, 0.001f)
    }
}
