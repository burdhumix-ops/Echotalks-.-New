package co.znxdnd.echotalk.data.media

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Shared, reliability-hardened image preparation, compression, retry, and error-mapping engine
 * used across profile photos, DM/PM/room images, stories, moments, albums, communities, and mood boards.
 */
object ReliableImageUploadEngine {

    private const val TAG = "ImageUploadEngine"
    const val MAX_RAW_IMAGE_BYTES: Long = 35L * 1024L * 1024L // 35 MB hard read ceiling to prevent OOM
    const val MIN_ADAPTIVE_DIMENSION_PX = 320
    const val DEFAULT_MAX_RETRY_ATTEMPTS = 2
    private const val BASE_RETRY_DELAY_MS = 650L
    private const val MAX_RETRY_DELAY_MS = 5_000L
    private const val READ_BUFFER_BYTES = 16 * 1024

    enum class DetectedFormat(val mimeType: String, val extension: String) {
        JPEG("image/jpeg", "jpg"),
        PNG("image/png", "png"),
        WEBP("image/webp", "webp"),
        GIF("image/gif", "gif"),
        HEIC("image/heic", "heic")
    }

    enum class OutputCodec(val mimeType: String, val extension: String) {
        JPEG("image/jpeg", "jpg"),
        WEBP("image/webp", "webp")
    }

    data class EncodedImage(
        val bytes: ByteArray,
        val mimeType: String,
        val extension: String,
        val width: Int,
        val height: Int
    )

