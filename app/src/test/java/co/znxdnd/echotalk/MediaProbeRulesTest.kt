package co.znxdnd.echotalk.data.media.compat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaProbeRulesTest {

    @Test
    fun acceptsSupportedVideoAudioAndImageFormats() {
        val video = MediaFormatRules.evaluateProbe(
            ProbedMediaKind.VIDEO, "video/mp4", "video/hevc", "audio/mp4a-latm",
            1080, 1920, 0, 15_000L, 5_000_000L
        )
        assertTrue(video.ok)

        val audio = MediaFormatRules.evaluateProbe(
            ProbedMediaKind.AUDIO, "audio/ogg", null, "audio/opus",
            0, 0, 0, 20_000L, 500_000L
        )
        assertTrue(audio.ok)

        val img = MediaFormatRules.evaluateProbe(
            ProbedMediaKind.IMAGE, "image/heic", null, null,
            3024, 4032, 90, 0L, 2_000_000L
        )
        assertTrue(img.ok)
    }

    @Test
    fun rejectsDrmUnsupportedCodecZeroDurationAndOversizedResolution() {
        val drm = MediaFormatRules.evaluateProbe(
            ProbedMediaKind.VIDEO, "video/mp4", "video/avc", null,
            1080, 1920, 0, 5_000L, 1_000_000L, isDrmProtected = true
        )
        assertFalse(drm.ok)
        assertEquals(MediaReasonCode.DRM_PROTECTED, drm.reasonCode)

        val zero = MediaFormatRules.evaluateProbe(
            ProbedMediaKind.AUDIO, "audio/mpeg", null, "audio/mpeg",
            0, 0, 0, 0L, 100_000L
        )
        assertEquals(MediaReasonCode.ZERO_DURATION, zero.reasonCode)

        val huge = MediaFormatRules.evaluateProbe(
            ProbedMediaKind.IMAGE, "image/jpeg", null, null,
            9000, 5000, 0, 0L, 5_000_000L
        )
        assertEquals(MediaReasonCode.RESOLUTION_TOO_LARGE, huge.reasonCode)

        val badCodec = MediaFormatRules.evaluateProbe(
            ProbedMediaKind.VIDEO, "video/x-matroska", "video/x-unknown", null,
            1280, 720, 0, 5_000L, 1_000_000L
        )
        assertEquals(MediaReasonCode.UNSUPPORTED_CODEC, badCodec.reasonCode)
    }
}
