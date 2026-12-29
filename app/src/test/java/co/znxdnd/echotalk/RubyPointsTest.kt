package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.ruby.RubyPointEvent
import co.znxdnd.echotalk.companion.ruby.RubyPointsEngine
import co.znxdnd.echotalk.companion.ruby.RubyState
import org.junit.Assert.assertEquals
import org.junit.Test

class RubyPointsTest {
    @Test
    fun `daily open awards 5 points once per day`() {
        var state = RubyState()
        state = RubyPointsEngine.applyEvent(state, RubyPointEvent.DAILY_OPEN, "2026-12-29")
        assertEquals(5, state.points)
        state = RubyPointsEngine.applyEvent(state, RubyPointEvent.DAILY_OPEN, "2026-12-29")
        assertEquals(5, state.points)
        state = RubyPointsEngine.applyEvent(state, RubyPointEvent.DAILY_OPEN, "2026-12-30")
        assertEquals(10, state.points)
    }

    @Test
    fun `reply and weather caps are enforced per day`() {
        var state = RubyState()
        repeat(15) {
            state = RubyPointsEngine.applyEvent(state, RubyPointEvent.REPLY, "2026-12-29")
        }
        assertEquals(20, state.points) // 10 * 2
        repeat(8) {
            state = RubyPointsEngine.applyEvent(state, RubyPointEvent.WEATHER_EMOJI, "2026-12-29")
        }
        assertEquals(25, state.points) // + 5 * 1
    }

    @Test
    fun `song and scene reward once each and hard cap at 100`() {
        var state = RubyState(points = 96)
        state = RubyPointsEngine.applyEvent(state, RubyPointEvent.SONG, "2026-12-29", itemId = "track_1")
        assertEquals(99, state.points)
        state = RubyPointsEngine.applyEvent(state, RubyPointEvent.SONG, "2026-12-29", itemId = "track_1")
        assertEquals(99, state.points)
        state = RubyPointsEngine.applyEvent(state, RubyPointEvent.SCENE_COMPLETE, "2026-12-29", itemId = "c1_s1")
        assertEquals(100, state.points)
        state = RubyPointsEngine.applyEvent(state, RubyPointEvent.SCENE_COMPLETE, "2026-12-29", itemId = "c1_s2")
        assertEquals(100, state.points)
    }
}
