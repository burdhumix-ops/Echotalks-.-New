package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part2.NotificationUi
import co.znxdnd.echotalk.ui.components.part2.UndoableNotificationList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoAfterDismissTest {
    @Test
    fun dismissingItemCanBeUndoneBackToOriginalPosition() {
        val list = UndoableNotificationList(
            listOf(
                NotificationUi("1", "New message", "1m", unread = true, isRequest = false),
                NotificationUi("2", "Friend request", "5m", unread = true, isRequest = true),
                NotificationUi("3", "Earlier update", "1d", unread = false, isRequest = false)
            )
        )
        val removed = list.dismiss("2")
        assertEquals("2", removed?.id)
        assertEquals(listOf("1", "3"), list.snapshot().map { it.id })

        assertTrue(list.undo())
        assertEquals(listOf("1", "2", "3"), list.snapshot().map { it.id })
        assertFalse(list.undo())
    }
}
