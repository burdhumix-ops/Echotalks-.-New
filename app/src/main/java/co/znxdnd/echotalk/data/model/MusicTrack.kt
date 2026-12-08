package co.znxdnd.echotalk.data.model

import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class MusicTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSeconds: Int = 180,
    val previewAudioUrl: String? = null,
    val sourcePlatform: String = "YouTube Music",
    val album: String? = null
) {
    fun formattedDuration(): String = MusicTrackCodec.formatSeconds(durationSeconds)

    fun youtubeWatchUrl(): String = "https://www.youtube.com/watch?v=$videoId"

    fun youtubeMusicUrl(): String = "https://music.youtube.com/watch?v=$videoId"
}

/**
 * Deterministic serializer codec for embedding MusicTrack payloads into existing
 * ChatMessage / DirectMessageDto / RoomMessageDto / LocalChatMessageEntity fields
 * without violating Postgres message_type constraints or bumping the Room schema.
 */
object MusicTrackCodec {
    const val PREFIX = "ytmusic:v1:"

    private val codecJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun encode(track: MusicTrack): String {
        return PREFIX + codecJson.encodeToString(MusicTrack.serializer(), track)
    }

    fun decode(raw: String?): MusicTrack? {
        if (raw.isNullOrBlank() || !raw.startsWith(PREFIX)) return null
        val jsonPart = raw.removePrefix(PREFIX).trim()
        if (jsonPart.isBlank()) return null
        return runCatching {
            val parsed = codecJson.decodeFromString(MusicTrack.serializer(), jsonPart)
            if (parsed.videoId.isBlank() || parsed.title.isBlank()) null else parsed
        }.getOrNull()
    }

    fun toTransportText(track: MusicTrack): String {
        val cleanArtist = track.artist.ifBlank { "YouTube Music" }
        return "${track.title} — $cleanArtist"
    }

    fun formatSeconds(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun parseDurationSeconds(text: String?): Int {
        if (text.isNullOrBlank()) return 180
        val parts = text.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]).coerceAtLeast(1)
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]).coerceAtLeast(1)
            else -> 180
        }
    }
}
