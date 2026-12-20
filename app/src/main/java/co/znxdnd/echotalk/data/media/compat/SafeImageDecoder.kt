package co.znxdnd.echotalk.data.media.compat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream

/**
 * Decodes images reliably across API 24-36 using [ImageDecoder] (API 28+) and
 * [BitmapFactory] (API 24-27), applying EXIF orientation first, capping display
 * preview at 2048 px, and stripping identifying EXIF metadata on save.
 */
object SafeImageDecoder {

    const val DISPLAY_MAX_LONG_SIDE = 2048

    sealed interface DecodeOutcome {
        data class Success(val bitmap: Bitmap) : DecodeOutcome
        data class Failure(val userMessage: String, val reasonCode: MediaReasonCode) : DecodeOutcome
    }

    fun decodeForDisplay(
        context: Context,
        uri: Uri,
        maxLongSide: Int = DISPLAY_MAX_LONG_SIDE
    ): DecodeOutcome {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = maxOf(w, h)
                    if (longest > maxLongSide && longest > 0) {
                        val scale = maxLongSide.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
                DecodeOutcome.Success(bitmap)
            } else {
                decodeLegacyWithExif(context, uri, maxLongSide)
            }
        } catch (_: OutOfMemoryError) {
            DecodeOutcome.Failure(
                MediaReasonCode.RESOLUTION_TOO_LARGE.userMessage,
                MediaReasonCode.RESOLUTION_TOO_LARGE
            )
        } catch (_: Exception) {
            DecodeOutcome.Failure(
                MediaReasonCode.CORRUPT_FILE.userMessage,
                MediaReasonCode.CORRUPT_FILE
            )
        }
    }

    private fun decodeLegacyWithExif(context: Context, uri: Uri, maxLongSide: Int): DecodeOutcome {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return DecodeOutcome.Failure(MediaReasonCode.CORRUPT_FILE.userMessage, MediaReasonCode.CORRUPT_FILE)
        }
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longest / sample > maxLongSide * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return DecodeOutcome.Failure(MediaReasonCode.CORRUPT_FILE.userMessage, MediaReasonCode.CORRUPT_FILE)

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val oriented = applyExifOrientation(raw, orientation)
        val scaled = scaleDownIfNeeded(oriented, maxLongSide)
        if (oriented !== raw) raw.recycle()
        if (scaled !== oriented) oriented.recycle()
        return DecodeOutcome.Success(scaled)
    }

    fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun scaleDownIfNeeded(bitmap: Bitmap, maxLongSide: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxLongSide || longest <= 0) return bitmap
        val scale = maxLongSide.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    /** Writes a bitmap cleanly without EXIF metadata (location, device, serials). */
    fun writeCleanBitmap(
        bitmap: Bitmap,
        outputFile: File,
        outputMime: String,
        jpegQuality: Int = 92
    ): Boolean {
        return try {
            outputFile.parentFile?.mkdirs()
            val format = if (outputMime.equals("image/png", ignoreCase = true)) {
                Bitmap.CompressFormat.PNG
            } else {
                Bitmap.CompressFormat.JPEG
            }
            FileOutputStream(outputFile).use { out ->
                bitmap.compress(format, jpegQuality.coerceIn(50, 100), out)
                out.flush()
            }
            if (format == Bitmap.CompressFormat.JPEG) {
                stripExifMetadata(outputFile)
            }
            outputFile.exists() && outputFile.length() > 0L
        } catch (_: Exception) {
            false
        }
    }

    fun stripExifMetadata(file: File) {
        runCatching {
            val exif = ExifInterface(file.absolutePath)
            val tags = listOf(
                ExifInterface.TAG_GPS_LATITUDE,
                ExifInterface.TAG_GPS_LONGITUDE,
                ExifInterface.TAG_GPS_ALTITUDE,
                ExifInterface.TAG_GPS_LATITUDE_REF,
                ExifInterface.TAG_GPS_LONGITUDE_REF,
                ExifInterface.TAG_GPS_ALTITUDE_REF,
                ExifInterface.TAG_GPS_DATESTAMP,
                ExifInterface.TAG_GPS_TIMESTAMP,
                ExifInterface.TAG_GPS_PROCESSING_METHOD,
                ExifInterface.TAG_GPS_AREA_INFORMATION,
                ExifInterface.TAG_MAKE,
                ExifInterface.TAG_MODEL,
                ExifInterface.TAG_BODY_SERIAL_NUMBER,
                ExifInterface.TAG_LENS_SERIAL_NUMBER,
                ExifInterface.TAG_CAMERA_OWNER_NAME,
                ExifInterface.TAG_USER_COMMENT,
                ExifInterface.TAG_SOFTWARE
            )
            for (tag in tags) {
                exif.setAttribute(tag, null)
            }
            exif.saveAttributes()
        }
    }
}
