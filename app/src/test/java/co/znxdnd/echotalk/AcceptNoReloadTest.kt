package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.repository.CrewLoadState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AcceptNoReloadTest {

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
    @Test
    fun acceptRequest_updatesSingleTargetRowInPlaceWithoutReloadingOrReordering() {
        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            repo.setServerVerifiedUserForTesting(User(id = "self-1", name = "Self"))
            repo.setUsersForTesting(
                listOf(
                    User(id = "u-1", name = "Alpha", isFriend = true, friendStatus = "accepted"),
                    User(id = "u-2", name = "Bravo", isFriend = false, friendStatus = "pending", reqCount = 1),
                    User(id = "u-3", name = "Charlie", isFriend = false, friendStatus = "none")
                )
            )
            EchoTalkRepository::class.java.getDeclaredField("isLocalFixtureTestSession").apply {
                isAccessible = true
                setBoolean(repo, true)
            }
            val loadStateField = EchoTalkRepository::class.java.getDeclaredField("_crewLoadState").apply {
                isAccessible = true
            }
            (loadStateField.get(repo) as MutableStateFlow<CrewLoadState>).value = CrewLoadState.LOADED

            val notifRepo = NotificationRepository.getInstance()
            val notifField = NotificationRepository::class.java.getDeclaredField("_notifications").apply {
                isAccessible = true
            }
            val notifFlow = notifField.get(notifRepo) as MutableStateFlow<List<NotificationRow>>
            notifFlow.value = listOf(
                NotificationRow(
                    id = "n-1",
                    category = NotificationCategory.MESSAGE.key,
                    actorId = "u-1",
                    actorName = "Alpha",
                    unreadCount = 2
                ),
                NotificationRow(
                    id = "n-2",
                    category = NotificationCategory.FRIEND.key,
                    actorId = "u-2",
                    actorName = "Bravo",
                    targetId = "u-2",
                    unreadCount = 1
                )
            )

            val result = repo.acceptRequestSuspend("u-2")
            assertTrue(result.isSuccess)
            notifRepo.markRequestHandledLocally("n-2", accepted = true)

            val updatedUsers = repo.users.value
            assertEquals(listOf("u-1", "u-2", "u-3"), updatedUsers.map { it.id })
            assertEquals("accepted", updatedUsers[1].friendStatus)
            assertTrue(updatedUsers[1].isFriend)
            assertEquals(0, updatedUsers[1].reqCount)
            assertEquals(CrewLoadState.LOADED, repo.crewLoadState.value)

            val updatedNotifications = notifRepo.notifications.value
            assertEquals(listOf("n-1", "n-2"), updatedNotifications.map { it.id })
            assertEquals("friend_accepted", updatedNotifications[1].targetType)
            assertEquals(2, updatedNotifications[0].unreadCount)
        }
    }
}
