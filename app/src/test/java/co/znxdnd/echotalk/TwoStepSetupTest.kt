package co.znxdnd.echotalk

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.ui.components.chat.TwoStepVerificationSetupDialog
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TwoStepSetupTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun displaysTotpRequirementAndTriggersEnrollmentCallback() {
        var started = false
        composeRule.setContent {
            MaterialTheme {
                TwoStepVerificationSetupDialog(
                    isProviderMfaEnabled = false,
                    onDismiss = {},
                    onStartEnrollment = { started = true }
                )
            }
        }
        composeRule.onNodeWithText("Two-step verification").assertIsDisplayed()
        composeRule.onNodeWithTag("two_step_enroll_button").performClick()
        assertTrue(started)
    }
}
