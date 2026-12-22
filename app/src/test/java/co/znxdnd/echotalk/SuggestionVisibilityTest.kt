package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.utils.SmartReplyRanker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SuggestionVisibilityTest {

    private val partner = User(id = "p1", name = "Lena", online = true, isFriend = true)

    @Test
    fun emptyThreadAndOutgoingMessagesNeverShowSuggestions() {
        assertTrue(SmartReplyRanker.suggestReplies(emptyList(), "Me", partner).isEmpty())
        assertTrue(
            SmartReplyRanker.suggestRepliesIfEligible(
                thread = emptyList(),
                currentUserName = "Me",
                partner = partner,
                isComposerEmpty = true,
                delayElapsedAfterIncoming = true
            ).isEmpty()
        )

        val outgoingOnly = listOf(
            ChatMessage(id = "m1", sender = "Me", text = "Hey Lena!", timestamp = "10:00 AM", timestampMillis = 1000L)
        )
        assertTrue(SmartReplyRanker.suggestReplies(outgoingOnly, "Me", partner).isEmpty())
        assertTrue(
            SmartReplyRanker.suggestRepliesIfEligible(
                thread = outgoingOnly,
                currentUserName = "Me",
                partner = partner,
                isComposerEmpty = true,
                delayElapsedAfterIncoming = true
            ).isEmpty()
        )
    }

    @Test
    fun incomingSuggestionsRequireEightSecondDelayAndEmptyComposer() {
        assertEquals(8_000L, SmartReplyRanker.REPLY_SUGGESTION_DELAY_MS)
        val threadWithIncoming = listOf(
            ChatMessage(id = "m1", sender = "Lena", text = "Want to play chess?", timestamp = "10:01 AM", timestampMillis = 2000L)
        )

        // Immediately after arrival (before 8 seconds) -> hidden
        assertTrue(
            SmartReplyRanker.suggestRepliesIfEligible(
                thread = threadWithIncoming,
                currentUserName = "Me",
                partner = partner,
                isComposerEmpty = true,
                delayElapsedAfterIncoming = false
            ).isEmpty()
        )

        // While user is typing -> hidden even after delay
        assertTrue(
            SmartReplyRanker.suggestRepliesIfEligible(
                thread = threadWithIncoming,
                currentUserName = "Me",
                partner = partner,
                isComposerEmpty = false,
                delayElapsedAfterIncoming = true
            ).isEmpty()
        )

        // After 8s with empty composer and latest message incoming -> shown
        val eligible = SmartReplyRanker.suggestRepliesIfEligible(
            thread = threadWithIncoming,
            currentUserName = "Me",
            partner = partner,
            isComposerEmpty = true,
            delayElapsedAfterIncoming = true
        )
        assertTrue(eligible.isNotEmpty())
    }
}
