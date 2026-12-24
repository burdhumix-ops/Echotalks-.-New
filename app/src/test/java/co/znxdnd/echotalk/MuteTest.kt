package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.MutePreset
import co.znxdnd.echotalk.data.chat.computeMuteUntilIso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class MuteTest {
    @Test
    fun computesExpectedMuteTimestampsForAllPresets() {
        val now = Instant.parse("2026-12-24T12:00:00Z").toEpochMilli()
        assertNull(computeMuteUntilIso(MutePreset.OFF, now, ZoneOffset.UTC))
        assertEquals("2026-12-24T13:00:00Z", computeMuteUntilIso(MutePreset.ONE_HOUR, now, ZoneOffset.UTC))
        assertEquals("2026-12-24T20:00:00Z", computeMuteUntilIso(MutePreset.EIGHT_HOURS, now, ZoneOffset.UTC))
        assertEquals("2026-12-25T08:00:00Z", computeMuteUntilIso(MutePreset.TOMORROW_MORNING, now, ZoneOffset.UTC))
        val forever = computeMuteUntilIso(MutePreset.FOREVER, now, ZoneOffset.UTC)
        assertNotNull(forever)
        assertTrue(forever!!.startsWith("9999-"))
    }
}
