package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.weather.CompanionCue
import co.znxdnd.echotalk.companion.weather.CompanionCueSink
import co.znxdnd.echotalk.companion.weather.CueStep
import co.znxdnd.echotalk.companion.weather.ReactionPlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReactionPlayerTest {
    @Test
    fun handlesReduceMotionBatterySaverInterruptAndCancel() = runTest {
        val cues = mutableListOf<CompanionCue>()
        var heldStill = false
        var cancelled = false
        val sink = object : CompanionCueSink {
            override fun perform(cue: CompanionCue) { cues.add(cue) }
            override fun holdStill() { heldStill = true }
            override fun cancelReactions() { cancelled = true }
        }
        val player = ReactionPlayer(this, sink)
        val plan = listOf(CueStep(CompanionCue.LookUp, 400L), CueStep(CompanionCue.Settle, 400L))

        // Reduce motion holds still.
        player.play(plan, reduceMotion = true, batterySaver = false)
        runCurrent()
        assertTrue(heldStill)

        // Battery saver halves holds.
        cues.clear()
        player.play(plan, reduceMotion = false, batterySaver = true)
        runCurrent()
        assertEquals(listOf(CompanionCue.LookUp), cues)
        advanceTimeBy(200L)
        runCurrent()
        assertEquals(listOf(CompanionCue.LookUp, CompanionCue.Settle), cues)

        // Interrupt settles immediately.
        cues.clear()
        player.play(plan, reduceMotion = false, batterySaver = false)
        player.interrupt()
        assertEquals(CompanionCue.Settle, cues.last())

        // Cancel calls sink cancel and stops job.
        player.cancel()
        assertTrue(cancelled)
        assertFalse(player.isPlaying)
    }
}
