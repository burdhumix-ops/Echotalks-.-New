package co.znxdnd.echotalk.data.model

import java.util.Locale
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val MUSIC_MESSAGE_TYPE = "music"
const val MUSIC_SHARE_NOTIFICATION_TEXT = "Shared a song with you"

/**
 * Structured payload sent in the server column `music_data` for messages with
 * `message_type = "music"`. Contains only public metadata and a track reference;
 * never carries stream URLs or local file paths.
 */
@Serializable
data class MusicDataDto(
    val title: String,
    val artist: String,
    val artwork: String = "",
    val source: String = MUSIC_SOURCE_ONLINE,
    @SerialName("track_ref") val trackRef: String,
    @SerialName("duration_ms") val durationMs: Long = 0L,
    @SerialName("offline_allowed") val offlineAllowed: Boolean = false
) {
    fun normalizedSource(): String {
        val clean = source.trim().lowercase(Locale.US)
        return when (clean) {
            MUSIC_SOURCE_LICENSED, "catalog" -> MUSIC_SOURCE_LICENSED
            MUSIC_SOURCE_UPLOAD, "uploaded", "file" -> MUSIC_SOURCE_UPLOAD
            else -> MUSIC_SOURCE_ONLINE
        }
    }

    fun toMusicTrack(): MusicTrack? {
        val cleanRef = trackRef.trim()
        val cleanTitle = title.trim()
        if (cleanRef.isEmpty() || cleanTitle.isEmpty()) return null
        val platform = when (normalizedSource()) {
            MUSIC_SOURCE_LICENSED -> "EchoTalk Licensed"
            MUSIC_SOURCE_UPLOAD -> "Shared Upload"
            else -> "Online Stream"
        }
        val seconds = if (durationMs > 0L) (durationMs / 1000L).toInt().coerceAtLeast(1) else 180
        return MusicTrack(
            videoId = cleanRef,
            title = cleanTitle,
            artist = artist.trim().ifBlank { "Unknown Artist" },
            thumbnailUrl = artwork.trim().takeUnless { isLocalFilePath(it) }.orEmpty(),
            durationSeconds = seconds,
            previewAudioUrl = null,
            sourcePlatform = platform
        )
    }

    companion object {
        const val MUSIC_SOURCE_LICENSED = "licensed"
        const val MUSIC_SOURCE_UPLOAD = "upload"
        const val MUSIC_SOURCE_ONLINE = "online"
    }
}

private fun isLocalFilePath(value: String): Boolean {
    val trimmed = value.trim().lowercase(Locale.US)
    return trimmed.startsWith("file://") ||
        trimmed.startsWith("content://") ||
        trimmed.startsWith("/data/") ||
        trimmed.startsWith("/storage/") ||
        trimmed.startsWith("/sdcard/")
}

/**
 * Converts a domain [MusicTrack] into the minimal 7-field [MusicDataDto].
 * Deliberately strips stream URLs and local file paths.
 */
fun MusicTrack.toMusicDataDto(): MusicDataDto {
    val sourceValue = when (sourceType) {
        MusicSourceType.LICENSED -> MusicDataDto.MUSIC_SOURCE_LICENSED
        MusicSourceType.UPLOADED -> MusicDataDto.MUSIC_SOURCE_UPLOAD
        MusicSourceType.YOUTUBE -> MusicDataDto.MUSIC_SOURCE_ONLINE
    }
    val safeArtwork = thumbnailUrl.trim().takeUnless { isLocalFilePath(it) }.orEmpty()
    return MusicDataDto(
        title = title.trim(),
        artist = artist.trim().ifBlank { "Unknown Artist" },
        artwork = safeArtwork,
        source = sourceValue,
        trackRef = videoId.trim(),
        durationMs = durationSeconds.coerceAtLeast(0) * 1000L,
        offlineAllowed = supportsOfflineCache
    )
}

/**
 * Builds the notification preview string for a message without leaking track titles.
 */
fun resolveMessageNotificationPreview(
    isMusic: Boolean,
    isViewOnce: Boolean,
    text: String
): String = when {
    isViewOnce -> "Sent a view-once photo"
    isMusic -> MUSIC_SHARE_NOTIFICATION_TEXT
    else -> text.take(120)
}

/**
 * Detects music tracks from new `music_data` payloads or legacy stored formats
 * without mutating stored messages.
 */
fun resolveMusicTrack(
    messageType: String,
    musicData: MusicDataDto?,
    stickerPackId: String?,
    content: String?
): MusicTrack? {
    if (messageType.equals(MUSIC_MESSAGE_TYPE, ignoreCase = true) && musicData != null) {
        musicData.toMusicTrack()?.let { return it }
    }
    musicData?.toMusicTrack()?.let { return it }
    return detectLegacyMusicTrack(
        text = content,
        stickerPackId = stickerPackId,
        audioDuration = null
    )
}

/**
 * Non-mutating detector for pre-redesign music messages stored as codec strings
 * or prefixed transport text.
 */
fun detectLegacyMusicTrack(
    text: String?,
    stickerPackId: String?,
    audioDuration: String? = null
): MusicTrack? {
    MusicTrackCodec.decode(stickerPackId)?.let { return it }
    MusicTrackCodec.decode(text)?.let { return it }

    val trimmed = text?.trim().orEmpty()
    if (trimmed.isEmpty()) return null

    // Legacy explicit prefix: "Shared a song: Title — Artist" or "Shared a song: Title"
    val prefixes = listOf("Shared a song:", "Shared track:", "Now playing:")
    val matchedPrefix = prefixes.firstOrNull { trimmed.startsWith(it, ignoreCase = true) }
    if (matchedPrefix != null) {
        val body = trimmed.substring(matchedPrefix.length).trim()
        if (body.isNotEmpty()) {
            val parts = body.split("—", " - ", limit = 2).map { it.trim() }
            val title = parts.getOrNull(0).orEmpty().ifBlank { body }
            val artist = parts.getOrNull(1).orEmpty().ifBlank { "Shared Track" }
            val stableRef = "legacy-" + Integer.toHexString((title + "|" + artist).hashCode())
            return MusicTrack(
                videoId = stableRef,
                title = title,
                artist = artist,
                thumbnailUrl = "",
                durationSeconds = MusicTrackCodec.parseDurationSeconds(audioDuration),
                previewAudioUrl = null,
                sourcePlatform = "Online Stream"
            )
        }
    }
    return null
}

/**
 * Neutralizes legacy source labels when displaying music messages.
 */
fun MusicTrack.sourcePillLabel(): String = when (sourceType) {
    MusicSourceType.LICENSED -> "Licensed"
    MusicSourceType.UPLOADED -> "Shared file"
    MusicSourceType.YOUTUBE -> "Online only"
}
