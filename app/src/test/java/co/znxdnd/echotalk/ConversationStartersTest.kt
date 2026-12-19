package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.experience.ConversationStarters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationStartersTest {

    @Test
    fun deterministicOutputForSameInputs() {
        val mine = listOf("music", "books", "travel", "photography")
        val theirs = listOf("travel", "music", "photography", "books")
        val first = ConversationStarters.generate(mine, theirs)
        val second = ConversationStarters.generate(mine.reversed(), theirs.reversed())
        assertEquals(first, second)
    }

    @Test
    fun maxThreePromptsReturned() {
        val shared = listOf("music", "books", "travel", "photography", "films")
        val prompts = ConversationStarters.generate(shared, shared)
        assertEquals(3, prompts.size)
    }

    @Test
    fun emptyWhenNoSharedInterests() {
        val prompts = ConversationStarters.generate(listOf("music"), listOf("fitness"))
        assertTrue(prompts.isEmpty())
    }

    @Test
    fun quietThresholdRequiresThreeDays() {
        val now = 1_760_000_000_000L
        val day = 86_400_000L
        assertFalse(ConversationStarters.isChatQuietLongEnough(now - 2 * day, now))
        assertTrue(ConversationStarters.isChatQuietLongEnough(now - 3 * day, now))
        assertFalse(ConversationStarters.isChatQuietLongEnough(null, now))
    }
}
