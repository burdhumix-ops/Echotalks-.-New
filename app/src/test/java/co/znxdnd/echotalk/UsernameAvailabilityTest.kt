package co.znxdnd.echotalk

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import co.znxdnd.echotalk.ui.screens.profile.UsernameEditField
import co.znxdnd.echotalk.ui.screens.profile.UsernameRules
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UsernameAvailabilityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun usernameFormatValidationEnforcesLengthAndCharacters() {
        assertFalse(UsernameRules.isValidFormat("ab"))
        assertFalse(UsernameRules.isValidFormat("Bad-Name"))
        assertFalse(UsernameRules.isValidFormat("a".repeat(25)))
        assertTrue(UsernameRules.isValidFormat("@Maya_01"))
    }

    @Test
    fun availableAndTakenFeedbackAppearAfterCheck() {
        composeTestRule.mainClock.autoAdvance = false
        var checkAvailable = true
        composeTestRule.setContent {
            EchoTalkTheme {
                var value by remember { mutableStateOf("maya_old") }
                UsernameEditField(
                    currentUsername = "maya_old",
                    value = value,
                    onValueChange = { value = it },
                    usernameChangedAtIso = null,
                    availabilityChecker = { Result.success(checkAvailable) }
                )
            }
        }

        composeTestRule.onNodeWithTag("edit_profile_username_input").performTextReplacement("maya_new")
        composeTestRule.mainClock.advanceTimeBy(450L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Username is available").assertIsDisplayed()

        checkAvailable = false
        composeTestRule.onNodeWithTag("edit_profile_username_input").performTextReplacement("maya_taken")
        composeTestRule.mainClock.advanceTimeBy(450L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("That username is already taken").assertIsDisplayed()
    }
}
