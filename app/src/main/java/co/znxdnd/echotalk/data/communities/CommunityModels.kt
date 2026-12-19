package co.znxdnd.echotalk.data.communities

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CommunityDto(
    val id: String,
    val name: String,
    val description: String = "",
    val category: String = "general",
    @SerialName("join_mode") val joinMode: String = "open",
    @SerialName("owner_id") val ownerId: String = "",
    @SerialName("member_count") val memberCount: Int = 1,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class CommunityMemberDto(
    @SerialName("community_id") val communityId: String,
    @SerialName("user_id") val userId: String,
    val role: String = "member",
    val status: String = "active",
    @SerialName("joined_at") val joinedAt: String = ""
)

@Serializable
data class CommunityPostDto(
    val id: String,
    @SerialName("community_id") val communityId: String,
    @SerialName("author_id") val authorId: String,
    val body: String = "",
    @SerialName("media_path") val mediaPath: String? = null,
    @SerialName("has_poll") val hasPoll: Boolean = false,
    @SerialName("comment_count") val commentCount: Int = 0,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class CommunityCommentDto(
    val id: String,
    @SerialName("post_id") val postId: String,
    @SerialName("community_id") val communityId: String,
    @SerialName("author_id") val authorId: String,
    val body: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class CommunityPollDto(
    val id: String,
    @SerialName("post_id") val postId: String,
    val question: String = "",
    @SerialName("closes_at") val closesAt: String? = null
)

@Serializable
data class CommunityPollOptionDto(
    val id: String,
    @SerialName("poll_id") val pollId: String,
    @SerialName("option_index") val optionIndex: Int = 0,
    val label: String = "",
    @SerialName("vote_count") val voteCount: Int = 0
)

@Serializable
data class CommunityPollVoteDto(
    @SerialName("poll_id") val pollId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("option_id") val optionId: String
)

@Serializable
data class CommunityEventDto(
    val id: String,
    @SerialName("community_id") val communityId: String,
    @SerialName("creator_id") val creatorId: String,
    val title: String = "",
    val description: String = "",
    @SerialName("starts_at") val startsAt: String = "",
    @SerialName("event_timezone") val eventTimezone: String = "UTC",
    @SerialName("location_text") val locationText: String = "",
    @SerialName("going_count") val goingCount: Int = 0,
    @SerialName("interested_count") val interestedCount: Int = 0,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class CommunityEventRsvpDto(
    @SerialName("event_id") val eventId: String,
    @SerialName("user_id") val userId: String,
    val status: String = "going"
)

data class CommunitySummary(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val joinMode: String,
    val ownerId: String,
    val memberCount: Int,
    val createdAt: String,
    val myMembershipStatus: String? = null,
    val myRole: String? = null
) {
    val isActiveMember: Boolean get() = myMembershipStatus == "active"
    val isPendingMember: Boolean get() = myMembershipStatus == "pending"
}

data class CommunityMember(
    val communityId: String,
    val userId: String,
    val displayName: String,
    val handle: String,
    val avatarUrl: String,
    val role: String,
    val status: String,
    val joinedAt: String
)

data class CommunityPollOption(
    val id: String,
    val optionIndex: Int,
    val label: String,
    val voteCount: Int
)

data class CommunityPoll(
    val id: String,
    val postId: String,
    val question: String,
    val closesAt: String?,
    val options: List<CommunityPollOption>,
    val mySelectedOptionId: String?
)

data class CommunityPost(
    val id: String,
    val communityId: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val body: String,
    val mediaPath: String?,
    val signedMediaUrl: String?,
    val poll: CommunityPoll?,
    val commentCount: Int,
    val createdAt: String
)

data class CommunityComment(
    val id: String,
    val postId: String,
    val communityId: String,
    val authorId: String,
    val authorName: String,
    val body: String,
    val createdAt: String
)

data class CommunityEvent(
    val id: String,
    val communityId: String,
    val creatorId: String,
    val title: String,
    val description: String,
    val startsAt: String,
    val eventTimezone: String,
    val locationText: String,
    val goingCount: Int,
    val interestedCount: Int,
    val myRsvp: String?
)
