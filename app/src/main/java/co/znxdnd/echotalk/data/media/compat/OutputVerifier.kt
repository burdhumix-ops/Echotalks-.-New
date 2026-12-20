package co.znxdnd.echotalk.data.media.compat

/**
 * Pure verification rules for prepared output files prior to upload.
 * Ensures videos are H.264+AAC MP4, audio is AAC M4A, and images are JPEG/PNG/GIF.
 */
sealed interface VerifyResult {
    data class Verified(val probe: ProbeResult) : VerifyResult
    data class Failed(
        val userMessage: String = VERIFY_FAILURE_MESSAGE,
        val reasonCode: MediaReasonCode
    ) : VerifyResult

    companion object {
        const val VERIFY_FAILURE_MESSAGE = "We couldn't prepare this file. Try saving it again."
    }
}

object OutputVerifier {

    fun verify(
        probe: ProbeResult,
        expectedKind: ProbedMediaKind,
        maxDurationMs: Long = 0L
    ): VerifyResult {
        if (!probe.ok) {
            return VerifyResult.Failed(reasonCode = probe.reasonCode)
        }
        if (probe.kind != expectedKind) {
            return VerifyResult.Failed(reasonCode = MediaReasonCode.UNSUPPORTED_FORMAT)
        }
        if (probe.sizeBytes <= 0L) {
            return VerifyResult.Failed(reasonCode = MediaReasonCode.CORRUPT_FILE)
        }

        return when (expectedKind) {
            ProbedMediaKind.VIDEO -> {
                val containerOk = probe.mimeType == "video/mp4"
                val videoOk = probe.videoCodecMime == "video/avc"
                val audioOk = probe.audioCodecMime == null || probe.audioCodecMime == "audio/mp4a-latm"
                val lengthOk = probe.durationMs > 0L && (maxDurationMs <= 0L || probe.durationMs <= maxDurationMs)
                if (containerOk && videoOk && audioOk && lengthOk && probe.width > 0 && probe.height > 0) {
                    VerifyResult.Verified(probe)
                } else {
                    val code = when {
                        !lengthOk -> if (probe.durationMs <= 0L) MediaReasonCode.ZERO_DURATION else MediaReasonCode.TOO_LONG
                        else -> MediaReasonCode.UNSUPPORTED_CODEC
                    }
                    VerifyResult.Failed(reasonCode = code)
                }
            }

            ProbedMediaKind.AUDIO -> {
                val containerOk = probe.mimeType == "audio/mp4" || probe.mimeType == "video/mp4" || probe.mimeType == "audio/mp4a-latm"
                val audioOk = probe.audioCodecMime == "audio/mp4a-latm"
                val lengthOk = probe.durationMs > 0L && (maxDurationMs <= 0L || probe.durationMs <= maxDurationMs)
                if (containerOk && audioOk && lengthOk) {
                    VerifyResult.Verified(probe)
                } else {
                    VerifyResult.Failed(reasonCode = if (!lengthOk) MediaReasonCode.ZERO_DURATION else MediaReasonCode.UNSUPPORTED_CODEC)
                }
            }

            ProbedMediaKind.IMAGE -> {
                val mimeOk = probe.mimeType?.lowercase() in MediaFormatRules.PASSTHROUGH_IMAGE_MIMES
                val dimsOk = probe.width in 1..MediaFormatRules.MAX_DIMENSION_PX &&
                    probe.height in 1..MediaFormatRules.MAX_DIMENSION_PX
                if (mimeOk && dimsOk) {
                    VerifyResult.Verified(probe)
                } else {
                    VerifyResult.Failed(reasonCode = if (!dimsOk) MediaReasonCode.CORRUPT_FILE else MediaReasonCode.UNSUPPORTED_FORMAT)
                }
            }

            ProbedMediaKind.UNKNOWN -> VerifyResult.Failed(reasonCode = MediaReasonCode.UNSUPPORTED_FORMAT)
        }
    }
}
