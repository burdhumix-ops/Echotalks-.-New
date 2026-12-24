package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.scheduling.ScheduledMessageRules
import co.znxdnd.echotalk.data.scheduling.ScheduledSendWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduledSendTest {
    @Test
    fun enforcesMaxTwentyScheduledMessagesAndKeyName() {
        val now = 1_000_000L
        assertEquals("scheduled_id", ScheduledSendWorker.KEY_ID)
        assertEquals(20, ScheduledMessageRules.MAX_SCHEDULED_MESSAGES)
        assertNull(ScheduledMessageRules.validate("Hi later", now + 120_000L, currentCount = 0, nowMillis = now))
        assertNotNull(ScheduledMessageRules.validate("Overflow", now + 120_000L, currentCount = 20, nowMillis = now))
        assertNotNull(ScheduledMessageRules.validate("Too soon", now + 10_000L, currentCount = 0, nowMillis = now))
    }
}