    /**
     * Reads at most [maxBytes] from [input] in bounded chunks so corrupted or enormous streams
     * fail fast instead of triggering an OutOfMemoryError.
     */
    fun readStreamBytesCapped(
        input: java.io.InputStream,
        maxBytes: Long = MAX_RAW_IMAGE_BYTES,
        emptyMessage: String = "The selected file is empty.",
        tooLargeMessage: String? = null
    ): Result<ByteArray> {
        return try {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(READ_BUFFER_BYTES)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    val mb = (maxBytes / (1024L * 1024L)).coerceAtLeast(1L)
                    return Result.failure(
                        IllegalArgumentException(
                            tooLargeMessage ?: "This file is too large (over $mb MB). Please choose a smaller file."
                        )
                    )
                }
                out.write(buffer, 0, read)
            }
            val bytes = out.toByteArray()
            if (bytes.isEmpty()) {
                Result.failure(IllegalArgumentException(emptyMessage))
            } else {
                Result.success(bytes)
            }
        } catch (_: OutOfMemoryError) {
            Result.failure(IllegalStateException("Not enough memory to open this file. Try a smaller one."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyError(e, "Unable to read the selected file."), e))
        }
    }

    /**
     * Reads at most [maxBytes] from [file] safely without risking an unbounded allocation.
     */
    fun readFileBytesCapped(
        file: File,
        maxBytes: Long = MAX_RAW_IMAGE_BYTES,
        emptyMessage: String = "The selected file is empty.",
        tooLargeMessage: String? = null
    ): Result<ByteArray> {
        if (!file.exists()) {
            return Result.failure(IllegalArgumentException("The selected file was not found."))
        }
        if (file.length() > maxBytes) {
            val mb = (maxBytes / (1024L * 1024L)).coerceAtLeast(1L)
            return Result.failure(
                IllegalArgumentException(
                    tooLargeMessage ?: "This file is too large (over $mb MB). Please choose a smaller file."
                )
            )
        }
        return try {
            file.inputStream().use { input ->
                readStreamBytesCapped(input, maxBytes, emptyMessage, tooLargeMessage)
            }
        } catch (_: OutOfMemoryError) {
            Result.failure(IllegalStateException("Not enough memory to open this file. Try a smaller one."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyError(e, "Unable to read the selected file."), e))
        }
    }

    /**
     * Reads at most [maxBytes] from [uri] in bounded chunks so corrupted or enormous files
     * fail fast instead of triggering an OutOfMemoryError.
     */
    fun readBytesCapped(
        resolver: ContentResolver,
        uri: Uri,
        maxBytes: Long = MAX_RAW_IMAGE_BYTES
    ): Result<ByteArray> {
        return try {
            val stream = resolver.openInputStream(uri)
                ?: return Result.failure(IllegalStateException("Unable to open the selected image."))
            stream.use { input ->
                val mb = (maxBytes / (1024L * 1024L)).coerceAtLeast(1L)
                readStreamBytesCapped(
                    input = input,
                    maxBytes = maxBytes,
                    emptyMessage = "The selected image file is empty.",
                    tooLargeMessage = "This image is too large (over $mb MB). Please choose a smaller photo."
                )
            }
        } catch (_: OutOfMemoryError) {
            Result.failure(IllegalStateException("Not enough memory to open this image. Try a smaller photo."))
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Permission to read this photo expired. Please pick it again.", e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyError(e, "Unable to read the selected image."), e))
        }
    }

    /**
     * Detects true image format via magic bytes first (reliable across missing/spoofed MIME types),
     * falling back to [mimeType] if headers are ambiguous.
     */
    fun sniffFormat(mimeType: String?, header: ByteArray): DetectedFormat? {
        if (header.size >= 6 &&
            header[0] == 'G'.code.toByte() && header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() && header[3] == '8'.code.toByte() &&
            (header[4] == '7'.code.toByte() || header[4] == '9'.code.toByte()) &&
            header[5] == 'a'.code.toByte()
        ) {
            return DetectedFormat.GIF
        }
        if (header.size >= 8 &&
            header[0] == 0x89.toByte() && header[1] == 0x50.toByte() &&
            header[2] == 0x4E.toByte() && header[3] == 0x47.toByte()
        ) {
            return DetectedFormat.PNG
        }
        if (header.size >= 3 &&
            header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()
        ) {
            return DetectedFormat.JPEG
        }
        if (header.size >= 12 &&
            header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() && header[11] == 'P'.code.toByte()
        ) {
            return DetectedFormat.WEBP
        }
        if (header.size >= 12 &&
            header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
            header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte()
        ) {
            val brand = String(header, 8, 4, Charsets.US_ASCII).lowercase(Locale.US)
            if (brand in setOf("heic", "heix", "hevc", "hevx", "heim", "heis", "hevm", "hevs", "mif1", "msf1")) {
                return DetectedFormat.HEIC
            }
        }
        return when (mimeType?.lowercase(Locale.US)?.substringBefore(';')?.trim()) {
            "image/jpeg", "image/jpg" -> DetectedFormat.JPEG
            "image/png" -> DetectedFormat.PNG
            "image/webp" -> DetectedFormat.WEBP
            "image/gif" -> DetectedFormat.GIF
            "image/heic", "image/heif" -> DetectedFormat.HEIC
            else -> null
        }
    }

    fun isSupportedMimeOrNull(mimeType: String?): Boolean {
        if (mimeType.isNullOrBlank()) return true
        val normalized = mimeType.lowercase(Locale.US).substringBefore(';').trim()
        return normalized in setOf(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp",
            "image/gif",
            "image/heic",
            "image/heif"
        )
    }

    /**
     * Full 8-way EXIF orientation transformation matrix with optional uniform scaling.
     */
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

    /**
     * Decodes [uri] with [maxLongSide] bounding, applies orientation cleanly, supports HEIC/HEIF on API 28+,
     * and falls back to half resolution automatically if an [OutOfMemoryError] occurs.
     */
    fun decodeOrientedBitmap(
        context: Context,
        uri: Uri,
        maxLongSide: Int
    ): Result<Bitmap> {
        return try {
            decodeOrientedOnce(context, uri, maxLongSide)
        } catch (_: OutOfMemoryError) {
            val reducedSide = (maxLongSide / 2).coerceAtLeast(MIN_ADAPTIVE_DIMENSION_PX)
            Log.w(TAG, "OOM while decoding image at ${maxLongSide}px; retrying at ${reducedSide}px")
            try {
                decodeOrientedOnce(context, uri, reducedSide)
            } catch (_: OutOfMemoryError) {
                Result.failure(IllegalStateException("Not enough memory to process this photo. Choose a smaller image."))
            }
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Permission to read this photo expired. Please pick it again.", e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyError(e, "Could not open this image. Choose another photo."), e))
        }
    }

    private fun decodeOrientedOnce(context: Context, uri: Uri, maxLongSide: Int): Result<Bitmap> {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedByPlatform = runCatching {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val longest = max(info.size.width, info.size.height)
                    if (longest > maxLongSide && longest > 0) {
                        val (tw, th) = calculateTargetDimensions(info.size.width, info.size.height, maxLongSide)
                        decoder.setTargetSize(tw, th)
                    }
                }
            }.getOrNull()
            if (decodedByPlatform != null) {
                return Result.success(decodedByPlatform)
            }
        }

        val rawBytes = readBytesCapped(resolver, uri).getOrElse { return Result.failure(it) }
        val header = rawBytes.copyOfRange(0, minOf(16, rawBytes.size))
        val format = sniffFormat(resolver.getType(uri), header)
            ?: return Result.failure(IllegalArgumentException("Unsupported image format. Choose JPEG, PNG, WebP, or HEIC."))
        if (format == DetectedFormat.HEIC && Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return Result.failure(IllegalArgumentException("HEIC photos aren't supported on this Android version. Choose a JPEG or PNG."))
        }
        return decodeBytesLegacy(rawBytes, maxLongSide)
    }

    fun decodeBytesLegacy(rawBytes: ByteArray, maxLongSide: Int): Result<Bitmap> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) {
            return Result.failure(IllegalArgumentException("Selected file is not a valid image."))
        }
        val longest = max(srcW, srcH)
        var sample = 1
        while (longest / (sample * 2) >= maxLongSide) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(
            rawBytes,
            0,
            rawBytes.size,
            BitmapFactory.Options().apply {
                inSampleSize = sample.coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        ) ?: return Result.failure(IllegalArgumentException("Could not decode the selected image."))

        val orientation = runCatching {
            rawBytes.inputStream().use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val curLong = max(decoded.width, decoded.height)
        val scale = if (curLong > maxLongSide && curLong > 0) {
            maxLongSide.toFloat() / curLong.toFloat()
        } else {
            1f
        }
        val matrix = exifTransformMatrix(orientation, scale)
        val transformed = if (!matrix.isIdentity) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        return Result.success(transformed)
    }

    /**
     * Compresses [uri] reliably to fit within [targetMaxBytes] (and strictly under [hardMaxBytes]),
     * progressively lowering quality and, if needed, scaling dimensions down so noisy high-resolution
     * photos upload cleanly instead of failing.
     */
    fun encodeUriToLimit(
        context: Context,
        uri: Uri,
        maxLongSide: Int,
        targetMaxBytes: Int,
        hardMaxBytes: Int = targetMaxBytes,
        preferredCodec: OutputCodec = OutputCodec.JPEG,
        startQuality: Int = 88,
        minQuality: Int = 35
    ): Result<EncodedImage> {
        val bitmap = decodeOrientedBitmap(context, uri, maxLongSide).getOrElse {
            return Result.failure(it)
        }
        return try {
            encodeBitmapAdaptively(
                source = bitmap,
                targetMaxBytes = targetMaxBytes,
                hardMaxBytes = hardMaxBytes,
                preferredCodec = preferredCodec,
                startQuality = startQuality,
                minQuality = minQuality
            )
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Adaptive quality + progressive downscale ladder. Does NOT recycle [source].
     */
    fun encodeBitmapAdaptively(
        source: Bitmap,
        targetMaxBytes: Int,
        hardMaxBytes: Int = targetMaxBytes,
        preferredCodec: OutputCodec = OutputCodec.JPEG,
        startQuality: Int = 88,
        minQuality: Int = 35
    ): Result<EncodedImage> {
        val compressFormat = when (preferredCodec) {
            OutputCodec.JPEG -> Bitmap.CompressFormat.JPEG
            OutputCodec.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
        }

        var working = source
        var ownedWorking = false
        return try {
            var bestBytes: ByteArray? = null
            var bestW = working.width
            var bestH = working.height

            repeat(5) { step ->
                val bytes = compressWithQualityLadder(
                    bitmap = working,
                    format = compressFormat,
                    targetMaxBytes = targetMaxBytes,
                    startQuality = startQuality,
                    minQuality = minQuality
                )
                if (bytes.isNotEmpty() && (bestBytes == null || bytes.size < bestBytes!!.size)) {
                    bestBytes = bytes
                    bestW = working.width
                    bestH = working.height
                }
                if (bytes.isNotEmpty() && bytes.size <= targetMaxBytes) {
                    return Result.success(
                        EncodedImage(
                            bytes = bytes,
                            mimeType = preferredCodec.mimeType,
                            extension = preferredCodec.extension,
                            width = working.width,
                            height = working.height
                        )
                    )
                }

                // Too large even at minQuality -> downscale by 20% and retry
                val longest = max(working.width, working.height)
                if (longest <= MIN_ADAPTIVE_DIMENSION_PX || step == 4) {
                    return@repeat
                }
                val nextLongSide = (longest * 0.8f).roundToInt().coerceAtLeast(MIN_ADAPTIVE_DIMENSION_PX)
                val (nw, nh) = calculateTargetDimensions(working.width, working.height, nextLongSide)
                val scaled = Bitmap.createScaledBitmap(working, nw, nh, true)
                if (ownedWorking && working !== scaled) {
                    working.recycle()
                }
                working = scaled
                ownedWorking = (working !== source)
            }

            // If WEBP encoding produced empty/oversized bytes on an older emulator/device, retry as JPEG
            val finalBytes = bestBytes
            if ((finalBytes == null || finalBytes.isEmpty() || finalBytes.size > hardMaxBytes) &&
                preferredCodec == OutputCodec.WEBP
            ) {
                return encodeBitmapAdaptively(
                    source = working,
                    targetMaxBytes = targetMaxBytes,
                    hardMaxBytes = hardMaxBytes,
                    preferredCodec = OutputCodec.JPEG,
                    startQuality = 85,
                    minQuality = 30
                )
            }

            if (finalBytes != null && finalBytes.isNotEmpty() && finalBytes.size <= hardMaxBytes) {
                return Result.success(
                    EncodedImage(
                        bytes = finalBytes,
                        mimeType = preferredCodec.mimeType,
                        extension = preferredCodec.extension,
                        width = bestW,
                        height = bestH
                    )
                )
            }
            Result.failure(IllegalArgumentException("Image is still too large after compression. Choose a smaller photo."))
        } catch (_: OutOfMemoryError) {
            Result.failure(IllegalStateException("Not enough memory to compress this photo. Choose a smaller image."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFriendlyError(e, "Could not prepare this photo."), e))
        } finally {
            if (ownedWorking && working !== source) {
                working.recycle()
            }
        }
    }

    fun compressWithQualityLadder(
        bitmap: Bitmap,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG,
        targetMaxBytes: Int,
        startQuality: Int = 88,
        minQuality: Int = 35,
        step: Int = 8
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        var quality = startQuality.coerceIn(minQuality, 100)
        while (true) {
            baos.reset()
            bitmap.compress(format, quality, baos)
            val size = baos.size()
            if (size <= targetMaxBytes || quality <= minQuality) break
            quality = (quality - step).coerceAtLeast(minQuality)
        }
        return baos.toByteArray()
    }

    /**
     * Moves [source] to [destination] safely, falling back to copy+delete when cross-filesystem
     * renames fail (common on Android cache/files partitions).
     */
    fun safeMoveFile(source: File, destination: File): Boolean {
        destination.parentFile?.mkdirs()
        if (destination.exists()) destination.delete()
        if (source.renameTo(destination) && destination.exists() && destination.length() > 0L) {
            return true
        }
        return try {
            source.copyTo(destination, overwrite = true)
            val ok = destination.exists() && destination.length() > 0L
            if (ok) source.delete()
            ok
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Returns true if [error] represents a transient network/server hiccup that is safe to retry.
     */
    fun isTransientUploadError(error: Throwable): Boolean {
        if (error is CancellationException) return false
        if (error is SocketTimeoutException ||
            error is UnknownHostException ||
            error is SocketException ||
            error is SSLException ||
            error is IOException
        ) {
            return true
        }
        val msg = error.message.orEmpty().lowercase(Locale.US)
        if (msg.contains("401") || msg.contains("403") || msg.contains("413") ||
            msg.contains("400") || msg.contains("unauthorized") || msg.contains("forbidden") ||
            msg.contains("payload too large") || msg.contains("policy") || msg.contains("bucket") && msg.contains("not found") ||
            msg.contains("blocked") || msg.contains("unsupported")
        ) {
            return false
        }
        return msg.contains("timeout") ||
            msg.contains("timed out") ||
            msg.contains("connection reset") ||
            msg.contains("broken pipe") ||
            msg.contains("unable to resolve host") ||
            msg.contains("network") ||
            msg.contains("temporarily unavailable") ||
            msg.contains("408") ||
            msg.contains("429") ||
            msg.contains("500") ||
            msg.contains("502") ||
            msg.contains("503") ||
            msg.contains("504")
    }

    fun computeRetryDelayMs(attempt: Int, jitterRatio: Double = Random.nextDouble(0.0, 0.25)): Long {
        val clampedAttempt = attempt.coerceIn(0, 6)
        val raw = BASE_RETRY_DELAY_MS * (1L shl clampedAttempt)
        val capped = raw.coerceAtMost(MAX_RETRY_DELAY_MS)
        val jitter = (capped * jitterRatio.coerceIn(0.0, 0.35)).toLong()
        return (capped + jitter).coerceAtMost(MAX_RETRY_DELAY_MS)
    }

    /**
     * Retries [block] up to [maxRetries] times on transient upload errors with jittered exponential backoff.
     * Always rethrows [CancellationException] immediately.
     */
    suspend fun <T> executeWithRetry(
        operationName: String,
        maxRetries: Int = DEFAULT_MAX_RETRY_ATTEMPTS,
        block: suspend () -> T
    ): Result<T> {
        var lastError: Throwable? = null
        val totalAttempts = maxRetries.coerceAtLeast(0) + 1
        for (attempt in 0 until totalAttempts) {
            try {
                return Result.success(block())
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Throwable) {
                lastError = e
                val shouldRetry = attempt < totalAttempts - 1 && isTransientUploadError(e)
                if (!shouldRetry) break
                val delayMs = computeRetryDelayMs(attempt)
                Log.w(TAG, "$operationName transient failure (attempt ${attempt + 1}/$totalAttempts): ${e.message}. Retrying in ${delayMs}ms")
                delay(delayMs)
            }
        }
        val err = lastError ?: IllegalStateException("Upload failed.")
        return Result.failure(err)
    }

    fun mapFriendlyError(
        error: Throwable?,
        fallback: String = "Could not upload photo. Please try again."
    ): String {
        val raw = error?.message.orEmpty().trim()
        val lower = raw.lowercase(Locale.US)
        return when {
            lower.contains("bucket") && (lower.contains("not found") || lower.contains("does not exist")) ->
                "Photo storage is not ready on the server yet."
            lower.contains("413") || lower.contains("payload too large") || lower.contains("exceeds the maximum") ->
                "This image is too large for the upload limit. Choose a smaller photo."
            lower.contains("401") || lower.contains("unauthorized") || lower.contains("jwt") || lower.contains("sign in") ->
                "Your session expired. Sign in again to upload photos."
            lower.contains("403") || lower.contains("policy") || lower.contains("permission") || lower.contains("forbidden") ->
                "You don't have permission to upload this photo here."
            lower.contains("mime") || lower.contains("unsupported") || lower.contains("not a valid image") ->
                "Unsupported photo format. Choose a JPEG, PNG, WebP, or HEIC image."
            lower.contains("timeout") || lower.contains("timed out") ->
                "Upload timed out. Check your connection and tap Retry."
            lower.contains("unable to resolve host") || lower.contains("network") ||
                lower.contains("connection") || lower.contains("no address") ->
                "No internet connection. Check your network and try again."
            lower.contains("out of memory") || lower.contains("not enough memory") ->
                "Not enough memory to process this photo. Try a smaller image."
            lower.contains("429") || lower.contains("rate limit") ->
                "Too many uploads right now. Wait a moment and try again."
            raw.isNotBlank() && raw.length <= 140 && !raw.contains('{') && !raw.contains("Exception") ->
                raw
            else -> fallback
        }
    }
}
