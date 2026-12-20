package co.znxdnd.echotalk.data.media.compat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputVerificationTest {

    @Test
    fun verifiesValidOutputs() {
        val goodVideo = ProbeResult(
            ok = true, kind = ProbedMediaKind.VIDEO, mimeType = "video/mp4",
            videoCodecMime = "video/avc", audioCodecMime = "audio/mp4a-latm",
            width = 1080, height = 1920, durationMs = 5_000L, sizeBytes = 1_500_000L
        )
        assertTrue(OutputVerifier.verify(goodVideo, ProbedMediaKind.VIDEO) is VerifyResult.Verified)

        val goodAudio = ProbeResult(
            ok = true, kind = ProbedMediaKind.AUDIO, mimeType = "audio/mp4",
            audioCodecMime = "audio/mp4a-latm", durationMs = 5_000L, sizeBytes = 100_000L
        )
        assertTrue(OutputVerifier.verify(goodAudio, ProbedMediaKind.AUDIO) is VerifyResult.Verified)

        val goodImage = ProbeResult(
            ok = true, kind = ProbedMediaKind.IMAGE, mimeType = "image/jpeg",
            width = 1080, height = 1080, sizeBytes = 250_000L
        )
        assertTrue(OutputVerifier.verify(goodImage, ProbedMediaKind.IMAGE) is VerifyResult.Verified)
    }

    @Test
    fun rejectsBadCodecOrWrongContainerWithPlainMessage() {
        val badVideo = ProbeResult(
            ok = true, kind = ProbedMediaKind.VIDEO, mimeType = "video/webm",
            videoCodecMime = "video/x-vnd.on2.vp9", width = 1280, height = 720,
            durationMs = 5_000L, sizeBytes = 1_000_000L
        )
        val res = OutputVerifier.verify(badVideo, ProbedMediaKind.VIDEO)
        assertTrue(res is VerifyResult.Failed)
        assertEquals(VerifyResult.VERIFY_FAILURE_MESSAGE, (res as VerifyResult.Failed).userMessage)
    }
}
