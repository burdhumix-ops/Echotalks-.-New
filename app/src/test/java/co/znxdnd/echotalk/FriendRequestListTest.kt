package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.FriendRequestsPartitioner
import co.znxdnd.echotalk.data.model.RequestDirection
import co.znxdnd.echotalk.data.model.RequestOutcome
import co.znxdnd.echotalk.data.model.User
import org.junit.Assert.assertEquals
import org.junit.Test

class FriendRequestListTest {

    @Test
    fun partitionsReceivedAndSentByRequesterId() {
        val users = listOf(
            User(id = "u-in", name = "Aoi", handle = "@aoi", isFriend = false, friendStatus = "pending"),
            User(id = "u-out", name = "Ren", handle = "@ren", isFriend = false, friendStatus = "pending"),
            User(id = "u-friend", name = "Kai", handle = "@kai", isFriend = true, friendStatus = "accepted")
        )
        val result = FriendRequestsPartitioner.partition(
            users = users,
            currentUserId = "me",
            currentUserName = "Me",
            requesterIds = mapOf(
                "u-in" to "u-in",
                "u-out" to "me",
                "u-friend" to "u-friend"
            ),
            declinedIds = emptySet(),
            canceledIds = emptySet(),
            requestTimestamps = mapOf(
                "u-in" to 2_000L,
                "u-out" to 1_000L,
                "u-friend" to 3_000L
            ),
            historySnapshots = emptyMap(),
            dms = emptyMap()
        )
        assertEquals(listOf("u-in"), result.receivedPending.map { it.user.id })
        assertEquals(RequestDirection.RECEIVED, result.receivedPending.first().direction)
        assertEquals(listOf("u-out"), result.sentPending.map { it.user.id })
        assertEquals(RequestDirection.SENT, result.sentPending.first().direction)
        assertEquals(listOf("u-friend"), result.receivedDone.map { it.user.id })
        assertEquals(RequestOutcome.ACCEPTED, result.receivedDone.first().outcome)
    }
}
