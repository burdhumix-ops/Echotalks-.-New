package co.znxdnd.echotalk.data.experience

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.time.Duration.Companion.hours

@Serializable
data class FriendshipWeatherInfo(
    val enabled: Boolean = false,
    val state: String? = null,
    @SerialName("days_since_contact") val daysSinceContact: Int? = null
)

@Serializable
data class MoodBoardItem(
    val id: String = "",
    val kind: String = "note",
    @SerialName("text_value") val textValue: String? = null,
    @SerialName("media_path") val mediaPath: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("is_mine") val isMine: Boolean = false,
    @SerialName("added_by_name") val addedByName: String = "",
    val signedUrl: String? = null
)

@Serializable
data class SentTimeCapsule(
    val id: String = "",
    @SerialName("recipient_name") val recipientName: String = "",
    val subject: String = "",
    @SerialName("open_at") val openAt: String = "",
    @SerialName("created_at") val createdAt: String = "",
    val status: String = "waiting"
)

@Serializable
data class QuietRoomSession(
    val id: String = "",
    val status: String = "invited",
    val minutes: Int = 25,
    @SerialName("starts_at") val startsAt: String? = null,
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("i_am_host") val iAmHost: Boolean = false,
    @SerialName("other_name") val otherName: String = ""
)

@Serializable
data class SharedPlaylistItem(
    val id: String = "",
    @SerialName("track_ref") val trackRef: String = "",
    val title: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("is_mine") val isMine: Boolean = false,
    @SerialName("added_by_name") val addedByName: String = ""
)

/**
 * Repository for all EchoTalks Experience Features using exact server RPC names.
 * Never logs user ids, names, notes, messages, letters, capsules, track references, or board items.
 */
class ExperienceFeaturesRepository private constructor() {

    @Volatile
    private var openedDueCheckedThisSession = false

    fun resetSessionFlags() {
        openedDueCheckedThisSession = false
    }

    // --- Friendship Weather ---

