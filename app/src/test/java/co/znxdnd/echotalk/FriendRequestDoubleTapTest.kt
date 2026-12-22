package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.notifications.NotificationCard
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
class FriendRequestDoubleTapTest {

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
    fun notificationAcceptButton_ignoresRapidSecondTapWhileInFlight() {
        var invocations by mutableIntStateOf(0)
        val row = NotificationRow(
            id = "n-dbl-1",
            category = NotificationCategory.FRIEND.key,
            actorId = "u-dbl",
            actorName = "Nora"
        )

        composeRule.setContent {
            EchoTalkTheme {
                var isProcessing by remember { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxWidth()) {
                    NotificationCard(
                        row = row,
                        isProcessing = isProcessing,
                        onOpenTarget = {},
                        onAcceptRequest = {
                            invocations++
                            isProcessing = true
                        }
                    )
                }
            }
        }

        val buttonTag = "notification_accept_friend_button_n-dbl-1"
        composeRule.onNodeWithTag(buttonTag).performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithTag(buttonTag).assertIsNotEnabled()
        composeRule.onNodeWithTag(buttonTag).performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        assertEquals(1, invocations)
    }

    @Suppress("UNCHECKED_CAST")
    @Test
    fun repository_blocksConcurrentFriendMutationForSameTarget() {
        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            repo.setServerVerifiedUserForTesting(User(id = "self-1", name = "Self"))
            repo.setUsersForTesting(listOf(User(id = "target-1", name = "Target")))
            EchoTalkRepository::class.java.getDeclaredField("isLocalFixtureTestSession").apply {
                isAccessible = true
                setBoolean(repo, true)
            }

            val inFlightField = EchoTalkRepository::class.java.getDeclaredField("activeFriendMutations").apply {
                isAccessible = true
            }
            val activeSet = inFlightField.get(repo) as MutableSet<String>
            synchronized(activeSet) { activeSet.add("target-1") }

            val duplicateSend = repo.sendFriendRequestSuspend("target-1", confirmedByUser = true)
            val duplicateAccept = repo.acceptRequestSuspend("target-1")
            assertTrue(duplicateSend.isFailure)
            assertTrue(duplicateAccept.isFailure)

            synchronized(activeSet) { activeSet.remove("target-1") }
        }
    }
}
