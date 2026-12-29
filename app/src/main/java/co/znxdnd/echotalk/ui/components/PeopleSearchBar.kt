package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import coil.compose.AsyncImage
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object PeopleSearchSpecs {
    const val PLACEHOLDER = "Search by username or email"
    const val DEBOUNCE_MS = 300L
    const val MIN_QUERY_LENGTH = 2
    const val DEFAULT_LIMIT = 20
    const val FINDABLE_SWITCH_TITLE = "Let people find me by username and email"
    const val FINDABLE_SWITCH_SUBTITLE =
        "People who have your email can find you. Your email is never shown to them."
}

/** Public search row returned by `find_people`. Intentionally carries no email field. */
@Serializable
data class PeopleSearchResult(
    val id: String,
    val username: String? = null,
    @SerialName("display_name") val displayName: String = "EchoTalker",
    @SerialName("avatar_url") val avatarUrl: String = "",
    @SerialName("is_verified") val isVerified: Boolean = false
)

sealed interface PeopleSearchState {
    data object Idle : PeopleSearchState
    data object TooShort : PeopleSearchState
    data object Loading : PeopleSearchState
    data object Empty : PeopleSearchState
    data class Results(val items: List<PeopleSearchResult>) : PeopleSearchState
    data class RateLimited(val message: String) : PeopleSearchState
    data class Error(val message: String) : PeopleSearchState
}

/** Controller executing debounced `find_people` lookups without ever exposing email addresses. */
class PeopleSearchController(
    private val searchRpc: suspend (query: String, limit: Int) -> Result<List<PeopleSearchResult>> =
        ::defaultFindPeopleRpc
) {
    suspend fun execute(rawQuery: String): PeopleSearchState {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return PeopleSearchState.Idle
        if (trimmed.length < PeopleSearchSpecs.MIN_QUERY_LENGTH) return PeopleSearchState.TooShort
        val result = searchRpc(trimmed, PeopleSearchSpecs.DEFAULT_LIMIT)
        return result.fold(
            onSuccess = { items ->
                if (items.isEmpty()) PeopleSearchState.Empty else PeopleSearchState.Results(items)
            },
            onFailure = { error ->
                val raw = error.message.orEmpty().lowercase()
                if (raw.contains("rate") || raw.contains("limit") || raw.contains("429") || raw.contains("too many")) {
                    PeopleSearchState.RateLimited("Too many searches right now. Please wait a moment and try again.")
                } else {
                    PeopleSearchState.Error("Could not search people right now. Please try again.")
                }
            }
        )
    }
}

/** Calls the verified Supabase RPC `find_people(p_query, p_limit)`. Never logs query or results. */
suspend fun defaultFindPeopleRpc(
    query: String,
    limit: Int = PeopleSearchSpecs.DEFAULT_LIMIT
): Result<List<PeopleSearchResult>> = runCatching {
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("People search is unavailable while disconnected.")
    val params = buildJsonObject {
        put("p_query", query)
        put("p_limit", limit)
    }
    client.postgrest.rpc("find_people", params).decodeList<PeopleSearchResult>()
}

/** Persists `profiles.findable` for the signed-in user without logging identifiers. */
suspend fun updateProfileFindable(userId: String, findable: Boolean): Result<Unit> = runCatching {
    if (userId.isBlank()) return@runCatching
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to update privacy setting while disconnected.")
    client.postgrest["profiles"].update(
        buildJsonObject {
            put("findable", findable)
        }
    ) {
        filter {
            eq("id", userId)
        }
    }
}

/**
 * Shared people search bar placed at the top of Chats and Discover.
 * Debounces typing by 300 ms, requires at least 2 characters, and never renders emails.
 */
@Composable
fun PeopleSearchBar(
    onSelectPerson: (PeopleSearchResult) -> Unit,
    modifier: Modifier = Modifier,
    controller: PeopleSearchController = remember { PeopleSearchController() },
    testTagPrefix: String = "people_search"
) {
    var query by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<PeopleSearchState>(PeopleSearchState.Idle) }

    LaunchedEffect(query, controller) {
        val trimmed = query.trim()
        when {
            trimmed.isEmpty() -> state = PeopleSearchState.Idle
            trimmed.length < PeopleSearchSpecs.MIN_QUERY_LENGTH -> state = PeopleSearchState.TooShort
            else -> {
                state = PeopleSearchState.Loading
                delay(PeopleSearchSpecs.DEBOUNCE_MS)
                state = controller.execute(trimmed)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EchoGlassSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = PeopleSearchSpecs.PLACEHOLDER,
            testTag = "${testTagPrefix}_input"
        )

        when (val current = state) {
            PeopleSearchState.Idle -> Unit
            PeopleSearchState.TooShort -> {
                PeopleSearchStatusCard(
                    text = "Type at least 2 characters to search people.",
                    testTag = "${testTagPrefix}_too_short"
                )
            }
            PeopleSearchState.Loading -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    modifier = Modifier.fillMaxWidth().testTag("${testTagPrefix}_loading")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Searching people…",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            PeopleSearchState.Empty -> {
                PeopleSearchStatusCard(
                    text = "No matching people found.",
                    testTag = "${testTagPrefix}_empty"
                )
            }
            is PeopleSearchState.RateLimited -> {
                PeopleSearchStatusCard(
                    text = current.message,
                    isError = true,
                    testTag = "${testTagPrefix}_rate_limited"
                )
            }
            is PeopleSearchState.Error -> {
                PeopleSearchStatusCard(
                    text = current.message,
                    isError = true,
                    testTag = "${testTagPrefix}_error"
                )
            }
            is PeopleSearchState.Results -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier.fillMaxWidth().testTag("${testTagPrefix}_results")
                ) {
                    Column {
                        current.items.forEach { person ->
                            PeopleSearchResultRow(
                                person = person,
                                onClick = {
                                    query = ""
                                    state = PeopleSearchState.Idle
                                    onSelectPerson(person)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PeopleSearchResultRow(
    person: PeopleSearchResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("people_search_row_${person.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (person.avatarUrl.isNotBlank()) {
            AsyncImage(
                model = person.avatarUrl,
                contentDescription = person.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(40.dp).clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = person.displayName.take(1).uppercase(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = person.displayName,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (person.isVerified) {
                    BlueTickBadge(size = 14.dp)
                }
            }
            val cleanHandle = person.username?.removePrefix("@").orEmpty()
            if (cleanHandle.isNotBlank()) {
                Text(
                    text = "@$cleanHandle",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PeopleSearchStatusCard(
    text: String,
    testTag: String,
    isError: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        },
        modifier = Modifier.fillMaxWidth().testTag(testTag)
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = if (isError) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}
