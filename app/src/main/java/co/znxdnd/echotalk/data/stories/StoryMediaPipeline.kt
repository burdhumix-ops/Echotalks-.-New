package co.znxdnd.echotalk.data.stories

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import kotlin.coroutines.resume

data class PreparedMedia(
    val file: File,
    val mediaType: String, // "image" or "video"
    val mimeType: String,
    val width: Int,
    val height: Int,
    val durationMs: Int,
    val sizeBytes: Long,
    val note: String = ""
)

sealed interface PrepareResult {
    data class Success(val media: PreparedMedia) : PrepareResult
    data class Error(val message: String) : PrepareResult
}

object StoryMediaPipeline {

    @OptIn(UnstableApi::class)
    suspend fun transcodeVideo(
        context: Context,
        input: Uri,
        output: File,
        plan: VideoPlan.Transcode,
        original: VideoInfo? = null
    ): Boolean =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val videoEffects = plan.targetShortSide?.let { shortSide ->
                    val isRotated90or270 = original != null &&
                        (original.rotationDegrees == 90 || original.rotationDegrees == 270)
                    val displayW = if (original == null) 0 else if (isRotated90or270) original.height else original.width
                    val displayH = if (original == null) 0 else if (isRotated90or270) original.width else original.height
                    val targetHeight = if (displayH > displayW && displayW > 0) {
                        val raw = kotlin.math.round(shortSide.toFloat() * displayH.toFloat() / displayW.toFloat()).toInt()
                        if (raw % 2 != 0) raw + 1 else raw
                    } else {
                        shortSide
                    }
                    listOf(Presentation.createForHeight(targetHeight))
                } ?: emptyList()
                val effects = Effects(emptyList(), videoEffects)
                val encoderFactory = DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(plan.bitrate).build())
                    .build()
                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactory)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (cont.isActive) cont.resume(true)
                        }
                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            if (cont.isActive) cont.resume(false)
                        }
                    })
                    .build()
                cont.invokeOnCancellation { transformer.cancel() }
                transformer.start(
                    EditedMediaItem.Builder(MediaItem.fromUri(input)).setEffects(effects).build(),
                    output.absolutePath
                )
            }
        }

    fun verifyTranscode(original: VideoInfo, output: File, plan: VideoPlan.Transcode): Boolean {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(output.absolutePath)
            val duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: return false
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return false
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return false
            val rotation = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val fps = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
            val shortOk = plan.targetShortSide == null || kotlin.math.abs(minOf(w, h) - plan.targetShortSide) <= 2
            val fpsOk = fps == null || original.frameRate == null || kotlin.math.abs(fps - original.frameRate) <= 1f
            val mustShrink = plan.targetShortSide != null || plan.bitrate < original.bitrate
            val sizeOk = !mustShrink || output.length() < original.sizeBytes
            shortOk && fpsOk && sizeOk &&
                rotation == original.rotationDegrees &&
                kotlin.math.abs(duration - original.durationMs) <= 300
        } catch (e: Exception) {
            false
        } finally {
            r.release()
        }
    }

    suspend fun preparePhoto(
        context: Context,
        uri: Uri,
        quality: StoryQuality,
        removeLocation: Boolean
    ): PrepareResult = withContext(Dispatchers.IO) {
        val cacheDir = File(context.cacheDir, "story_pipeline").apply { mkdirs() }
        val tempRaw = File(cacheDir, "raw_${UUID.randomUUID()}")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempRaw.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext PrepareResult.Error("Could not read photo.")
        } catch (e: Exception) {
            return@withContext PrepareResult.Error("Could not read photo: ${e.message}")
        }

        if (tempRaw.length() > StoryRules.MAX_PHOTO_BYTES) {
            tempRaw.delete()
            return@withContext PrepareResult.Error("Photos can be up to 50 MB.")
        }

        val rawMime = context.contentResolver.getType(uri)
            ?: runCatching {
                BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    .also { BitmapFactory.decodeFile(tempRaw.absolutePath, it) }.outMimeType
            }.getOrNull()
            ?: "image/jpeg"

        val isHeic = rawMime.contains("heic", ignoreCase = true) || rawMime.contains("heif", ignoreCase = true)
        val isPng = rawMime.contains("png", ignoreCase = true)
        val isWebp = rawMime.contains("webp", ignoreCase = true)
        val isJpeg = !isHeic && !isPng && !isWebp

        var orientation = ExifInterface.ORIENTATION_NORMAL
        var hasLocation = false
        try {
            val exif = ExifInterface(tempRaw.absolutePath)
            orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val lat = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE)
            val lon = exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE)
            hasLocation = !lat.isNullOrBlank() || !lon.isNullOrBlank()
        } catch (_: Exception) {
        }

        val targetFile = File(cacheDir, "photo_${UUID.randomUUID()}.jpg")

        if (quality == StoryQuality.ORIGINAL) {
            if (isHeic) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    try {
                        val source = ImageDecoder.createSource(tempRaw)
                        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        }
                        val outW = bitmap.width
                        val outH = bitmap.height
                        FileOutputStream(targetFile).use { out ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                        }
                        bitmap.recycle()
                        tempRaw.delete()
                        return@withContext PrepareResult.Success(
                            PreparedMedia(
                                file = targetFile,
                                mediaType = "image",
                                mimeType = "image/jpeg",
                                width = outW,
                                height = outH,
                                durationMs = 5000,
                                sizeBytes = targetFile.length()
                            )
                        )
                    } catch (e: Exception) {
                        tempRaw.delete()
                        return@withContext PrepareResult.Error("Could not process HEIC photo.")
                    }
                } else {
                    tempRaw.delete()
                    return@withContext PrepareResult.Error("This photo format isn't supported on this phone. Choose another photo.")
                }
            } else if (isPng || isWebp) {
                val ext = if (isPng) "png" else "webp"
                val outUnchanged = File(cacheDir, "photo_${UUID.randomUUID()}.$ext")
                if (!co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.safeMoveFile(tempRaw, outUnchanged)) {
                    tempRaw.delete()
                    return@withContext PrepareResult.Error("Could not save story photo.")
                }
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(outUnchanged.absolutePath, opts)
                return@withContext PrepareResult.Success(
                    PreparedMedia(
                        file = outUnchanged,
                        mediaType = "image",
                        mimeType = rawMime,
                        width = opts.outWidth,
                        height = opts.outHeight,
                        durationMs = 5000,
                        sizeBytes = outUnchanged.length()
                    )
                )
            } else {
                // Original JPEG: clear GPS tags with ExifInterface and keep pixels exactly as they are
                if (!co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.safeMoveFile(tempRaw, targetFile)) {
                    tempRaw.delete()
                    return@withContext PrepareResult.Error("Could not save story photo.")
                }
                if (removeLocation && hasLocation) {
                    try {
                        val exif = ExifInterface(targetFile.absolutePath)
                        exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, null)
                        exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, null)
                        exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, null)
                        exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, null)
                        exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, null)
                        exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE_REF, null)
                        exif.setAttribute(ExifInterface.TAG_GPS_DATESTAMP, null)
                        exif.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP, null)
                        exif.saveAttributes()
                    } catch (_: Exception) {
                    }
                }
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(targetFile.absolutePath, opts)
                return@withContext PrepareResult.Success(
                    PreparedMedia(
                        file = targetFile,
                        mediaType = "image",
                        mimeType = "image/jpeg",
                        width = opts.outWidth,
                        height = opts.outHeight,
                        durationMs = 5000,
                        sizeBytes = targetFile.length()
                    )
                )
            }
        }

        // HD or SD
        val maxLong = StoryRules.photoMaxLongSide(quality) ?: 2560
        val jpegQuality = StoryRules.photoJpegQuality(quality) ?: 92

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(tempRaw.absolutePath, bounds)
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        val origLong = maxOf(origW, origH)

        if (origLong <= maxLong && isJpeg && (!hasLocation || !removeLocation)) {
            if (!co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.safeMoveFile(tempRaw, targetFile)) {
                tempRaw.delete()
                return@withContext PrepareResult.Error("Could not save story photo.")
            }
            val note = "This photo is already within ${quality.label} limits."
            return@withContext PrepareResult.Success(
                PreparedMedia(
                    file = targetFile,
                    mediaType = "image",
                    mimeType = "image/jpeg",
                    width = origW,
                    height = origH,
                    durationMs = 5000,
                    sizeBytes = targetFile.length(),
                    note = note
                )
            )
        }

        // Decode with inSampleSize
        var inSampleSize = 1
        while (origLong / (inSampleSize * 2) >= maxLong) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(tempRaw.absolutePath, decodeOpts)
        tempRaw.delete()
        if (decoded == null) {
            return@withContext PrepareResult.Error("Could not decode photo.")
        }

        val currentLong = maxOf(decoded.width, decoded.height)
        val scale = if (currentLong > maxLong) maxLong.toFloat() / currentLong.toFloat() else 1f
        val matrix = co.znxdnd.echotalk.data.media.ReliableImageUploadEngine.exifTransformMatrix(orientation, scale)

        val processedBitmap = if (!matrix.isIdentity) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        } else {
            decoded
        }

        val outW = processedBitmap.width
        val outH = processedBitmap.height
        FileOutputStream(targetFile).use { out ->
            processedBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
        }
        if (processedBitmap != decoded) decoded.recycle()
        processedBitmap.recycle()

        PrepareResult.Success(
            PreparedMedia(
                file = targetFile,
                mediaType = "image",
                mimeType = "image/jpeg",
                width = outW,
                height = outH,
                durationMs = 5000,
                sizeBytes = targetFile.length()
            )
        )
    }

    suspend fun prepareVideo(
        context: Context,
        uri: Uri,
        quality: StoryQuality,
        removeLocation: Boolean
    ): PrepareResult = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val durationMs: Long
        val width: Int
        val height: Int
        val rotation: Int
        val bitrate: Int
        val frameRate: Float?
        val hasLocation: Boolean
        val mimeType: String
        var sizeBytes = 0L

        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            frameRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
            val locationMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
            hasLocation = !locationMeta.isNullOrBlank()
            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: "video/mp4"
        } catch (e: Exception) {
            retriever.release()
            return@withContext PrepareResult.Error("Could not read video metadata.")
        } finally {
            retriever.release()
        }

        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                sizeBytes = pfd.statSize
            }
        } catch (_: Exception) {
        }

        // HDR extraction via MediaExtractor
        var isHdr = false
        val extractor = MediaExtractor()
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                extractor.setDataSource(pfd.fileDescriptor)
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("video/")) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && format.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) {
                            val transfer = format.getInteger(MediaFormat.KEY_COLOR_TRANSFER)
                            if (transfer == MediaFormat.COLOR_TRANSFER_HLG || transfer == MediaFormat.COLOR_TRANSFER_ST2084) {
                                isHdr = true
                            }
                        }
                        break
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            extractor.release()
        }

        val info = VideoInfo(
            durationMs = durationMs,
            width = width,
            height = height,
            rotationDegrees = rotation,
            bitrate = bitrate,
            frameRate = frameRate,
            isHdr = isHdr,
            hasLocation = hasLocation,
            sizeBytes = sizeBytes
        )

        val plan = VideoPlanner.plan(info, quality, removeLocation)
        val cacheDir = File(context.cacheDir, "story_pipeline").apply { mkdirs() }

        when (plan) {
            is VideoPlan.Reject -> return@withContext PrepareResult.Error(plan.message)
            is VideoPlan.KeepOriginal -> {
                val copiedFile = File(cacheDir, "video_${UUID.randomUUID()}.mp4")
                try {
                    context.contentResolver.openInputStream(uri)?.use { inStream ->
                        copiedFile.outputStream().use { outStream -> inStream.copyTo(outStream) }
                    } ?: return@withContext PrepareResult.Error("Could not read video.")
                } catch (e: Exception) {
                    return@withContext PrepareResult.Error("Could not copy video: ${e.message}")
                }
                return@withContext PrepareResult.Success(
                    PreparedMedia(
                        file = copiedFile,
                        mediaType = "video",
                        mimeType = mimeType,
                        width = width,
                        height = height,
                        durationMs = durationMs.toInt(),
                        sizeBytes = copiedFile.length(),
                        note = plan.note
                    )
                )
            }
            is VideoPlan.Transcode -> {
                val transcodeOutput = File(cacheDir, "video_transcoded_${UUID.randomUUID()}.mp4")
                val success = transcodeVideo(context, uri, transcodeOutput, plan, info)
                val passed = success && verifyTranscode(info, transcodeOutput, plan)

                if (passed) {
                    val r = MediaMetadataRetriever()
                    var outW = width
                    var outH = height
                    try {
                        r.setDataSource(transcodeOutput.absolutePath)
                        outW = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: width
                        outH = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: height
                    } catch (_: Exception) {
                    } finally {
                        r.release()
                    }
                    return@withContext PrepareResult.Success(
                        PreparedMedia(
                            file = transcodeOutput,
                            mediaType = "video",
                            mimeType = "video/mp4",
                            width = outW,
                            height = outH,
                            durationMs = durationMs.toInt(),
                            sizeBytes = transcodeOutput.length()
                        )
                    )
                } else {
                    transcodeOutput.delete()
                    if (removeLocation) {
                        return@withContext PrepareResult.Error("Couldn't remove the location from this video. Try another video.")
                    } else if (info.sizeBytes <= StoryRules.MAX_ORIGINAL_VIDEO_BYTES) {
                        val copiedFile = File(cacheDir, "video_${UUID.randomUUID()}.mp4")
                        context.contentResolver.openInputStream(uri)?.use { inStream ->
                            copiedFile.outputStream().use { outStream -> inStream.copyTo(outStream) }
                        }
                        return@withContext PrepareResult.Success(
                            PreparedMedia(
                                file = copiedFile,
                                mediaType = "video",
                                mimeType = mimeType,
                                width = width,
                                height = height,
                                durationMs = durationMs.toInt(),
                                sizeBytes = copiedFile.length(),
                                note = "The compressed copy didn't pass the quality checks, so the original was used."
                            )
                        )
                    } else {
                        return@withContext PrepareResult.Error("Couldn't prepare this video. Try a shorter one.")
                    }
                }
            }
        }
    }
}
