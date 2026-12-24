package co.znxdnd.echotalk.data.chat

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.presence.PresenceRules
import co.znxdnd.echotalk.data.presence.PresenceVisibility
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.InetAddress
import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

// 5.1 Chat folders
enum class ChatFolder { ALL, FRIENDS, PERSONAL, REQUESTS, UNREAD }

data class ChatSummary(
    val id: String,
    val isFriend: Boolean,
    val isIncomingRequest: Boolean,
    val isAcceptedRequest: Boolean,
    val unreadCount: Int,
    val markedUnread: Boolean,
    val archived: Boolean
)

fun ChatFolder.matches(c: ChatSummary): Boolean = !c.archived && when (this) {
    ChatFolder.ALL -> true
    ChatFolder.FRIENDS -> c.isFriend
    ChatFolder.PERSONAL -> c.isAcceptedRequest && !c.isFriend
    ChatFolder.REQUESTS -> c.isIncomingRequest
    ChatFolder.UNREAD -> c.unreadCount > 0 || c.markedUnread
}

fun countByFolder(chats: List<ChatSummary>): Map<ChatFolder, Int> =
    ChatFolder.entries.associateWith { folder -> chats.count { folder.matches(it) } }

// 5.2 Pinned chats order
fun sortPinnedFirst(chats: List<ChatSummary>, pinnedOrder: List<String>): List<ChatSummary> {
    val rank = pinnedOrder.withIndex().associate { (idx, id) -> id to idx }
    return chats.sortedWith(compareBy({ rank[it.id] ?: Int.MAX_VALUE }, { it.id }))
}

// 5.3 Mute presets
enum class MutePreset(val label: String) {
    ONE_HOUR("1 hour"),
    EIGHT_HOURS("8 hours"),
    TOMORROW_MORNING("Until tomorrow morning"),
    FOREVER("Forever"),
    OFF("Unmute")
}

fun computeMuteUntilIso(
    preset: MutePreset,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
): String? = when (preset) {
    MutePreset.OFF -> null
    MutePreset.ONE_HOUR -> Instant.ofEpochMilli(nowMillis + 3_600_000L).toString()
    MutePreset.EIGHT_HOURS -> Instant.ofEpochMilli(nowMillis + 8L * 3_600_000L).toString()
    MutePreset.TOMORROW_MORNING -> {
        val nextDay = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zoneId)
            .toLocalDate()
            .plusDays(1)
            .atTime(8, 0)
            .atZone(zoneId)
        nextDay.toInstant().toString()
    }
    MutePreset.FOREVER -> "9999-12-31T23:59:59Z"
}

// 5.4 Archive toggle
fun toggleArchived(archivedIds: Set<String>, partnerId: String, archive: Boolean): Set<String> =
    if (archive) archivedIds + partnerId else archivedIds - partnerId

// 5.5 Disappearing timers (exact server values)
enum class DisappearingTimerOption(val seconds: Int?, val label: String) {
    OFF(null, "Off"),
    ONE_HOUR(3600, "1 hour"),
    ONE_DAY(86400, "1 day"),
    ONE_WEEK(604800, "1 week"),
    ONE_MONTH(2592000, "1 month")
}

// 5.7 Silent message helper
object SilentMessageHelper {
    fun shouldPlaySound(isSilent: Boolean, userSoundEnabled: Boolean): Boolean =
        !isSilent && userSoundEnabled
}

// 5.10 Edit label
fun formatEditedLabel(timeLabel: String, editedAt: String?): String =
    if (!editedAt.isNullOrBlank()) "$timeLabel · edited" else timeLabel

// 5.11 Forward plan (comment sent before forwarded message)
data class ForwardStep(val text: String, val isForwarded: Boolean, val forwardedFrom: String?)

fun buildForwardPlan(comment: String?, originalText: String, forwardedFrom: String): List<ForwardStep> {
    val steps = mutableListOf<ForwardStep>()
    val cleanComment = comment?.trim().orEmpty()
    if (cleanComment.isNotEmpty()) {
        steps.add(ForwardStep(text = cleanComment, isForwarded = false, forwardedFrom = null))
    }
    steps.add(ForwardStep(text = originalText, isForwarded = true, forwardedFrom = forwardedFrom))
    return steps
}

// 5.12 Reaction motion tokens
object ReactionMotionTokens {
    const val TAP_SCALE = 1.24f
    const val SETTLE_SCALE = 1.0f
    const val DURATION_MS = 180
}

// 5.13 Wallpaper per chat in extra_json
object ChatWallpaperExtraJson {
    const val KEY = "chat_wallpaper_by_chat"
    const val GLOBAL_KEY = "all"

