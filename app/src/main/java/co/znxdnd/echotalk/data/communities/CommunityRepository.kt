package co.znxdnd.echotalk.data.communities

import android.content.Context
import android.net.Uri
import co.znxdnd.echotalk.data.remote.ImageCompressor
import co.znxdnd.echotalk.data.remote.ProfileDto
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.ui.screens.communities.CommunityMath
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

class CommunityRepository private constructor() {

    private fun currentUid(): String? =
        SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id

    private fun isUuid(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        return runCatching { UUID.fromString(value.trim()) }.isSuccess
    }

    private suspend fun fetchProfilesByIds(ids: Collection<String>): Map<String, ProfileDto> {
        val cleanIds = ids.filter { isUuid(it) }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val client = SupabaseClientProvider.getClientOrNull() ?: return emptyMap()
        return runCatching {
            client.postgrest.from("profiles")
                .select {
                    filter { isIn("id", cleanIds) }
                }
                .decodeList<ProfileDto>()
                .associateBy { it.id }
        }.getOrDefault(emptyMap())
    }

    suspend fun listCommunities(): Result<List<CommunitySummary>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        val uid = currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Sign in required."))

        ResilienceGuardian.executeSupabaseCall("listCommunities", maxTransientRetries = 1) {
            val communities = client.postgrest.from("communities")
                .select {
                    order("created_at", Order.DESCENDING)
                    limit(100)
                }
                .decodeList<CommunityDto>()

            val myMemberships = client.postgrest.from("community_members")
                .select {
                    filter { eq("user_id", uid) }
                }
                .decodeList<CommunityMemberDto>()
                .associateBy { it.communityId }

            communities.map { dto ->
                val mem = myMemberships[dto.id]
                CommunitySummary(
                    id = dto.id,
                    name = dto.name,
                    description = dto.description,
                    category = dto.category,
                    joinMode = dto.joinMode,
                    ownerId = dto.ownerId,
                    memberCount = dto.memberCount,
                    createdAt = dto.createdAt,
                    myMembershipStatus = mem?.status,
                    myRole = mem?.role
                )
            }
        }
    }

    suspend fun createCommunity(
        name: String,
        description: String,
        category: String,
        joinMode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))

        ResilienceGuardian.executeSupabaseCall("createCommunity", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "create_community",
                parameters = buildJsonObject {
                    put("p_name", name.trim())
                    put("p_description", description.trim())
                    put("p_category", category)
                    put("p_join_mode", joinMode)
                }
            ).data.trim().trim('"')
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(IllegalStateException(CommunityMath.mapCommunityError(it.message))) }
        )
    }

    suspend fun requestJoin(communityId: String): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(communityId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid community is required."))
        }

        ResilienceGuardian.executeSupabaseCall("requestJoinCommunity", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "request_join",
                parameters = buildJsonObject {
                    put("p_community_id", communityId)
                }
            ).data.trim().trim('"')
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(IllegalStateException(CommunityMath.mapCommunityError(it.message))) }
        )
    }

    suspend fun leaveCommunity(communityId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(communityId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid community is required."))
        }

        ResilienceGuardian.executeSupabaseCall("leaveCommunity", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "leave_community",
                parameters = buildJsonObject {
                    put("p_community_id", communityId)
                }
            )
            Unit
        }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { Result.failure(IllegalStateException(CommunityMath.mapCommunityError(it.message))) }
        )
    }

    suspend fun approveMember(
        communityId: String,
        targetUserId: String,
        approve: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(communityId) || !isUuid(targetUserId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid member and community are required."))
        }

        ResilienceGuardian.executeSupabaseCall("approveCommunityMember", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "approve_community_member",
                parameters = buildJsonObject {
                    put("p_community_id", communityId)
                    put("p_target_user_id", targetUserId)
                    put("p_approve", approve)
                }
            )
            Unit
        }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { Result.failure(IllegalStateException(CommunityMath.mapCommunityError(it.message))) }
        )
    }

    suspend fun transferOwnership(
        communityId: String,
        newOwnerId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(communityId) || !isUuid(newOwnerId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid community member is required."))
        }

        ResilienceGuardian.executeSupabaseCall("transferCommunityOwnership", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "transfer_community_ownership",
                parameters = buildJsonObject {
                    put("p_community_id", communityId)
                    put("p_new_owner_id", newOwnerId)
                }
            )
            Unit
        }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { Result.failure(IllegalStateException(CommunityMath.mapCommunityError(it.message))) }
        )
    }

    suspend fun loadFeed(communityId: String): Result<List<CommunityPost>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        val uid = currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(communityId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid community is required."))
        }

        ResilienceGuardian.executeSupabaseCall("loadCommunityFeed", maxTransientRetries = 1) {
            val postDtos = client.postgrest.from("community_posts")
                .select {
                    filter { eq("community_id", communityId) }
                    order("created_at", Order.DESCENDING)
                    limit(50)
                }
                .decodeList<CommunityPostDto>()

            if (postDtos.isEmpty()) return@executeSupabaseCall emptyList()

            val profiles = fetchProfilesByIds(postDtos.map { it.authorId })
            val pollPostIds = postDtos.filter { it.hasPoll }.map { it.id }

            val pollDtos = if (pollPostIds.isEmpty()) emptyList() else {
                client.postgrest.from("community_polls")
                    .select { filter { isIn("post_id", pollPostIds) } }
                    .decodeList<CommunityPollDto>()
            }
            val pollIds = pollDtos.map { it.id }

            val optionDtos = if (pollIds.isEmpty()) emptyList() else {
                client.postgrest.from("community_poll_options")
                    .select {
                        filter { isIn("poll_id", pollIds) }
                        order("option_index", Order.ASCENDING)
                    }
                    .decodeList<CommunityPollOptionDto>()
            }
            val myVotes = if (pollIds.isEmpty()) emptyMap() else {
                client.postgrest.from("community_poll_votes")
                    .select {
                        filter {
                            eq("user_id", uid)
                            isIn("poll_id", pollIds)
                        }
                    }
                    .decodeList<CommunityPollVoteDto>()
                    .associate { it.pollId to it.optionId }
            }

            val optionsByPoll = optionDtos.groupBy { it.pollId }
            val pollsByPost = pollDtos.associate { pollDto ->
                pollDto.postId to CommunityPoll(
                    id = pollDto.id,
                    postId = pollDto.postId,
                    question = pollDto.question,
                    closesAt = pollDto.closesAt,
                    options = optionsByPoll[pollDto.id].orEmpty().map { opt ->
                        CommunityPollOption(
                            id = opt.id,
                            optionIndex = opt.optionIndex,
                            label = opt.label,
                            voteCount = opt.voteCount
                        )
                    },
                    mySelectedOptionId = myVotes[pollDto.id]
                )
            }

            val mediaBucket = client.storage.from(CommunityMath.STORAGE_BUCKET_COMMUNITY_MEDIA)

            postDtos.map { dto ->
                val author = profiles[dto.authorId]
                val displayName = author?.displayName?.ifBlank { "Member" } ?: "Member"
                val handle = author?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: ""
                val signedUrl = dto.mediaPath?.takeIf { it.isNotBlank() }?.let { path ->
                    runCatching {
                        mediaBucket.createSignedUrl(path = path, expiresIn = 300.seconds)
                    }.getOrNull()
                }
                CommunityPost(
                    id = dto.id,
                    communityId = dto.communityId,
                    authorId = dto.authorId,
                    authorName = displayName,
                    authorHandle = handle,
                    body = dto.body,
                    mediaPath = dto.mediaPath,
                    signedMediaUrl = signedUrl,
                    poll = pollsByPost[dto.id],
                    commentCount = dto.commentCount,
                    createdAt = dto.createdAt
                )
            }
        }
    }

    suspend fun uploadCommunityMedia(
        context: Context,
        communityId: String,
        uri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        val uid = currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(communityId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid community is required."))
        }

        val compressed = ImageCompressor.compressUri(context, uri)
            .getOrElse { return@withContext Result.failure(it) }

        val objectPath = "$communityId/$uid/${UUID.randomUUID()}.${compressed.extension}"
        val parsedContentType = runCatching { io.ktor.http.ContentType.parse(compressed.mimeType) }
            .getOrDefault(io.ktor.http.ContentType.Image.JPEG)
        return@withContext co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.executeWithRetry("uploadCommunityMedia") {
            val bucket = client.storage.from(CommunityMath.STORAGE_BUCKET_COMMUNITY_MEDIA)
            bucket.upload(objectPath, compressed.bytes) {
                upsert = false
                contentType = parsedContentType
            }
            objectPath
        }.recoverCatching { err ->
            throw IllegalStateException(
                co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.mapFriendlyError(
                    err,
                    "Could not upload community photo. Please try again."
                ),
                err
            )
        }
    }

    suspend fun createPost(
        communityId: String,
        body: String,
        mediaPath: String? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(communityId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid community is required."))
        }

        val cleanQuestion = pollQuestion?.trim()?.takeIf { it.isNotEmpty() }
        val cleanOptions = pollOptions?.map { it.trim() }?.filter { it.isNotEmpty() }

        ResilienceGuardian.executeSupabaseCall("createCommunityPost", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "create_post",
                parameters = buildJsonObject {
                    put("p_community_id", communityId)
                    put("p_body", body.trim())
                    if (!mediaPath.isNullOrBlank()) put("p_media_path", mediaPath) else put("p_media_path", JsonNull)
                    if (cleanQuestion != null) put("p_poll_question", cleanQuestion) else put("p_poll_question", JsonNull)
                    if (cleanQuestion != null && !cleanOptions.isNullOrEmpty()) {
                        put("p_poll_options", JsonArray(cleanOptions.map { JsonPrimitive(it) }))
                    } else {
                        put("p_poll_options", JsonNull)
                    }
                    put("p_poll_closes_at", JsonNull)
                }
            ).data.trim().trim('"')
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(IllegalStateException(CommunityMath.mapCommunityError(it.message))) }
        )
    }

    suspend fun loadComments(postId: String): Result<List<CommunityComment>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(postId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid post is required."))
        }

        ResilienceGuardian.executeSupabaseCall("loadCommunityComments", maxTransientRetries = 1) {
            val dtos = client.postgrest.from("community_comments")
                .select {
                    filter { eq("post_id", postId) }
                    order("created_at", Order.ASCENDING)
                    limit(100)
                }
                .decodeList<CommunityCommentDto>()
            val profiles = fetchProfilesByIds(dtos.map { it.authorId })
            dtos.map { dto ->
                val author = profiles[dto.authorId]
                CommunityComment(
                    id = dto.id,
                    postId = dto.postId,
                    communityId = dto.communityId,
                    authorId = dto.authorId,
                    authorName = author?.displayName?.ifBlank { "Member" } ?: "Member",
                    body = dto.body,
                    createdAt = dto.createdAt
                )
            }
        }
    }

    suspend fun addComment(postId: String, body: String): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(postId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid post is required."))
        }

        ResilienceGuardian.executeSupabaseCall("addCommunityComment", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "add_comment",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_body", body.trim())
                }
            ).data.trim().trim('"')
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(IllegalStateException(CommunityMath.mapCommunityError(it.message))) }
        )
    }

    suspend fun votePoll(pollId: String, optionId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(pollId) || !isUuid(optionId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid poll option is required."))
        }

        ResilienceGuardian.executeSupabaseCall("voteCommunityPoll", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "vote_poll",
                parameters = buildJsonObject {
                    put("p_poll_id", pollId)
                    put("p_option_id", optionId)
                }
            )
            Unit
        }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { Result.failure(IllegalStateException(CommunityMath.mapCommunityError(it.message))) }
        )
    }

    suspend fun loadEvents(communityId: String): Result<List<CommunityEvent>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        val uid = currentUid()
            ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(communityId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid community is required."))
        }

        ResilienceGuardian.executeSupabaseCall("loadCommunityEvents", maxTransientRetries = 1) {
            val eventDtos = client.postgrest.from("community_events")
                .select {
                    filter { eq("community_id", communityId) }
                    order("starts_at", Order.ASCENDING)
                    limit(50)
                }
                .decodeList<CommunityEventDto>()
            if (eventDtos.isEmpty()) return@executeSupabaseCall emptyList()

            val myRsvps = client.postgrest.from("community_event_rsvps")
                .select {
                    filter {
                        eq("user_id", uid)
                        isIn("event_id", eventDtos.map { it.id })
                    }
                }
                .decodeList<CommunityEventRsvpDto>()
                .associate { it.eventId to it.status }

            eventDtos.map { dto ->
                CommunityEvent(
                    id = dto.id,
                    communityId = dto.communityId,
                    creatorId = dto.creatorId,
                    title = dto.title,
                    description = dto.description,
                    startsAt = dto.startsAt,
                    eventTimezone = dto.eventTimezone,
                    locationText = dto.locationText,
                    goingCount = dto.goingCount,
                    interestedCount = dto.interestedCount,
                    myRsvp = myRsvps[dto.id]
                )
            }
        }
    }

    suspend fun createEvent(
        communityId: String,
        title: String,
        description: String,
        startsAtIso: String,
        eventTimezone: String,
        locationText: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(communityId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid community is required."))
        }

        ResilienceGuardian.executeSupabaseCall("createCommunityEvent", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "create_event",
                parameters = buildJsonObject {
                    put("p_community_id", communityId)
                    put("p_title", title.trim())
                    put("p_description", description.trim())
                    put("p_starts_at", startsAtIso)
                    put("p_event_timezone", eventTimezone.trim().ifBlank { "UTC" })
                    put("p_location_text", locationText.trim())
                }
            ).data.trim().trim('"')
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { Result.failure(IllegalStateException(CommunityMath.mapCommunityError(it.message))) }
        )
    }

    suspend fun setRsvp(eventId: String, status: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(eventId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid event is required."))
        }

        ResilienceGuardian.executeSupabaseCall("setCommunityEventRsvp", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "set_rsvp",
                parameters = buildJsonObject {
                    put("p_event_id", eventId)
                    put("p_status", status)
                }
            )
            Unit
        }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { Result.failure(IllegalStateException(CommunityMath.mapCommunityError(it.message))) }
        )
    }

    suspend fun loadMembers(communityId: String): Result<List<CommunityMember>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Backend is not configured."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in required."))
        if (!isUuid(communityId)) {
            return@withContext Result.failure(IllegalArgumentException("Valid community is required."))
        }

        ResilienceGuardian.executeSupabaseCall("loadCommunityMembers", maxTransientRetries = 1) {
            val dtos = client.postgrest.from("community_members")
                .select {
                    filter { eq("community_id", communityId) }
                    order("joined_at", Order.ASCENDING)
                    limit(200)
                }
                .decodeList<CommunityMemberDto>()
            val profiles = fetchProfilesByIds(dtos.map { it.userId })
            dtos.map { dto ->
                val p = profiles[dto.userId]
                CommunityMember(
                    communityId = dto.communityId,
                    userId = dto.userId,
                    displayName = p?.displayName?.ifBlank { "Member" } ?: "Member",
                    handle = p?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "",
                    avatarUrl = p?.avatarUrl.orEmpty(),
                    role = dto.role,
                    status = dto.status,
                    joinedAt = dto.joinedAt
                )
            }
        }
    }

    suspend fun reportCommunityContent(
        subjectUserId: String,
        reasonCode: String,
        itemRef: String,
        itemText: String
    ): Result<String> {
        return SupabaseSocialRepository.getInstance().submitSafetyReport(
            subjectUserId = subjectUserId,
            reasonCode = reasonCode,
            itemKind = "text",
            itemRef = itemRef,
            itemText = itemText,
            contextKind = "profile"
        )
    }

    companion object {
        @Volatile
        private var instance: CommunityRepository? = null

        fun getInstance(): CommunityRepository {
            return instance ?: synchronized(this) {
                instance ?: CommunityRepository().also { instance = it }
            }
        }
    }
}
