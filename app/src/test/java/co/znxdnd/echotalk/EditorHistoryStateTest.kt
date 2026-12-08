package co.znxdnd.echotalk

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import co.znxdnd.echotalk.image.ColorAdjustments
import co.znxdnd.echotalk.image.CropTransformState
import co.znxdnd.echotalk.image.EditorStroke
import co.znxdnd.echotalk.image.FilterPreset
import co.znxdnd.echotalk.ui.components.editor.AdjustParam
import co.znxdnd.echotalk.ui.components.editor.EditorHistoryState
import co.znxdnd.echotalk.ui.components.editor.EditorSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorHistoryStateTest {

    @Test
    fun `undo and redo restore snapshots cleanly and clear redo on new commit`() {
        var history = EditorHistoryState()
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)

        val step1 = EditorSnapshot(adjustments = ColorAdjustments(exposure = 0.25f))
        val step2 = EditorSnapshot(adjustments = ColorAdjustments(exposure = 0.25f, filterPreset = FilterPreset.VIVID))

        history = history.commit(step1).commit(step2)
        assertTrue(history.canUndo)
        assertFalse(history.canRedo)
        assertEquals(FilterPreset.VIVID, history.current.adjustments.filterPreset)

        history = history.undo()
        assertEquals(FilterPreset.ORIGINAL, history.current.adjustments.filterPreset)
        assertEquals(0.25f, history.current.adjustments.exposure, 0.001f)
        assertTrue(history.canRedo)

        history = history.redo()
        assertEquals(FilterPreset.VIVID, history.current.adjustments.filterPreset)
        assertFalse(history.canRedo)

        history = history.undo()
        val branched = EditorSnapshot(adjustments = ColorAdjustments(brightness = 0.3f))
        history = history.commit(branched)
        assertFalse(history.canRedo)
    }

    @Test
    fun `history caps undo stack at 50 steps`() {
        var history = EditorHistoryState()
        for (i in 1..65) {
            val exp = (i / 100f).coerceIn(-0.8f, 0.8f)
            history = history.commit(
                EditorSnapshot(
                    adjustments = ColorAdjustments(exposure = exp),
                    transform = CropTransformState(rotationDegrees = (i * 90) % 360)
                )
            )
        }
        assertEquals(EditorHistoryState.MAX_HISTORY_STEPS, history.undoStack.size)
        assertEquals(50, history.undoStack.size)
    }

    @Test
    fun `hasUnsavedEdits reflects adjustments transforms strokes and text`() {
        val clean = EditorHistoryState()
        assertFalse(clean.hasUnsavedEdits)

        val editedAdj = clean.commit(EditorSnapshot(adjustments = ColorAdjustments(fade = 0.2f)))
        assertTrue(editedAdj.hasUnsavedEdits)
        assertFalse(editedAdj.resetAll().hasUnsavedEdits)

        val editedStroke = clean.commit(
            EditorSnapshot(
                strokes = listOf(EditorStroke(listOf(Offset(0.1f, 0.1f)), Color.White, 0.02f))
            )
        )
        assertTrue(editedStroke.hasUnsavedEdits)
    }

    @Test
    fun `zero point snapping and double tap reset restore exact default`() {
        val snappedExposure = EditorHistoryState.snapAdjustValue(AdjustParam.EXPOSURE, 0.03f)
        assertEquals(0f, snappedExposure, 0.0001f)

        val outsideSnap = EditorHistoryState.snapAdjustValue(AdjustParam.EXPOSURE, 0.35f)
        assertEquals(0.35f, outsideSnap, 0.0001f)

        val snappedContrast = EditorHistoryState.snapAdjustValue(AdjustParam.CONTRAST, 1.015f)
        assertEquals(1.0f, snappedContrast, 0.0001f)

        val history = EditorHistoryState().commit(
            EditorSnapshot(adjustments = ColorAdjustments(brightness = 0.45f, contrast = 1.3f))
        )
        val afterDoubleTap = history.resetParam(AdjustParam.BRIGHTNESS)
        assertEquals(0f, afterDoubleTap.current.adjustments.brightness, 0.0001f)
        assertEquals(1.3f, afterDoubleTap.current.adjustments.contrast, 0.0001f)
    }
}
