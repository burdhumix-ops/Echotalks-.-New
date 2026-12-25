package co.znxdnd.echotalk

import androidx.compose.ui.geometry.Offset
import co.znxdnd.echotalk.companion.weather.CompanionCue
import co.znxdnd.echotalk.companion.weather.reactionPlan
import co.znxdnd.echotalk.weather.WeatherKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionPlanTest {
    @Test
    fun everyKindHasDistinctFirstCueAndFinishesWithinSevenSeconds() {
        val firstCues = WeatherKind.entries.map { reactionPlan(it, null).first().cue }.toSet()
        assertEquals(WeatherKind.entries.size, firstCues.size)

        WeatherKind.entries.forEach { kind ->
            listOf(null, Offset(100f, 100f)).forEach { target ->
                val plan = reactionPlan(kind, target)
                val totalMs = plan.sumOf { it.holdMs + it.anticipationMs }
                assertTrue("Plan for $kind exceeded 7000ms: $totalMs", totalMs <= 7_000L)
                assertEquals(CompanionCue.Settle, plan.last().cue)
            }
        }
    }

    @Test
    fun snowPlanUsesReachOnlyWhenTargetExists() {
        val withTarget = reactionPlan(WeatherKind.SNOW, Offset(50f, 80f))
        val withoutTarget = reactionPlan(WeatherKind.SNOW, null)
        assertTrue(withTarget.any { it.cue is CompanionCue.ReachFor })
        assertFalse(withoutTarget.any { it.cue is CompanionCue.ReachFor })
        assertTrue(withoutTarget.any { it.cue == CompanionCue.ReachUpInPlace })
    }
}
