package co.znxdnd.echotalk.data.moments

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

@Serializable
data class MomentItem(
    val id: String = "",
    @SerialName("author_id") val authorId: String = "",
    @SerialName("author_name") val authorName: String = "",
    val body: String = "",
    @SerialName("media_path") val mediaPath: String? = null,
    val visibility: String = "everyone",
    val archived: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("reaction_count") val reactionCount: Int = 0,
    @SerialName("reply_count") val replyCount: Int = 0,
    @SerialName("my_reaction") val myReaction: String? = null,
    @SerialName("is_mine") val isMine: Boolean = false
)

@Serializable
data class MomentReplyItem(
    val id: String = "",
    @SerialName("moment_id") val momentId: String = "",
    @SerialName("author_id") val authorId: String = "",
    @SerialName("author_name") val authorName: String = "",
    val body: String = "",
    @SerialName("created_at") val createdAt: String? = null
)

class MomentsRepository private constructor() {

    companion object {
        const val BUCKET_MOMENT_MEDIA = "moment-media"
        private val CONTENT_TYPE_WEBP = ContentType("image", "webp")

        @Volatile
        private var instance: MomentsRepository? = null

        fun getInstance(): MomentsRepository =
            instance ?: synchronized(this) {
                instance ?: MomentsRepository().also { instance = it }
            }
    }

