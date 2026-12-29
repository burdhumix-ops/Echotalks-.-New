package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.NavBarHideButton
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
class BarHideButtonTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun hideButtonHas48dpTargetAndHidesBar() {
        assertEquals(48.dp, NavBarVisibilitySpecs.HIDE_BUTTON_SIZE)
        var hidden = false
        composeTestRule.setContent {
            EchoTalkTheme {
                NavBarHideButton(onHideBar = { hidden = true })
            }
        }
        composeTestRule.onNodeWithTag("nav_bar_hide_button").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Hide navigation bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_bar_hide_button").performClick()
        assertTrue(hidden)
    }
}
