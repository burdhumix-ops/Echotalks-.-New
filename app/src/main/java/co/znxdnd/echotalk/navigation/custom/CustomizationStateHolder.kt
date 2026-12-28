package co.znxdnd.echotalk.navigation.custom

import android.content.Context
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.part6.CustomizationStore
import co.znxdnd.echotalk.weather.WeatherPrefs
import co.znxdnd.echotalk.data.remote.UserProgressFirestoreSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Shared in-memory state holder backed by [CustomizationStore] and offline-first Firestore sync
 * so edits applied in [NavEditorContent] or [WeatherSettingsContent] take effect immediately.
 */
object CustomizationStateHolder {
    private val defaultAvailableIds = NavTab.allTabs.map { it.id }
    private val defaultOrder = NavTab.allTabs.map { it.id }
    private val defaultHidden = NavTab.scrollableTabs.map { it.id }.toSet()
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _navLayout = MutableStateFlow(
        NavRules.restoreDefault(
            availableIds = defaultAvailableIds,
            defaults = defaultOrder,
            hiddenByDefault = defaultHidden
        )
    )
    val navLayout: StateFlow<NavLayoutPref> = _navLayout.asStateFlow()

    private val _hasCustomNavLayout = MutableStateFlow(false)
    val hasCustomNavLayout: StateFlow<Boolean> = _hasCustomNavLayout.asStateFlow()

    private val _weatherPrefs = MutableStateFlow(WeatherPrefs())
    val weatherPrefs: StateFlow<WeatherPrefs> = _weatherPrefs.asStateFlow()

    @Volatile private var hydrated = false

    fun hydrate(context: Context, userIdProvider: () -> String? = { null }) {
        if (hydrated) return
        synchronized(this) {
            if (hydrated) return
            val store = CustomizationStore.getInstance(context, userIdProvider)
            store.loadNavLayout()?.let { saved ->
                val normalized = NavRules.normalize(saved, defaultAvailableIds, defaultOrder)
                _navLayout.value = normalized
                _hasCustomNavLayout.value = normalized != defaultNavLayout()
            }
            store.loadWeatherPrefs()?.let { saved ->
                _weatherPrefs.value = saved
            }
            hydrated = true
        }
    }

    fun applyNavLayout(context: Context, layout: NavLayoutPref, userIdProvider: () -> String? = { null }) {
        val normalized = NavRules.normalize(layout, defaultAvailableIds, defaultOrder)
        _navLayout.value = normalized
        _hasCustomNavLayout.value = normalized != defaultNavLayout()
        CustomizationStore.getInstance(context, userIdProvider).saveNavLayout(normalized)
        val uid = userIdProvider()?.takeIf { it.isNotBlank() }
        if (uid != null) {
            syncScope.launch {
                UserProgressFirestoreSync.saveNavLayout(uid, normalized)
            }
        }
    }

    suspend fun syncNavLayoutFromFirestore(context: Context, userId: String) {
        val remote = UserProgressFirestoreSync.loadNavLayout(userId).getOrNull() ?: return
        val normalized = NavRules.normalize(remote, defaultAvailableIds, defaultOrder)
        _navLayout.value = normalized
        _hasCustomNavLayout.value = normalized != defaultNavLayout()
        CustomizationStore.getInstance(context) { userId }.saveNavLayout(normalized)
    }

    fun defaultNavLayout(): NavLayoutPref =
        NavRules.restoreDefault(defaultAvailableIds, defaultOrder, defaultHidden)

    fun updateWeatherPrefs(context: Context, prefs: WeatherPrefs, userIdProvider: () -> String? = { null }) {
        _weatherPrefs.value = prefs
        CustomizationStore.getInstance(context, userIdProvider).saveWeatherPrefs(prefs)
    }

    internal fun resetForTesting() {
        synchronized(this) {
            hydrated = false
            _hasCustomNavLayout.value = false
            _navLayout.value = defaultNavLayout()
            _weatherPrefs.value = WeatherPrefs()
        }
    }
}
