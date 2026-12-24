package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.FriendRequestsPartitioner
import co.znxdnd.echotalk.data.model.RequestDirection
import co.znxdnd.echotalk.data.model.RequestOutcome
import co.znxdnd.echotalk.data.model.User
import org.junit.Assert.assertEquals
import org.junit.Test

class MessageRequestStateTest {

    @Test
    fun classifiesMessageRequestThreadsUsingSenderDirection() {
        val incomingUser = User(id = "msg-in", name = "Lina", handle = "@lina", isFriend = false, friendStatus = "none")
        val outgoingUser = User(id = "msg-out", name = "Nico", handle = "@nico", isFriend = false, friendStatus = "none")
        val dms = mapOf(
            "msg-in" to listOf(
                ChatMessage(id = "m1", sender = "Lina", text = "Hey there!", timestampMillis = 1_000L)
            ),
            "msg-out" to listOf(
                ChatMessage(id = "m2", sender = "Me", text = "Hello!", timestampMillis = 2_000L)
            )
        )
        val result = FriendRequestsPartitioner.partition(
            users = listOf(incomingUser, outgoingUser),
            currentUserId = "me",
            currentUserName = "Me",
            requesterIds = emptyMap(),
            declinedIds = emptySet(),
            canceledIds = emptySet(),
            requestTimestamps = emptyMap(),
            historySnapshots = emptyMap(),
            dms = dms
        )
        assertEquals(listOf("msg-in"), result.receivedPending.map { it.user.id })
        assertEquals(RequestDirection.RECEIVED, result.receivedPending.first().direction)
        assertEquals(RequestOutcome.PENDING, result.receivedPending.first().outcome)
        assertEquals(listOf("msg-out"), result.sentPending.map { it.user.id })
        assertEquals(RequestDirection.SENT, result.sentPending.first().direction)
    }
}
