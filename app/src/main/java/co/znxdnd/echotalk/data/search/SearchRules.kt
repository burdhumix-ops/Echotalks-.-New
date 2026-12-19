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
        "moment"
    )

    val GROUP_LABELS: Map<String, String> = mapOf(
        "person" to "People",
        "topic" to "Discussions",
        "community" to "Communities",
        "room" to "Voice rooms",
        "moment" to "Moments"
    )

    fun isSearchableQuery(query: String): Boolean = query.trim().length >= MIN_QUERY_LENGTH

    fun groupResults(raw: List<SearchResultItem>): List<SearchResultGroup> {
        val byKind = raw.groupBy { it.kind }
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
