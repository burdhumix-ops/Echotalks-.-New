package co.znxdnd.echotalk.data.search

import kotlinx.serialization.Serializable

@Serializable
data class SearchResultItem(
    val kind: String = "",
    val ref: String = "",
    val title: String = "",
    val subtitle: String = "",
    val rank: Double = 0.0
)

data class SearchResultGroup(
    val kind: String,
    val label: String,
    val items: List<SearchResultItem>
)

object SearchRules {
    const val MIN_QUERY_LENGTH = 2
    const val DEBOUNCE_MS = 350L
    const val MAX_RESULTS_PER_GROUP = 5
    const val MAX_RECENT_SEARCHES = 8

    val GROUP_ORDER: List<String> = listOf(
        "person",
        "topic",
        "community",
        "room",
        "moment",
        "game"
    )

    val GROUP_LABELS: Map<String, String> = mapOf(
        "person" to "People",
        "topic" to "Discussions",
        "community" to "Communities",
        "room" to "Voice rooms",
        "moment" to "Moments",
        "game" to "Arcade & Games"
    )

    val BUILT_IN_GAMES: List<SearchResultItem> = listOf(
        SearchResultItem("game", "chess", "Grandmaster Chess", "Live multiplayer & engine arena", 0.95),
        SearchResultItem("game", "arcade", "Arcade Lounge", "Explore casual & retro mini-games", 0.90),
        SearchResultItem("game", "soundscapes", "Ambient Soundscapes", "Calm lo-fi, rain, and coffee shop audio", 0.85)
    )

    val BUILT_IN_ROOMS: List<SearchResultItem> = listOf(
        SearchResultItem("room", "general", "General Voice Lounge", "Open community voice room", 0.85),
        SearchResultItem("room", "chill", "Chill & Music", "Ambient audio & casual chat", 0.80),
        SearchResultItem("room", "languages", "Language Exchange Corner", "Practice speaking languages together", 0.82)
    )

    fun isSearchableQuery(query: String): Boolean = query.trim().length >= MIN_QUERY_LENGTH

    fun groupResults(raw: List<SearchResultItem>, query: String = ""): List<SearchResultGroup> {
        val clean = query.trim().lowercase()
        val extraItems = mutableListOf<SearchResultItem>()
        if (clean.isNotEmpty()) {
            extraItems.addAll(BUILT_IN_GAMES.filter { it.title.lowercase().contains(clean) || it.subtitle.lowercase().contains(clean) })
            extraItems.addAll(BUILT_IN_ROOMS.filter { it.title.lowercase().contains(clean) || it.subtitle.lowercase().contains(clean) })
        }
        val allItems = (raw + extraItems).distinctBy { "${it.kind}:${it.ref}" }
        val byKind = allItems.groupBy { it.kind }
        return GROUP_ORDER.mapNotNull { kind ->
            val items = byKind[kind]
                ?.sortedByDescending { it.rank }
                ?.take(MAX_RESULTS_PER_GROUP)
                .orEmpty()
            if (items.isEmpty()) null else SearchResultGroup(
                kind = kind,
                label = GROUP_LABELS[kind] ?: kind.replaceFirstChar { it.uppercase() },
                items = items
            )
        }
    }
}
