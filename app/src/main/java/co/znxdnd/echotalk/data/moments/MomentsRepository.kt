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
            val mime = context.contentResolver.getType(photoUri)?.lowercase()
            if (mime != null && mime !in MomentRules.ALLOWED_MIME_TYPES && !mime.startsWith("image/")) {
                return@withContext Result.failure(IllegalArgumentException("Please choose a JPEG, PNG, or WebP image."))
            }
            val bytes = encodeWebp(context, photoUri).getOrElse { err ->
                return@withContext Result.failure(err)
            }
            if (!MomentRules.isValidPhotoSize(bytes.size.toLong())) {
                return@withContext Result.failure(IllegalArgumentException("Photo must be 3 MB or smaller."))
            }
            val path = "$uid/${UUID.randomUUID()}.webp"
            val uploadResult = ResilienceGuardian.executeSupabaseCall("momentUpload", maxTransientRetries = 0) {
                client.storage.from(BUCKET_MOMENT_MEDIA).upload(path, bytes) {
                    upsert = false
                    contentType = CONTENT_TYPE_WEBP
                }
                Unit
            }
            if (uploadResult.isFailure) {
                return@withContext Result.failure(
                    uploadResult.exceptionOrNull() ?: IllegalStateException("Could not upload photo.")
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

    suspend fun signedUrl(mediaPath: String): Result<String> = withContext(Dispatchers.IO) {
        if (mediaPath.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Missing photo path."))
        }
        val now = System.currentTimeMillis()
        signedUrlCache[mediaPath]?.let { cached ->
            if (now < cached.expiresAtMs - 60_000L) {
                return@withContext Result.success(cached.url)
            }
        }
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("momentSignedUrl", maxTransientRetries = 0) {
            val url = client.storage.from(BUCKET_MOMENT_MEDIA)
                .createSignedUrl(path = mediaPath, expiresIn = 3600.seconds)
            signedUrlCache[mediaPath] = CachedSignedUrl(url, now + 3_600_000L)
            url
        }
    }

    private fun encodeWebp(context: Context, uri: Uri): Result<ByteArray> {
        var decoded: Bitmap? = null
        var oriented: Bitmap? = null
        var scaled: Bitmap? = null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return Result.failure(IllegalArgumentException("Could not read this image."))
            }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= MomentRules.MAX_IMAGE_LONGEST_SIDE ||
                bounds.outHeight / (sample * 2) >= MomentRules.MAX_IMAGE_LONGEST_SIDE
            ) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
            decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return Result.failure(IllegalStateException("Could not load this image."))

            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                runCatching { ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            oriented = rotateBitmapIfNeeded(decoded, orientation)
            val maxDim = maxOf(oriented.width, oriented.height)
            scaled = if (maxDim > MomentRules.MAX_IMAGE_LONGEST_SIDE) {
                val ratio = MomentRules.MAX_IMAGE_LONGEST_SIDE.toFloat() / maxDim.toFloat()
                Bitmap.createScaledBitmap(
                    oriented,
                    (oriented.width * ratio).toInt().coerceAtLeast(1),
                    (oriented.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                oriented
            }

            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            var quality = 85
            while (quality >= 40) {
                val out = ByteArrayOutputStream()
                if (scaled.compress(format, quality, out)) {
                    val bytes = out.toByteArray()
                    if (MomentRules.isValidPhotoSize(bytes.size.toLong())) {
                        return Result.success(bytes)
                    }
                }
                quality -= 10
            }
            Result.failure(IllegalArgumentException("Photo is too large to upload."))
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Could not prepare this photo."))
        } finally {
            if (scaled != null && scaled !== oriented && scaled !== decoded) scaled.recycle()
            if (oriented != null && oriented !== decoded) oriented.recycle()
            decoded?.recycle()
        }
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
