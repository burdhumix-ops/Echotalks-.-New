package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.search.SearchResultItem
import co.znxdnd.echotalk.data.search.SearchRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRulesTest {

    @Test
    fun singleCharacterQueryDoesNotSearch() {
        assertFalse(SearchRules.isSearchableQuery("a"))
        assertFalse(SearchRules.isSearchableQuery("  a  "))
        assertTrue(SearchRules.isSearchableQuery("ab"))
    }

    @Test
    fun groupsFollowStrictOrderAndCapAtFive() {
        val raw = buildList {
            repeat(7) { i -> add(SearchResultItem(kind = "moment", ref = "m$i", title = "Moment $i", rank = 1.0 - i * 0.05)) }
            repeat(7) { i -> add(SearchResultItem(kind = "room", ref = "r$i", title = "Room $i", rank = 1.0 - i * 0.05)) }
            repeat(7) { i -> add(SearchResultItem(kind = "community", ref = "c$i", title = "Comm $i", rank = 1.0 - i * 0.05)) }
            repeat(7) { i -> add(SearchResultItem(kind = "topic", ref = "t$i", title = "Topic $i", rank = 1.0 - i * 0.05)) }
            repeat(7) { i -> add(SearchResultItem(kind = "person", ref = "p$i", title = "Person $i", rank = 1.0 - i * 0.05)) }
        }
        val grouped = SearchRules.groupResults(raw)
        assertEquals(listOf("person", "topic", "community", "room", "moment"), grouped.map { it.kind })
        grouped.forEach { group ->
            assertEquals(5, group.items.size)
        }
    }

    @Test
    fun arcadeGamesDiscoveredWhenQueryMatches() {
        val grouped = SearchRules.groupResults(emptyList(), query = "chess")
        assertTrue(grouped.any { it.kind == "game" })
        val gameGroup = grouped.first { it.kind == "game" }
        assertTrue(gameGroup.items.any { it.ref == "chess" })
    }
}
