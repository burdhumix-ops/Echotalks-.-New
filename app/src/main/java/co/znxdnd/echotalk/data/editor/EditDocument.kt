package co.znxdnd.echotalk.data.editor

import kotlinx.serialization.Serializable

@Serializable
enum class EditorMediaKind {
    PHOTO,
    VIDEO,
    AUDIO
}

@Serializable
enum class EditorAspectRatio(val id: String, val label: String, val ratio: Float?) {
    ORIGINAL("original", "Original", null),
    VERTICAL_9_16("9_16", "9:16", 9f / 16f),
    PORTRAIT_4_5("4_5", "4:5", 4f / 5f),
    SQUARE_1_1("1_1", "1:1", 1f),
    LANDSCAPE_16_9("16_9", "16:9", 16f / 9f);

    companion object {
        fun fromId(id: String?): EditorAspectRatio =
            entries.firstOrNull { it.id == id } ?: ORIGINAL
    }
}

@Serializable
enum class EditorTextAlign(val id: String, val label: String) {
    LEFT("left", "Left"),
    CENTER("center", "Center"),
    RIGHT("right", "Right")
}

@Serializable
enum class EditorTextFontStyle(val id: String, val label: String) {
    CLASSIC("classic", "Classic"),
    MODERN("modern", "Modern"),
    BOLD_POP("bold_pop", "Bold"),
    MONO("mono", "Mono")
}

@Serializable
data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val isFull: Boolean
        get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f
}

@Serializable
data class ColorAdjustmentsDoc(
    val brightness: Int = 0,   // -100..100
    val contrast: Int = 0,     // -100..100
    val saturation: Int = 0,   // -100..100
    val warmth: Int = 0        // -100..100
) {
    val isIdentity: Boolean
        get() = brightness == 0 && contrast == 0 && saturation == 0 && warmth == 0
}

@Serializable
data class TimelineSegment(
    val id: String,
    val sourceStartMs: Long,
    val sourceEndMs: Long
) {
    val durationMs: Long get() = (sourceEndMs - sourceStartMs).coerceAtLeast(0L)
}

@Serializable
data class TextLayer(
    val id: String,
    val text: String,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val colorArgb: Long = 0xFFFFFFFFL,
    val backgroundArgb: Long = 0x99000000L,
    val fontStyle: EditorTextFontStyle = EditorTextFontStyle.MODERN,
    val align: EditorTextAlign = EditorTextAlign.CENTER,
    val sizeSp: Float = 24f,
    val startMs: Long = 0L,
    val endMs: Long = Long.MAX_VALUE
)

@Serializable
data class StickerLayer(
    val id: String,
    val stickerRef: String,
    val label: String = "",
    val isEmoji: Boolean = false,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val startMs: Long = 0L,
    val endMs: Long = Long.MAX_VALUE
)

@Serializable
data class DrawPoint(
    val x: Float,
    val y: Float
)

@Serializable
data class DrawStroke(
    val id: String,
    val points: List<DrawPoint>,
    val colorArgb: Long = 0xFFFFFFFFL,
    val widthPx: Float = 8f,
    val isEraser: Boolean = false
)

@Serializable
data class MusicClipDoc(
    val trackId: String,
    val title: String,
    val artist: String = "",
    val uriOrUrl: String,
    val startOffsetMs: Long = 0L,
    val volume: Int = 70 // 0..200
)

@Serializable
data class VoiceOverClipDoc(
    val id: String,
    val filePath: String,
    val timelineStartMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Int = 100 // 0..200
)

@Serializable
data class CaptionCue(
    val id: String,
    val text: String,
    val startMs: Long,
    val endMs: Long
)

@Serializable
data class ExportPreset(
    val id: String,
    val name: String,
    val maxShortSide: Int?,       // null keeps original
    val videoBitrateBps: Int?,   // null keeps original
    val photoMaxLongSide: Int?,  // null keeps original
    val photoJpegQuality: Int?,  // null keeps original (still re-encoded cleanly if edited)
    val isBuiltIn: Boolean = false
)

@Serializable
data class FilterRecipe(
    val id: String,
    val name: String,
    val filterId: String,
    val filterIntensity: Int,
    val adjustments: ColorAdjustmentsDoc
)

@Serializable
data class ExportVersionRecord(
    val id: String,
    val createdAtMs: Long,
    val presetId: String,
    val presetName: String,
    val outputPath: String,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L
)

/**
 * Non-destructive edit document for photo, video, and audio editing.
 * Never modifies the original source media.
 */
@Serializable
data class EditDocument(
    val id: String,
    val sourceId: String,
    val sourceUri: String,
    val mediaKind: EditorMediaKind,
    val sourceDurationMs: Long = 0L,
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val sourceSizeBytes: Long = 0L,
    val targetPurpose: String = "post", // "story", "post", "chat", "profile"
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val segments: List<TimelineSegment> = emptyList(),
    val speed: Float = 1.0f, // 0.25..4.0
    val videoVolume: Int = 100, // 0..200
    val filterId: String = "original",
    val filterIntensity: Int = 100, // 0..100
    val adjustments: ColorAdjustmentsDoc = ColorAdjustmentsDoc(),
    val cropRect: NormalizedCropRect = NormalizedCropRect(),
    val aspectRatioId: String = EditorAspectRatio.ORIGINAL.id,
    val rotationDeg: Int = 0, // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val textLayers: List<TextLayer> = emptyList(),
    val stickerLayers: List<StickerLayer> = emptyList(),
    val drawingStrokes: List<DrawStroke> = emptyList(),
    val coverFrameTimeMs: Long = 0L,
    val musicClip: MusicClipDoc? = null,
    val voiceOverClips: List<VoiceOverClipDoc> = emptyList(),
    val captions: List<CaptionCue> = emptyList(),
    val exportPresetId: String = "story_original",
    val stripLocation: Boolean = true,
    val updatedAtMs: Long = 0L
) {
    val effectiveEndMs: Long
        get() = if (trimEndMs > trimStartMs) trimEndMs else sourceDurationMs

    val trimmedDurationMs: Long
        get() = if (segments.isNotEmpty()) {
            segments.sumOf { it.durationMs }
        } else {
            (effectiveEndMs - trimStartMs).coerceAtLeast(0L)
        }

    val playbackDurationMs: Long
        get() = if (speed > 0f) (trimmedDurationMs / speed).toLong().coerceAtLeast(0L) else trimmedDurationMs

    val hasAnyEdits: Boolean
        get() = trimStartMs > 0L ||
            (sourceDurationMs > 0L && effectiveEndMs < sourceDurationMs) ||
            segments.size > 1 ||
            speed != 1.0f ||
            videoVolume != 100 ||
            filterId != "original" ||
            !adjustments.isIdentity ||
            !cropRect.isFull ||
            aspectRatioId != EditorAspectRatio.ORIGINAL.id ||
            rotationDeg != 0 ||
            flipHorizontal ||
            flipVertical ||
            textLayers.isNotEmpty() ||
            stickerLayers.isNotEmpty() ||
            drawingStrokes.isNotEmpty() ||
            musicClip != null ||
            voiceOverClips.isNotEmpty() ||
            captions.isNotEmpty()
}