    fun read(extraJson: JsonObject?, chatId: String): String? {
        val obj = extraJson?.get(KEY) as? JsonObject ?: return null
        return obj[chatId]?.jsonPrimitive?.contentOrNull
            ?: obj[GLOBAL_KEY]?.jsonPrimitive?.contentOrNull
    }

    fun write(existing: JsonObject?, chatId: String, wallpaperId: String): JsonObject {
        val currentMap = (existing?.get(KEY) as? JsonObject)?.toMutableMap() ?: mutableMapOf()
        currentMap[chatId] = JsonPrimitive(wallpaperId)
        val root = existing?.toMutableMap() ?: mutableMapOf()
        root[KEY] = JsonObject(currentMap)
        return JsonObject(root)
    }
}

// 5.15 Sticker sets add/remove/reorder in extra_json
object StickerSetsExtraJson {
    const val KEY = "sticker_sets"

    fun read(extraJson: JsonObject?): List<String> =
        extraJson?.get(KEY)?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()

    fun add(existing: JsonObject?, setId: String): JsonObject {
        val next = (read(existing) + setId).distinct()
        return writeList(existing, next)
    }

    fun remove(existing: JsonObject?, setId: String): JsonObject =
        writeList(existing, read(existing).filterNot { it == setId })

    fun reorder(existing: JsonObject?, orderedIds: List<String>): JsonObject =
        writeList(existing, orderedIds.distinct())

    private fun writeList(existing: JsonObject?, list: List<String>): JsonObject {
        val root = existing?.toMutableMap() ?: mutableMapOf()
        root[KEY] = JsonArray(list.map { JsonPrimitive(it) })
        return JsonObject(root)
    }
}

// 5.16 Status line validator (<= 60 chars)
fun validateStatusLine(raw: String): String = PresenceRules.sanitizeCustomText(raw)

// 5.18 In-chat search with date range
fun searchMessagesInRange(
    messages: List<ChatMessage>,
    query: String,
    fromMillis: Long? = null,
    toMillis: Long? = null
): List<ChatMessage> {
    val q = query.trim()
    return messages.filter { msg ->
        val matchesText = q.isEmpty() || msg.text.contains(q, ignoreCase = true)
        val matchesFrom = fromMillis == null || msg.timestampMillis >= fromMillis
        val matchesTo = toMillis == null || msg.timestampMillis <= toMillis
        matchesText && matchesFrom && matchesTo
    }
}

// 5.19 Gallery per chat
enum class ChatGalleryCategory { PHOTOS, VIDEOS, FILES, LINKS, MUSIC }

fun filterChatGallery(messages: List<ChatMessage>, category: ChatGalleryCategory): List<ChatMessage> =
    when (category) {
        ChatGalleryCategory.PHOTOS -> messages.filter { it.mediaUrl?.let { u -> u.endsWith(".jpg", true) || u.endsWith(".jpeg", true) || u.endsWith(".png", true) || u.endsWith(".webp", true) } == true }
        ChatGalleryCategory.VIDEOS -> messages.filter { it.mediaUrl?.endsWith(".mp4", true) == true }
        ChatGalleryCategory.FILES -> messages.filter { !it.mediaUrl.isNullOrBlank() && !it.isMusic && !it.isAudio }
        ChatGalleryCategory.LINKS -> messages.filter { it.text.contains("https://", ignoreCase = true) }
        ChatGalleryCategory.MUSIC -> messages.filter { it.isMusic || it.isAudio }
    }

// 5.20 Voice playback speed
val VOICE_SPEED_OPTIONS = listOf(1.0f, 1.5f, 2.0f)

fun applyVoiceSpeed(player: Player, speed: Float) {
    player.playbackParameters = PlaybackParameters(speed.coerceIn(0.5f, 2f))
}

// 5.21 Link preview safety
const val LINK_PREVIEW_TIMEOUT_MS = 4_000L
const val LINK_PREVIEW_MAX_BYTES = 1024 * 1024

fun isPublicHost(host: String): Boolean {
    val lower = host.lowercase(Locale.ROOT)
    if (lower.isBlank() || lower == "localhost" || lower.endsWith(".local")) return false
    val ip = runCatching { InetAddress.getByName(lower) }.getOrNull() ?: return false
    return !(ip.isLoopbackAddress || ip.isSiteLocalAddress || ip.isLinkLocalAddress || ip.isAnyLocalAddress)
}

fun isAllowedPreviewUrl(url: String): Boolean {
    val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host ?: return false
    return isPublicHost(host)
}

