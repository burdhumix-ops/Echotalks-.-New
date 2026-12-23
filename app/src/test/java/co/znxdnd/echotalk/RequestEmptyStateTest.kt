package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.model.PartitionedFriendRequests
import co.znxdnd.echotalk.data.repository.CrewLoadState
import co.znxdnd.echotalk.ui.screens.requests.MessageRequestsHub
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class RequestEmptyStateTest {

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
    fun emptyState_displaysCleanMessagesForReceivedAndSent() {
        composeRule.setContent {
            EchoTalkTheme {
                MessageRequestsHub(
                    partitioned = PartitionedFriendRequests(),
                    searchQuery = "",
                    crewLoadState = CrewLoadState.LOADED,
                    crewLoadError = null,
                    inFlightIds = emptySet(),
                    dmPermissions = "Everyone",
                    privacySyncError = null,
                    bottomClearance = 0.dp,
                    onRetryLoad = {},
                    onAccept = {},
                    onDecline = {},
                    onCancel = {},
                    onOpenPartner = {},
                    onUpdateDmPermissions = {},
                    onDismissPrivacyError = {}
                )
            }
        }
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithTag("requests_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("No incoming message requests right now.").assertIsDisplayed()

        composeRule.onNodeWithTag("requests_tab_sent").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithText("No sent message requests yet.").assertIsDisplayed()
    }

    @Test
    fun errorState_displaysErrorAndRetryButtonInsteadOfFakeEmpty() {
        var retried = false
        composeRule.setContent {
            EchoTalkTheme {
                MessageRequestsHub(
                    partitioned = PartitionedFriendRequests(),
                    searchQuery = "",
                    crewLoadState = CrewLoadState.ERROR,
                    crewLoadError = "Network timeout",
                    inFlightIds = emptySet(),
                    dmPermissions = "Everyone",
                    privacySyncError = null,
                    bottomClearance = 0.dp,
                    onRetryLoad = { retried = true },
                    onAccept = {},
                    onDecline = {},
                    onCancel = {},
                    onOpenPartner = {},
                    onUpdateDmPermissions = {},
                    onDismissPrivacyError = {}
                )
            }
        }
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithText("Network timeout").assertIsDisplayed()
        composeRule.onNodeWithTag("requests_error_retry_button").performClick()
        assertTrue(retried)
    }
}
