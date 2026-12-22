package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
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
class MutualRequestTest {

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
    fun sendingRequestToUserWhoAlreadyRequestedSelf_immediatelyMakesFriends() {
        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            repo.setServerVerifiedUserForTesting(User(id = "self-1", name = "Self"))
            repo.setUsersForTesting(
                listOf(
                    User(id = "u-mutual", name = "Kai", isFriend = false, friendStatus = "pending", reqCount = 1)
                )
            )
            EchoTalkRepository::class.java.getDeclaredField("isLocalFixtureTestSession").apply {
                isAccessible = true
                setBoolean(repo, true)
            }

            // Other person initiated the pending request
            repo.setIncomingPendingRequesterForTesting(partnerId = "u-mutual", requesterId = "u-mutual")

            val result = repo.sendFriendRequestSuspend("u-mutual", confirmedByUser = true)
            assertTrue(result.isSuccess)
            assertEquals("accepted", result.getOrNull())

            val updated = repo.users.value.first { it.id == "u-mutual" }
            assertEquals("accepted", updated.friendStatus)
            assertTrue(updated.isFriend)
            assertEquals(0, updated.reqCount)
        }
    }
}