// 5.22-5.28 Media download policy, storage, data saver, night schedule, RTL, skin tone
enum class KeepMediaDuration(val days: Int?, val label: String) {
    DAYS_30(30, "30 days"),
    DAYS_90(90, "90 days"),
    FOREVER(null, "Forever")
}

data class MediaDownloadPolicy(
    val wifiAutoDownload: Boolean = true,
    val mobileAutoDownload: Boolean = false,
    val roamingAutoDownload: Boolean = false,
    val dataSaverForCalls: Boolean = false,
    val keepMedia: KeepMediaDuration = KeepMediaDuration.DAYS_90
) {
    fun shouldAutoDownload(isWifi: Boolean, isRoaming: Boolean): Boolean = when {
        isWifi -> wifiAutoDownload
        isRoaming -> roamingAutoDownload && !dataSaverForCalls
        else -> mobileAutoDownload && !dataSaverForCalls
    }
}

fun estimateChatStorageBytes(messages: List<ChatMessage>): Long =
    messages.sumOf { msg ->
        val textBytes = msg.text.toByteArray(Charsets.UTF_8).size.toLong()
        val mediaEstimate = if (!msg.mediaUrl.isNullOrBlank()) 240L * 1024L else 0L
        textBytes + mediaEstimate
    }

data class NightThemeSchedule(
    val enabled: Boolean = false,
    val followSunset: Boolean = false,
    val startHour: Int = 20,
    val endHour: Int = 6
) {
    fun isDarkAt(hour: Int, isAfterSunset: Boolean = false): Boolean {
        if (!enabled) return false
        if (followSunset) return isAfterSunset
        val h = hour.coerceIn(0, 23)
        return if (startHour <= endHour) h in startHour until endHour
        else h >= startHour || h < endHour
    }
}

fun isRtlLocale(languageTag: String): Boolean {
    val lang = languageTag.lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')
    return lang in setOf("ar", "he", "iw", "fa", "ur", "yi")
}

enum class EmojiSkinTone(val modifier: String, val label: String) {
    DEFAULT("", "Default"),
    LIGHT("\uD83C\uDFFB", "Light"),
    MEDIUM_LIGHT("\uD83C\uDFFC", "Medium-Light"),
    MEDIUM("\uD83C\uDFFD", "Medium"),
    MEDIUM_DARK("\uD83C\uDFFE", "Medium-Dark"),
    DARK("\uD83C\uDFFF", "Dark")
}

// 5.29 Contact card payload
@Serializable
data class ContactCardPayload(
    val name: String,
    val username: String,
    val userId: String? = null
) {
    fun toJson(): String = Json.encodeToString(this)

    companion object {
        private val codec = Json { ignoreUnknownKeys = true }
        fun fromJson(raw: String): ContactCardPayload? =
            runCatching { codec.decodeFromString<ContactCardPayload>(raw) }.getOrNull()
    }
}

// 5.31 Room poll validator
object RoomPollValidator {
    const val MIN_OPTIONS = 2
    const val MAX_OPTIONS = 6
    const val MAX_DURATION_MS = 7L * 24L * 60L * 60L * 1000L

    fun validate(question: String, options: List<String>, closesAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String? {
        if (question.trim().isEmpty()) return "Enter a poll question."
        val cleanOpts = options.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanOpts.size !in MIN_OPTIONS..MAX_OPTIONS) return "Add between 2 and 6 options."
        if (closesAtMillis != null && (closesAtMillis <= nowMillis || closesAtMillis - nowMillis > MAX_DURATION_MS)) {
            return "Poll end time must be within 7 days."
        }
        return null
    }
}

// 5.32 Shared queue ownership rule
fun canRemoveQueueItem(currentUserId: String, addedByUserId: String): Boolean =
    currentUserId.isNotBlank() && currentUserId == addedByUserId

// 5.35 Keep-on-device honesty rule
object KeepOnDeviceRule {
    const val IS_END_TO_END_ENCRYPTED = false
    const val DESCRIPTION = "Messages pass through the server to be delivered, then expire from the server after delivery. This is not end-to-end encryption."
}

// 5.36-5.37 Privacy rule enums
enum class AvatarVisibility(val storedValue: String) {
    EVERYONE("everyone"),
    FRIENDS("friends")
}

enum class CallPermission(val storedValue: String) {
    EVERYONE("everyone"),
    FRIENDS("friends"),
    NOBODY("nobody")
}

fun parseLastSeenVisibility(raw: String?): PresenceVisibility =
    PresenceVisibility.fromStored(raw)
