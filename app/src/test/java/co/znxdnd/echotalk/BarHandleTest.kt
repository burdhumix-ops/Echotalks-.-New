package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.NavBarRevealHandle
import co.znxdnd.echotalk.ui.components.NavBarVisibilitySpecs
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BarHandleTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun revealHandleHasCorrectSizeAccessibilityAndClickAction() {
        assertEquals(40.dp, NavBarVisibilitySpecs.HANDLE_WIDTH)
        assertEquals(24.dp, NavBarVisibilitySpecs.HANDLE_HEIGHT)

        var shown = false
        composeTestRule.setContent {
            EchoTalkTheme {
                NavBarRevealHandle(onShowBar = { shown = true })
            }
        }
        composeTestRule.onNodeWithTag("nav_bar_reveal_handle").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Show navigation bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_bar_reveal_handle").performClick()
        assertTrue(shown)
    }
}
