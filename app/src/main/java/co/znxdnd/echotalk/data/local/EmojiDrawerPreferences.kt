package co.znxdnd.echotalk.data.local

import android.content.Context
import android.content.SharedPreferences
import co.znxdnd.echotalk.data.chat.EmojiCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * On-device persistence for the Emoji Drawer and Reactions UX:
 * - Recent emoji (most recent first)
 * - Remembered skin tone modifier per base emoji
 * - Favourite stickers & recent stickers
 * - Saved GIFs (ephemeral URLs for user-saved favorites only; never used to cache GIPHY search responses)
 * - Last active drawer tab (0 = Emoji, 1 = GIFs, 2 = Stickers)
 * - Most-used reaction emoji counts (drives reaction bar ordering)
 * - Unseen reaction tracking per DM partner (drives heart badge in chat list)
 */
data class SavedGifEntry(
    val id: String,
    val url: String,
    val previewUrl: String,
    val title: String,
    val provider: String, // "klipy" or "giphy"
    val width: Int = 200,
    val height: Int = 200,
    val savedAtMs: Long = System.currentTimeMillis()
)

data class EmojiDrawerSnapshot(
    val lastTab: Int = 0,
    val recentEmojis: List<String> = emptyList(),
    val skinTonesByBase: Map<String, String> = emptyMap(),
    val favouriteStickerIds: List<String> = emptyList(),
    val recentStickerIds: List<String> = emptyList(),
    val savedGifs: List<SavedGifEntry> = emptyList(),
    val reactionUsageCounts: Map<String, Int> = emptyMap(),
    val unseenReactionPartners: Set<String> = emptySet()
)

class EmojiDrawerPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadSnapshot())
    val state: StateFlow<EmojiDrawerSnapshot> = _state.asStateFlow()

    companion object {
        private const val PREFS_NAME = "echotalk_emoji_drawer_prefs"
        private const val KEY_LAST_TAB = "last_tab"
        private const val KEY_RECENT_EMOJIS = "recent_emojis"
        private const val KEY_SKIN_TONES = "skin_tones_json"
        private const val KEY_FAV_STICKERS = "favourite_stickers"
        private const val KEY_RECENT_STICKERS = "recent_stickers"
        private const val KEY_SAVED_GIFS = "saved_gifs_json"
        private const val KEY_REACTION_USAGE = "reaction_usage_json"
        private const val KEY_UNSEEN_REACTION_PARTNERS = "unseen_reaction_partners"

        private const val MAX_RECENT_EMOJIS = 32
        private const val MAX_RECENT_STICKERS = 24
        private const val MAX_SAVED_GIFS = 60

        const val TAB_EMOJI = 0
        const val TAB_GIFS = 1
        const val TAB_STICKERS = 2

        @Volatile
        private var instance: EmojiDrawerPreferences? = null

        fun getInstance(context: Context): EmojiDrawerPreferences {
            return instance ?: synchronized(this) {
                instance ?: EmojiDrawerPreferences(context.applicationContext).also { instance = it }
            }
        }

        internal fun resetForTesting() {
            instance = null
        }
    }

    private fun loadSnapshot(): EmojiDrawerSnapshot {
        val lastTab = prefs.getInt(KEY_LAST_TAB, TAB_EMOJI).coerceIn(TAB_EMOJI, TAB_STICKERS)
        val recentEmojis = decodeStringList(prefs.getString(KEY_RECENT_EMOJIS, null))
        val skinTones = decodeStringMap(prefs.getString(KEY_SKIN_TONES, null))
        val favStickers = decodeStringList(prefs.getString(KEY_FAV_STICKERS, null))
        val recentStickers = decodeStringList(prefs.getString(KEY_RECENT_STICKERS, null))
        val savedGifs = decodeSavedGifs(prefs.getString(KEY_SAVED_GIFS, null))
        val usageCounts = decodeIntMap(prefs.getString(KEY_REACTION_USAGE, null))
        val unseenPartners = prefs.getStringSet(KEY_UNSEEN_REACTION_PARTNERS, emptySet())?.toSet() ?: emptySet()
        return EmojiDrawerSnapshot(
            lastTab = lastTab,
            recentEmojis = recentEmojis,
            skinTonesByBase = skinTones,
            favouriteStickerIds = favStickers,
            recentStickerIds = recentStickers,
            savedGifs = savedGifs,
            reactionUsageCounts = usageCounts,
            unseenReactionPartners = unseenPartners
        )
    }

    fun setLastTab(tab: Int) {
        val clamped = tab.coerceIn(TAB_EMOJI, TAB_STICKERS)
        prefs.edit().putInt(KEY_LAST_TAB, clamped).apply()
        _state.value = _state.value.copy(lastTab = clamped)
    }

    fun recordRecentEmoji(emoji: String) {
        if (emoji.isBlank()) return
        val next = (listOf(emoji) + _state.value.recentEmojis.filterNot { it == emoji })
            .take(MAX_RECENT_EMOJIS)
        prefs.edit().putString(KEY_RECENT_EMOJIS, encodeStringList(next)).apply()
        _state.value = _state.value.copy(recentEmojis = next)
    }

    fun setSkinTone(baseEmoji: String, toneModifier: String) {
        val cleanBase = EmojiCatalog.stripSkinTone(baseEmoji)
        val next = _state.value.skinTonesByBase.toMutableMap()
        if (toneModifier.isEmpty()) next.remove(cleanBase) else next[cleanBase] = toneModifier
        prefs.edit().putString(KEY_SKIN_TONES, encodeStringMap(next)).apply()
        _state.value = _state.value.copy(skinTonesByBase = next)
    }

    fun getEffectiveEmoji(baseEmoji: String): String {
        val cleanBase = EmojiCatalog.stripSkinTone(baseEmoji)
        val mod = _state.value.skinTonesByBase[cleanBase].orEmpty()
        return EmojiCatalog.applySkinTone(cleanBase, mod)
    }

    fun recordReactionUsed(emoji: String) {
        if (emoji.isBlank()) return
        val next = _state.value.reactionUsageCounts.toMutableMap()
        next[emoji] = (next[emoji] ?: 0) + 1
        prefs.edit().putString(KEY_REACTION_USAGE, encodeIntMap(next)).apply()
        _state.value = _state.value.copy(reactionUsageCounts = next)
        recordRecentEmoji(emoji)
    }

    fun toggleFavouriteSticker(stickerId: String): Boolean {
        if (stickerId.isBlank()) return false
        val current = _state.value.favouriteStickerIds
        val added: Boolean
        val next = if (current.contains(stickerId)) {
            added = false
            current - stickerId
        } else {
            added = true
            listOf(stickerId) + current
        }
        prefs.edit().putString(KEY_FAV_STICKERS, encodeStringList(next)).apply()
        _state.value = _state.value.copy(favouriteStickerIds = next)
        return added
    }

    fun recordRecentSticker(stickerId: String) {
        if (stickerId.isBlank()) return
        val next = (listOf(stickerId) + _state.value.recentStickerIds.filterNot { it == stickerId })
            .take(MAX_RECENT_STICKERS)
        prefs.edit().putString(KEY_RECENT_STICKERS, encodeStringList(next)).apply()
        _state.value = _state.value.copy(recentStickerIds = next)
    }

    fun toggleSavedGif(entry: SavedGifEntry): Boolean {
        if (entry.url.isBlank() || entry.provider.equals("tenor", ignoreCase = true)) return false
        val current = _state.value.savedGifs
        val exists = current.any { it.id == entry.id || it.url == entry.url }
        val next = if (exists) {
            current.filterNot { it.id == entry.id || it.url == entry.url }
        } else {
            (listOf(entry.copy(savedAtMs = System.currentTimeMillis())) + current).take(MAX_SAVED_GIFS)
        }
        prefs.edit().putString(KEY_SAVED_GIFS, encodeSavedGifs(next)).apply()
        _state.value = _state.value.copy(savedGifs = next)
        return !exists
    }

    fun isGifSaved(urlOrId: String): Boolean =
        _state.value.savedGifs.any { it.id == urlOrId || it.url == urlOrId }

    fun markPartnerHasUnseenReaction(partnerId: String) {
        if (partnerId.isBlank()) return
        val next = _state.value.unseenReactionPartners + partnerId
        prefs.edit().putStringSet(KEY_UNSEEN_REACTION_PARTNERS, next).apply()
        _state.value = _state.value.copy(unseenReactionPartners = next)
    }

    fun clearPartnerUnseenReaction(partnerId: String) {
        if (!_state.value.unseenReactionPartners.contains(partnerId)) return
        val next = _state.value.unseenReactionPartners - partnerId
        prefs.edit().putStringSet(KEY_UNSEEN_REACTION_PARTNERS, next).apply()
        _state.value = _state.value.copy(unseenReactionPartners = next)
    }

    fun hasUnseenReaction(partnerId: String): Boolean =
        _state.value.unseenReactionPartners.contains(partnerId)

    fun clearAll() {
        prefs.edit().clear().apply()
        _state.value = EmojiDrawerSnapshot()
    }

    private fun encodeStringList(items: List<String>): String =
        JSONArray().apply { items.forEach { put(it) } }.toString()

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun encodeStringMap(map: Map<String, String>): String =
        JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }.toString()

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k)
                    if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeIntMap(map: Map<String, Int>): String =
        JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }.toString()

    private fun decodeIntMap(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optInt(k, 0)
                    if (k.isNotBlank() && v > 0) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeSavedGifs(items: List<SavedGifEntry>): String =
        JSONArray().apply {
            items.forEach { gif ->
                put(
                    JSONObject().apply {
                        put("id", gif.id)
                        put("url", gif.url)
                        put("previewUrl", gif.previewUrl)
                        put("title", gif.title)
                        put("provider", gif.provider)
                        put("width", gif.width)
                        put("height", gif.height)
                        put("savedAtMs", gif.savedAtMs)
                    }
                )
            }
        }.toString()

    private fun decodeSavedGifs(raw: String?): List<SavedGifEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url")
                    val provider = obj.optString("provider")
                    if (url.isBlank() || provider.equals("tenor", ignoreCase = true)) continue
                    add(
                        SavedGifEntry(
                            id = obj.optString("id").ifBlank { url },
                            url = url,
                            previewUrl = obj.optString("previewUrl").ifBlank { url },
                            title = obj.optString("title"),
                            provider = provider.ifBlank { "klipy" },
                            width = obj.optInt("width", 200).coerceAtLeast(1),
                            height = obj.optInt("height", 200).coerceAtLeast(1),
                            savedAtMs = obj.optLong("savedAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
