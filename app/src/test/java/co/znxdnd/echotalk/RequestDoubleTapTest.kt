package co.znxdnd.echotalk

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.model.FriendRequestCardItem
import co.znxdnd.echotalk.data.model.PartitionedFriendRequests
import co.znxdnd.echotalk.data.model.RequestDirection
import co.znxdnd.echotalk.data.model.RequestOutcome
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.CrewLoadState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.screens.requests.MessageRequestsHub
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.runBlocking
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
class RequestDoubleTapTest {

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
    fun inFlightRequest_disablesAcceptAndDeclineButtonsInHub() {
        val partner = User(id = "u-inflight", name = "Sora", handle = "@sora", isFriend = false, friendStatus = "pending")
        val partitioned = PartitionedFriendRequests(
            receivedPending = listOf(
                FriendRequestCardItem(
                    user = partner,
                    direction = RequestDirection.RECEIVED,
                    outcome = RequestOutcome.PENDING,
                    timestampMillis = System.currentTimeMillis(),
                    requesterId = partner.id
                )
            )
        )
        composeRule.setContent {
            EchoTalkTheme {
                MessageRequestsHub(
                    partitioned = partitioned,
                    searchQuery = "",
                    crewLoadState = CrewLoadState.LOADED,
                    crewLoadError = null,
                    inFlightIds = setOf("u-inflight"),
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
        composeRule.onNodeWithTag("request_accept_u-inflight").assertIsNotEnabled()
        composeRule.onNodeWithTag("request_decline_u-inflight").assertIsNotEnabled()
    }

    @Suppress("UNCHECKED_CAST")
    @Test
    fun repository_blocksDoubleTapAcrossAcceptDeclineCancel() {
        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            repo.setServerVerifiedUserForTesting(User(id = "self-dbl", name = "Self"))
            repo.setUsersForTesting(listOf(User(id = "u-lock", name = "Lock", isFriend = false, friendStatus = "pending")))
            val inFlightField = EchoTalkRepository::class.java.getDeclaredField("activeFriendMutations").apply {
                isAccessible = true
            }
            val activeSet = inFlightField.get(repo) as MutableSet<String>
            synchronized(activeSet) { activeSet.add("u-lock") }
            assertTrue(repo.acceptRequestSuspend("u-lock").isFailure)
            assertTrue(repo.declineRequestSuspend("u-lock").isFailure)
            assertTrue(repo.cancelFriendRequestSuspend("u-lock").isFailure)
            synchronized(activeSet) { activeSet.remove("u-lock") }
        }
    }
}