    suspend fun getFriendshipWeather(friendId: String): Result<FriendshipWeatherInfo?> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("friendship_weather", maxTransientRetries = 1) {
                val raw = client.postgrest.rpc(
                    function = "friendship_weather",
                    parameters = buildJsonObject { put("p_friend", friendId.trim()) }
                ).data.trim()
                if (raw.isBlank() || raw == "null") null
                else SupabaseClientProvider.json.decodeFromString<FriendshipWeatherInfo>(raw)
            }
        }

    // --- Mood Boards ---

    suspend fun getOrCreateMoodBoard(friendId: String): Result<String> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("mood_board_get_or_create", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "mood_board_get_or_create",
                    parameters = buildJsonObject { put("p_friend", friendId.trim()) }
                ).data.trim().trim('"')
            }
        }

    suspend fun listMoodBoardItems(boardId: String): Result<List<MoodBoardItem>> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("mood_board_items_list", maxTransientRetries = 1) {
                val raw = client.postgrest.rpc(
                    function = "mood_board_items_list",
                    parameters = buildJsonObject { put("p_board", boardId.trim()) }
                ).data.trim()
                val items = if (raw.isBlank() || raw == "null") {
                    emptyList()
                } else {
                    SupabaseClientProvider.json.decodeFromString<List<MoodBoardItem>>(raw)
                }
                val bucket = client.storage.from(ExperienceFeatureRules.MOOD_BOARD_BUCKET)
                items.map { item ->
                    val path = item.mediaPath
                    if (item.kind == "photo" && !path.isNullOrBlank()) {
                        val url = runCatching {
                            bucket.createSignedUrl(path = path, expiresIn = 1.hours)
                        }.getOrNull()
                        item.copy(signedUrl = url)
                    } else {
                        item
                    }
                }
            }
        }

    suspend fun addMoodBoardTextItem(
        boardId: String,
        kind: String,
        text: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanText = text.trim().take(ExperienceFeatureRules.MOOD_BOARD_MAX_TEXT)
        if (cleanText.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Enter some text first."))
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        ResilienceGuardian.executeSupabaseCall("mood_board_add_item", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "mood_board_add_item",
                parameters = buildJsonObject {
                    put("p_board", boardId.trim())
                    put("p_kind", kind)
                    put("p_text", cleanText)
                    put("p_media", "")
                }
            )
            Unit
        }
    }

    suspend fun addMoodBoardPhotoItem(
        context: Context,
        boardId: String,
        userId: String,
        uri: Uri,
        caption: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        val bytes = encodeToWebp(context, uri, ExperienceFeatureRules.MOOD_BOARD_PHOTO_MAX_SIDE_PX)
            ?: return@withContext Result.failure(IllegalStateException("Could not prepare that image."))
        val objectPath = "${userId.trim()}/${UUID.randomUUID()}.webp"
        val bucket = client.storage.from(ExperienceFeatureRules.MOOD_BOARD_BUCKET)
        val uploadResult = runCatching {
            bucket.upload(path = objectPath, data = bytes) { upsert = false }
        }
        if (uploadResult.isFailure) {
            return@withContext Result.failure(IllegalStateException("Could not upload the photo."))
        }
        val rpcResult = ResilienceGuardian.executeSupabaseCall("mood_board_add_item", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "mood_board_add_item",
                parameters = buildJsonObject {
                    put("p_board", boardId.trim())
                    put("p_kind", "photo")
                    put("p_text", caption.trim().take(ExperienceFeatureRules.MOOD_BOARD_MAX_TEXT))
                    put("p_media", objectPath)
                }
            )
            Unit
        }
        if (rpcResult.isFailure) {
            runCatching { bucket.delete(objectPath) }
        }
        rpcResult
    }

    suspend fun removeMoodBoardItem(itemId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("mood_board_remove_item", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "mood_board_remove_item",
                    parameters = buildJsonObject { put("p_item", itemId.trim()) }
                )
                Unit
            }
        }

    private fun encodeToWebp(context: Context, uri: Uri, maxSidePx: Int): ByteArray? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxSidePx * 2) {
                sample *= 2
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null
            val longest = max(decoded.width, decoded.height)
            val scaled = if (longest > maxSidePx) {
                val ratio = maxSidePx.toFloat() / longest.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }
            val out = ByteArrayOutputStream()
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            scaled.compress(format, 82, out)
            if (scaled !== decoded) decoded.recycle()
            scaled.recycle()
            out.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    // --- Time Capsules ---

    suspend fun createTimeCapsule(
        friendId: String,
        subject: String,
        body: String,
        openAtIso: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        ResilienceGuardian.executeSupabaseCall("time_capsule_create", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "time_capsule_create",
                parameters = buildJsonObject {
                    put("p_friend", friendId.trim())
                    put("p_subject", subject.trim())
                    put("p_body", body.trim())
                    put("p_open_at", openAtIso.trim())
                }
            ).data.trim().trim('"')
        }
    }

    suspend fun cancelTimeCapsule(capsuleId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("time_capsule_cancel", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "time_capsule_cancel",
                    parameters = buildJsonObject { put("p_id", capsuleId.trim()) }
                )
                Unit
            }
        }

    suspend fun listSentTimeCapsules(): Result<List<SentTimeCapsule>> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("time_capsules_sent", maxTransientRetries = 1) {
                val raw = client.postgrest.rpc(function = "time_capsules_sent").data.trim()
                if (raw.isBlank() || raw == "null") emptyList()
                else SupabaseClientProvider.json.decodeFromString<List<SentTimeCapsule>>(raw)
            }
        }

    suspend fun openDueTimeCapsulesOncePerSession(): Result<Int> =
        withContext(Dispatchers.IO) {
            if (openedDueCheckedThisSession) return@withContext Result.success(0)
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.success(0)
            openedDueCheckedThisSession = true
            ResilienceGuardian.executeSupabaseCall("time_capsules_open_due", maxTransientRetries = 0) {
                val raw = client.postgrest.rpc(function = "time_capsules_open_due").data.trim()
                raw.trim('"').toIntOrNull() ?: 0
            }
        }

    // --- Quiet Rooms ---

    suspend fun inviteQuietRoom(friendId: String, minutes: Int): Result<String> =
        withContext(Dispatchers.IO) {
            if (!ExperienceFeatureRules.isQuietRoomDurationAllowed(minutes)) {
                return@withContext Result.failure(IllegalArgumentException("Choose between 10 and 120 minutes."))
            }
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("quiet_invite", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "quiet_invite",
                    parameters = buildJsonObject {
                        put("p_friend", friendId.trim())
                        put("p_minutes", minutes)
                    }
                ).data.trim().trim('"')
            }
        }

    suspend fun respondQuietRoom(sessionId: String, accept: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("quiet_respond", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "quiet_respond",
                    parameters = buildJsonObject {
                        put("p_session", sessionId.trim())
                        put("p_accept", accept)
                    }
                )
                Unit
            }
        }

    suspend fun endQuietRoom(sessionId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("quiet_end", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "quiet_end",
                    parameters = buildJsonObject { put("p_session", sessionId.trim()) }
                )
                Unit
            }
        }

    suspend fun currentQuietRooms(): Result<List<QuietRoomSession>> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("quiet_current", maxTransientRetries = 1) {
                val raw = client.postgrest.rpc(function = "quiet_current").data.trim()
                if (raw.isBlank() || raw == "null") emptyList()
                else SupabaseClientProvider.json.decodeFromString<List<QuietRoomSession>>(raw)
            }
        }

    // --- Shared Playlist ---

    suspend fun getOrCreateSharedPlaylist(friendId: String): Result<String> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("shared_playlist_get_or_create", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "shared_playlist_get_or_create",
                    parameters = buildJsonObject { put("p_friend", friendId.trim()) }
                ).data.trim().trim('"')
            }
        }

    suspend fun listSharedPlaylistItems(playlistId: String): Result<List<SharedPlaylistItem>> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("shared_playlist_items_list", maxTransientRetries = 1) {
                val raw = client.postgrest.rpc(
                    function = "shared_playlist_items_list",
                    parameters = buildJsonObject { put("p_playlist", playlistId.trim()) }
                ).data.trim()
                if (raw.isBlank() || raw == "null") emptyList()
                else SupabaseClientProvider.json.decodeFromString<List<SharedPlaylistItem>>(raw)
            }
        }

    suspend fun addSharedPlaylistTrack(
        playlistId: String,
        trackRef: String,
        title: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        ResilienceGuardian.executeSupabaseCall("shared_playlist_add_track", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "shared_playlist_add_track",
                parameters = buildJsonObject {
                    put("p_playlist", playlistId.trim())
                    put("p_track_ref", trackRef.trim())
                    put("p_title", title.trim())
                }
            )
            Unit
        }
    }

    suspend fun removeSharedPlaylistTrack(itemId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("shared_playlist_remove_track", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "shared_playlist_remove_track",
                    parameters = buildJsonObject { put("p_item", itemId.trim()) }
                )
                Unit
            }
        }

    // --- Thank-you notes ---

    suspend fun sendThank(kind: String, refId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            ResilienceGuardian.executeSupabaseCall("thank_send", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "thank_send",
                    parameters = buildJsonObject {
                        put("p_kind", kind)
                        put("p_ref", refId.trim())
                    }
                )
                Unit
            }
        }

    suspend fun thankedForMe(kind: String, refId: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.success(false)
            ResilienceGuardian.executeSupabaseCall("thanked_for_me", maxTransientRetries = 1) {
                val raw = client.postgrest.rpc(
                    function = "thanked_for_me",
                    parameters = buildJsonObject {
                        put("p_kind", kind)
                        put("p_ref", refId.trim())
                    }
                ).data.trim()
                runCatching {
                    SupabaseClientProvider.json.parseToJsonElement(raw).jsonPrimitive.booleanOrNull
                }.getOrNull() ?: raw.equals("true", ignoreCase = true)
            }
        }

    companion object {
        @Volatile
        private var instance: ExperienceFeaturesRepository? = null

        fun getInstance(): ExperienceFeaturesRepository =
            instance ?: synchronized(this) {
                instance ?: ExperienceFeaturesRepository().also { instance = it }
            }
    }
}
