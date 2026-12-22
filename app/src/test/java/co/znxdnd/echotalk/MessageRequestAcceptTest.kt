package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MessageRequestAcceptTest {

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
    fun threeMessageCap_blocksFourthBeforeAcceptAndUnlocksAfterAccept() {
        runBlocking {
            val repo = EchoTalkRepository.getInstance()
            repo.setServerVerifiedUserForTesting(User(id = "self-1", name = "Self"))
            repo.setUsersForTesting(
                listOf(
                    User(id = "u-req", name = "Lena", isFriend = false, friendStatus = "pending", reqCount = 0)
                )
            )
            EchoTalkRepository::class.java.getDeclaredField("isLocalFixtureTestSession").apply {
                isAccessible = true
                setBoolean(repo, true)
            }

            assertTrue(repo.sendDM("u-req", "Hello 1").first)
            assertTrue(repo.sendDM("u-req", "Hello 2").first)
            assertTrue(repo.sendDM("u-req", "Hello 3").first)

            val blockedFourth = repo.sendDM("u-req", "Hello 4")
            assertFalse(blockedFourth.first)
            assertEquals(3, repo.dms.value["u-req"]?.size)

            assertTrue(repo.acceptRequestSuspend("u-req").isSuccess)
            val unlockedFourth = repo.sendDM("u-req", "Hello 4 unlocked")
            assertTrue(unlockedFourth.first)
            assertEquals(4, repo.dms.value["u-req"]?.size)
        }
    }
}
