package co.znxdnd.echotalk.data.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditHistoryTest {

    private fun doc(filterId: String = "original", brightness: Int = 0) = EditDocument(
        id = "d1",
        sourceId = "s1",
        sourceUri = "content://photo/1",
        mediaKind = EditorMediaKind.PHOTO,
        filterId = filterId,
        adjustments = ColorAdjustmentsDoc(brightness = brightness)
    )

    @Test
    fun undoAndRedoRestoreExactSnapshots() {
        val h0 = EditHistory(doc("original", 0))
        val h1 = h0.push(doc("vivid", 10))
        val h2 = h1.push(doc("moody", -20))

        assertTrue(h2.canUndo)
        assertFalse(h2.canRedo)

        val undone = h2.undo()
        assertEquals("vivid", undone.current.filterId)
        assertEquals(10, undone.current.adjustments.brightness)
        assertTrue(undone.canRedo)

        val redone = undone.redo()
        assertEquals("moody", redone.current.filterId)
        assertEquals(-20, redone.current.adjustments.brightness)
    }

    @Test
    fun newPushClearsRedoStack() {
        val h = EditHistory(doc("original"))
            .push(doc("vivid"))
            .push(doc("crisp"))
            .undo()
        assertTrue(h.canRedo)

        val branched = h.push(doc("vintage"))
        assertFalse(branched.canRedo)
        assertEquals("vintage", branched.current.filterId)
    }

    @Test
    fun historyCapsAtOneHundredSteps() {
        var h = EditHistory(doc(brightness = 0))
        for (i in 1..150) {
            h = h.push(doc(brightness = i % 100))
        }
        assertEquals(EditHistory.MAX_STEPS, h.undoCount)
        assertEquals(100, EditHistory.MAX_STEPS)
    }

    @Test
    fun previewAndCommitFromCreateSingleUndoEntry() {
        val start = doc(brightness = 0)
        val h = EditHistory(start)
            .preview(doc(brightness = 15))
            .preview(doc(brightness = 30))
        assertEquals(0, h.undoCount)
        val committed = h.commitFrom(start)
        assertEquals(1, committed.undoCount)
        assertEquals(30, committed.current.adjustments.brightness)
        assertEquals(0, committed.undo().current.adjustments.brightness)
    }
}
