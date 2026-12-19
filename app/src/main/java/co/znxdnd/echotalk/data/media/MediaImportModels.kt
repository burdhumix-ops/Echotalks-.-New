package co.znxdnd.echotalk.data.media

import android.net.Uri
import co.znxdnd.echotalk.data.stories.StoryQuality
import java.io.File
import java.util.Locale

enum class MediaKind {
    IMAGE,
    VIDEO
}

enum class MediaStagingPresentation {
    HIDDEN,
    SHEET,
    INLINE_STRIP,
    FULLSCREEN_STUDIO
}

sealed interface MediaPrepStatus {
    data object Queued : MediaPrepStatus
    data class Preparing(
        val progress: Float = 0.25f,
        val stageLabel: String = "Optimizing..."
    ) : MediaPrepStatus

    data class Ready(
        val preparedFile: File,
        val thumbnailFile: File? = null,
        val mimeType: String,
        val width: Int,
        val height: Int,
        val durationMs: Long = 0L,
        val sizeBytes: Long = 0L,
        val originalSizeBytes: Long = 0L,
        val note: String = ""
    ) : MediaPrepStatus

    data class Failed(
        val message: String,
        val recoverable: Boolean = true
    ) : MediaPrepStatus
}

data class StagedMediaItem(
    val id: String,
    val sourceUri: Uri,
    val editedUri: Uri? = null,
    val kind: MediaKind,
    val hasLocationMetadata: Boolean = false,
    val stripLocation: Boolean = true,
    val isViewOnce: Boolean = false,
    val quality: StoryQuality = StoryQuality.HD,
    val caption: String = "",
    val previewThumbnailFile: File? = null,
    val durationMs: Long = 0L,
    val status: MediaPrepStatus = MediaPrepStatus.Queued
) {
    val activeUri: Uri get() = editedUri ?: sourceUri
    val isReady: Boolean get() = status is MediaPrepStatus.Ready
    val isPreparing: Boolean get() = status is MediaPrepStatus.Queued || status is MediaPrepStatus.Preparing
    val isFailed: Boolean get() = status is MediaPrepStatus.Failed
}

data class MediaImportConfig(
    val maxItems: Int = 10,
    val allowVideo: Boolean = true,
    val allowViewOnce: Boolean = true,
    val allowQualitySelection: Boolean = false,
    val allowInlineStripMinimize: Boolean = true,
    val maxVideoDurationMs: Long = 90_000L,
    val maxPhotoBytes: Long = 50L * 1024L * 1024L,
    val defaultQuality: StoryQuality = StoryQuality.HD
)

data class MediaStagingUiState(
    val items: List<StagedMediaItem> = emptyList(),
    val activeIndex: Int = 0,
    val presentation: MediaStagingPresentation = MediaStagingPresentation.HIDDEN,
    val batchCaption: String = "",
    val isSendingBatch: Boolean = false,
    val batchProgress: Float = 0f,
    val sendError: String? = null
) {
    val activeItem: StagedMediaItem? get() = items.getOrNull(activeIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    val readyCount: Int get() = items.count { it.isReady }
    val preparingCount: Int get() = items.count { it.isPreparing }
    val hasAnyItems: Boolean get() = items.isNotEmpty()
    val allReady: Boolean get() = items.isNotEmpty() && items.all { it.isReady }
    val anyViewOnce: Boolean get() = items.any { it.isViewOnce }

    val totalOriginalBytes: Long
        get() = items.sumOf { (it.status as? MediaPrepStatus.Ready)?.originalSizeBytes ?: 0L }

    val totalPreparedBytes: Long
        get() = items.sumOf { (it.status as? MediaPrepStatus.Ready)?.sizeBytes ?: 0L }
}

object MediaImportFormatting {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSec = ((durationMs + 500L) / 1000L).coerceAtLeast(1L)
        return "%d:%02d".format(totalSec / 60L, totalSec % 60L)
    }

    fun isVideoReference(mediaUrl: String?): Boolean {
        if (mediaUrl.isNullOrBlank()) return false
        val lower = mediaUrl.lowercase(Locale.US)
        val clean = lower.substringBefore('?').substringBefore('#')
        return clean.endsWith(".mp4") ||
            clean.endsWith(".mov") ||
            clean.endsWith(".webm") ||
            clean.endsWith(".m4v") ||
            clean.endsWith(".3gp") ||
            lower.contains("chat_video_") ||
            lower.contains("#echovid")
    }

    fun computeRemainingPickerLimit(currentCount: Int, maxCount: Int): Int {
        return (maxCount - currentCount).coerceAtLeast(1)
    }
}
