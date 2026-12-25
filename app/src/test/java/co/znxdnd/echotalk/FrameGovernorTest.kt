package co.znxdnd.echotalk

import co.znxdnd.echotalk.weather.FrameGovernor
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameGovernorTest {
    @Test
    fun lowersBudgetOnSlowFramesAndRaisesOnFastFrames() {
        val updates = mutableListOf<Float>()
        val governor = FrameGovernor { updates.add(it) }
        repeat(60) { governor.onFrame(30f) }
        assertTrue("Expected lowered budget, got ${updates.last()}", updates.last() < 1f)
        val lowered = updates.last()
        repeat(60) { governor.onFrame(12f) }
        assertTrue("Expected raised budget, got ${updates.last()}", updates.last() > lowered)
    }
}