    private data class CachedSignedUrl(val url: String, val expiresAtMs: Long)
    private val signedUrlCache = ConcurrentHashMap<String, CachedSignedUrl>()

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun feed(limit: Int = 40, before: String? = null): Result<List<MomentItem>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))

        ResilienceGuardian.executeSupabaseCall("momentFeed", maxTransientRetries = 1) {
            client.postgrest.rpc(
                function = "moment_feed",
                parameters = buildJsonObject {
                    put("p_limit", limit)
                    if (!before.isNullOrBlank()) put("p_before", before) else put("p_before", JsonNull)
                }
            ).decodeList<MomentItem>()
        }
    }

    suspend fun create(
        context: Context,
        body: String,
        photoUri: Uri?,
        visibility: String = "everyone"
    ): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        val uid = currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val cleanBody = body.trim()
        if (!MomentRules.isValidBody(cleanBody, hasPhoto = photoUri != null)) {
            return@withContext Result.failure(IllegalArgumentException("Enter up to 280 characters or attach a photo."))
        }
        val cleanVisibility = if (visibility == "friends") "friends" else "everyone"

        var uploadedPath: String? = null
        if (photoUri != null) {
            val mime = runCatching { context.contentResolver.getType(photoUri)?.lowercase() }.getOrNull()
            if (mime != null && !co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.isSupportedMimeOrNull(mime) && !mime.startsWith("image/")) {
                return@withContext Result.failure(IllegalArgumentException("Please choose a JPEG, PNG, WebP, or HEIC image."))
            }
            val encoded = co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.encodeUriToLimit(
                context = context,
                uri = photoUri,
                maxLongSide = MomentRules.MAX_IMAGE_LONGEST_SIDE,
                targetMaxBytes = 2 * 1024 * 1024,
                hardMaxBytes = 3 * 1024 * 1024,
                preferredCodec = co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.OutputCodec.WEBP,
                startQuality = 85,
                minQuality = 40
            ).getOrElse { err ->
                return@withContext Result.failure(err)
            }
            if (!MomentRules.isValidPhotoSize(encoded.bytes.size.toLong())) {
                return@withContext Result.failure(IllegalArgumentException("Photo must be 3 MB or smaller."))
            }
            val path = "$uid/${UUID.randomUUID()}.${encoded.extension}"
            val parsedType = runCatching { ContentType.parse(encoded.mimeType) }.getOrDefault(CONTENT_TYPE_WEBP)
            val uploadResult = co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.executeWithRetry("momentUpload") {
                client.storage.from(BUCKET_MOMENT_MEDIA).upload(path, encoded.bytes) {
                    upsert = false
                    contentType = parsedType
                }
                Unit
            }
            if (uploadResult.isFailure) {
                return@withContext Result.failure(
                    IllegalStateException(
                        co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.mapFriendlyError(
                            uploadResult.exceptionOrNull(),
                            "Could not upload photo. Please try again."
                        )
                    )
                )
            }
            uploadedPath = path
        }

        val createResult = ResilienceGuardian.executeSupabaseCall("momentCreate", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "moment_create",
                parameters = buildJsonObject {
                    put("p_body", cleanBody)
                    if (uploadedPath != null) put("p_media_path", uploadedPath) else put("p_media_path", JsonNull)
                    put("p_visibility", cleanVisibility)
                }
            ).data.trim().trim('"')
        }

        if (createResult.isFailure && uploadedPath != null) {
            runCatching { client.storage.from(BUCKET_MOMENT_MEDIA).delete(uploadedPath) }
        }
        createResult
    }

    suspend fun react(momentId: String, kind: String): Result<String?> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        if (!MomentRules.isValidReaction(kind)) {
            return@withContext Result.failure(IllegalArgumentException("Unsupported reaction."))
        }
        ResilienceGuardian.executeSupabaseCall("momentReact", maxTransientRetries = 0) {
            val raw = client.postgrest.rpc(
                function = "moment_react",
                parameters = buildJsonObject {
                    put("p_moment", momentId)
                    put("p_kind", kind)
                }
            ).data.trim().trim('"')
            raw.takeIf { it.isNotBlank() && it != "null" }
        }
    }

    suspend fun reply(momentId: String, body: String): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val clean = body.trim()
        if (!MomentRules.isValidReply(clean)) {
            return@withContext Result.failure(IllegalArgumentException("Reply must be 1 to 500 characters."))
        }
        ResilienceGuardian.executeSupabaseCall("momentReply", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "moment_reply",
                parameters = buildJsonObject {
                    put("p_moment", momentId)
                    put("p_body", clean)
                }
            ).data.trim().trim('"')
        }
    }

    suspend fun replies(momentId: String, limit: Int = 50): Result<List<MomentReplyItem>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("momentReplies", maxTransientRetries = 1) {
            client.postgrest.rpc(
                function = "moment_replies_list",
                parameters = buildJsonObject {
                    put("p_moment", momentId)
                    put("p_limit", limit)
                }
            ).decodeList<MomentReplyItem>()
        }
    }

    suspend fun archive(momentId: String, archived: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("momentArchive", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "moment_archive",
                parameters = buildJsonObject {
                    put("p_moment", momentId)
                    put("p_archived", archived)
                }
            )
            Unit
        }
    }

    suspend fun delete(momentId: String, mediaPath: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val res = ResilienceGuardian.executeSupabaseCall("momentDelete", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "moment_delete",
                parameters = buildJsonObject {
                    put("p_moment", momentId)
                }
            )
            Unit
        }
        if (res.isSuccess && !mediaPath.isNullOrBlank()) {
            runCatching { client.storage.from(BUCKET_MOMENT_MEDIA).delete(mediaPath) }
            signedUrlCache.remove(mediaPath)
        }
        res
    }

    private fun pruneSignedUrlCacheIfNeeded(nowMs: Long) {
        if (signedUrlCache.size < 250) return
        signedUrlCache.entries
            .filter { nowMs >= it.value.expiresAtMs - 60_000L }
            .map { it.key }
            .forEach { signedUrlCache.remove(it) }
        val overflow = signedUrlCache.size - 249
        if (overflow > 0) {
            signedUrlCache.entries
                .sortedBy { it.value.expiresAtMs }
                .take(overflow)
                .forEach { signedUrlCache.remove(it.key) }
        }
    }

    suspend fun signedUrl(mediaPath: String): Result<String> = withContext(Dispatchers.IO) {
        if (mediaPath.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Missing photo path."))
        }
        val now = System.currentTimeMillis()
        signedUrlCache[mediaPath]?.let { cached ->
            if (now < cached.expiresAtMs - 60_000L) {
                return@withContext Result.success(cached.url)
            } else {
                signedUrlCache.remove(mediaPath)
            }
        }
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("momentSignedUrl", maxTransientRetries = 0) {
            val url = client.storage.from(BUCKET_MOMENT_MEDIA)
                .createSignedUrl(path = mediaPath, expiresIn = 3600.seconds)
            pruneSignedUrlCacheIfNeeded(now)
            signedUrlCache[mediaPath] = CachedSignedUrl(url, now + 3_600_000L)
            url
        }
    }
}
