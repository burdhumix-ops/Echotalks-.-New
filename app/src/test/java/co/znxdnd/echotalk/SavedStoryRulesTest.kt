package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.stories.SavedStoryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedStoryRulesTest {

    @Test
    fun `canSave enforces max 30 limit`() {
        assertTrue(SavedStoryRules.canSave(0))
        assertTrue(SavedStoryRules.canSave(29))
        assertFalse(SavedStoryRules.canSave(30))
        assertFalse(SavedStoryRules.canSave(31))
    }

    @Test
    fun `durationLabel formats milliseconds cleanly`() {
        assertEquals("", SavedStoryRules.durationLabel(null))
        assertEquals("", SavedStoryRules.durationLabel(0))
        assertEquals("", SavedStoryRules.durationLabel(-500))
        assertEquals("0:07", SavedStoryRules.durationLabel(7_000))
        assertEquals("1:30", SavedStoryRules.durationLabel(90_000))
    }
}
