package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.BottomBarStateSpecs
import co.znxdnd.echotalk.ui.components.NavTab
import org.junit.Assert.assertEquals
import org.junit.Test

class BarDefaultWidthTest {
    @Test
    fun defaultWidthShowsThreeTabsAt184dp() {
        assertEquals(3, BottomBarStateSpecs.DEFAULT_VISIBLE_COUNT)
        assertEquals(184f, BottomBarStateSpecs.DEFAULT_WIDTH_DP, 0.001f)
        assertEquals(184f, BottomBarStateSpecs.defaultWidthDp(390f), 0.001f)
        assertEquals(
            listOf(NavTab.PROFILE, NavTab.DMS, NavTab.DISCOVER),
            BottomBarStateSpecs.ORDERED_BAR_TABS.take(3)
        )
    }
}
