package co.znxdnd.echotalk.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

enum class ChatImageFormat(val mimeType: String, val extension: String) {
    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp"),
    GIF("image/gif", "gif"),
    HEIC("image/heic", "heic")
}

data class PreparedChatImage(
    val bytes: ByteArray,
    val safetyProbeBytes: ByteArray,
    val safetyProbeMimeType: String,
    val mimeType: String,
    val extension: String,
    val width: Int,
    val height: Int
)

data class PreparedBinaryUpload(
    val bytes: ByteArray,
    val mimeType: String,
    val extension: String
)

object ChatMediaPreparer {
    const val CHAT_MEDIA_MAX_BYTES: Long = 20L * 1024L * 1024L
    const val CHAT_IMAGE_MAX_LONG_SIDE: Int = 2048
    const val CHAT_IMAGE_JPEG_QUALITY: Int = 90
    const val CHAT_IMAGE_MAX_UPLOAD_BYTES: Int = 900 * 1024
    private const val SAFETY_PROBE_MAX_BYTES: Int = 900 * 1024
    private const val SAFETY_PROBE_MAX_SIDE: Int = 1024

    fun generateObjectPath(uid: String, extension: String): String {
        val cleanExt = extension.trim().trimStart('.').lowercase(Locale.US).ifBlank { "bin" }
        return "$uid/${UUID.randomUUID()}.$cleanExt"
    }

    fun detectImageFormat(mimeType: String?, header: ByteArray): ChatImageFormat? =
        when (ReliableImageUploadEngine.sniffFormat(mimeType, header)) {
            ReliableImageUploadEngine.DetectedFormat.JPEG -> ChatImageFormat.JPEG
            ReliableImageUploadEngine.DetectedFormat.PNG -> ChatImageFormat.PNG
            ReliableImageUploadEngine.DetectedFormat.WEBP -> ChatImageFormat.WEBP
            ReliableImageUploadEngine.DetectedFormat.GIF -> ChatImageFormat.GIF
            ReliableImageUploadEngine.DetectedFormat.HEIC -> ChatImageFormat.HEIC
            null -> null
        }

    fun exifTransformMatrix(exifOrientation: Int, scale: Float = 1f): Matrix {
        val m = Matrix()
        if (scale != 1f) {
            m.postScale(scale, scale)
        }
        when (exifOrientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                m.postRotate(90f)
                m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                m.postRotate(270f)
                m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
        }
        return m
    }

