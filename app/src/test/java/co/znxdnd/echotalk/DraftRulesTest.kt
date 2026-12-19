package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.drafts.DraftRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftRulesTest {

    @Test
    fun autosaveDelayIs1500Millis() {
        assertEquals(1500L, DraftRules.AUTOSAVE_DELAY_MS)
    }

    @Test
    fun emptyTitleAndBodyMeanDelete() {
        assertTrue(DraftRules.shouldDelete("", ""))
        assertTrue(DraftRules.shouldDelete("   ", null))
        assertFalse(DraftRules.shouldDelete("Title", ""))
        assertFalse(DraftRules.shouldDelete("", "Body"))
    }

    @Test
    fun keyBuildersProduceExpectedKeysAndClampAt120() {
        assertEquals("dm:abc", DraftRules.dmKey("abc"))
        assertEquals("moment:new", DraftRules.momentKey())
        assertEquals("forum:reply:t1", DraftRules.forumReplyKey("t1"))
        assertEquals("forum:topic:new", DraftRules.forumTopicKey())
        assertEquals("challenge:c9", DraftRules.challengeKey("c9"))
        assertEquals(120, DraftRules.dmKey("x".repeat(200)).length)
    }
}
