package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.BottomBarLayoutMath
import co.znxdnd.echotalk.ui.components.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test for F1:
 * Verifies that all 4 main tabs (Profile, Chats, Discover, Settings) fit inside the
 * compact bottom bar on 320dp, 360dp, and 412dp phone widths without clipping, while
 * keeping every tab touch target >= 48dp wide and scrolling cleanly for overflow tabs.
 */
class BottomBarSettingsTest {

    @Test
    fun settingsTabIsInMainTabs() {
        assertTrue(NavTab.mainTabs.contains(NavTab.SETTINGS))
        assertEquals(4, NavTab.mainTabs.size)
        assertTrue(NavTab.allTabs.indexOf(NavTab.SETTINGS) < NavTab.mainTabs.size)
    }

    @Test
    fun allFourMainTabsFitOn320dpPhoneWithoutClipping() {
        // 320dp screen minus 14dp horizontal padding on each side = 292dp available
        val dims = BottomBarLayoutMath.computeDimensions(
            maxWidthDp = 292f,
            mainTabCount = NavTab.mainTabs.size
        )
        val requiredWidth = NavTab.mainTabs.size * dims.tabWidthDp + dims.barInnerPaddingDp * 2f
        assertTrue("Expected tabWidth >= 48dp, got ${dims.tabWidthDp}", dims.tabWidthDp >= 48f)
        assertTrue(
            "Expected 4 main tabs ($requiredWidth dp) to fit inside compactBarWidth (${dims.compactBarWidthDp} dp)",
            requiredWidth <= dims.compactBarWidthDp + 0.01f
        )
        assertTrue(
            "Expected compactBarWidth (${dims.compactBarWidthDp} dp) <= available 292dp",
            dims.compactBarWidthDp <= 292f + 0.01f
        )
    }

    @Test
    fun allFourMainTabsFitOn360dpPhoneWithoutClipping() {
        // 360dp screen minus 14dp horizontal padding on each side = 332dp available
        val dims = BottomBarLayoutMath.computeDimensions(
            maxWidthDp = 332f,
            mainTabCount = NavTab.mainTabs.size
        )
        val requiredWidth = NavTab.mainTabs.size * dims.tabWidthDp + dims.barInnerPaddingDp * 2f
        assertTrue("Expected tabWidth >= 48dp, got ${dims.tabWidthDp}", dims.tabWidthDp >= 48f)
        assertTrue(
            "Expected 4 main tabs ($requiredWidth dp) to fit inside compactBarWidth (${dims.compactBarWidthDp} dp)",
            requiredWidth <= dims.compactBarWidthDp + 0.01f
        )
        assertTrue(dims.compactBarWidthDp <= dims.expandedBarWidthDp + 0.01f)
    }

    @Test
    fun allFourMainTabsFitOn412dpPhoneWithoutClipping() {
        // 412dp screen minus 14dp horizontal padding on each side = 384dp available
        val dims = BottomBarLayoutMath.computeDimensions(
            maxWidthDp = 384f,
            mainTabCount = NavTab.mainTabs.size
        )
        val requiredWidth = NavTab.mainTabs.size * dims.tabWidthDp + dims.barInnerPaddingDp * 2f
        assertEquals(76f, dims.tabWidthDp, 0.01f)
        assertTrue(requiredWidth <= dims.compactBarWidthDp + 0.01f)
        assertTrue(dims.compactBarWidthDp <= dims.expandedBarWidthDp + 0.01f)
    }

    @Test
    fun scrollOffsetIsZeroForMainTabsAndPositiveForOverflowTabs() {
        val count = NavTab.mainTabs.size
        NavTab.mainTabs.forEachIndexed { idx, _ ->
            assertEquals(0, BottomBarLayoutMath.targetScrollOffsetPx(idx, count, 76f))
        }
        val roomsIdx = NavTab.allTabs.indexOf(NavTab.ROOMS)
        val aiIdx = NavTab.allTabs.indexOf(NavTab.AI)
        assertTrue(BottomBarLayoutMath.targetScrollOffsetPx(roomsIdx, count, 76f) > 0)
        assertTrue(
            BottomBarLayoutMath.targetScrollOffsetPx(aiIdx, count, 76f) >
                BottomBarLayoutMath.targetScrollOffsetPx(roomsIdx, count, 76f)
        )
    }
}
