package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.canRemoveQueueItem
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedQueueTest {
    @Test
    fun allowsOnlyTrackOwnerToRemoveSharedQueueItem() {
        assertTrue(canRemoveQueueItem(currentUserId = "u-1", addedByUserId = "u-1"))
        assertFalse(canRemoveQueueItem(currentUserId = "u-2", addedByUserId = "u-1"))
        assertFalse(canRemoveQueueItem(currentUserId = "", addedByUserId = "u-1"))
    }
}
