package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.scheduling.ScheduledMessageRules
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduledMessageRulesTest {

    @Test
    fun validatesPastLessThanOneMinuteAndMaxLimit() {
        val now = 1_000_000_000L

        // In the past -> refused
        assertNotNull(ScheduledMessageRules.validate("Hello", now - 5_000L, 0, now))

        // Less than 60s ahead -> refused
        assertNotNull(ScheduledMessageRules.validate("Hello", now + 30_000L, 0, now))

        // At least 60s ahead -> allowed
        assertNull(ScheduledMessageRules.validate("Hello", now + 60_000L, 0, now))

        // 21st message (currentCount == 20) -> refused
        assertNotNull(ScheduledMessageRules.validate("Hello", now + 120_000L, 20, now))
    }
}
