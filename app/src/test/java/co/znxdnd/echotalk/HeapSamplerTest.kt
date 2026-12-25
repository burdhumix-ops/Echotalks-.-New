package co.znxdnd.echotalk

import co.znxdnd.echotalk.core.debug.HeapSampler
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeapSamplerTest {

    @Test
    fun samplerThrottlesWithinMinuteAndLogsZeroPiiNumericLine() {
        val emitted = mutableListOf<String>()
        val first = HeapSampler.sampleIfDue(
            nowMs = 1_000_000L,
            force = true
        ) { emitted += it }
        assertNotNull(first)
        assertEqualsSafeSampleLine(first!!)

        val suppressed = HeapSampler.sampleIfDue(
            nowMs = 1_010_000L,
            force = false
        ) { emitted += it }
        assertNull(suppressed)

        val nextMinute = HeapSampler.sampleIfDue(
            nowMs = 1_070_000L,
            force = false
        ) { emitted += it }
        assertNotNull(nextMinute)
        assertEqualsSafeSampleLine(nextMinute!!)
        assertTrue(emitted.size == 2)
    }

    private fun assertEqualsSafeSampleLine(line: String) {
        assertTrue(line.contains("heap_mb="))
        assertTrue(line.contains("max_mb="))
        assertTrue(line.contains("caches="))
        assertTrue(line.contains("dropped_frames="))
        assertFalse(line.contains("@"))
        assertFalse(line.contains("http"))
    }
}
