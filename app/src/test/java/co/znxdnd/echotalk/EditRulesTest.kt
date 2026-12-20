package co.znxdnd.echotalk.data.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditRulesTest {

    private fun baseVideoDoc(durationMs: Long = 30_000L, purpose: String = "story") = EditDocument(
        id = "doc1",
        sourceId = "src1",
        sourceUri = "content://media/1",
        mediaKind = EditorMediaKind.VIDEO,
        sourceDurationMs = durationMs,
        trimStartMs = 0L,
        trimEndMs = durationMs,
        targetPurpose = purpose
    )

    @Test
    fun rejectsOutOfRangeSpeed() {
        assertFalse(EditRules.validate(baseVideoDoc().copy(speed = 0.1f)).isValid)
        assertFalse(EditRules.validate(baseVideoDoc().copy(speed = 5.0f)).isValid)
        assertFalse(EditRules.validate(baseVideoDoc().copy(speed = Float.NaN)).isValid)
        assertTrue(EditRules.validate(baseVideoDoc().copy(speed = 1.5f)).isValid)
    }

    @Test
    fun rejectsOutOfRangeVolumeAndAdjustments() {
        assertFalse(EditRules.validate(baseVideoDoc().copy(videoVolume = -1)).isValid)
        assertFalse(EditRules.validate(baseVideoDoc().copy(videoVolume = 201)).isValid)
        assertFalse(
            EditRules.validate(
                baseVideoDoc().copy(adjustments = ColorAdjustmentsDoc(brightness = 120))
            ).isValid
        )
        assertFalse(EditRules.validate(baseVideoDoc().copy(filterIntensity = 105)).isValid)
    }

    @Test
    fun rejectsInvalidRotationAndCrop() {
        assertFalse(EditRules.validate(baseVideoDoc().copy(rotationDeg = 45)).isValid)
        assertFalse(
            EditRules.validate(
                baseVideoDoc().copy(cropRect = NormalizedCropRect(left = 0.8f, top = 0f, right = 0.2f, bottom = 1f))
            ).isValid
        )
    }

    @Test
    fun enforcesStoryNinetySecondLimitAndPostTenMinuteLimit() {
        assertEquals(90_000L, EditRules.MAX_STORY_VIDEO_MS)
        assertEquals(600_000L, EditRules.DEFAULT_POSTED_VIDEO_LIMIT_MS)
        assertFalse(EditRules.validate(baseVideoDoc(durationMs = 95_000L, purpose = "story")).isValid)
        assertTrue(EditRules.validate(baseVideoDoc(durationMs = 95_000L, purpose = "post")).isValid)
        assertFalse(EditRules.validate(baseVideoDoc(durationMs = 605_000L, purpose = "post")).isValid)
    }

    @Test
    fun splitAndDeleteSegmentPreserveMinimumDuration() {
        val split = EditRules.splitSegmentsAt(baseVideoDoc(durationMs = 10_000L), 5_000L)
        assertEquals(2, split.segments.size)
        assertEquals(5_000L, split.segments[0].durationMs)
        val afterDelete = EditRules.deleteSegment(split, split.segments.first().id)
        assertEquals(1, afterDelete.segments.size)
        val cannotDeleteLast = EditRules.deleteSegment(afterDelete, afterDelete.segments.first().id)
        assertEquals(1, cannotDeleteLast.segments.size)
    }

    @Test
    fun clampingHelpersStayWithinBounds() {
        assertEquals(EditRules.MIN_SPEED, EditRules.clampSpeed(0.01f), 0.001f)
        assertEquals(EditRules.MAX_SPEED, EditRules.clampSpeed(10f), 0.001f)
        assertEquals(EditRules.MIN_VOLUME, EditRules.clampVolume(-50))
        assertEquals(EditRules.MAX_VOLUME, EditRules.clampVolume(300))
        assertEquals(90, EditRules.normalizeRotation(88))
        assertEquals(270, EditRules.normalizeRotation(-90))
    }
}
