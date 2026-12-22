package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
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
class ReceiptSettingTest {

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
    fun readReceiptsAndTypingIndicatorsDefaultOnAndRespectOffState() {
        val defaults = EchoSettings()
        assertTrue(defaults.readReceipts)
        assertTrue(defaults.typingIndicators)

        val repo = EchoTalkRepository.getInstance()
        repo.activateAuthenticatedSession("acct-receipts", User(id = "acct-receipts", name = "Me"))
        repo.setUsersForTesting(listOf(User(id = "p-1", name = "Noah", isFriend = true)))
        repo.setDMsDirect(
            mapOf(
                "p-1" to listOf(
                    ChatMessage(id = "in-1", sender = "Noah", text = "Hi", timestamp = "11:00 AM", status = "delivered", timestampMillis = 1000L)
                )
            )
        )

        // When readReceipts is OFF, opening/marking conversation read must NOT mark partner messages seen
        repo.updateReadReceipts(false)
        repo.markDmConversationRead("p-1", "in-1")
        assertEquals("delivered", repo.dms.value["p-1"]?.first()?.status)

        // When readReceipts is ON, partner messages transition to seen
        repo.updateReadReceipts(true)
        repo.markDmConversationRead("p-1", "in-1")
        assertEquals("seen", repo.dms.value["p-1"]?.first()?.status)

        // Typing indicators: active when ON, blocked and cleared when OFF
        repo.updateTypingIndicators(true)
        repo.setUserTyping("p-1", true)
        assertFalse(repo.settings.value.typingIndicators.not())

        repo.updateTypingIndicators(false)
        assertFalse(repo.settings.value.typingIndicators)
        assertTrue(repo.typingParticipants.value.isEmpty())
    }
}
