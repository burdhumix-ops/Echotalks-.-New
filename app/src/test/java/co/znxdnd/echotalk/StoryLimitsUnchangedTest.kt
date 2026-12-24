package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.stories.StoryQuality
import co.znxdnd.echotalk.data.stories.StoryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryLimitsUnchangedTest {

    @Test
    fun storyDurationAndQualityDefaultsRemainIntact() {
        assertEquals(90_000L, StoryRules.MAX_VIDEO_MS)
        assertTrue(StoryRules.isVideoLengthOk(90_000L))
        assertFalse(StoryRules.isVideoLengthOk(90_001L))

        assertEquals(StoryQuality.ORIGINAL, StoryRules.qualityFrom(null))
        assertEquals(StoryQuality.ORIGINAL, StoryRules.qualityFrom("original"))
        assertEquals(StoryQuality.HD, StoryRules.qualityFrom("hd"))
        assertEquals(StoryQuality.SD, StoryRules.qualityFrom("sd"))

        assertNull(StoryRules.videoMaxShortSide(StoryQuality.ORIGINAL))
        assertEquals(1080, StoryRules.videoMaxShortSide(StoryQuality.HD))
        assertEquals(720, StoryRules.videoMaxShortSide(StoryQuality.SD))
    }
}
