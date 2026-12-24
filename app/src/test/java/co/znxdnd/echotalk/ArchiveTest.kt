package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.toggleArchived
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveTest {
    @Test
    fun archivesAndRestoresConversationIds() {
        val archived = toggleArchived(emptySet(), "p-1", archive = true)
        assertTrue("p-1" in archived)
        val restored = toggleArchived(archived, "p-1", archive = false)
        assertFalse("p-1" in restored)
    }
}
