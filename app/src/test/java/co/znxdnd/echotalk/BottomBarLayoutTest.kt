package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.BottomBarLayoutMath
import co.znxdnd.echotalk.ui.components.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BottomBarLayoutTest {
    @Test
    fun mainTabsFitAtLeast48dpEachOnNarrowPhones() {
        val dims = BottomBarLayoutMath.computeDimensions(maxWidthDp = 320f, mainTabCount = NavTab.mainTabs.size)
        assertTrue("Expected tab width >= 48dp, got ${dims.tabWidthDp}", dims.tabWidthDp >= 48f)
        assertTrue(dims.compactBarWidthDp <= 384f)
    }

    @Test
    fun mainTabsIncludeSettingsAndScrollableTabsRemainAccessible() {
        assertTrue(NavTab.mainTabs.contains(NavTab.SETTINGS))
        assertTrue(NavTab.allTabs.containsAll(NavTab.scrollableTabs))
        assertEquals(0, BottomBarLayoutMath.targetScrollOffsetPx(0, NavTab.mainTabs.size, 64f))
        assertTrue(BottomBarLayoutMath.targetScrollOffsetPx(NavTab.mainTabs.size, NavTab.mainTabs.size, 64f) > 0)
    }

    @Test
    fun scaffoldAppliesBottomPaddingForGestureNav() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2NavAndTopBar.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2NavAndTopBar.kt")
        val src = file.readText()
        assertTrue(src.contains("calculateBottomPadding()"))
    }
}
