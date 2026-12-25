package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.screens.ProfileSetupScreen
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp", application = EchoTalkApplication::class)
class ValidationMessageTest {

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
    fun profileSetupShowsInlineSupportingTextErrorsForBlankNameAndInvalidHandle() {
        val repo = EchoTalkRepository.getInstance()
        repo.loadDemoFixturesForTesting("u-validation")

        composeRule.setContent {
            EchoTalkTheme {
                ProfileSetupScreen(
                    repository = repo,
                    onComplete = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Short/invalid handle triggers inline validation immediately
        composeRule.onNodeWithTag("profile_setup_handle_input").performScrollTo()
        composeRule.onNodeWithTag("profile_setup_handle_input").performTextReplacement("x")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_setup_handle_error", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Blank display name on Save displays inline error rather than toast-only rejection
        composeRule.onNodeWithTag("profile_setup_name_input").performScrollTo()
        composeRule.onNodeWithTag("profile_setup_name_input").performTextReplacement("")
        composeRule.onNodeWithTag("profile_setup_save_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_setup_name_error", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }
}
