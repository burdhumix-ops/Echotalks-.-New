package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.PermissionRationaleDialog
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = EchoTalkApplication::class)
class PermissionRationaleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun permissionRationaleExplainsNeedWithAccessibleContinueAndNotNowButtons() {
        var continued = false
        var dismissed = false

        composeRule.setContent {
            EchoTalkTheme {
                PermissionRationaleDialog(
                    title = "Microphone access for voice",
                    body = "EchoTalk uses your microphone when you record a voice note.",
                    onContinue = { continued = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("permission_rationale_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Microphone access for voice").assertIsDisplayed()

        val contBtn = composeRule.onNodeWithTag("permission_rationale_continue")
        val contBounds = contBtn.getUnclippedBoundsInRoot()
        assertTrue((contBounds.bottom - contBounds.top) >= 48.dp)

        val notNowBtn = composeRule.onNodeWithTag("permission_rationale_not_now")
        val notNowBounds = notNowBtn.getUnclippedBoundsInRoot()
        assertTrue((notNowBounds.bottom - notNowBounds.top) >= 48.dp)

        notNowBtn.performClick()
        composeRule.waitForIdle()
        assertTrue(dismissed)

        contBtn.performClick()
        composeRule.waitForIdle()
        assertTrue(continued)
    }
}
