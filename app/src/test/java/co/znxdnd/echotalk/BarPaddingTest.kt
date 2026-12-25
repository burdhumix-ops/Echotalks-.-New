package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.navigation.custom.EchoNavBar
import co.znxdnd.echotalk.navigation.custom.NavIconCatalog
import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.navigation.custom.NavSize
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.components.NavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BarPaddingTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun echoNavBarHeightNeverCollapsesBelowSelectedNavSize() {
        val specs = NavIconCatalog.specs(NavTab.allTabs)
        val layout = NavLayoutPref(
            size = NavSize.LARGE.name,
            items = listOf(
                NavItemPref("profile", visible = true),
                NavItemPref("dms", visible = true),
                NavItemPref("settings", visible = true)
            )
        )
        var defaultClearance = (-1).dp

        rule.setContent {
            defaultClearance = LocalFloatingBottomBarClearance.current
            MaterialTheme {
                EchoNavBar(
                    layout = layout,
                    specs = specs,
                    selectedId = "dms",
                    onSelect = {},
                    onMore = {}
                )
            }
        }

        rule.mainClock.advanceTimeBy(600L)
        rule.waitForIdle()
        assertEquals(0.dp, defaultClearance)
        rule.onNodeWithTag("echo_nav_bar").assertHeightIsAtLeast(NavSize.LARGE.barHeight)
        assertTrue(NavSize.LARGE.barHeight > NavSize.MEDIUM.barHeight)
        assertTrue(NavSize.MEDIUM.barHeight > NavSize.SMALL.barHeight)
    }
}
