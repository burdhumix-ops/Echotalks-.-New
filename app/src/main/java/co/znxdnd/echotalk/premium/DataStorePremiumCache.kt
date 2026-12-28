package co.znxdnd.echotalk.premium

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val Context.premiumDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "echotalk_premium_cache",
    scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
)

/**
 * DataStore-backed implementation of [PremiumCache].
 * Reads keep an in-memory snapshot warm so startup never blocks on disk I/O.
 */
class DataStorePremiumCache(context: Context) : PremiumCache {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val entitlementsKey = stringPreferencesKey("entitlements_json")
    private val lastRefreshKey = longPreferencesKey("last_refresh_ms")

    @Volatile private var memorySnapshot: Entitlements? = null
    @Volatile private var lastRefreshSnapshot: Long = 0L

    init {
        scope.launch {
            val prefs = runCatching { appContext.premiumDataStore.data.firstOrNull() }
                .onFailure { err -> Log.w("DataStorePremiumCache", "Failed to read premium cache from DataStore", err) }
                .getOrNull()
                ?: return@launch
            prefs[entitlementsKey]?.let { raw ->
                memorySnapshot = runCatching { json.decodeFromString(Entitlements.serializer(), raw) }
                    .onFailure { err -> Log.w("DataStorePremiumCache", "Failed to decode cached entitlements", err) }
                    .getOrNull()
            }
            lastRefreshSnapshot = prefs[lastRefreshKey] ?: 0L
        }
    }

    override fun last(): Entitlements? = memorySnapshot

    override fun save(entitlements: Entitlements) {
        memorySnapshot = entitlements
        val encoded = json.encodeToString(Entitlements.serializer(), entitlements)
        scope.launch {
            runCatching {
                appContext.premiumDataStore.edit { prefs ->
                    prefs[entitlementsKey] = encoded
                }
            }.onFailure { err ->
                Log.w("DataStorePremiumCache", "Failed to persist entitlements to DataStore", err)
            }
        }
    }

    override fun lastRefreshMs(): Long = lastRefreshSnapshot

    override fun saveLastRefreshMs(timestampMs: Long) {
        lastRefreshSnapshot = timestampMs
        scope.launch {
            runCatching {
                appContext.premiumDataStore.edit { prefs ->
                    prefs[lastRefreshKey] = timestampMs
                }
            }.onFailure { err ->
                Log.w("DataStorePremiumCache", "Failed to persist last refresh timestamp to DataStore", err)
            }
        }
    }

    companion object {
        @Volatile private var instance: DataStorePremiumCache? = null

        fun getInstance(context: Context): DataStorePremiumCache =
            instance ?: synchronized(this) {
                instance ?: DataStorePremiumCache(context.applicationContext).also { instance = it }
            }
    }
}
