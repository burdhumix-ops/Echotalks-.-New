package co.znxdnd.echotalk

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.navigation.custom.NavRules
import co.znxdnd.echotalk.ui.components.NavBarVisibilitySpecs
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.animatedNavBarBottomPadding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BarNeverCoversTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun hiddenBarStillReservesInsetPlus16dpGap() {
        var measured: Dp = 0.dp
        composeTestRule.setContent {
            measured = animatedNavBarBottomPadding(
                isBarVisible = false,
                barHeight = 84.dp,
                navBarInset = 20.dp
            )
        }
        composeTestRule.waitForIdle()
        assertEquals(20.dp + NavBarVisibilitySpecs.BOTTOM_EXTRA_GAP, measured)
        assertTrue(measured > 20.dp)
    }

    @Test
    fun settingsCanNeverBeHiddenFromNavigationBar() {
        val defaultLayout = NavLayoutPref(
            items = NavTab.allTabs.map { NavItemPref(it.id, visible = true) }
        )
        val attemptedHide = NavRules.setVisible(defaultLayout, NavRules.SETTINGS_ID, false)
        assertTrue(
            "Settings must stay visible even when attempting to hide it",
            attemptedHide.items.any { it.id == NavRules.SETTINGS_ID && it.visible }
        )
    }
}
