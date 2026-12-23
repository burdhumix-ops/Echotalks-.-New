package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.RoomLivePoll
import co.znxdnd.echotalk.ui.components.RoomPollOption
import co.znxdnd.echotalk.ui.components.SpatialAudioMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveRoomInteractiveDockTest {

    @Test
    fun spatialAudioMode_cyclesThroughAllModesAndWraps() {
        val first = SpatialAudioMode.WIDE_STAGE
        val second = first.next()
        val third = second.next()
        val wrapped = third.next()

        assertEquals(SpatialAudioMode.STUDIO_FOCUS, second)
        assertEquals(SpatialAudioMode.WARM_LOUNGE, third)
        assertEquals(SpatialAudioMode.WIDE_STAGE, wrapped)
    }

    @Test
    fun roomLivePoll_voteIncrementsSwitchesAndIgnoresDuplicateTap() {
        val initial = RoomLivePoll.defaultForRoom("Night Lounge")
        assertNull(initial.userVoteOptionId)
        assertEquals(6, initial.totalVotes)

        val afterFirstVote = initial.vote("music")
        assertEquals("music", afterFirstVote.userVoteOptionId)
        assertEquals(7, afterFirstVote.totalVotes)
        assertEquals(3, afterFirstVote.options.first { it.id == "music" }.votes)

        val afterRepeatVote = afterFirstVote.vote("music")
        assertEquals(afterFirstVote, afterRepeatVote)

        val afterSwitchVote = afterFirstVote.vote("topic")
        assertEquals("topic", afterSwitchVote.userVoteOptionId)
        assertEquals(7, afterSwitchVote.totalVotes)
        assertEquals(2, afterSwitchVote.options.first { it.id == "music" }.votes)
        assertEquals(2, afterSwitchVote.options.first { it.id == "topic" }.votes)
    }

    @Test
    fun roomLivePoll_fractionForHandlesZeroAndNonZeroTotals() {
        val emptyPoll = RoomLivePoll(
            question = "Empty poll",
            options = listOf(
                RoomPollOption("a", "Option A", 0),
                RoomPollOption("b", "Option B", 0)
            )
        )
        assertEquals(0f, emptyPoll.fractionFor(emptyPoll.options[0]), 0.0001f)
        assertEquals(0f, emptyPoll.fractionFor(emptyPoll.options[1]), 0.0001f)

        val votedPoll = emptyPoll.vote("a")
        assertEquals(1f, votedPoll.fractionFor(votedPoll.options[0]), 0.0001f)
        assertEquals(0f, votedPoll.fractionFor(votedPoll.options[1]), 0.0001f)
    }
}
