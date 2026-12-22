package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.drafts.LocalDraftCrashBuffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DraftCrashRecoveryTest {

    @After
    fun tearDown() {
        LocalDraftCrashBuffer.clearForTesting()
    }

    @Test
    fun savesRestoresAndRemovesDraftsImmediately() {
        LocalDraftCrashBuffer.saveImmediate(null, "dm_partner_1", "Hello", "Draft message text")
        val loaded = LocalDraftCrashBuffer.load(null, "dm_partner_1")

        assertNotNull(loaded)
        assertEquals("Hello", loaded?.title)
        assertEquals("Draft message text", loaded?.body)

        LocalDraftCrashBuffer.removeImmediate(null, "dm_partner_1")
        assertNull(LocalDraftCrashBuffer.load(null, "dm_partner_1"))
    }
}
