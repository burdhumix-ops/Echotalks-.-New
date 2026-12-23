package co.znxdnd.echotalk.data.model

enum class RequestDirection {
    RECEIVED,
    SENT
}

enum class RequestOutcome(val label: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    CANCELED("Canceled")
}

data class FriendRequestCardItem(
    val user: User,
    val direction: RequestDirection,
    val outcome: RequestOutcome,
    val timestampMillis: Long,
    val requesterId: String
)

data class PartitionedFriendRequests(
    val receivedPending: List<FriendRequestCardItem> = emptyList(),
    val receivedDone: List<FriendRequestCardItem> = emptyList(),
    val sentPending: List<FriendRequestCardItem> = emptyList(),
    val sentDone: List<FriendRequestCardItem> = emptyList()
) {
    val totalPendingCount: Int
        get() = receivedPending.size + sentPending.size
}

object RequestTimeFormatter {
    fun formatRelativeTime(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (timestampMillis <= 0L) return "Recently"
        val deltaMs = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val minutes = deltaMs / 60_000L
        val hours = deltaMs / 3_600_000L
        val days = deltaMs / 86_400_000L
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            hours < 24L -> "${hours}h ago"
            days == 1L -> "Yesterday"
            days < 30L -> "${days}d ago"
            else -> "${days / 30L}mo ago"
        }
    }
}

object FriendRequestsPartitioner {
    fun partition(
        users: List<User>,
        currentUserId: String,
        currentUserName: String,
        requesterIds: Map<String, String>,
        declinedIds: Set<String>,
        canceledIds: Set<String>,
        requestTimestamps: Map<String, Long>,
        historySnapshots: Map<String, FriendRequestCardItem>,
        dms: Map<String, List<ChatMessage>>
    ): PartitionedFriendRequests {
        val byPartnerId = linkedMapOf<String, FriendRequestCardItem>()

        users.forEach { user ->
            if (user.id.isBlank() || user.id == currentUserId) return@forEach
            val history = historySnapshots[user.id]
            val requesterId = requesterIds[user.id]
                ?.takeIf { it.isNotBlank() }
                ?: history?.requesterId.orEmpty()
            val thread = dms[user.id].orEmpty()
            val ts = requestTimestamps[user.id]
                ?: thread.lastOrNull()?.timestampMillis
                ?: history?.timestampMillis
                ?: 0L

            val outcome: RequestOutcome? = when {
                declinedIds.contains(user.id) || user.friendStatus == "declined" -> RequestOutcome.DECLINED
                canceledIds.contains(user.id) -> RequestOutcome.CANCELED
                user.isFriend || user.friendStatus == "accepted" -> {
                    if (history != null || requesterIds.containsKey(user.id)) RequestOutcome.ACCEPTED else null
                }
                user.friendStatus == "pending" || thread.isNotEmpty() -> RequestOutcome.PENDING
                else -> null
            }

            if (outcome != null) {
                val direction = when {
                    requesterId == currentUserId -> RequestDirection.SENT
                    requesterId.isNotBlank() -> RequestDirection.RECEIVED
                    history != null -> history.direction
                    outcome == RequestOutcome.CANCELED -> RequestDirection.SENT
                    outcome == RequestOutcome.DECLINED -> RequestDirection.RECEIVED
                    thread.isNotEmpty() && thread.first().sender == currentUserName &&
                        thread.none { it.sender != currentUserName } -> RequestDirection.SENT
                    else -> RequestDirection.RECEIVED
                }
                byPartnerId[user.id] = FriendRequestCardItem(
                    user = user,
                    direction = direction,
                    outcome = outcome,
                    timestampMillis = ts,
                    requesterId = requesterId
                )
            }
        }

        // Preserve declined/canceled snapshots even after partner is removed from active crew list
        historySnapshots.forEach { (partnerId, snapshot) ->
            if (partnerId == currentUserId || byPartnerId.containsKey(partnerId)) return@forEach
            val latestTs = requestTimestamps[partnerId] ?: snapshot.timestampMillis
            byPartnerId[partnerId] = snapshot.copy(timestampMillis = latestTs)
        }

        val sorted = byPartnerId.values.sortedByDescending { it.timestampMillis }
        return PartitionedFriendRequests(
            receivedPending = sorted.filter {
                it.direction == RequestDirection.RECEIVED && it.outcome == RequestOutcome.PENDING
            },
            receivedDone = sorted.filter {
                it.direction == RequestDirection.RECEIVED && it.outcome != RequestOutcome.PENDING
            },
            sentPending = sorted.filter {
                it.direction == RequestDirection.SENT && it.outcome == RequestOutcome.PENDING
            },
            sentDone = sorted.filter {
                it.direction == RequestDirection.SENT && it.outcome != RequestOutcome.PENDING
            }
        )
    }
}
