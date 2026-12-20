package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.discover.DiscoverCard
import co.znxdnd.echotalk.data.discover.DiscoverDeckResponse
import co.znxdnd.echotalk.data.discover.DiscoverReason
import co.znxdnd.echotalk.data.discover.DiscoverRules
import co.znxdnd.echotalk.data.model.User
import org.junit.Assert.*
import org.junit.Test

class DiscoverDeckMappingTest {

    @Test
    fun testExploreCardHint() {
        val card = DiscoverCard(
            userId = "user_1",
            name = "Alice",
            kind = "explore"
        )
        assertTrue(DiscoverRules.isExploreCard(card))
        val hint = if (DiscoverRules.isExploreCard(card)) {
            DiscoverRules.EXPLORE_LABEL
        } else {
            DiscoverRules.getVisibleReasons(card).firstOrNull()
        }
        assertEquals("New to you", hint)
    }

    @Test
    fun testSharedInterestReasonHint() {
        val card = DiscoverCard(
            userId = "user_2",
            name = "Bob",
            kind = "match",
            reasons = listOf(DiscoverReason(code = "shared_interest", value = "chess"))
        )
        assertFalse(DiscoverRules.isExploreCard(card))
        val reasons = DiscoverRules.getVisibleReasons(card)
        assertFalse(reasons.isEmpty())
        assertTrue(reasons[0].contains("chess", ignoreCase = true))
    }

    @Test
    fun testDeckResponseCaughtUp() {
        val deck = DiscoverDeckResponse(
            enabled = true,
            reason = "caught_up",
            cards = emptyList()
        )
        assertTrue(deck.cards.isEmpty())
        assertEquals("caught_up", deck.reason)
        assertTrue(deck.enabled)
    }

    @Test
    fun testUserFallbackMapping() {
        val card = DiscoverCard(
            userId = "user_99",
            name = "Charlie",
            avatarUrl = "https://example.com/avatar.jpg"
        )
        val usersMap = emptyMap<String, User>()
        val user = usersMap[card.userId] ?: User(
            id = card.userId,
            name = card.name,
            handle = "@${card.userId.take(8)}",
            avatarUrl = card.avatarUrl
        )

        assertEquals("user_99", user.id)
        assertEquals("Charlie", user.name)
        assertEquals("https://example.com/avatar.jpg", user.avatarUrl)
        assertEquals("@user_99", user.handle)
    }
}
