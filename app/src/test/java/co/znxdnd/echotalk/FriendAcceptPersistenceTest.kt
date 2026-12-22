package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.ui.screens.notifications.NotificationCenterScreen
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.flow.MutableStateFlow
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
class FriendAcceptPersistenceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
    }

    @After
    fun tearDown() {
        NotificationRepository.getInstance().clearSessionState()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Suppress("UNCHECKED_CAST")
    private fun seedNotification(row: NotificationRow) {
        val repo = NotificationRepository.getInstance()
        val field = NotificationRepository::class.java.getDeclaredField("_notifications").apply {
            isAccessible = true
        }
        val stateFlow = field.get(repo) as MutableStateFlow<List<NotificationRow>>
        stateFlow.value = listOf(row)
    }

    @Test
    fun acceptFailure_doesNotFakeAcceptedStateAndKeepsActionButtons() {
        val row = NotificationRow(
            id = "notif-friend-fail",
            category = NotificationCategory.FRIEND.key,
            actorId = "u-sender-1",
            actorName = "Elena",
            targetType = "friend_request",
            targetId = "u-sender-1",
            unreadCount = 1
        )
        seedNotification(row)

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.fillMaxWidth()) {
                    NotificationCenterScreen(
                        onBack = {},
                        onOpenTarget = {},
                        onAcceptRequest = { Result.failure(IllegalStateException("Network unavailable")) },
                        onDeclineRequest = { Result.success(Unit) }
                    )
                }
            }
        }

        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithTag("notification_accept_friend_button_notif-friend-fail").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        assertEquals(0, composeRule.onAllNodesWithText("You're now friends").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("notification_accept_friend_button_notif-friend-fail").assertIsDisplayed()
        composeRule.onNodeWithText("Network unavailable").assertIsDisplayed()
    }

    @Test
    fun acceptSuccess_updatesRowToAcceptedAfterServerConfirms() {
        val row = NotificationRow(
            id = "notif-friend-ok",
            category = NotificationCategory.FRIEND.key,
            actorId = "u-sender-2",
            actorName = "Marcus",
            targetType = "friend_request",
            targetId = "u-sender-2",
            unreadCount = 1
        )
        seedNotification(row)

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.fillMaxWidth()) {
                    NotificationCenterScreen(
                        onBack = {},
                        onOpenTarget = {},
                        onAcceptRequest = { Result.success(Unit) },
                        onDeclineRequest = { Result.success(Unit) }
                    )
                }
            }
        }

        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithTag("notification_accept_friend_button_notif-friend-ok").performClick()
        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)

        composeRule.onNodeWithText("You're now friends").assertIsDisplayed()
        composeRule.onNodeWithTag("notification_say_hello_button_notif-friend-ok").assertIsDisplayed()
    }
}
