package co.znxdnd.echotalk

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.notifications.NotificationCard
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class DeclineCancelSyncTest {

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
    fun realtimeDeclineAndLocalCancel_syncStateCleanlyOnBothSides() {
        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            repo.setServerVerifiedUserForTesting(User(id = "self-1", name = "Self"))
            repo.setUsersForTesting(
                listOf(
                    User(id = "u-decliner", name = "Maya", isFriend = false, friendStatus = "pending"),
                    User(id = "u-cancel", name = "Noah", isFriend = false, friendStatus = "pending")
                )
            )
            EchoTalkRepository::class.java.getDeclaredField("isLocalFixtureTestSession").apply {
                isAccessible = true
                setBoolean(repo, true)
            }

            repo.applyRealtimeFriendshipEvent(
                partnerId = "u-decliner",
                requesterId = "self-1",
                status = "declined"
            )
            val declined = repo.users.value.first { it.id == "u-decliner" }
            assertEquals("declined", declined.friendStatus)
            assertFalse(declined.isFriend)
            assertTrue(repo.declinedRequestPartnerIds.value.contains("u-decliner"))

            assertTrue(repo.cancelFriendRequestSuspend("u-cancel").isSuccess)
            val canceled = repo.users.value.first { it.id == "u-cancel" }
            assertEquals("none", canceled.friendStatus)
            assertFalse(canceled.isFriend)
        }
    }

    @Test
    fun notificationCard_rendersRequestDeclinedLabelWhenDeclined() {
        val declinedRow = NotificationRow(
            id = "n-dec-1",
            category = NotificationCategory.FRIEND.key,
            actorId = "u-decliner",
            actorName = "Maya",
            targetType = "friend_declined",
            groupKey = "friend_declined"
        )

        composeRule.setContent {
            EchoTalkTheme {
                Box(modifier = Modifier.fillMaxWidth()) {
                    NotificationCard(
                        row = declinedRow,
                        onOpenTarget = {}
                    )
                }
            }
        }

        RobolectricTestCleanup.settleComposeAndCoroutines(composeRule, testDispatcher)
        composeRule.onNodeWithTag("notification_request_declined_n-dec-1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Request declined", useUnmergedTree = true).assertIsDisplayed()
    }
}
