package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.discover.DiscoverCard
import co.znxdnd.echotalk.data.discover.DiscoverReason
import co.znxdnd.echotalk.data.discover.DiscoverRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class DiscoverRulesTest {

    @Test
    fun `shared interest uses catalog label when present or replaces underscores with spaces`() {
        // Known catalog item: art_design -> "Art & design"
        val knownReason = DiscoverReason(code = "shared_interest", value = "art_design")
        val knownFormatted = DiscoverRules.formatReason(knownReason, Locale.ENGLISH)
        assertEquals("You both enjoy Art & design", knownFormatted)

        // Known catalog item: photography -> "Photography"
        val photoReason = DiscoverReason(code = "shared_interest", value = "photography")
        val photoFormatted = DiscoverRules.formatReason(photoReason, Locale.ENGLISH)
        assertEquals("You both enjoy Photography", photoFormatted)

        // Unknown catalog item: board_games -> "board games"
        val unknownReason = DiscoverReason(code = "shared_interest", value = "board_games")
        val unknownFormatted = DiscoverRules.formatReason(unknownReason, Locale.ENGLISH)
        assertEquals("You both enjoy board games", unknownFormatted)
    }

    @Test
    fun `mutual friends sentence is singular for 1 and plural for more`() {
        val singularReason = DiscoverReason(code = "mutual_friends", count = 1)
        val singularFormatted = DiscoverRules.formatReason(singularReason, Locale.ENGLISH)
        assertEquals("1 mutual friend", singularFormatted)

        val pluralReason2 = DiscoverReason(code = "mutual_friends", count = 2)
        val pluralFormatted2 = DiscoverRules.formatReason(pluralReason2, Locale.ENGLISH)
        assertEquals("2 mutual friends", pluralFormatted2)

        val pluralReason5 = DiscoverReason(code = "mutual_friends", count = 5)
        val pluralFormatted5 = DiscoverRules.formatReason(pluralReason5, Locale.ENGLISH)
        assertEquals("5 mutual friends", pluralFormatted5)
    }

    @Test
    fun `shared language uses locale display name`() {
        val reasonEn = DiscoverReason(code = "shared_language", value = "en")
        val formattedEn = DiscoverRules.formatReason(reasonEn, Locale.ENGLISH)
        assertEquals("You both speak English", formattedEn)

        val reasonEs = DiscoverReason(code = "shared_language", value = "es")
        val formattedEs = DiscoverRules.formatReason(reasonEs, Locale.ENGLISH)
        assertEquals("You both speak Spanish", formattedEs)
    }

    @Test
    fun `active week and same country format correctly`() {
        val activeReason = DiscoverReason(code = "active_week")
        assertEquals("Active this week", DiscoverRules.formatReason(activeReason, Locale.ENGLISH))

        val countryReason = DiscoverReason(code = "same_country", value = "US")
        assertEquals("Also in United States", DiscoverRules.formatReason(countryReason, Locale.ENGLISH))
    }

    @Test
    fun `at most two reasons are shown on match cards`() {
        val card = DiscoverCard(
            userId = "test_user_1",
            name = "Alex",
            kind = "match",
            reasons = listOf(
                DiscoverReason(code = "shared_interest", value = "music"),
                DiscoverReason(code = "mutual_friends", count = 3),
                DiscoverReason(code = "active_week"),
                DiscoverReason(code = "shared_language", value = "en")
            )
        )
        val visible = DiscoverRules.getVisibleReasons(card, Locale.ENGLISH)
        assertEquals(2, visible.size)
        assertEquals("You both enjoy Music", visible[0])
        assertEquals("3 mutual friends", visible[1])
    }

    @Test
    fun `explore cards show no reasons and have explore label`() {
        val exploreCard = DiscoverCard(
            userId = "test_user_explore",
            name = "Maya",
            kind = "explore",
            reasons = listOf(
                DiscoverReason(code = "shared_interest", value = "music"),
                DiscoverReason(code = "mutual_friends", count = 2)
            )
        )
        assertTrue(DiscoverRules.isExploreCard(exploreCard))
        val visible = DiscoverRules.getVisibleReasons(exploreCard, Locale.ENGLISH)
        assertTrue(visible.isEmpty())
        assertEquals("New to you", DiscoverRules.EXPLORE_LABEL)
    }

    @Test
    fun `deck progress label is 3 of 12 today when 3 cards left`() {
        val label = DiscoverRules.deckProgressLabel(cardsLeft = 3, totalCards = 12)
        assertEquals("3 of 12 today", label)

        val singleLeft = DiscoverRules.deckProgressLabel(cardsLeft = 1, totalCards = 10)
        assertEquals("1 of 10 today", singleLeft)
    }

    @Test
    fun `undo window is 5 seconds`() {
        assertEquals(5, DiscoverRules.UNDO_WINDOW_SECONDS)
        assertEquals(5000L, DiscoverRules.UNDO_WINDOW_MS)
    }
}
