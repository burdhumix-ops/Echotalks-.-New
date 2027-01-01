package co.znxdnd.echotalk.data.albums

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
data class AlbumPhoto(
    val id: String = "",
    @SerialName("media_path") val mediaPath: String = "",
    val caption: String? = null
)

@Serializable
data class ProfileAlbum(
    val id: String = "",
    val title: String = "",
    val visibility: String = "everyone",
    val position: Int = 0,
    val photos: List<AlbumPhoto> = emptyList()
)

class AlbumsRepository private constructor() {

    companion object {
        const val BUCKET_ALBUM_MEDIA = "album-media"
        private val CONTENT_TYPE_WEBP = ContentType("image", "webp")

        @Volatile
        private var instance: AlbumsRepository? = null

        fun getInstance(): AlbumsRepository =
            instance ?: synchronized(this) {
                instance ?: AlbumsRepository().also { instance = it }
            }
    }

    private data class CachedSignedUrl(val url: String, val expiresAtMs: Long)
    private val signedUrlCache = ConcurrentHashMap<String, CachedSignedUrl>()

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun albumsFor(userId: String): Result<List<ProfileAlbum>> = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext Result.success(emptyList())
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("albumsFor", maxTransientRetries = 1) {
            client.postgrest.rpc(
                function = "albums_for",
                parameters = buildJsonObject {
                    put("p_user", userId)
                }
            ).decodeList<ProfileAlbum>()
                .sortedBy { it.position }
        }
    }

    suspend fun create(title: String, visibility: String = "everyone"): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val clean = title.trim()
        if (!AlbumRules.isValidTitle(clean)) {
            return@withContext Result.failure(IllegalArgumentException("Album title must be 1 to 60 characters."))
        }
        val cleanVis = if (visibility in setOf("everyone", "friends", "only_me")) visibility else "everyone"
        ResilienceGuardian.executeSupabaseCall("albumCreate", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "album_create",
                parameters = buildJsonObject {
                    put("p_title", clean)
                    put("p_visibility", cleanVis)
                }
            ).data.trim().trim('"')
        }
    }

    suspend fun update(albumId: String, title: String, visibility: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val clean = title.trim()
        if (!AlbumRules.isValidTitle(clean)) {
            return@withContext Result.failure(IllegalArgumentException("Album title must be 1 to 60 characters."))
        }
        val cleanVis = if (visibility in setOf("everyone", "friends", "only_me")) visibility else "everyone"
        ResilienceGuardian.executeSupabaseCall("albumUpdate", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "album_update",
                parameters = buildJsonObject {
                    put("p_id", albumId)
                    put("p_title", clean)
                    put("p_visibility", cleanVis)
                }
            )
            Unit
        }
    }

    suspend fun delete(albumId: String, mediaPaths: List<String> = emptyList()): Result<Unit> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
            val res = ResilienceGuardian.executeSupabaseCall("albumDelete", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "album_delete",
                    parameters = buildJsonObject {
                        put("p_id", albumId)
                    }
                )
                Unit
            }
            if (res.isSuccess) {
                mediaPaths.forEach { path ->
                    if (path.isNotBlank()) {
                        runCatching { client.storage.from(BUCKET_ALBUM_MEDIA).delete(path) }
                        signedUrlCache.remove(path)
                    }
                }
            }
            res
        }

    suspend fun addPhoto(
        context: Context,
        albumId: String,
        photoUri: Uri,
        caption: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        val uid = currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val cleanCaption = caption?.trim()?.takeIf { it.isNotEmpty() }
        if (!AlbumRules.isValidCaption(cleanCaption)) {
            return@withContext Result.failure(IllegalArgumentException("Caption must be 140 characters or fewer."))
        }
        val encoded = co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.encodeUriToLimit(
            context = context,
            uri = photoUri,
            maxLongSide = AlbumRules.MAX_IMAGE_LONGEST_SIDE,
            targetMaxBytes = AlbumRules.MAX_PHOTO_BYTES.toInt().coerceAtMost(3 * 1024 * 1024),
            hardMaxBytes = AlbumRules.MAX_PHOTO_BYTES.toInt().coerceAtMost(4 * 1024 * 1024),
            preferredCodec = co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.OutputCodec.WEBP,
            startQuality = 85,
            minQuality = 40
        ).getOrElse { return@withContext Result.failure(it) }
        val path = "$uid/${UUID.randomUUID()}.${encoded.extension}"
        val parsedType = runCatching { ContentType.parse(encoded.mimeType) }.getOrDefault(CONTENT_TYPE_WEBP)
        val uploadResult = co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.executeWithRetry("albumUpload") {
            client.storage.from(BUCKET_ALBUM_MEDIA).upload(path, encoded.bytes) {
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

        val addResult = ResilienceGuardian.executeSupabaseCall("albumAddPhoto", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "album_add_photo",
                parameters = buildJsonObject {
                    put("p_album", albumId)
                    put("p_path", path)
                    if (cleanCaption != null) put("p_caption", cleanCaption) else put("p_caption", JsonNull)
                }
            ).data.trim().trim('"')
        }
        if (addResult.isFailure) {
            runCatching { client.storage.from(BUCKET_ALBUM_MEDIA).delete(path) }
        }
        addResult
    }

    suspend fun removePhoto(photoId: String, mediaPath: String? = null): Result<Unit> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
            val res = ResilienceGuardian.executeSupabaseCall("albumRemovePhoto", maxTransientRetries = 0) {
                client.postgrest.rpc(
                    function = "album_remove_photo",
                    parameters = buildJsonObject {
                        put("p_photo", photoId)
                    }
                )
                Unit
            }
            if (res.isSuccess && !mediaPath.isNullOrBlank()) {
                runCatching { client.storage.from(BUCKET_ALBUM_MEDIA).delete(mediaPath) }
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
        ResilienceGuardian.executeSupabaseCall("albumSignedUrl", maxTransientRetries = 0) {
            val url = client.storage.from(BUCKET_ALBUM_MEDIA)
                .createSignedUrl(path = mediaPath, expiresIn = 3600.seconds)
            pruneSignedUrlCacheIfNeeded(now)
            signedUrlCache[mediaPath] = CachedSignedUrl(url, now + 3_600_000L)
            url
        }
    }
}
