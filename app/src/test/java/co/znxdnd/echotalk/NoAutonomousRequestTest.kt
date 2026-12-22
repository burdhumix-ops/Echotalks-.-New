package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.discover.DiscoverCard
import co.znxdnd.echotalk.data.discover.DiscoverDeckResponse
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.FullBleedProfileDialog
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class NoAutonomousRequestTest {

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
    fun askBeforeFriendRequest_defaultsToTrueAndUnconfirmedSendIsRejected() {
        assertTrue(EchoSettings().askBeforeFriendRequest)

        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            repo.setServerVerifiedUserForTesting(User(id = "self-1", name = "Self"))
            repo.setUsersForTesting(listOf(User(id = "u-peer", name = "Peer", friendStatus = "none")))
            EchoTalkRepository::class.java.getDeclaredField("isLocalFixtureTestSession").apply {
                isAccessible = true
                setBoolean(repo, true)
            }

            val rejected = repo.sendFriendRequestSuspend("u-peer", confirmedByUser = false)
            assertTrue(rejected.isFailure)
            assertEquals("none", repo.users.value.first { it.id == "u-peer" }.friendStatus)

            repo.sendFriendRequest("u-peer", confirmedByUser = false)
            assertEquals("none", repo.users.value.first { it.id == "u-peer" }.friendStatus)
        }
    }

    @Test
    fun tappingAddFriendInProfile_opensConfirmDialogBeforeSendingRequest() {
        val repo = EchoTalkRepository.getInstance()
        val peer = User(id = "u-confirm-1", name = "Aria", handle = "@aria", isFriend = false, friendStatus = "none")
        repo.setServerVerifiedUserForTesting(User(id = "self-1", name = "Self"))
        repo.setUsersForTesting(listOf(peer))
        EchoTalkRepository::class.java.getDeclaredField("isLocalFixtureTestSession").apply {
            isAccessible = true
            setBoolean(repo, true)
        }

        // Also ensure DiscoverCard builder types stay healthy in scope
        assertTrue(DiscoverDeckResponse(cards = listOf(DiscoverCard(userId = peer.id))).cards.isNotEmpty())

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.width(380.dp).height(760.dp)) {
                    FullBleedProfileDialog(
                        user = peer,
                        onStartDM = {},
                        onDismiss = {},
                        repository = repo
                    )
                }
            }
        }

        assertTrue("askBeforeFriendRequest must default to true", repo.settings.value.askBeforeFriendRequest)
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithTag("profile_friend_action_button").performScrollTo().performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        // Dialog must appear before mutating friend state
        val statusAfterTap = repo.users.value.first { it.id == peer.id }.friendStatus
        assertEquals("Tap must not mutate friendStatus before confirm", "none", statusAfterTap)
        composeRule.onNodeWithTag("friend_request_confirm_dialog").assertExists()

        composeRule.onNodeWithTag("confirm_send_friend_request_button").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        assertEquals("pending", repo.users.value.first { it.id == peer.id }.friendStatus)
    }
}
