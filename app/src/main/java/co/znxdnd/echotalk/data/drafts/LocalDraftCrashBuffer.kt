package co.znxdnd.echotalk.data.drafts

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/**
 * Crash-safe synchronous draft snapshot buffer.
 * Keeps in-flight drafts backed by immediate SharedPreferences commit() writes
 * so unsent text survives offline periods and unexpected process termination.
 */
object LocalDraftCrashBuffer {
    private const val PREFS_NAME = "echotalk_crash_safe_drafts"
    private const val TITLE_SUFFIX = "::title"
    private const val BODY_SUFFIX = "::body"
    private val pendingMemory = ConcurrentHashMap<String, Pair<String, String>>()

    fun saveImmediate(context: Context?, key: String, title: String, body: String) {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return
        if (title.isBlank() && body.isBlank()) {
            removeImmediate(context, cleanKey)
            return
        }
        pendingMemory[cleanKey] = title to body
        context?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString("$cleanKey$TITLE_SUFFIX", title)
            ?.putString("$cleanKey$BODY_SUFFIX", body)
            ?.commit()
    }

    fun load(context: Context?, key: String): DraftContent? {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return null
        pendingMemory[cleanKey]?.let { (t, b) ->
            return DraftContent(title = t, body = b)
        }
        val prefs = context?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return null
        val t = prefs.getString("$cleanKey$TITLE_SUFFIX", null)
        val b = prefs.getString("$cleanKey$BODY_SUFFIX", null)
        if (t == null && b == null) return null
        return DraftContent(title = t.orEmpty(), body = b.orEmpty())
    }

    fun removeImmediate(context: Context?, key: String) {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return
        pendingMemory.remove(cleanKey)
        context?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove("$cleanKey$TITLE_SUFFIX")
            ?.remove("$cleanKey$BODY_SUFFIX")
            ?.commit()
    }

    fun flushPendingSync(context: Context) {
        if (pendingMemory.isEmpty()) return
        val editor = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
        pendingMemory.forEach { (key, value) ->
            editor.putString("$key$TITLE_SUFFIX", value.first)
            editor.putString("$key$BODY_SUFFIX", value.second)
        }
        editor.commit()
    }

    fun clearForTesting() {
        pendingMemory.clear()
    }
}
