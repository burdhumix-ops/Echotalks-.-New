package co.znxdnd.echotalk.data.media.compat

import co.znxdnd.echotalk.data.editor.EditDocument
import co.znxdnd.echotalk.data.editor.EditRules
import co.znxdnd.echotalk.data.editor.EditorMediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputPlannerTest {

    private val originalPreset = EditRules.BUILT_IN_EXPORT_PRESETS.first { it.id == "story_original" }
    private val sdPreset = EditRules.BUILT_IN_EXPORT_PRESETS.first { it.id == "story_sd" }

    @Test
    fun remuxesCleanH264AacMp4AndTranscodesEverythingElse() {
        val cleanMp4 = ProbeResult(
            ok = true, kind = ProbedMediaKind.VIDEO, mimeType = "video/mp4",
            videoCodecMime = "video/avc", audioCodecMime = "audio/mp4a-latm",
            width = 1080, height = 1920, durationMs = 10_000L, sizeBytes = 4_000_000L
        )
        assertTrue(OutputPlanner.planFor(cleanMp4, null, originalPreset, true) is OutputPlan.RemuxVideoMp4)

        val editedDoc = EditDocument(
            id = "e1", sourceId = "s1", sourceUri = "content://v/1",
            mediaKind = EditorMediaKind.VIDEO, filterId = "vivid"
        )
        assertTrue(OutputPlanner.planFor(cleanMp4, editedDoc, originalPreset, true) is OutputPlan.TranscodeVideoMp4)

        val hevc = cleanMp4.copy(videoCodecMime = "video/hevc")
        assertTrue(OutputPlanner.planFor(hevc, null, originalPreset, true) is OutputPlan.TranscodeVideoMp4)

        val audio = ProbeResult(
            ok = true, kind = ProbedMediaKind.AUDIO, mimeType = "audio/ogg",
            audioCodecMime = "audio/opus", durationMs = 12_000L, sizeBytes = 300_000L
        )
        assertTrue(OutputPlanner.planFor(audio, null, originalPreset) is OutputPlan.TranscodeAudioM4a)
    }

    @Test
    fun plansImageConversionsCorrectly() {
        val smallGif = ProbeResult(
            ok = true, kind = ProbedMediaKind.IMAGE, mimeType = "image/gif",
            width = 480, height = 480, sizeBytes = 2_000_000L, isAnimatedGif = true
        )
        val p1 = OutputPlanner.planFor(smallGif, null, originalPreset) as OutputPlan.EncodeImage
        assertEquals("image/gif", p1.outputMime)
        assertFalse(p1.firstFrameOnly)

        val largeGif = smallGif.copy(sizeBytes = 12_000_000L)
        val p2 = OutputPlanner.planFor(largeGif, null, originalPreset) as OutputPlan.EncodeImage
        assertEquals("image/jpeg", p2.outputMime)
        assertTrue(p2.firstFrameOnly)

        val heic = ProbeResult(
            ok = true, kind = ProbedMediaKind.IMAGE, mimeType = "image/heic",
            width = 2000, height = 3000, sizeBytes = 1_500_000L
        )
        val p3 = OutputPlanner.planFor(heic, null, sdPreset, isOriginalQuality = false) as OutputPlan.EncodeImage
        assertEquals("image/jpeg", p3.outputMime)
        assertEquals(82, p3.jpegQuality)

        val alphaPng = ProbeResult(
            ok = true, kind = ProbedMediaKind.IMAGE, mimeType = "image/png",
            width = 512, height = 512, sizeBytes = 200_000L, hasAlpha = true
        )
        val p4 = OutputPlanner.planFor(alphaPng, null, originalPreset) as OutputPlan.EncodeImage
        assertEquals("image/png", p4.outputMime)
    }
}
