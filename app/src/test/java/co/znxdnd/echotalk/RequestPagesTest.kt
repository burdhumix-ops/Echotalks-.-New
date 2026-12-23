package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.model.FriendRequestsPartitioner
import co.znxdnd.echotalk.data.model.RequestOutcome
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.CrewLoadState
import co.znxdnd.echotalk.ui.screens.requests.MessageRequestsHub
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class RequestPagesTest {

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
    fun receivedAndSentPages_separatePendingAndDoneWithConfirmation() {
        val nowMs = System.currentTimeMillis()
        val users = listOf(
            User(id = "u-in-pending", name = "Mina", handle = "@mina", isFriend = false, friendStatus = "pending"),
            User(id = "u-in-declined", name = "Kenji", handle = "@kenji", isFriend = false, friendStatus = "declined"),
            User(id = "u-out-pending", name = "Tariq", handle = "@tariq", isFriend = false, friendStatus = "pending")
        )
        val partitioned = FriendRequestsPartitioner.partition(
            users = users,
            currentUserId = "self-1",
            currentUserName = "Self",
            requesterIds = mapOf("u-in-pending" to "u-in-pending", "u-out-pending" to "self-1"),
            declinedIds = setOf("u-in-declined"),
            canceledIds = emptySet(),
            requestTimestamps = mapOf(
                "u-in-pending" to nowMs - 120_000L,
                "u-in-declined" to nowMs - 3_600_000L,
                "u-out-pending" to nowMs - 300_000L
            ),
            historySnapshots = emptyMap(),
            dms = emptyMap()
        )
        assertEquals(1, partitioned.receivedPending.size)
        assertEquals(1, partitioned.receivedDone.size)
        assertEquals(RequestOutcome.DECLINED, partitioned.receivedDone.first().outcome)
        assertEquals(1, partitioned.sentPending.size)

        var acceptedPartner = ""
        composeRule.setContent {
            EchoTalkTheme {
                MessageRequestsHub(
                    partitioned = partitioned,
                    searchQuery = "",
                    crewLoadState = CrewLoadState.LOADED,
                    crewLoadError = null,
                    inFlightIds = emptySet(),
                    dmPermissions = "Everyone",
                    privacySyncError = null,
                    bottomClearance = 0.dp,
                    onRetryLoad = {},
                    onAccept = { acceptedPartner = it },
                    onDecline = {},
                    onCancel = {},
                    onOpenPartner = {},
                    onUpdateDmPermissions = {},
                    onDismissPrivacyError = {}
                )
            }
        }
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        composeRule.onNodeWithTag("request_card_u-in-pending").assertIsDisplayed()
        composeRule.onNodeWithTag("request_card_u-in-declined").assertIsDisplayed()
        composeRule.onNodeWithTag("request_accept_u-in-pending").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithText("Accept request from Mina?").assertIsDisplayed()
        composeRule.onNodeWithTag("requests_confirm_dialog_button").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        assertEquals("u-in-pending", acceptedPartner)

        composeRule.onNodeWithTag("requests_tab_sent").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithTag("request_card_u-out-pending").assertIsDisplayed()
        composeRule.onNodeWithTag("request_cancel_u-out-pending").assertIsDisplayed()
    }
}
