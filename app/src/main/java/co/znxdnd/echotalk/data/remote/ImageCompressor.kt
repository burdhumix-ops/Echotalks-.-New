package co.znxdnd.echotalk.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import co.znxdnd.echotalk.data.media.ReliableImageUploadEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Compresses and downscales user-selected images on Dispatchers.IO before uploading to
 * Supabase Free Storage (`profile-images` bucket, 1 MB strict limit).
 * Targets <= 720px longest side and <= 300 KB payload to protect free-tier egress & storage.
 */
object ImageCompressor {

    const val MAX_DIMENSION_PX = 720
    const val TARGET_MAX_BYTES = 300 * 1024 // 300 KB
    const val HARD_MAX_BYTES = 1024 * 1024 - 1024 // < 1 MB bucket cap

    private val ALLOWED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/heic",
        "image/heif"
    )

    data class CompressedImage(
        val bytes: ByteArray,
        val mimeType: String,
        val extension: String,
        val width: Int,
        val height: Int
    )

    fun isSupportedMimeType(mimeType: String?): Boolean {
        if (mimeType.isNullOrBlank()) return true // Some URIs omit MIME until decoded
        return ALLOWED_MIME_TYPES.contains(mimeType.lowercase().substringBefore(';').trim())
    }

    fun calculateTargetDimensions(width: Int, height: Int, maxDim: Int = MAX_DIMENSION_PX): Pair<Int, Int> =
        ReliableImageUploadEngine.calculateTargetDimensions(width, height, maxDim)

    suspend fun compressUri(context: Context, uri: Uri): Result<CompressedImage> = withContext(Dispatchers.IO) {
        val detectedMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        if (!isSupportedMimeType(detectedMime)) {
            return@withContext Result.failure(
                IllegalArgumentException("Unsupported image format ($detectedMime). Please choose a JPEG, PNG, WebP, or HEIC image.")
            )
        }
        ReliableImageUploadEngine.encodeUriToLimit(
            context = context,
            uri = uri,
            maxLongSide = MAX_DIMENSION_PX,
            targetMaxBytes = TARGET_MAX_BYTES,
            hardMaxBytes = HARD_MAX_BYTES,
            preferredCodec = ReliableImageUploadEngine.OutputCodec.JPEG,
            startQuality = 86,
            minQuality = 30
        ).map { encoded ->
            CompressedImage(
                bytes = encoded.bytes,
                mimeType = encoded.mimeType,
                extension = encoded.extension,
                width = encoded.width,
                height = encoded.height
            )
        }
    }

    fun compressBitmapToLimit(
        bitmap: Bitmap,
        targetMaxBytes: Int = TARGET_MAX_BYTES
    ): ByteArray {
        return ReliableImageUploadEngine.encodeBitmapAdaptively(
            source = bitmap,
            targetMaxBytes = targetMaxBytes,
            hardMaxBytes = HARD_MAX_BYTES,
            preferredCodec = ReliableImageUploadEngine.OutputCodec.JPEG,
            startQuality = 86,
            minQuality = 30
        ).map { it.bytes }.getOrElse {
            ReliableImageUploadEngine.compressWithQualityLadder(
                bitmap = bitmap,
                format = Bitmap.CompressFormat.JPEG,
                targetMaxBytes = targetMaxBytes,
                startQuality = 86,
                minQuality = 30,
                step = 8
            )
        }
    }
}
