package co.znxdnd.echotalk.data.forums

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class ForumCategory(
    val id: String,
    val label: String
)

data class ForumReportReason(
    val code: String,
    val label: String
)

@Serializable
data class ForumTopicDto(
    val id: String,
    @SerialName("author_id") val authorId: String = "",
    val category: String = "general",
    val title: String = "",
    val body: String = "",
    @SerialName("reply_count") val replyCount: Int = 0,
    @SerialName("upvote_count") val upvoteCount: Int = 0,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("is_locked") val isLocked: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class ForumReplyDto(
    val id: String,
    @SerialName("topic_id") val topicId: String = "",
    @SerialName("author_id") val authorId: String = "",
    val body: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class ForumTopicVoteDto(
    @SerialName("topic_id") val topicId: String,
    @SerialName("user_id") val userId: String
)

data class ForumTopic(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val category: String,
    val title: String,
    val body: String,
    val replyCount: Int,
    val upvoteCount: Int,
    val upvotedByMe: Boolean,
    val isPinned: Boolean,
    val isLocked: Boolean,
    val createdAt: String
)

data class ForumReply(
    val id: String,
    val topicId: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val body: String,
    val createdAt: String
)
