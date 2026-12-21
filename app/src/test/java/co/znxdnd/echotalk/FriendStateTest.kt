package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.discover.DiscoverRepository
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.repository.CrewLoadState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.screens.DiscoverScreen
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class FriendStateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun respondToFriendship_andNotificationMutations_failCleanlyWithoutFakingSuccessWhenOffline() {
        runBlocking {
            val socialRepo = SupabaseSocialRepository.getInstance()
            val acceptRes = socialRepo.respondToFriendship("00000000-0000-0000-0000-000000000001", accept = true)
            assertTrue(acceptRes.isFailure)

            val declineRes = socialRepo.respondToFriendship("00000000-0000-0000-0000-000000000001", accept = false)
            assertTrue(declineRes.isFailure)

            val notifRepo = NotificationRepository.getInstance()
            assertTrue(notifRepo.markRead("notif-1").isFailure)
            assertTrue(notifRepo.archive("notif-1").isFailure)
            assertTrue(DiscoverRepository.getInstance().getDeck().isFailure)
        }
    }

    @Test
    fun discoverScreen_showsRetryErrorInsteadOfEmptyFilterOrCaughtUpWhenDeckFails() {
        val repo = EchoTalkRepository.getInstance()
        repo.setServerVerifiedUserForTesting(User(id = "u-self", name = "Self"))

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.width(360.dp).height(800.dp)) {
                    DiscoverScreen(
                        repository = repo,
                        onStartDM = {},
                        onViewProfile = {},
                        onLaunchGameChallenge = { _, _ -> }
                    )
                }
            }
        }
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("discover_error_retry_button"))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("discover_error_retry_button").assertIsDisplayed()
        composeRule.onNodeWithText("Couldn't load Discover").assertIsDisplayed()
    }

    @Test
    fun repository_acceptAndDeclineRequests_updateStateInLocalSessionAndResetCrewLoadOnLogout() {
        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            repo.setServerVerifiedUserForTesting(User(id = "me", name = "Me"))
            repo.setUsersForTesting(
                listOf(
                    User(id = "req-1", name = "Req One", isFriend = false, friendStatus = "pending", reqCount = 1),
                    User(id = "req-2", name = "Req Two", isFriend = false, friendStatus = "pending", reqCount = 1)
                )
            )
            // Keep test offline/fixture mode so no cloud request fails without server
            val field = EchoTalkRepository::class.java.getDeclaredField("isLocalFixtureTestSession").apply {
                isAccessible = true
            }
            field.setBoolean(repo, true)

            assertTrue(repo.acceptRequestSuspend("req-1").isSuccess)
            val updatedReq1 = repo.users.value.first { it.id == "req-1" }
            assertTrue(updatedReq1.isFriend)
            assertEquals("accepted", updatedReq1.friendStatus)

            assertTrue(repo.declineRequestSuspend("req-2").isSuccess)
            assertFalse(repo.users.value.any { it.id == "req-2" })

            repo.clearSessionOnLogout()
            assertEquals(CrewLoadState.IDLE, repo.crewLoadState.value)
            assertNull(repo.crewLoadError.value)
        }
    }
}
