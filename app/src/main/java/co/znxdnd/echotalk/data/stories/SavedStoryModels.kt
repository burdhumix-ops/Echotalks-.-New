package co.znxdnd.echotalk.data.stories

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed interface SavedStoryResult<out T> {
    data class Success<T>(val data: T, val message: String = "") : SavedStoryResult<T>
    data class Failure(val message: String) : SavedStoryResult<Nothing>
}

@Serializable
data class SavedStoryRow(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("owner_id") val ownerId: String = "",
    @SerialName("source_story_id") val sourceStoryId: String? = null,
    @SerialName("drive_file_id") val driveFileId: String = "",
    @SerialName("media_type") val mediaType: String = "image",
    val quality: String = "original",
    val visibility: String = "friends",
    val width: Int = 0,
    val height: Int = 0,
    @SerialName("duration_ms") val durationMs: Int? = null,
    val caption: String? = null,
    @SerialName("size_bytes") val sizeBytes: Long? = null,
    @SerialName("created_at") val createdAt: String? = null
) {
    val posterId: String
        get() = userId.ifBlank { ownerId }

    val storyVisibility: StoryVisibility
        get() = StoryRules.visibilityFrom(visibility)

    val storyQuality: StoryQuality
        get() = StoryRules.qualityFrom(quality)
}
