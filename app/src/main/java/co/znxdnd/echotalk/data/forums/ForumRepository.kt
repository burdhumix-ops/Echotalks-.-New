package co.znxdnd.echotalk.data.forums

import co.znxdnd.echotalk.data.remote.ProfileDto
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

class ForumRepository private constructor() {

    private fun currentUid(): String? =
        SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id

    private fun isUuid(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        return runCatching { UUID.fromString(value.trim()) }.isSuccess
    }

    private suspend fun fetchProfiles(authorIds: Collection<String>): Map<String, ProfileDto> {
        val cleanIds = authorIds.filter { isUuid(it) }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val client = SupabaseClientProvider.getClientOrNull() ?: return emptyMap()
        return runCatching {
            client.postgrest.from("profiles")
                .select { filter { isIn("id", cleanIds) } }
                .decodeList<ProfileDto>()
                .associateBy { it.id }
        }.getOrDefault(emptyMap())
    }

    suspend fun listTopics(category: String? = null): Result<List<ForumTopic>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        val uid = currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Sign in required."))

        ResilienceGuardian.executeSupabaseCall("listForumTopics", maxTransientRetries = 1) {
            val topicDtos = client.postgrest.from("forum_topics")
                .select {
                    if (!category.isNullOrBlank() && category != "all") {
                        filter { eq("category", category) }
                    }
                    order("is_pinned", Order.DESCENDING)
                    order("created_at", Order.DESCENDING)
                    limit(60)
                }
                .decodeList<ForumTopicDto>()

            if (topicDtos.isEmpty()) return@executeSupabaseCall emptyList()

            val profiles = fetchProfiles(topicDtos.map { it.authorId })
            val myVotes = runCatching {
                client.postgrest.from("forum_topic_votes")
                    .select {
                        filter {
                            eq("user_id", uid)
                            isIn("topic_id", topicDtos.map { it.id })
                        }
                    }
                    .decodeList<ForumTopicVoteDto>()
                    .map { it.topicId }
                    .toSet()
            }.getOrDefault(emptySet())

            topicDtos.map { dto ->
                val author = profiles[dto.authorId]
                ForumTopic(
                    id = dto.id,
                    authorId = dto.authorId,
                    authorName = author?.displayName?.ifBlank { "Member" } ?: "Member",
                    authorHandle = author?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "",
                    category = dto.category,
                    title = dto.title,
                    body = dto.body,
                    replyCount = dto.replyCount,
                    upvoteCount = dto.upvoteCount,
                    upvotedByMe = dto.id in myVotes,
                    isPinned = dto.isPinned,
                    isLocked = dto.isLocked,
                    createdAt = dto.createdAt
                )
            }
        }
    }

    suspend fun loadReplies(topicId: String): Result<List<ForumReply>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(topicId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid topic is required."))
        }

        ResilienceGuardian.executeSupabaseCall("loadForumReplies", maxTransientRetries = 1) {
            val dtos = client.postgrest.from("forum_replies")
                .select {
                    filter { eq("topic_id", topicId) }
                    order("created_at", Order.ASCENDING)
                    limit(150)
                }
                .decodeList<ForumReplyDto>()
            val profiles = fetchProfiles(dtos.map { it.authorId })
            dtos.map { dto ->
                val author = profiles[dto.authorId]
                ForumReply(
                    id = dto.id,
                    topicId = dto.topicId,
                    authorId = dto.authorId,
                    authorName = author?.displayName?.ifBlank { "Member" } ?: "Member",
                    authorHandle = author?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "",
                    body = dto.body,
                    createdAt = dto.createdAt
                )
            }
        }
    }

    suspend fun createTopic(
        category: String,
        title: String,
        body: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))

        if (!ForumRules.isValidTitle(title)) {
            return@withContext Result.failure(IllegalArgumentException("Title must be between 3 and 140 characters."))
        }
        if (!ForumRules.isValidBody(body)) {
            return@withContext Result.failure(IllegalArgumentException("Topic body cannot be empty."))
        }

        ResilienceGuardian.executeSupabaseCall("createForumTopic", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "forum_create_topic",
                parameters = buildJsonObject {
                    put("p_category", category)
                    put("p_title", title.trim())
                    put("p_body", body.trim())
                }
            ).data.trim().trim('"')
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(IllegalStateException(ForumRules.mapForumError(it.message))) }
        )
    }

    suspend fun addReply(topicId: String, body: String): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(topicId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid topic is required."))
        }
        if (!ForumRules.isValidReply(body)) {
            return@withContext Result.failure(IllegalArgumentException("Reply must be between 1 and 2000 characters."))
        }

        ResilienceGuardian.executeSupabaseCall("addForumReply", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "forum_add_reply",
                parameters = buildJsonObject {
                    put("p_topic_id", topicId)
                    put("p_body", body.trim())
                }
            ).data.trim().trim('"')
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(IllegalStateException(ForumRules.mapForumError(it.message))) }
        )
    }

    suspend fun toggleTopicVote(topicId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(topicId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid topic is required."))
        }

        ResilienceGuardian.executeSupabaseCall("toggleForumVote", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "forum_toggle_vote",
                parameters = buildJsonObject {
                    put("p_topic_id", topicId)
                }
            )
            Unit
        }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { Result.failure(IllegalStateException(ForumRules.mapForumError(it.message))) }
        )
    }

    suspend fun reportForumContent(
        subjectUserId: String,
        reasonCode: String,
        targetKind: String,
        targetId: String,
        previewText: String,
        note: String
    ): Result<String> {
        if (!ForumRules.isAllowedReportReason(reasonCode)) {
            return Result.failure(IllegalArgumentException("Choose a listed safety reason."))
        }
        val cleanNote = ForumRules.trimReportNote(note)
        val combined = if (cleanNote.isNotBlank()) "$cleanNote\n---\n$previewText" else previewText
        return SupabaseSocialRepository.getInstance().submitSafetyReport(
            subjectUserId = subjectUserId,
            reasonCode = reasonCode,
            itemKind = "text",
            itemRef = "forum_${targetKind}:$targetId",
            itemText = combined.take(1000),
            contextKind = "profile"
        )
    }

    companion object {
        @Volatile
        private var instance: ForumRepository? = null

        fun getInstance(): ForumRepository {
            return instance ?: synchronized(this) {
                instance ?: ForumRepository().also { instance = it }
            }
        }
    }
}
