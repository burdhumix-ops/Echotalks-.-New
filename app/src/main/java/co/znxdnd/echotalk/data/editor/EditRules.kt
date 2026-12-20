package co.znxdnd.echotalk.data.editor

import co.znxdnd.echotalk.data.stories.StoryQuality
import co.znxdnd.echotalk.data.stories.StoryRules

/**
 * Pure Kotlin validation, limits, clamping, and export-privacy rules for the editor.
 * Zero Android imports so all unit tests run directly on the JVM.
 */
object EditRules {
    const val MIN_SPEED = 0.25f
    const val MAX_SPEED = 4.0f
    const val MIN_VOLUME = 0
    const val MAX_VOLUME = 200
    const val MIN_FILTER_INTENSITY = 0
    const val MAX_FILTER_INTENSITY = 100
    const val MIN_ADJUSTMENT = -100
    const val MAX_ADJUSTMENT = 100
    const val MIN_TRIM_DURATION_MS = 250L
    const val MAX_STORY_VIDEO_MS = StoryRules.MAX_VIDEO_MS // 90_000L
    const val DEFAULT_POSTED_VIDEO_LIMIT_MS = 10L * 60L * 1000L // 10 minutes
    const val MAX_AUDIO_DURATION_MS = 10L * 60L * 1000L
    const val MAX_CUSTOM_PRESETS = 5
    const val MAX_VERSIONS_PER_DRAFT = 5
    const val DRAFT_UNDO_WINDOW_MS = 5_000L

    val VALID_ROTATIONS = setOf(0, 90, 180, 270)
    val SPEED_PRESETS = listOf(0.5f, 1.0f, 1.5f, 2.0f)

    val BUILT_IN_EXPORT_PRESETS: List<ExportPreset> = listOf(
        ExportPreset(
            id = "story_original",
            name = "Original",
            maxShortSide = StoryRules.videoMaxShortSide(StoryQuality.ORIGINAL),
            videoBitrateBps = StoryRules.videoMaxBitrate(StoryQuality.ORIGINAL),
            photoMaxLongSide = StoryRules.photoMaxLongSide(StoryQuality.ORIGINAL),
            photoJpegQuality = StoryRules.photoJpegQuality(StoryQuality.ORIGINAL),
            isBuiltIn = true
        ),
        ExportPreset(
            id = "story_hd",
            name = "HD (1080p)",
            maxShortSide = StoryRules.videoMaxShortSide(StoryQuality.HD),
            videoBitrateBps = StoryRules.videoMaxBitrate(StoryQuality.HD),
            photoMaxLongSide = StoryRules.photoMaxLongSide(StoryQuality.HD),
            photoJpegQuality = StoryRules.photoJpegQuality(StoryQuality.HD),
            isBuiltIn = true
        ),
        ExportPreset(
            id = "story_sd",
            name = "SD (720p)",
            maxShortSide = StoryRules.videoMaxShortSide(StoryQuality.SD),
            videoBitrateBps = StoryRules.videoMaxBitrate(StoryQuality.SD),
            photoMaxLongSide = StoryRules.photoMaxLongSide(StoryQuality.SD),
            photoJpegQuality = StoryRules.photoJpegQuality(StoryQuality.SD),
            isBuiltIn = true
        ),
        ExportPreset(
            id = "post_balanced",
            name = "Balanced Post",
            maxShortSide = 1080,
            videoBitrateBps = 6_000_000,
            photoMaxLongSide = 2048,
            photoJpegQuality = 88,
            isBuiltIn = true
        ),
        ExportPreset(
            id = "chat_compact",
            name = "Compact Chat",
            maxShortSide = 720,
            videoBitrateBps = 2_200_000,
            photoMaxLongSide = 1600,
            photoJpegQuality = 82,
            isBuiltIn = true
        )
    )

    data class ValidationResult(
        val isValid: Boolean,
        val errors: List<String> = emptyList()
    )

    fun maxDurationMsFor(purpose: String, mediaKind: EditorMediaKind): Long = when {
        mediaKind == EditorMediaKind.PHOTO -> 0L
        purpose.equals("story", ignoreCase = true) -> MAX_STORY_VIDEO_MS
        mediaKind == EditorMediaKind.AUDIO -> MAX_AUDIO_DURATION_MS
        else -> DEFAULT_POSTED_VIDEO_LIMIT_MS
    }

