package co.znxdnd.echotalk.data.chat

import co.znxdnd.echotalk.data.presence.PresenceRules
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.AppDispatchers
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class ActiveSessionDto(
    val id: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("last_active_at") val lastActiveAt: String? = null,
    @SerialName("is_this_device") val isThisDevice: Boolean = false
)

@Serializable
data class SavedMessageDto(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("message_type") val messageType: String = "text",
    val body: String? = null,
    @SerialName("media_url") val mediaUrl: String? = null,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class SharedQueueItemDto(
    val id: String = "",
    @SerialName("track_ref") val trackRef: String = "",
    val title: String = "",
    @SerialName("added_by") val addedBy: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

object ChatRpcService {

    suspend fun setPinnedMessage(partnerId: String, messageId: String?): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                SupabaseClientProvider.requireClient().postgrest.rpc(
                    function = "chat_set_pinned_message",
                    parameters = buildJsonObject {
                        put("p_partner", partnerId)
                        if (messageId == null) put("p_message", JsonNull) else put("p_message", messageId)
                    }
                )
                Unit
            }
        }

    suspend fun setMute(partnerId: String, untilIso: String?): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                SupabaseClientProvider.requireClient().postgrest.rpc(
                    function = "chat_set_mute",
                    parameters = buildJsonObject {
                        put("p_partner", partnerId)
                        if (untilIso == null) put("p_until", JsonNull) else put("p_until", untilIso)
                    }
                )
                Unit
            }
        }

    suspend fun setMarkedUnread(partnerId: String, markedUnread: Boolean): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                SupabaseClientProvider.requireClient().postgrest.rpc(
                    function = "chat_set_marked_unread",
                    parameters = buildJsonObject {
                        put("p_partner", partnerId)
                        put("p_value", markedUnread)
                    }
                )
                Unit
            }
        }

    suspend fun setDisappearing(partnerId: String, seconds: Int?): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                SupabaseClientProvider.requireClient().postgrest.rpc(
                    function = "chat_set_disappearing",
                    parameters = buildJsonObject {
                        put("p_partner", partnerId)
                        if (seconds == null) put("p_seconds", JsonNull) else put("p_seconds", seconds)
                    }
                )
                Unit
            }
        }

    suspend fun listSavedMessages(limit: Int = 50, beforeIso: String? = null): Result<List<SavedMessageDto>> =
        withContext(AppDispatchers.io) {
            runCatching {
                val res = SupabaseClientProvider.requireClient().postgrest.rpc(
                    function = "saved_messages_list",
                    parameters = buildJsonObject {
                        put("p_limit", limit)
                        if (beforeIso == null) put("p_before", JsonNull) else put("p_before", beforeIso)
                    }
                )
                SupabaseClientProvider.json.decodeFromString<List<SavedMessageDto>>(res.data)
            }
        }

    suspend fun addSavedMessage(messageType: String, body: String?, mediaUrl: String?): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                val client = SupabaseClientProvider.requireClient()
                val uid = client.auth.currentUserOrNull()?.id ?: error("Sign in first")
                client.postgrest.from("saved_messages").insert(
                    buildJsonObject {
                        put("user_id", uid)
                        put("message_type", messageType)
                        if (body != null) put("body", body) else put("body", JsonNull)
                        if (mediaUrl != null) put("media_url", mediaUrl) else put("media_url", JsonNull)
                    }
                )
                Unit
            }
        }

    suspend fun deleteSavedMessage(id: String): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                SupabaseClientProvider.requireClient().postgrest.from("saved_messages").delete {
                    filter { eq("id", id) }
                }
                Unit
            }
        }

    suspend fun addToSharedQueue(partnerId: String, trackRef: String, title: String): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                SupabaseClientProvider.requireClient().postgrest.rpc(
                    function = "shared_queue_add",
                    parameters = buildJsonObject {
                        put("p_partner", partnerId)
                        put("p_track_ref", trackRef)
                        put("p_title", title)
                    }
                )
                Unit
            }
        }

    suspend fun listSharedQueue(partnerId: String): Result<List<SharedQueueItemDto>> =
        withContext(AppDispatchers.io) {
            runCatching {
                val res = SupabaseClientProvider.requireClient().postgrest.rpc(
                    function = "shared_queue_list",
                    parameters = buildJsonObject { put("p_partner", partnerId) }
                )
                SupabaseClientProvider.json.decodeFromString<List<SharedQueueItemDto>>(res.data)
            }
        }

    suspend fun createRoomPoll(
        roomId: String,
        question: String,
        options: List<String>,
        closesAtIso: String?
    ): Result<Unit> = withContext(AppDispatchers.io) {
        runCatching {
            val validationError = RoomPollValidator.validate(question, options, null)
            require(validationError == null) { validationError ?: "Invalid poll" }
            SupabaseClientProvider.requireClient().postgrest.rpc(
                function = "room_poll_create",
                parameters = buildJsonObject {
                    put("p_room", roomId)
                    put("p_question", question.trim())
                    put("p_options", JsonArray(options.map { JsonPrimitive(it.trim()) }))
                    if (closesAtIso == null) put("p_closes_at", JsonNull) else put("p_closes_at", closesAtIso)
                }
            )
            Unit
        }
    }

    suspend fun voteRoomPoll(pollId: String, optionId: String): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                SupabaseClientProvider.requireClient().postgrest.rpc(
                    function = "room_poll_vote",
                    parameters = buildJsonObject {
                        put("p_poll", pollId)
                        put("p_option", optionId)
                    }
                )
                Unit
            }
        }

    suspend fun roomPollResults(pollId: String): Result<String> =
        withContext(AppDispatchers.io) {
            runCatching {
                SupabaseClientProvider.requireClient().postgrest.rpc(
                    function = "room_poll_results",
                    parameters = buildJsonObject { put("p_poll", pollId) }
                ).data
            }
        }

    suspend fun updateStatusLine(
        currentStatus: String,
        rawText: String,
        currentVisibility: String
    ): Result<Unit> = withContext(AppDispatchers.io) {
        runCatching {
            val cleanText = PresenceRules.sanitizeCustomText(rawText)
            SupabaseClientProvider.requireClient().postgrest.rpc(
                function = "presence_set",
                parameters = buildJsonObject {
                    put("p_status", currentStatus)
                    put("p_text", cleanText)
                    put("p_minutes", JsonNull)
                    put("p_visibility", currentVisibility)
                }
            )
            Unit
        }
    }

    suspend fun updateAvatarVisibility(visibility: AvatarVisibility): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                val client = SupabaseClientProvider.requireClient()
                val uid = client.auth.currentUserOrNull()?.id ?: error("Sign in first")
                client.postgrest.from("profiles").update(
                    buildJsonObject { put("avatar_visibility", visibility.storedValue) }
                ) { filter { eq("id", uid) } }
                Unit
            }
        }

    suspend fun updateCallPermissions(permission: CallPermission): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                val client = SupabaseClientProvider.requireClient()
                val uid = client.auth.currentUserOrNull()?.id ?: error("Sign in first")
                client.postgrest.from("profiles").update(
                    buildJsonObject { put("call_permissions", permission.storedValue) }
                ) { filter { eq("id", uid) } }
                Unit
            }
        }

    suspend fun listActiveSessions(): Result<List<ActiveSessionDto>> =
        withContext(AppDispatchers.io) {
            runCatching {
                val res = SupabaseClientProvider.requireClient().postgrest.rpc("my_active_sessions")
                SupabaseClientProvider.json.decodeFromString<List<ActiveSessionDto>>(res.data)
            }
        }

    suspend fun endSession(sessionId: String): Result<Unit> =
        withContext(AppDispatchers.io) {
            runCatching {
                SupabaseClientProvider.requireClient().postgrest.rpc(
                    function = "end_my_session",
                    parameters = buildJsonObject { put("p_session", sessionId) }
                )
                Unit
            }
        }
}
