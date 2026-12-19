package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.discover.DiscoverHiddenPerson
import co.znxdnd.echotalk.data.discover.HiddenListStateManager
import org.junit.Assert.*
import org.junit.Test

class HiddenListTest {

    @Test
    fun `an unhidden person is removed from the list at once`() {
        val person1 = DiscoverHiddenPerson(userId = "u1", name = "Sam")
        val person2 = DiscoverHiddenPerson(userId = "u2", name = "Robin")
        val manager = HiddenListStateManager(listOf(person1, person2))

        assertEquals(2, manager.items.size)

        val unhidden = manager.unhide("u1")
        assertTrue(unhidden)

        // Removed from the list at once
        assertEquals(1, manager.items.size)
        assertEquals("u2", manager.items[0].userId)
        assertFalse(manager.items.any { it.userId == "u1" })
        assertTrue(manager.isWindowOpen)
        assertTrue(manager.hasPendingUndo)
    }

    @Test
    fun `the Undo window restores them only when the window is open`() {
        val person1 = DiscoverHiddenPerson(userId = "u1", name = "Sam")
        val person2 = DiscoverHiddenPerson(userId = "u2", name = "Robin")
        val manager = HiddenListStateManager(listOf(person1, person2))

        manager.unhide("u1")
        assertEquals(1, manager.items.size)

        // While window is open, undo restores them
        assertTrue(manager.isWindowOpen)
        val undone = manager.undo()
        assertTrue(undone)
        assertEquals(2, manager.items.size)
        assertEquals("u1", manager.items[0].userId)
        assertFalse(manager.isWindowOpen)
        assertFalse(manager.hasPendingUndo)
    }

    @Test
    fun `when the window is closed undo does not restore them`() {
        val person1 = DiscoverHiddenPerson(userId = "u1", name = "Sam")
        val person2 = DiscoverHiddenPerson(userId = "u2", name = "Robin")
        val manager = HiddenListStateManager(listOf(person1, person2))

        manager.unhide("u1")
        assertEquals(1, manager.items.size)

        // Close the window (e.g. 5-second timer elapsed or sheet closed)
        manager.closeWindow()
        assertFalse(manager.isWindowOpen)
        assertFalse(manager.hasPendingUndo)

        // Undo fails and does not restore
        val undone = manager.undo()
        assertFalse(undone)
        assertEquals(1, manager.items.size)
        assertEquals("u2", manager.items[0].userId)
    }
}
