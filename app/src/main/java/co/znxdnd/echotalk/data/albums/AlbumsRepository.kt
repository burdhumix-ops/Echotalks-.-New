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
        val bytes = encodeWebp(context, photoUri).getOrElse { return@withContext Result.failure(it) }
        val path = "$uid/${UUID.randomUUID()}.webp"
        val uploadResult = ResilienceGuardian.executeSupabaseCall("albumUpload", maxTransientRetries = 0) {
            client.storage.from(BUCKET_ALBUM_MEDIA).upload(path, bytes) {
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
        ResilienceGuardian.executeSupabaseCall("albumSignedUrl", maxTransientRetries = 0) {
            val url = client.storage.from(BUCKET_ALBUM_MEDIA)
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
            while (bounds.outWidth / (sample * 2) >= AlbumRules.MAX_IMAGE_LONGEST_SIDE ||
                bounds.outHeight / (sample * 2) >= AlbumRules.MAX_IMAGE_LONGEST_SIDE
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
            scaled = if (maxDim > AlbumRules.MAX_IMAGE_LONGEST_SIDE) {
                val ratio = AlbumRules.MAX_IMAGE_LONGEST_SIDE.toFloat() / maxDim.toFloat()
                Bitmap.createScaledBitmap(
                    oriented,
                    (oriented.width * ratio).toInt().coerceAtLeast(1),
                    (oriented.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else oriented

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
                    if (bytes.size.toLong() in 1L..AlbumRules.MAX_PHOTO_BYTES) {
                        return Result.success(bytes)
                    }
                }
                quality -= 10
            }
            Result.failure(IllegalArgumentException("Photo is too large to upload."))
        } catch (_: Throwable) {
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
