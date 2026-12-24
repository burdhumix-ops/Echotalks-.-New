package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.RoomPollValidator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RoomPollTest {
    @Test
    fun validatesTwoToSixOptionsAndSevenDayWindow() {
        val now = 1_000_000L
        assertNull(RoomPollValidator.validate("Best song?", listOf("A", "B"), now + 3_600_000L, now))
        assertNotNull(RoomPollValidator.validate("Too few", listOf("Only one"), null, now))
        assertNotNull(RoomPollValidator.validate("Too many", listOf("1", "2", "3", "4", "5", "6", "7"), null, now))
        assertNotNull(RoomPollValidator.validate("Too long", listOf("A", "B"), now + RoomPollValidator.MAX_DURATION_MS + 1L, now))
    }
}
