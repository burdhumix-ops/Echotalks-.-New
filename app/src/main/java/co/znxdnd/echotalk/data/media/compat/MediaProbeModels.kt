package co.znxdnd.echotalk.data.media.compat

/**
 * Plain, path-free reason codes returned by [MediaProbe] and upload verification.
 * Never embeds filenames, directories, user IDs, or URLs.
 */
enum class MediaReasonCode(val userMessage: String) {
    OK(""),
    UNSUPPORTED_FORMAT("This file format isn't supported. Try saving it as MP4, M4A, or JPG."),
    UNSUPPORTED_CODEC("This phone can't read this media format. Try saving it again as MP4."),
    CORRUPT_FILE("This file looks damaged and can't be opened. Try choosing another file."),
    DRM_PROTECTED("Protected files can't be edited or shared here."),
    NO_VIDEO_TRACK("No video track was found in this file."),
    NO_AUDIO_TRACK("No audio track was found in this file."),
    ZERO_DURATION("This clip has no playable length."),
    RESOLUTION_TOO_LARGE("This image or video is too large to open safely (max 8192 px)."),
    TOO_LARGE("This file is too large to upload."),
    TOO_LONG("This clip is too long for this spot."),
    UNKNOWN("We couldn't read this file. Try choosing another one.")
}

enum class ProbedMediaKind {
    VIDEO,
    AUDIO,
    IMAGE,
    UNKNOWN
}

data class ProbeResult(
    val ok: Boolean,
    val kind: ProbedMediaKind,
    val mimeType: String? = null,
    val videoCodecMime: String? = null,
    val audioCodecMime: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val rotationDeg: Int = 0,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val hasAlpha: Boolean = false,
    val isAnimatedGif: Boolean = false,
    val isDrmProtected: Boolean = false,
    val reasonCode: MediaReasonCode = MediaReasonCode.OK
) {
    val userMessage: String get() = reasonCode.userMessage
}

/**
 * Canonical allowlists for real detected container/codec MIME types.
 * Never used with filename extensions.
 */
object MediaFormatRules {
    const val MAX_DIMENSION_PX = 8192
    const val MAX_ANIMATED_GIF_BYTES = 8L * 1024L * 1024L
    const val MAX_AUDIO_BYTES = 100L * 1024L * 1024L
    const val MAX_VIDEO_BYTES = 400L * 1024L * 1024L
    const val MAX_IMAGE_BYTES = 50L * 1024L * 1024L
    const val TARGET_AUDIO_BITRATE_BPS = 128_000
    const val TARGET_AUDIO_CHANNELS = 2
    const val TARGET_AUDIO_SAMPLE_RATE = 44_100

    val SUPPORTED_VIDEO_CONTAINERS = setOf(
        "video/mp4",
        "video/3gpp",
        "video/3gpp2",
        "video/webm",
        "video/x-matroska"
    )

    val SUPPORTED_VIDEO_CODECS = setOf(
        "video/avc",       // H.264
        "video/hevc",      // H.265 / HEVC
        "video/av01",      // AV1
        "video/x-vnd.on2.vp8",
        "video/x-vnd.on2.vp9"
    )

    val SUPPORTED_AUDIO_CODECS = setOf(
        "audio/mp4a-latm", // AAC
        "audio/mpeg",      // MP3
        "audio/opus",      // Opus
        "audio/vorbis",    // Vorbis
        "audio/flac",      // FLAC
        "audio/raw",       // WAV / PCM
        "audio/3gpp",      // AMR-NB
        "audio/amr-wb"     // AMR-WB
    )

