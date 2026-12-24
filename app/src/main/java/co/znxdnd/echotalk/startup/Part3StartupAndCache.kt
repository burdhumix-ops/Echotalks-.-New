package co.znxdnd.echotalk.startup

import android.content.Context
import androidx.compose.runtime.Immutable
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

object LocalCache {
    private const val PREFS_NAME = "echotalk_startup_cache"
    private const val KEY_LAST_TAB = "last_tab_id"

    @Volatile
    private var cachedLastTab: String? = null

    fun readLastScreen(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val tab = prefs.getString(KEY_LAST_TAB, null)
        cachedLastTab = tab
        return tab
    }

    fun saveLastScreen(context: Context, tabId: String) {
        cachedLastTab = tabId
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_TAB, tabId)
            .apply()
    }

    fun lastCachedScreen(): String? = cachedLastTab
}

object CacheFirst {
    private val ready = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = ready

    suspend fun warm(context: Context) = withContext(AppDispatchers.io) {
        LocalCache.readLastScreen(context)
        ready.value = true
    }

    fun resetForTests() {
        ready.value = false
    }
}

@Immutable
data class ChatMessageUi(
    val id: String,
    val text: String,
    val timeLabel: String,
    val isMine: Boolean,
    val status: String,
    val isEdited: Boolean
)

@Immutable
data class ChatUserUi(
    val id: String,
    val name: String,
    val handle: String,
    val avatarUrl: String?,
    val isOnline: Boolean
)
