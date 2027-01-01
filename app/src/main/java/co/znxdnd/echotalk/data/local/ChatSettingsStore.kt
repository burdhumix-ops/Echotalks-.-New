package co.znxdnd.echotalk.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

data class ChatSettingsSnapshot(
    val restrictedPartnerIds: Set<String> = emptySet(),
    val mutedPartnerIds: Set<String> = emptySet(),
    val mutedUntilMillis: Map<String, Long> = emptyMap(),
    val dmNicknames: Map<String, Pair<String?, String?>> = emptyMap(),
    val dmChatThemes: Map<String, String> = emptyMap(),
    val dmChatWallpapers: Map<String, String> = emptyMap(),
    val dmDisappearingSeconds: Map<String, Int> = emptyMap(),
    val unseenReactionPartners: Set<String> = emptySet()
) {
    /**
     * Returns a copy with all expired timed mutes removed.
     * `Long.MAX_VALUE` represents an indefinite ("forever") mute and never expires.
     */
    fun pruneExpiredMutes(nowMillis: Long): ChatSettingsSnapshot {
        val activeTimed = mutedUntilMillis.filterValues { until ->
            until == Long.MAX_VALUE || until > nowMillis
        }
        val expiredPartners = mutedUntilMillis.keys - activeTimed.keys
        if (expiredPartners.isEmpty()) return this
        return copy(
            mutedUntilMillis = activeTimed,
            mutedPartnerIds = mutedPartnerIds - expiredPartners
        )
    }
}

/**
 * Account-isolated local persistence for per-chat settings (mutes with expiry, restrictions,
 * nicknames, per-chat theme & wallpaper, disappearing timer, and unseen reaction indicators).
 */
class ChatSettingsStore private constructor(
    context: Context,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    prefsName: String = PREFS_NAME
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    private fun keyForOwner(ownerId: String): String {
        val safe = ownerId.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return "owner_chat_settings_$safe"
    }

    fun load(ownerId: String, nowMillis: Long = nowProvider()): ChatSettingsSnapshot {
        if (ownerId.isBlank()) return ChatSettingsSnapshot()
        val raw = prefs.getString(keyForOwner(ownerId), null) ?: return ChatSettingsSnapshot()
        if (raw.isBlank()) return ChatSettingsSnapshot()
        return try {
            val root = JSONObject(raw)
            val restricted = readStringSet(root.optJSONArray("restricted"))
            val muted = readStringSet(root.optJSONArray("muted")).toMutableSet()
            val mutedUntil = mutableMapOf<String, Long>()
            root.optJSONObject("mutedUntil")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val partner = keys.next()
                    val until = obj.optLong(partner, 0L)
                    if (until == Long.MAX_VALUE || until > nowMillis) {
                        mutedUntil[partner] = until
                        muted.add(partner)
                    } else {
                        muted.remove(partner)
                    }
                }
            }
            val nicknames = mutableMapOf<String, Pair<String?, String?>>()
            root.optJSONObject("nicknames")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val partner = keys.next()
                    val pairObj = obj.optJSONObject(partner) ?: continue
                    val meNick = if (pairObj.isNull("me")) null else pairObj.optString("me").ifEmpty { null }
                    val themNick = if (pairObj.isNull("them")) null else pairObj.optString("them").ifEmpty { null }
                    if (meNick != null || themNick != null) {
                        nicknames[partner] = meNick to themNick
                    }
                }
            }
            val themes = readStringMap(root.optJSONObject("themes"))
            val wallpapers = readStringMap(root.optJSONObject("wallpapers"))
            val disappearing = mutableMapOf<String, Int>()
            root.optJSONObject("disappearing")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val partner = keys.next()
                    val secs = obj.optInt(partner, 0)
                    if (secs > 0) disappearing[partner] = secs
                }
            }
            val unseenReactions = readStringSet(root.optJSONArray("unseenReactions"))

            ChatSettingsSnapshot(
                restrictedPartnerIds = restricted,
                mutedPartnerIds = muted,
                mutedUntilMillis = mutedUntil,
                dmNicknames = nicknames,
                dmChatThemes = themes,
                dmChatWallpapers = wallpapers,
                dmDisappearingSeconds = disappearing,
                unseenReactionPartners = unseenReactions
            ).pruneExpiredMutes(nowMillis)
        } catch (e: Exception) {
            Log.w(TAG, "Corrupted chat settings JSON ignored for owner: ${e.message}")
            ChatSettingsSnapshot()
        }
    }

    fun save(ownerId: String, snapshot: ChatSettingsSnapshot, nowMillis: Long = nowProvider()) {
        if (ownerId.isBlank()) return
        val clean = snapshot.pruneExpiredMutes(nowMillis)
        try {
            val root = JSONObject().apply {
                put("restricted", JSONArray(clean.restrictedPartnerIds.toList()))
                put("muted", JSONArray(clean.mutedPartnerIds.toList()))
                put("mutedUntil", JSONObject().apply {
                    clean.mutedUntilMillis.forEach { (k, v) -> put(k, v) }
                })
                put("nicknames", JSONObject().apply {
                    clean.dmNicknames.forEach { (k, pair) ->
                        if (pair.first != null || pair.second != null) {
                            put(k, JSONObject().apply {
                                put("me", pair.first ?: JSONObject.NULL)
                                put("them", pair.second ?: JSONObject.NULL)
                            })
                        }
                    }
                })
                put("themes", JSONObject().apply {
                    clean.dmChatThemes.forEach { (k, v) -> put(k, v) }
                })
                put("wallpapers", JSONObject().apply {
                    clean.dmChatWallpapers.forEach { (k, v) -> put(k, v) }
                })
                put("disappearing", JSONObject().apply {
                    clean.dmDisappearingSeconds.forEach { (k, v) -> if (v > 0) put(k, v) }
                })
                put("unseenReactions", JSONArray(clean.unseenReactionPartners.toList()))
            }
            prefs.edit().putString(keyForOwner(ownerId), root.toString()).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Failed saving chat settings: ${e.message}")
        }
    }

    fun clearOwner(ownerId: String) {
        if (ownerId.isBlank()) return
        prefs.edit().remove(keyForOwner(ownerId)).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun readStringSet(array: JSONArray?): Set<String> {
        if (array == null) return emptySet()
        val out = linkedSetOf<String>()
        for (i in 0 until array.length()) {
            val v = array.optString(i)
            if (v.isNotBlank()) out.add(v)
        }
        return out
    }

    private fun readStringMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val out = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k)
            if (k.isNotBlank() && v.isNotBlank()) out[k] = v
        }
        return out
    }

    companion object {
        private const val TAG = "ChatSettingsStore"
        private const val PREFS_NAME = "echotalk_chat_settings_v1"

        @Volatile
        private var instance: ChatSettingsStore? = null

        fun getInstance(context: Context): ChatSettingsStore {
            return instance ?: synchronized(this) {
                instance ?: ChatSettingsStore(context.applicationContext).also { instance = it }
            }
        }

        fun createForTesting(
            context: Context,
            nowProvider: () -> Long = { System.currentTimeMillis() },
            prefsName: String = "echotalk_chat_settings_test_${System.nanoTime()}"
        ): ChatSettingsStore = ChatSettingsStore(
            context = context.applicationContext,
            nowProvider = nowProvider,
            prefsName = prefsName
        )

        fun resetForTesting() {
            synchronized(this) {
                instance = null
            }
        }
    }
}
