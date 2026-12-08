package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.viewonce.ViewOnceTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewOnceTimerTest {

    @Test
    fun `starts once per message key and does not reset deadline on repeat start`() {
        val timer = ViewOnceTimer(messageKey = "msg-101", durationMs = 10_000L)
        val firstDeadline = timer.startIfNeeded(nowMs = 5_000L)
        assertEquals(15_000L, firstDeadline)
        assertTrue(timer.hasStarted)

        val secondDeadline = timer.startIfNeeded(nowMs = 9_000L)
        assertEquals(firstDeadline, secondDeadline)
        assertEquals(6_000L, timer.remainingMs(nowMs = 9_000L))
    }

    @Test
    fun `counts down from 10 to 0 one tick per second and expires at 0`() {
        val timer = ViewOnceTimer(messageKey = "msg-countdown", durationMs = 10_000L)
        val start = 100_000L
        timer.startIfNeeded(nowMs = start)

        assertEquals(10, timer.secondsLeft(start))
        assertEquals(10, timer.secondsLeft(start + 100L))
        assertEquals(9, timer.secondsLeft(start + 1_000L))
        assertEquals(5, timer.secondsLeft(start + 5_000L))
        assertEquals(1, timer.secondsLeft(start + 9_001L))
        assertFalse(timer.isExpired(start + 9_999L))

        assertEquals(0, timer.secondsLeft(start + 10_000L))
        assertTrue(timer.isExpired(start + 10_000L))
        assertTrue(timer.isExpired(start + 15_000L))
    }

    @Test
    fun `allows burn at most once`() {
        val timer = ViewOnceTimer(messageKey = "msg-burn", durationMs = 10_000L)
        assertFalse(timer.hasBurned)
        assertTrue(timer.consumeBurn())
        assertTrue(timer.hasBurned)
        assertFalse(timer.consumeBurn())
        assertFalse(timer.consumeBurn())
    }

    @Test
    fun `saved state restores remaining time and prevents burning twice`() {
        val original = ViewOnceTimer(messageKey = "msg-rotate", durationMs = 10_000L)
        val t0 = 50_000L
        original.startIfNeeded(t0)

        val savedBeforeBurn = original.saveState()
        val restored = ViewOnceTimer.restore(savedBeforeBurn)
        assertEquals("msg-rotate", restored.messageKey)
        assertEquals(4, restored.secondsLeft(t0 + 6_000L))
        assertFalse(restored.hasBurned)

        assertTrue(restored.consumeBurn())
        val savedAfterBurn = restored.saveState()
        val restoredAfterBurn = ViewOnceTimer.restore(savedAfterBurn)
        assertTrue(restoredAfterBurn.hasBurned)
        assertFalse(restoredAfterBurn.consumeBurn())
    }
}
