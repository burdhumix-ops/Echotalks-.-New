package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.UndoRemovalController
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoRemovalTest {
    @Test
    fun undoRestoresItemAndPreventsCommit() = runBlocking {
        val controller = UndoRemovalController<String>()
        var committed: String? = null
        controller.stage("track-1") { committed = it }
        assertTrue(controller.hasPending)

        val restored = controller.undo()
        assertEquals("track-1", restored)
        assertFalse(controller.hasPending)
        assertFalse(controller.commitIfPending())
        assertNull(committed)
    }

    @Test
    fun commitIfPendingRunsExactlyOnceAfterStaging() = runBlocking {
        val controller = UndoRemovalController<String>()
        var commitCount = 0
        controller.stage("photo-9") { commitCount++ }

        assertTrue(controller.commitIfPending())
        assertEquals(1, commitCount)
        assertFalse(controller.hasPending)
        assertFalse(controller.commitIfPending())
        assertEquals(1, commitCount)
    }
}