    fun validate(doc: EditDocument): ValidationResult {
        val errors = mutableListOf<String>()

        if (doc.speed < MIN_SPEED || doc.speed > MAX_SPEED || doc.speed.isNaN()) {
            errors.add("Speed must be between ${MIN_SPEED}x and ${MAX_SPEED}x.")
        }
        if (doc.videoVolume !in MIN_VOLUME..MAX_VOLUME) {
            errors.add("Volume must be between $MIN_VOLUME% and $MAX_VOLUME%.")
        }
        if (doc.filterIntensity !in MIN_FILTER_INTENSITY..MAX_FILTER_INTENSITY) {
            errors.add("Filter intensity must be between $MIN_FILTER_INTENSITY and $MAX_FILTER_INTENSITY.")
        }
        val adj = doc.adjustments
        if (adj.brightness !in MIN_ADJUSTMENT..MAX_ADJUSTMENT ||
            adj.contrast !in MIN_ADJUSTMENT..MAX_ADJUSTMENT ||
            adj.saturation !in MIN_ADJUSTMENT..MAX_ADJUSTMENT ||
            adj.warmth !in MIN_ADJUSTMENT..MAX_ADJUSTMENT
        ) {
            errors.add("Adjustments must be between $MIN_ADJUSTMENT and $MAX_ADJUSTMENT.")
        }
        if (doc.rotationDeg !in VALID_ROTATIONS) {
            errors.add("Rotation must be 0, 90, 180, or 270 degrees.")
        }
        val crop = doc.cropRect
        if (crop.left < 0f || crop.top < 0f || crop.right > 1f || crop.bottom > 1f ||
            crop.left >= crop.right || crop.top >= crop.bottom
        ) {
            errors.add("Crop region is out of bounds.")
        }
        if (doc.musicClip != null && doc.musicClip.volume !in MIN_VOLUME..MAX_VOLUME) {
            errors.add("Music volume must be between $MIN_VOLUME% and $MAX_VOLUME%.")
        }
        if (doc.voiceOverClips.any { it.volume !in MIN_VOLUME..MAX_VOLUME }) {
            errors.add("Voice-over volume must be between $MIN_VOLUME% and $MAX_VOLUME%.")
        }
        if (doc.mediaKind != EditorMediaKind.PHOTO && doc.sourceDurationMs > 0L) {
            if (doc.trimStartMs < 0L || doc.effectiveEndMs > doc.sourceDurationMs) {
                errors.add("Trim range must stay inside the clip.")
            }
            if (doc.trimmedDurationMs < MIN_TRIM_DURATION_MS) {
                errors.add("Keep at least 0.25 seconds.")
            }
            val limit = maxDurationMsFor(doc.targetPurpose, doc.mediaKind)
            if (limit > 0L && doc.playbackDurationMs > limit) {
                val secs = limit / 1000L
                errors.add("Too long for this spot (max ${secs}s).")
            }
        }
        if (doc.captions.any { it.startMs < 0L || it.endMs <= it.startMs }) {
            errors.add("Each caption end time must be after its start time.")
        }

        return ValidationResult(isValid = errors.isEmpty(), errors = errors)
    }

    fun clampSpeed(value: Float): Float =
        if (value.isNaN()) 1.0f else value.coerceIn(MIN_SPEED, MAX_SPEED)

    fun clampVolume(value: Int): Int = value.coerceIn(MIN_VOLUME, MAX_VOLUME)

    fun clampAdjustment(value: Int): Int = value.coerceIn(MIN_ADJUSTMENT, MAX_ADJUSTMENT)

    fun clampFilterIntensity(value: Int): Int = value.coerceIn(MIN_FILTER_INTENSITY, MAX_FILTER_INTENSITY)

    fun normalizeRotation(deg: Int): Int {
        val mod = ((deg % 360) + 360) % 360
        return when {
            mod < 45 || mod >= 315 -> 0
            mod < 135 -> 90
            mod < 225 -> 180
            else -> 270
        }
    }

    fun clampCropRect(rect: NormalizedCropRect): NormalizedCropRect {
        val l = rect.left.coerceIn(0f, 0.9f)
        val t = rect.top.coerceIn(0f, 0.9f)
        val r = rect.right.coerceIn(l + 0.05f, 1f)
        val b = rect.bottom.coerceIn(t + 0.05f, 1f)
        return NormalizedCropRect(l, t, r, b)
    }

    fun splitSegmentsAt(doc: EditDocument, splitMs: Long): EditDocument {
        if (doc.mediaKind == EditorMediaKind.PHOTO || doc.sourceDurationMs <= 0L) return doc
        val base = if (doc.segments.isNotEmpty()) doc.segments else {
            listOf(TimelineSegment(id = "seg_0", sourceStartMs = doc.trimStartMs, sourceEndMs = doc.effectiveEndMs))
        }
        val out = mutableListOf<TimelineSegment>()
        var didSplit = false
        for (seg in base) {
            if (!didSplit && splitMs > seg.sourceStartMs + MIN_TRIM_DURATION_MS &&
                splitMs < seg.sourceEndMs - MIN_TRIM_DURATION_MS
            ) {
                out.add(seg.copy(id = "${seg.id}_a", sourceEndMs = splitMs))
                out.add(seg.copy(id = "${seg.id}_b", sourceStartMs = splitMs))
                didSplit = true
            } else {
                out.add(seg)
            }
        }
        return if (didSplit) doc.copy(segments = out) else doc
    }

    fun deleteSegment(doc: EditDocument, segmentId: String): EditDocument {
        if (doc.segments.size <= 1) return doc
        val next = doc.segments.filterNot { it.id == segmentId }
        if (next.isEmpty() || next.size == doc.segments.size) return doc
        return doc.copy(
            segments = next,
            trimStartMs = next.minOf { it.sourceStartMs },
            trimEndMs = next.maxOf { it.sourceEndMs }
        )
    }

    /** Export privacy policy: always strip GPS/location and device identifying metadata. */
    val STRIPPED_EXIF_TAGS: List<String> = listOf(
        "GPSLatitude",
        "GPSLongitude",
        "GPSAltitude",
        "GPSLatitudeRef",
        "GPSLongitudeRef",
        "GPSAltitudeRef",
        "GPSDateStamp",
        "GPSTimeStamp",
        "GPSProcessingMethod",
        "GPSAreaInformation",
        "Make",
        "Model",
        "BodySerialNumber",
        "LensSerialNumber",
        "CameraOwnerName",
        "UserComment",
        "Software"
    )

    fun mustStripLocation(doc: EditDocument): Boolean = true

    fun canAddCustomPreset(existingCustomPresets: List<ExportPreset>): Boolean =
        existingCustomPresets.count { !it.isBuiltIn } < MAX_CUSTOM_PRESETS

    fun presetById(id: String, customPresets: List<ExportPreset>): ExportPreset =
        (BUILT_IN_EXPORT_PRESETS + customPresets).firstOrNull { it.id == id }
            ?: BUILT_IN_EXPORT_PRESETS.first()
}
