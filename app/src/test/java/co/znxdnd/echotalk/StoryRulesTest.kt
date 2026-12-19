package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.stories.StoryQuality
import co.znxdnd.echotalk.data.stories.StoryRules
import co.znxdnd.echotalk.data.stories.StoryVisibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryRulesTest {

    @Test
    fun `visibilityFrom maps stored values and defaults to FRIENDS`() {
        assertEquals(StoryVisibility.ONLY_ME, StoryRules.visibilityFrom("only_me"))
        assertEquals(StoryVisibility.PUBLIC, StoryRules.visibilityFrom("public"))
        assertEquals(StoryVisibility.FRIENDS, StoryRules.visibilityFrom("friends"))
        assertEquals(StoryVisibility.FRIENDS, StoryRules.visibilityFrom(null))
        assertEquals(StoryVisibility.FRIENDS, StoryRules.visibilityFrom("unknown"))
    }

    @Test
    fun `qualityFrom maps stored values and defaults to ORIGINAL`() {
        assertEquals(StoryQuality.ORIGINAL, StoryRules.qualityFrom(null))
        assertEquals(StoryQuality.ORIGINAL, StoryRules.qualityFrom("original"))
        assertEquals(StoryQuality.HD, StoryRules.qualityFrom("hd"))
        assertEquals(StoryQuality.SD, StoryRules.qualityFrom("sd"))
    }

    @Test
    fun `needsLink is false only for ONLY_ME`() {
        assertFalse(StoryRules.needsLink(StoryVisibility.ONLY_ME))
        assertTrue(StoryRules.needsLink(StoryVisibility.FRIENDS))
        assertTrue(StoryRules.needsLink(StoryVisibility.PUBLIC))
    }

    @Test
    fun `isVideoLengthOk accepts 1ms to 90000ms and rejects outside range`() {
        assertTrue(StoryRules.isVideoLengthOk(1L))
        assertTrue(StoryRules.isVideoLengthOk(90_000L))
        assertFalse(StoryRules.isVideoLengthOk(0L))
        assertFalse(StoryRules.isVideoLengthOk(90_001L))
    }
}
