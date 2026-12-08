package co.znxdnd.echotalk.data.model

import kotlinx.serialization.Serializable

@Serializable
data class MusicTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSeconds: Int = 180,
    val previewAudioUrl: String? = null,
    val sourcePlatform: String = "YouTube Music"
)
