package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChronologicalOrderTest {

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
    fun directMessagesSortStrictlyOldestToNewestByTimestampMillis() {
        val repo = EchoTalkRepository.getInstance()
        repo.activateAuthenticatedSession("acct-chrono", User(id = "acct-chrono", name = "Me"))

        val mNewest = ChatMessage(id = "m3", sender = "Sam", text = "Third", timestamp = "10:03 AM", timestampMillis = 3_000L)
        val mOldest = ChatMessage(id = "m1", sender = "Sam", text = "First", timestamp = "10:01 AM", timestampMillis = 1_000L)
        val mMiddle = ChatMessage(id = "m2", sender = "Me", text = "Second", timestamp = "10:02 AM", timestampMillis = 2_000L)

        // Intentionally insert out-of-order messages
        repo.setDMsDirect(mapOf("partner-1" to listOf(mNewest, mOldest, mMiddle)))

        val stored = repo.dms.value["partner-1"].orEmpty()
        assertEquals(listOf("m1", "m2", "m3"), stored.map { it.id })
        assertEquals(listOf(1_000L, 2_000L, 3_000L), stored.map { it.timestampMillis })

        // Verify pure helper preserves tie-breaking deterministically
        val sorted = EchoTalkRepository.sortMessagesChronologically(listOf(mNewest, mMiddle, mOldest))
        assertEquals(listOf("m1", "m2", "m3"), sorted.map { it.id })
    }
}
