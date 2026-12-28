package co.znxdnd.echotalk.data.search

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val Context.searchDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "echotalk_recent_searches",
    scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
)

class SearchRepository private constructor() {

    companion object {
        private val KEY_RECENT_QUERIES = stringPreferencesKey("recent_queries_json")

        @Volatile
        private var instance: SearchRepository? = null

        fun getInstance(): SearchRepository =
            instance ?: synchronized(this) {
                instance ?: SearchRepository().also { instance = it }
            }
    }

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun searchEverything(query: String, limit: Int = 30): Result<List<SearchResultGroup>> =
        withContext(AppDispatchers.io) {
            val clean = query.trim()
            if (!SearchRules.isSearchableQuery(clean)) {
                return@withContext Result.success(emptyList())
            }
            val client = SupabaseClientProvider.getClientOrNull()
            if (client == null || currentUid() == null) {
                return@withContext Result.success(SearchRules.groupResults(emptyList(), clean))
            }

            val rpcResult = ResilienceGuardian.executeSupabaseCall("searchEverything", maxTransientRetries = 1) {
                val items = client.postgrest.rpc(
                    function = "search_everything",
                    parameters = buildJsonObject {
                        put("p_query", clean)
                        put("p_limit", limit)
                    }
                ).decodeList<SearchResultItem>()
                SearchRules.groupResults(items, clean)
            }
            if (rpcResult.isSuccess) {
                rpcResult
            } else {
                val fallback = SearchRules.groupResults(emptyList(), clean)
                if (fallback.isNotEmpty()) Result.success(fallback) else rpcResult
            }
        }

    fun recentSearchesFlow(context: Context): Flow<List<String>> =
        context.applicationContext.searchDataStore.data.map { prefs ->
            val raw = prefs[KEY_RECENT_QUERIES] ?: return@map emptyList()
            runCatching { SupabaseClientProvider.json.decodeFromString<List<String>>(raw) }
                .getOrDefault(emptyList())
                .take(SearchRules.MAX_RECENT_SEARCHES)
        }

    suspend fun recordRecentSearch(context: Context, query: String) {
        val clean = query.trim()
        if (!SearchRules.isSearchableQuery(clean)) return
        context.applicationContext.searchDataStore.edit { prefs ->
            val existing = prefs[KEY_RECENT_QUERIES]?.let {
                runCatching { SupabaseClientProvider.json.decodeFromString<List<String>>(it) }.getOrNull()
            }.orEmpty()
            val updated = (listOf(clean) + existing.filterNot { it.equals(clean, ignoreCase = true) })
                .take(SearchRules.MAX_RECENT_SEARCHES)
            prefs[KEY_RECENT_QUERIES] = SupabaseClientProvider.json.encodeToString(updated)
        }
    }

    suspend fun removeRecentSearch(context: Context, query: String) {
        context.applicationContext.searchDataStore.edit { prefs ->
            val existing = prefs[KEY_RECENT_QUERIES]?.let {
                runCatching { SupabaseClientProvider.json.decodeFromString<List<String>>(it) }.getOrNull()
            }.orEmpty()
            val updated = existing.filterNot { it == query }
            prefs[KEY_RECENT_QUERIES] = SupabaseClientProvider.json.encodeToString(updated)
        }
    }

    suspend fun clearRecentSearches(context: Context) {
        context.applicationContext.searchDataStore.edit { it.clear() }
    }
}