    fun calculateTargetDimensions(width: Int, height: Int, maxLongSide: Int): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return maxLongSide to maxLongSide
        val longest = max(width, height)
        if (longest <= maxLongSide) return width to height
        val scale = maxLongSide.toFloat() / longest.toFloat()
        return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
    }

    fun prepareChatImage(
        context: Context,
        uri: Uri,
        isDoodle: Boolean = false
    ): Result<PreparedChatImage> {
        return try {
            val resolver = context.contentResolver
            val rawBytes = ReliableImageUploadEngine.readBytesCapped(
                resolver = resolver,
                uri = uri,
                maxBytes = ReliableImageUploadEngine.MAX_RAW_IMAGE_BYTES
            ).getOrElse { return Result.failure(it) }

            val header = rawBytes.copyOfRange(0, minOf(16, rawBytes.size))
            val mime = runCatching { resolver.getType(uri) }.getOrNull()
            val format = detectImageFormat(mime, header)
                ?: return Result.failure(IllegalArgumentException("Unsupported image format. Please choose JPEG, PNG, WebP, GIF, or HEIC."))

            if (format == ChatImageFormat.GIF) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                val srcW = bounds.outWidth
                val srcH = bounds.outHeight
                if (srcW <= 0 || srcH <= 0) {
                    return Result.failure(IllegalArgumentException("Unsupported or unreadable GIF file."))
                }
                if (rawBytes.size.toLong() > CHAT_MEDIA_MAX_BYTES) {
                    return Result.failure(IllegalArgumentException("GIF is larger than the 20 MB limit."))
                }
                val firstFrame = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    ?: return Result.failure(IllegalArgumentException("Could not decode GIF image."))
                val probe = buildSafetyProbeJpeg(firstFrame)
                firstFrame.recycle()
                return Result.success(
                    PreparedChatImage(
                        bytes = rawBytes,
                        safetyProbeBytes = probe,
                        safetyProbeMimeType = "image/jpeg",
                        mimeType = ChatImageFormat.GIF.mimeType,
                        extension = ChatImageFormat.GIF.extension,
                        width = srcW,
                        height = srcH
                    )
                )
            }

            val oriented = if (format == ChatImageFormat.HEIC) {
                ReliableImageUploadEngine.decodeOrientedBitmap(context, uri, CHAT_IMAGE_MAX_LONG_SIDE)
                    .getOrElse { return Result.failure(it) }
            } else {
                ReliableImageUploadEngine.decodeBytesLegacy(rawBytes, CHAT_IMAGE_MAX_LONG_SIDE)
                    .getOrElse {
                        // Fall back to platform ImageDecoder when BitmapFactory struggles on unusual encodings
                        ReliableImageUploadEngine.decodeOrientedBitmap(context, uri, CHAT_IMAGE_MAX_LONG_SIDE)
                            .getOrElse { err -> return Result.failure(err) }
                    }
            }

            val keepAlpha = isDoodle || (format == ChatImageFormat.PNG && (oriented.hasAlpha() || hasTransparentPixel(oriented)))
            var outMime: String
            var outExt: String
            var outBytes: ByteArray
            if (keepAlpha) {
                val baos = ByteArrayOutputStream()
                if (!oriented.compress(Bitmap.CompressFormat.PNG, 100, baos)) {
                    oriented.recycle()
                    return Result.failure(IllegalStateException("Could not encode PNG image."))
                }
                val pngBytes = baos.toByteArray()
                if (pngBytes.size <= CHAT_IMAGE_MAX_UPLOAD_BYTES) {
                    outMime = ChatImageFormat.PNG.mimeType
                    outExt = ChatImageFormat.PNG.extension
                    outBytes = pngBytes
                } else {
                    val encoded = ReliableImageUploadEngine.encodeBitmapAdaptively(
                        source = oriented,
                        targetMaxBytes = CHAT_IMAGE_MAX_UPLOAD_BYTES,
                        hardMaxBytes = CHAT_IMAGE_MAX_UPLOAD_BYTES,
                        preferredCodec = ReliableImageUploadEngine.OutputCodec.JPEG,
                        startQuality = CHAT_IMAGE_JPEG_QUALITY,
                        minQuality = 20
                    ).getOrElse {
                        oriented.recycle()
                        return Result.failure(it)
                    }
                    outMime = encoded.mimeType
                    outExt = encoded.extension
                    outBytes = encoded.bytes
                }
            } else {
                val encoded = ReliableImageUploadEngine.encodeBitmapAdaptively(
                    source = oriented,
                    targetMaxBytes = CHAT_IMAGE_MAX_UPLOAD_BYTES,
                    hardMaxBytes = CHAT_IMAGE_MAX_UPLOAD_BYTES,
                    preferredCodec = ReliableImageUploadEngine.OutputCodec.JPEG,
                    startQuality = CHAT_IMAGE_JPEG_QUALITY,
                    minQuality = 20
                ).getOrElse {
                    oriented.recycle()
                    return Result.failure(it)
                }
                outMime = encoded.mimeType
                outExt = encoded.extension
                outBytes = encoded.bytes
            }

            val probeBytes = if (outMime == "image/jpeg" && outBytes.size <= SAFETY_PROBE_MAX_BYTES) {
                outBytes
            } else {
                buildSafetyProbeJpeg(oriented)
            }
            val outW = oriented.width
            val outH = oriented.height
            oriented.recycle()

            Result.success(
                PreparedChatImage(
                    bytes = outBytes,
                    safetyProbeBytes = probeBytes,
                    safetyProbeMimeType = "image/jpeg",
                    mimeType = outMime,
                    extension = outExt,
                    width = outW,
                    height = outH
                )
            )
        } catch (_: OutOfMemoryError) {
            Result.failure(IllegalStateException("Not enough memory to process this photo. Try a smaller image."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(ReliableImageUploadEngine.mapFriendlyError(e, "Could not prepare image."), e))
        }
    }

    fun prepareVideoUpload(file: File): Result<PreparedBinaryUpload> {
        if (!file.exists() || file.length() <= 0L) {
            return Result.failure(IllegalArgumentException("Video file not found."))
        }
        if (file.length() > CHAT_MEDIA_MAX_BYTES) {
            return Result.failure(IllegalArgumentException("Video exceeds the 20 MB chat upload limit."))
        }
        val ext = file.extension.lowercase(Locale.US).ifBlank { "mp4" }
        val mime = when (ext) {
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            else -> "video/mp4"
        }
        val bytes = ReliableImageUploadEngine.readFileBytesCapped(
            file = file,
            maxBytes = CHAT_MEDIA_MAX_BYTES,
            emptyMessage = "Video file is empty.",
            tooLargeMessage = "Video exceeds the 20 MB chat upload limit."
        ).getOrElse { return Result.failure(it) }
        return Result.success(PreparedBinaryUpload(bytes, mime, if (ext == "mp4" || ext == "mov" || ext == "webm") ext else "mp4"))
    }

    fun prepareAudioUpload(file: File): Result<PreparedBinaryUpload> {
        if (!file.exists() || file.length() <= 0L) {
            return Result.failure(IllegalArgumentException("Voice note file not found."))
        }
        if (file.length() > CHAT_MEDIA_MAX_BYTES) {
            return Result.failure(IllegalArgumentException("Voice note exceeds the 20 MB limit."))
        }
        val ext = file.extension.lowercase(Locale.US).ifBlank { "wav" }
        val mime = when (ext) {
            "m4a", "mp4" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "ogg", "opus" -> "audio/ogg"
            else -> "audio/wav"
        }
        val resolvedExt = when (ext) {
            "m4a", "mp4", "mp3", "ogg", "wav" -> ext
            else -> "wav"
        }
        val bytes = ReliableImageUploadEngine.readFileBytesCapped(
            file = file,
            maxBytes = CHAT_MEDIA_MAX_BYTES,
            emptyMessage = "Voice note file is empty.",
            tooLargeMessage = "Voice note exceeds the 20 MB limit."
        ).getOrElse { return Result.failure(it) }
        return Result.success(PreparedBinaryUpload(bytes, mime, resolvedExt))
    }

    fun mapFriendlyUploadError(err: Throwable): String {
        val raw = err.message.orEmpty().lowercase(Locale.US)
        return when {
            raw.contains("bucket") && (raw.contains("not found") || raw.contains("does not exist")) ->
                "Chat media storage is not set up on the server yet."
            raw.contains("413") || raw.contains("payload too large") || raw.contains("20 mb") ->
                "File is larger than the 20 MB chat limit."
            raw.contains("401") || raw.contains("unauthorized") || raw.contains("jwt") ->
                "Your session expired. Sign in again to upload media."
            raw.contains("403") || raw.contains("policy") || raw.contains("permission") ->
                "Upload permission denied for this conversation."
            raw.contains("timeout") || raw.contains("timed out") ->
                "Upload timed out. Tap Retry on the message."
            raw.contains("network") || raw.contains("unable to resolve host") || raw.contains("connect") ->
                "No internet connection. Tap Retry once back online."
            else -> err.message?.takeIf { it.isNotBlank() }
                ?: "Could not upload media. Tap Retry to try again."
        }
    }

    private fun compressJpegWithinLimit(bitmap: Bitmap, startQuality: Int, maxBytes: Long): ByteArray {
        val baos = ByteArrayOutputStream()
        var quality = startQuality.coerceIn(10, 95)
        do {
            baos.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            quality -= 5
        } while (baos.size().toLong() > maxBytes && quality >= 10)
        return baos.toByteArray()
    }

    private fun buildSafetyProbeJpeg(bitmap: Bitmap): ByteArray {
        val (pw, ph) = calculateTargetDimensions(bitmap.width, bitmap.height, SAFETY_PROBE_MAX_SIDE)
        val probeBmp = if (pw != bitmap.width || ph != bitmap.height) {
            Bitmap.createScaledBitmap(bitmap, pw, ph, true)
        } else {
            bitmap
        }
        val bytes = compressJpegWithinLimit(probeBmp, 80, SAFETY_PROBE_MAX_BYTES.toLong())
        if (probeBmp !== bitmap) probeBmp.recycle()
        return bytes
    }

    private fun hasTransparentPixel(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return false
        val row = IntArray(w)
        for (y in 0 until h) {
            bitmap.getPixels(row, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                if ((row[x] ushr 24) < 255) return true
            }
        }
        return false
    }
}