    val SUPPORTED_IMAGE_MIMES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/gif",
        "image/bmp",
        "image/x-ms-bmp",
        "image/heic",
        "image/heif",
        "image/avif"
    )

    val PASSTHROUGH_IMAGE_MIMES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/gif"
    )

    fun evaluateProbe(
        kind: ProbedMediaKind,
        containerMime: String?,
        videoCodecMime: String?,
        audioCodecMime: String?,
        width: Int,
        height: Int,
        rotationDeg: Int,
        durationMs: Long,
        sizeBytes: Long,
        hasAlpha: Boolean = false,
        isAnimatedGif: Boolean = false,
        isDrmProtected: Boolean = false,
        maxDurationMs: Long = 0L
    ): ProbeResult {
        if (isDrmProtected) {
            return fail(kind, MediaReasonCode.DRM_PROTECTED, containerMime, videoCodecMime, audioCodecMime, sizeBytes)
        }
        if (kind == ProbedMediaKind.UNKNOWN) {
            return fail(kind, MediaReasonCode.UNSUPPORTED_FORMAT, containerMime, videoCodecMime, audioCodecMime, sizeBytes)
        }
        if (sizeBytes <= 0L) {
            return fail(kind, MediaReasonCode.CORRUPT_FILE, containerMime, videoCodecMime, audioCodecMime, sizeBytes)
        }

        val maxBytes = when (kind) {
            ProbedMediaKind.VIDEO -> MAX_VIDEO_BYTES
            ProbedMediaKind.AUDIO -> MAX_AUDIO_BYTES
            ProbedMediaKind.IMAGE -> MAX_IMAGE_BYTES
            ProbedMediaKind.UNKNOWN -> 0L
        }
        if (sizeBytes > maxBytes) {
            return fail(kind, MediaReasonCode.TOO_LARGE, containerMime, videoCodecMime, audioCodecMime, sizeBytes)
        }

        when (kind) {
            ProbedMediaKind.VIDEO -> {
                if (videoCodecMime == null) {
                    return fail(kind, MediaReasonCode.NO_VIDEO_TRACK, containerMime, null, audioCodecMime, sizeBytes)
                }
                if (videoCodecMime.lowercase() !in SUPPORTED_VIDEO_CODECS) {
                    return fail(kind, MediaReasonCode.UNSUPPORTED_CODEC, containerMime, videoCodecMime, audioCodecMime, sizeBytes)
                }
                if (audioCodecMime != null && audioCodecMime.lowercase() !in SUPPORTED_AUDIO_CODECS) {
                    return fail(kind, MediaReasonCode.UNSUPPORTED_CODEC, containerMime, videoCodecMime, audioCodecMime, sizeBytes)
                }
                if (durationMs <= 0L) {
                    return fail(kind, MediaReasonCode.ZERO_DURATION, containerMime, videoCodecMime, audioCodecMime, sizeBytes)
                }
                if (width <= 0 || height <= 0) {
                    return fail(kind, MediaReasonCode.CORRUPT_FILE, containerMime, videoCodecMime, audioCodecMime, sizeBytes)
                }
                if (width > MAX_DIMENSION_PX || height > MAX_DIMENSION_PX) {
                    return fail(kind, MediaReasonCode.RESOLUTION_TOO_LARGE, containerMime, videoCodecMime, audioCodecMime, sizeBytes)
                }
                if (maxDurationMs > 0L && durationMs > maxDurationMs) {
                    return fail(kind, MediaReasonCode.TOO_LONG, containerMime, videoCodecMime, audioCodecMime, sizeBytes)
                }
            }

            ProbedMediaKind.AUDIO -> {
                if (audioCodecMime == null) {
                    return fail(kind, MediaReasonCode.NO_AUDIO_TRACK, containerMime, null, null, sizeBytes)
                }
                if (audioCodecMime.lowercase() !in SUPPORTED_AUDIO_CODECS) {
                    return fail(kind, MediaReasonCode.UNSUPPORTED_CODEC, containerMime, null, audioCodecMime, sizeBytes)
                }
                if (durationMs <= 0L) {
                    return fail(kind, MediaReasonCode.ZERO_DURATION, containerMime, null, audioCodecMime, sizeBytes)
                }
                if (maxDurationMs > 0L && durationMs > maxDurationMs) {
                    return fail(kind, MediaReasonCode.TOO_LONG, containerMime, null, audioCodecMime, sizeBytes)
                }
            }

            ProbedMediaKind.IMAGE -> {
                val normMime = containerMime?.lowercase()
                if (normMime == null || normMime !in SUPPORTED_IMAGE_MIMES) {
                    return fail(kind, MediaReasonCode.UNSUPPORTED_FORMAT, containerMime, null, null, sizeBytes)
                }
                if (width <= 0 || height <= 0) {
                    return fail(kind, MediaReasonCode.CORRUPT_FILE, containerMime, null, null, sizeBytes)
                }
                if (width > MAX_DIMENSION_PX || height > MAX_DIMENSION_PX) {
                    return fail(kind, MediaReasonCode.RESOLUTION_TOO_LARGE, containerMime, null, null, sizeBytes)
                }
            }

            ProbedMediaKind.UNKNOWN -> {
                return fail(kind, MediaReasonCode.UNSUPPORTED_FORMAT, containerMime, null, null, sizeBytes)
            }
        }

        return ProbeResult(
            ok = true,
            kind = kind,
            mimeType = containerMime?.lowercase(),
            videoCodecMime = videoCodecMime?.lowercase(),
            audioCodecMime = audioCodecMime?.lowercase(),
            width = width,
            height = height,
            rotationDeg = rotationDeg,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            hasAlpha = hasAlpha,
            isAnimatedGif = isAnimatedGif,
            isDrmProtected = false,
            reasonCode = MediaReasonCode.OK
        )
    }

    private fun fail(
        kind: ProbedMediaKind,
        reason: MediaReasonCode,
        containerMime: String?,
        videoCodecMime: String?,
        audioCodecMime: String?,
        sizeBytes: Long
    ) = ProbeResult(
        ok = false,
        kind = kind,
        mimeType = containerMime?.lowercase(),
        videoCodecMime = videoCodecMime?.lowercase(),
        audioCodecMime = audioCodecMime?.lowercase(),
        sizeBytes = sizeBytes,
        reasonCode = reason
    )
}
