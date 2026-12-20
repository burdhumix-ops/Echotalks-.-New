package co.znxdnd.echotalk.data.editor

import co.znxdnd.echotalk.data.media.compat.OutputPlan
import co.znxdnd.echotalk.data.media.compat.OutputPlanner
import co.znxdnd.echotalk.data.media.compat.ProbeResult
import co.znxdnd.echotalk.data.media.compat.ProbedMediaKind
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportPrivacyTest {

    @Test
    fun locationAndDeviceTagsAreAlwaysStripped() {
        val doc = EditDocument(
            id = "p1",
            sourceId = "s1",
            sourceUri = "content://photo/1",
            mediaKind = EditorMediaKind.PHOTO,
            stripLocation = false
        )
        assertTrue(EditRules.mustStripLocation(doc))
        assertTrue(EditRules.STRIPPED_EXIF_TAGS.contains("GPSLatitude"))
        assertTrue(EditRules.STRIPPED_EXIF_TAGS.contains("GPSLongitude"))
        assertTrue(EditRules.STRIPPED_EXIF_TAGS.contains("BodySerialNumber"))
    }

    @Test
    fun outputPlannerAlwaysMarksStripLocationTrue() {
        val preset = EditRules.BUILT_IN_EXPORT_PRESETS.first()
        val videoProbe = ProbeResult(
            ok = true, kind = ProbedMediaKind.VIDEO, mimeType = "video/mp4",
            videoCodecMime = "video/avc", audioCodecMime = "audio/mp4a-latm",
            width = 1080, height = 1920, durationMs = 5_000L, sizeBytes = 2_000_000L
        )
        val plan = OutputPlanner.planFor(videoProbe, null, preset, isOriginalQuality = true)
        assertTrue(plan is OutputPlan.RemuxVideoMp4 && plan.stripLocation)

        val imgProbe = ProbeResult(
            ok = true, kind = ProbedMediaKind.IMAGE, mimeType = "image/jpeg",
            width = 1080, height = 1440, sizeBytes = 500_000L
        )
        val imgPlan = OutputPlanner.planFor(imgProbe, null, preset, isOriginalQuality = true)
        assertTrue(imgPlan is OutputPlan.EncodeImage && imgPlan.stripMetadataAfterOrientation)
    }
}
