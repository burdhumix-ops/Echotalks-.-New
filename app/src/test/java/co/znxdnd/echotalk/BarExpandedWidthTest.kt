package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.BottomBarStateSpecs
import co.znxdnd.echotalk.ui.components.NavTab
import org.junit.Assert.assertEquals
import org.junit.Test

class BarExpandedWidthTest {
    @Test
    fun expandedWidthIs352dpClampedToScreenMinus8dpAndIncludesSevenTabs() {
        assertEquals(6, BottomBarStateSpecs.EXPANDED_VISIBLE_COUNT)
        assertEquals(352f, BottomBarStateSpecs.EXPANDED_WIDTH_DP, 0.001f)
        assertEquals(352f, BottomBarStateSpecs.maxExpandedWidthDp(412f), 0.001f)
        assertEquals(312f, BottomBarStateSpecs.maxExpandedWidthDp(320f), 0.001f)
        assertEquals(
            listOf(
                NavTab.PROFILE,
                NavTab.DMS,
                NavTab.DISCOVER,
                NavTab.ROOMS,
                NavTab.ARCADE,
                NavTab.AI,
                NavTab.SETTINGS
            ),
            BottomBarStateSpecs.ORDERED_BAR_TABS
        )
    }
}
