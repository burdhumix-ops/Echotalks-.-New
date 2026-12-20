package co.znxdnd.echotalk.data.media.compat

import co.znxdnd.echotalk.data.editor.EditDocument
import co.znxdnd.echotalk.data.editor.ExportPreset

sealed interface OutputPlan {
    data class RemuxVideoMp4(
        val outputMime: String = "video/mp4",
        val stripLocation: Boolean = true
    ) : OutputPlan

    data class TranscodeVideoMp4(
        val outputMime: String = "video/mp4",
        val videoCodecMime: String = "video/avc",
        val audioCodecMime: String = "audio/mp4a-latm",
        val maxShortSide: Int? = null,
        val videoBitrateBps: Int? = null,
        val audioBitrateBps: Int = MediaFormatRules.TARGET_AUDIO_BITRATE_BPS,
        val stripLocation: Boolean = true
    ) : OutputPlan

    data class TranscodeAudioM4a(
        val outputMime: String = "audio/mp4",
        val audioCodecMime: String = "audio/mp4a-latm",
        val bitrateBps: Int = MediaFormatRules.TARGET_AUDIO_BITRATE_BPS,
        val channels: Int = MediaFormatRules.TARGET_AUDIO_CHANNELS,
        val sampleRate: Int = MediaFormatRules.TARGET_AUDIO_SAMPLE_RATE,
        val stripLocation: Boolean = true
    ) : OutputPlan

    data class EncodeImage(
        val outputMime: String, // "image/jpeg", "image/png", or "image/gif"
        val jpegQuality: Int?,  // null for PNG or pass-through GIF
        val maxLongSide: Int?,  // null keeps original size
        val firstFrameOnly: Boolean = false,
        val stripMetadataAfterOrientation: Boolean = true
    ) : OutputPlan

    data class Reject(val reasonCode: MediaReasonCode) : OutputPlan
}

/**
 * Pure Kotlin planner deciding whether media can be safely re-muxed/kept
 * or must be transcoded into a universally playable upload format.
 * Always strips location/device metadata after applying orientation.
 */
object OutputPlanner {

    fun planFor(
        probe: ProbeResult,
        doc: EditDocument?,
        preset: ExportPreset,
        isOriginalQuality: Boolean = preset.maxShortSide == null && preset.photoMaxLongSide == null
    ): OutputPlan {
        if (!probe.ok) return OutputPlan.Reject(probe.reasonCode)

        val hasVisualOrAudioEdits = doc?.hasAnyEdits == true

        return when (probe.kind) {
            ProbedMediaKind.VIDEO -> {
                val isMp4 = probe.mimeType == "video/mp4"
                val isH264 = probe.videoCodecMime == "video/avc"
                val isAacOrSilent = probe.audioCodecMime == null || probe.audioCodecMime == "audio/mp4a-latm"
                val fitsSize = probe.sizeBytes <= MediaFormatRules.MAX_VIDEO_BYTES
                val canRemux = isOriginalQuality && !hasVisualOrAudioEdits && isMp4 && isH264 && isAacOrSilent && fitsSize
                if (canRemux) {
                    OutputPlan.RemuxVideoMp4(stripLocation = true)
                } else {
                    OutputPlan.TranscodeVideoMp4(
                        maxShortSide = preset.maxShortSide,
                        videoBitrateBps = preset.videoBitrateBps,
                        stripLocation = true
                    )
                }
            }

            ProbedMediaKind.AUDIO -> {
                OutputPlan.TranscodeAudioM4a(stripLocation = true)
            }

            ProbedMediaKind.IMAGE -> {
                val normMime = probe.mimeType?.lowercase() ?: ""
                val isGif = normMime == "image/gif"
                val isPng = normMime == "image/png"
                val wantsResize = preset.photoMaxLongSide != null
                when {
                    isGif && probe.isAnimatedGif && !hasVisualOrAudioEdits &&
                        probe.sizeBytes < MediaFormatRules.MAX_ANIMATED_GIF_BYTES -> {
                        OutputPlan.EncodeImage(
                            outputMime = "image/gif",
                            jpegQuality = null,
                            maxLongSide = null,
                            firstFrameOnly = false,
                            stripMetadataAfterOrientation = true
                        )
                    }
                    isGif -> {
                        // Oversized or edited GIF -> export first frame as JPEG
                        OutputPlan.EncodeImage(
                            outputMime = "image/jpeg",
                            jpegQuality = preset.photoJpegQuality ?: 92,
                            maxLongSide = preset.photoMaxLongSide,
                            firstFrameOnly = true,
                            stripMetadataAfterOrientation = true
                        )
                    }
                    isPng && probe.hasAlpha -> {
                        OutputPlan.EncodeImage(
                            outputMime = "image/png",
                            jpegQuality = null,
                            maxLongSide = if (wantsResize) preset.photoMaxLongSide else null,
                            stripMetadataAfterOrientation = true
                        )
                    }
                    else -> {
                        // JPEG, BMP, WebP, HEIC/HEIF, AVIF, opaque PNG -> JPEG
                        val quality = preset.photoJpegQuality ?: if (isOriginalQuality) 92 else 82
                        OutputPlan.EncodeImage(
                            outputMime = "image/jpeg",
                            jpegQuality = quality,
                            maxLongSide = preset.photoMaxLongSide,
                            stripMetadataAfterOrientation = true
                        )
                    }
                }
            }

            ProbedMediaKind.UNKNOWN -> OutputPlan.Reject(MediaReasonCode.UNSUPPORTED_FORMAT)
        }
    }
}
