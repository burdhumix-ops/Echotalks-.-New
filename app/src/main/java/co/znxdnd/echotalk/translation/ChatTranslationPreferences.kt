package co.znxdnd.echotalk.translation

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Per-account, per-conversation auto-translate preference memory.
 * Keeps auto-translate state across app restarts and chat switches.
 */
object ChatTranslationPreferences {
    private const val PREFS_NAME = "echotalk_chat_translation_prefs"
    private const val KEY_AUTO_TRANSLATE_IDS = "auto_translate_conversation_keys"

    @Volatile
    private var loaded = false

    private val _enabledKeys = MutableStateFlow<Set<String>>(emptySet())
    val enabledKeys: StateFlow<Set<String>> = _enabledKeys.asStateFlow()

    private fun compositeKey(accountId: String, conversationId: String): String =
        "${accountId.trim()}::${conversationId.trim()}"

    fun ensureLoaded(context: Context?) {
        if (loaded || context == null) return
        synchronized(this) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _enabledKeys.value = prefs.getStringSet(KEY_AUTO_TRANSLATE_IDS, emptySet())?.toSet().orEmpty()
            loaded = true
        }
    }

    fun isEnabled(context: Context?, accountId: String, conversationId: String): Boolean {
        ensureLoaded(context)
        if (accountId.isBlank() || conversationId.isBlank()) return false
        return compositeKey(accountId, conversationId) in _enabledKeys.value
    }

    fun setEnabled(context: Context?, accountId: String, conversationId: String, enabled: Boolean) {
        ensureLoaded(context)
        if (accountId.isBlank() || conversationId.isBlank()) return
        val key = compositeKey(accountId, conversationId)
        val updated = if (enabled) _enabledKeys.value + key else _enabledKeys.value - key
        _enabledKeys.value = updated
        context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putStringSet(KEY_AUTO_TRANSLATE_IDS, updated)
            ?.apply()
    }

    fun clearForTesting() {
        _enabledKeys.value = emptySet()
        loaded = false
    }
}
