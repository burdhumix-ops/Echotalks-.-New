package co.znxdnd.echotalk

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder
import co.znxdnd.echotalk.ui.components.BottomNavBar
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp", application = EchoTalkApplication::class)
class NoOverlapTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bottomNavBarHasNoOverlappingChevronButtons() {
        CustomizationStateHolder.resetForTesting()
        composeRule.setContent {
            EchoTalkTheme {
                BottomNavBar(
                    activeTab = NavTab.PROFILE,
                    onTabSelected = {},
                    currentUser = null
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("floating_bottom_nav_bar").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("bottom_nav_scroll_left").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("bottom_nav_scroll_right").fetchSemanticsNodes().size)
    }
}
