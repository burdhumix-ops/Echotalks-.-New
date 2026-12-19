package co.znxdnd.echotalk.data.verification

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Pure validation rules and local cache preparation for blue tick selfie verification.
 * All files live inside cacheDir/verification only, stripped of EXIF/location tags,
 * square-cropped to 720x720 WebP <= 1,000,000 bytes.
 */
object SelfieFiles {

    const val TARGET_SIZE_PX = 720
    const val MAX_SELFIE_BYTES = 1_000_000L
    const val INITIAL_WEBP_QUALITY = 85
    const val MIN_WEBP_QUALITY = 40
    const val QUALITY_STEP = 10
    const val MAX_REJECTION_REASON_LENGTH = 300
    const val CACHE_FOLDER_NAME = "verification"
    const val STALE_FILE_AGE_MS = 60L * 60L * 1000L
    const val PREPARE_ERROR_MESSAGE = "Couldn't prepare this picture. Try again."

    fun isValidSelfiePath(path: String, userId: String): Boolean {
        if (userId.isBlank() || path.isBlank()) return false
        val expectedPrefix = "$userId/"
        return path.startsWith(expectedPrefix) && path.length > expectedPrefix.length && !path.contains("..")
    }

    fun isAllowedSelfieSize(sizeBytes: Long): Boolean =
        sizeBytes in 1L..MAX_SELFIE_BYTES

    fun isValidRejectionReason(reason: String): Boolean {
        val trimmed = reason.trim()
        return trimmed.isNotEmpty() && trimmed.length <= MAX_REJECTION_REASON_LENGTH
    }

    fun verificationCacheDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, CACHE_FOLDER_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun createTempCaptureFile(context: Context): File {
        val dir = verificationCacheDir(context)
        return File(dir, "capture_${UUID.randomUUID()}.jpg")
    }

    /**
     * Reads [rawFile], applies EXIF orientation to pixels, crops to a centred square,
     * scales to 720x720, and encodes as WebP at quality 85 stepping down by 10 to 40
     * until <= 1,000,000 bytes. Always writes inside cacheDir/verification with zero EXIF metadata.
     */
    fun prepareSquareWebp(context: Context, rawFile: File): Result<File> {
        var decoded: Bitmap? = null
        var oriented: Bitmap? = null
        var cropped: Bitmap? = null
        var scaled: Bitmap? = null
        return try {
            if (!rawFile.exists() || rawFile.length() <= 0L) {
                return Result.failure(IllegalArgumentException(PREPARE_ERROR_MESSAGE))
            }

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(rawFile.absolutePath, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return Result.failure(IllegalStateException(PREPARE_ERROR_MESSAGE))
            }

            val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, TARGET_SIZE_PX * 2)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            decoded = BitmapFactory.decodeFile(rawFile.absolutePath, decodeOpts)
                ?: return Result.failure(IllegalStateException(PREPARE_ERROR_MESSAGE))

            oriented = applyExifOrientation(decoded, rawFile.absolutePath)
            val squareSize = minOf(oriented.width, oriented.height)
            if (squareSize <= 0) {
                return Result.failure(IllegalStateException(PREPARE_ERROR_MESSAGE))
            }
            val cropX = ((oriented.width - squareSize) / 2).coerceAtLeast(0)
            val cropY = ((oriented.height - squareSize) / 2).coerceAtLeast(0)
            cropped = Bitmap.createBitmap(oriented, cropX, cropY, squareSize, squareSize)
            scaled = if (cropped.width == TARGET_SIZE_PX && cropped.height == TARGET_SIZE_PX) {
                cropped
            } else {
                Bitmap.createScaledBitmap(cropped, TARGET_SIZE_PX, TARGET_SIZE_PX, true)
            }

            val encodedBytes = encodeWebpFittingLimit(scaled)
                ?: return Result.failure(IllegalStateException(PREPARE_ERROR_MESSAGE))

            val outputFile = File(verificationCacheDir(context), "selfie_${UUID.randomUUID()}.webp")
            FileOutputStream(outputFile).use { fos ->
                fos.write(encodedBytes)
                fos.flush()
            }
            if (!isAllowedSelfieSize(outputFile.length())) {
                deleteFileQuietly(outputFile)
                return Result.failure(IllegalStateException(PREPARE_ERROR_MESSAGE))
            }
            Result.success(outputFile)
        } catch (_: Throwable) {
            Result.failure(IllegalStateException(PREPARE_ERROR_MESSAGE))
        } finally {
            if (scaled != null && scaled !== cropped && scaled !== oriented && scaled !== decoded) {
                scaled.recycle()
            }
            if (cropped != null && cropped !== oriented && cropped !== decoded) {
                cropped.recycle()
            }
            if (oriented != null && oriented !== decoded) {
                oriented.recycle()
            }
            decoded?.recycle()
        }
    }

    private fun encodeWebpFittingLimit(bitmap: Bitmap): ByteArray? {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        val qualities = buildList {
            var q = INITIAL_WEBP_QUALITY
            while (q >= MIN_WEBP_QUALITY) {
                add(q)
                q -= QUALITY_STEP
            }
            if (lastOrNull() != MIN_WEBP_QUALITY) {
                add(MIN_WEBP_QUALITY)
            }
        }
        for (quality in qualities) {
            val out = ByteArrayOutputStream()
            val ok = bitmap.compress(format, quality, out)
            if (!ok) continue
            val bytes = out.toByteArray()
            if (isAllowedSelfieSize(bytes.size.toLong())) {
                return bytes
            }
        }
        return null
    }

    private fun computeInSampleSize(width: Int, height: Int, targetMinSide: Int): Int {
        var inSampleSize = 1
        while (width / (inSampleSize * 2) >= targetMinSide &&
            height / (inSampleSize * 2) >= targetMinSide
        ) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun applyExifOrientation(bitmap: Bitmap, path: String): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun deleteFileQuietly(file: File?) {
        if (file == null) return
        runCatching {
            if (file.exists()) {
                file.delete()
            }
        }
    }

    /**
     * Deletes verification cache files older than one hour.
     */
    fun cleanupExpiredFiles(context: Context, nowMillis: Long = System.currentTimeMillis()): Int {
        val dir = File(context.applicationContext.cacheDir, CACHE_FOLDER_NAME)
        if (!dir.exists() || !dir.isDirectory) return 0
        val cutoff = nowMillis - STALE_FILE_AGE_MS
        var removed = 0
        dir.listFiles()?.forEach { child ->
            if (child.isFile && child.lastModified() in 1L..cutoff) {
                if (runCatching { child.delete() }.getOrDefault(false)) {
                    removed++
                }
            }
        }
        return removed
    }
}
