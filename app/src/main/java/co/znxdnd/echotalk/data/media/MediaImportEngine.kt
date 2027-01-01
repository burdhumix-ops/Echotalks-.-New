package co.znxdnd.echotalk.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import co.znxdnd.echotalk.data.stories.PrepareResult
import co.znxdnd.echotalk.data.stories.StoryMediaPipeline
import co.znxdnd.echotalk.data.stories.StoryQuality
import co.znxdnd.echotalk.data.stories.StoryRules
import co.znxdnd.echotalk.data.stories.VideoInfo
import co.znxdnd.echotalk.data.stories.VideoPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ProbedMedia(
    val kind: MediaKind,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val hasLocation: Boolean,
    val cachedSourceFile: File,
    val thumbnailFile: File?
)

object MediaImportEngine {

    private const val STAGING_DIR = "media_staging"
    private const val CHAT_VIDEO_TARGET_SHORT_SIDE = 720
    private const val CHAT_VIDEO_TARGET_BITRATE = 2_200_000
    private const val CHAT_VIDEO_DIRECT_COPY_LIMIT_BYTES = 12L * 1024L * 1024L
    private const val CHAT_PHOTO_MAX_LONG_SIDE = ChatMediaPreparer.CHAT_IMAGE_MAX_LONG_SIDE

    fun stagingDir(context: Context): File =
        File(context.cacheDir, STAGING_DIR).apply { mkdirs() }

    suspend fun probeAndCacheUri(context: Context, uri: Uri): Result<ProbedMedia> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val detectedMime = resolver.getType(uri).orEmpty()
            val displayName = runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull().orEmpty()

            val isVideo = detectedMime.startsWith("video/", ignoreCase = true) ||
                MediaImportFormatting.isVideoReference(uri.toString()) ||
                MediaImportFormatting.isVideoReference(displayName)

            val dir = stagingDir(context)
            val ext = when {
                isVideo -> "mp4"
                detectedMime.contains("gif", ignoreCase = true) -> "gif"
                detectedMime.contains("png", ignoreCase = true) -> "png"
                detectedMime.contains("webp", ignoreCase = true) -> "webp"
                else -> "jpg"
            }
            val cachedFile = File(dir, "src_${UUID.randomUUID()}.$ext")

            val filePath = uri.path?.takeIf { it.isNotBlank() }
            if (uri.scheme == "file" && filePath != null) {
                val existing = File(filePath)
                if (existing.exists()) {
                    existing.copyTo(cachedFile, overwrite = true)
                }
            }
            if (!cachedFile.exists() || cachedFile.length() == 0L) {
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(cachedFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Could not open selected media."))
            }

            val sizeBytes = cachedFile.length()
            if (isVideo) {
                val retriever = MediaMetadataRetriever()
                var width = 0
                var height = 0
                var durationMs = 0L
                var hasLocation = false
                var mime = detectedMime.ifBlank { "video/mp4" }
                var thumbFile: File? = null
                try {
                    retriever.setDataSource(cachedFile.absolutePath)
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    hasLocation = !retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION).isNullOrBlank()
                    mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: mime

                    val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        val tFile = File(dir, "thumb_${UUID.randomUUID()}.jpg")
                        FileOutputStream(tFile).use { out ->
                            frame.compress(Bitmap.CompressFormat.JPEG, 82, out)
                        }
                        frame.recycle()
                        if (tFile.exists() && tFile.length() > 0L) {
                            thumbFile = tFile
                        }
                    }
                } finally {
                    runCatching { retriever.release() }
                }

                Result.success(
                    ProbedMedia(
                        kind = MediaKind.VIDEO,
                        mimeType = mime,
                        sizeBytes = sizeBytes,
                        width = width,
                        height = height,
                        durationMs = durationMs,
                        hasLocation = hasLocation,
                        cachedSourceFile = cachedFile,
                        thumbnailFile = thumbFile
                    )
                )
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(cachedFile.absolutePath, bounds)
                var hasLocation = false
                runCatching {
                    val exif = ExifInterface(cachedFile.absolutePath)
                    val lat = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE)
                    val lon = exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE)
                    hasLocation = !lat.isNullOrBlank() || !lon.isNullOrBlank()
                }
                Result.success(
                    ProbedMedia(
                        kind = MediaKind.IMAGE,
                        mimeType = detectedMime.ifBlank { bounds.outMimeType ?: "image/jpeg" },
                        sizeBytes = sizeBytes,
                        width = bounds.outWidth.coerceAtLeast(0),
                        height = bounds.outHeight.coerceAtLeast(0),
                        durationMs = 0L,
                        hasLocation = hasLocation,
                        cachedSourceFile = cachedFile,
                        thumbnailFile = cachedFile
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun prepareItem(
        context: Context,
        probed: ProbedMedia,
        quality: StoryQuality,
        stripLocation: Boolean,
        useStoryLimits: Boolean,
        maxVideoDurationMs: Long,
        onProgress: (Float, String) -> Unit
    ): MediaPrepStatus = withContext(Dispatchers.IO) {
        if (probed.kind == MediaKind.VIDEO) {
            if (probed.durationMs > maxVideoDurationMs) {
                val maxSec = maxVideoDurationMs / 1000L
                return@withContext MediaPrepStatus.Failed(
                    message = "Videos can be up to $maxSec seconds.",
                    recoverable = false
                )
            }

            val cachedUri = Uri.fromFile(probed.cachedSourceFile)
            if (useStoryLimits) {
                onProgress(0.35f, "Preparing story video...")
                return@withContext when (val res = StoryMediaPipeline.prepareVideo(context, cachedUri, quality, stripLocation)) {
                    is PrepareResult.Success -> MediaPrepStatus.Ready(
                        preparedFile = res.media.file,
                        thumbnailFile = probed.thumbnailFile,
                        mimeType = res.media.mimeType,
                        width = res.media.width,
                        height = res.media.height,
                        durationMs = res.media.durationMs.toLong(),
                        sizeBytes = res.media.sizeBytes,
                        originalSizeBytes = probed.sizeBytes,
                        note = res.media.note
                    )
                    is PrepareResult.Error -> MediaPrepStatus.Failed(res.message, recoverable = true)
                }
            }

            // Chat / Room video preparation
            onProgress(0.4f, "Optimizing clip...")
            val dir = stagingDir(context)
            if (probed.sizeBytes <= CHAT_VIDEO_DIRECT_COPY_LIMIT_BYTES && !stripLocation) {
                return@withContext MediaPrepStatus.Ready(
                    preparedFile = probed.cachedSourceFile,
                    thumbnailFile = probed.thumbnailFile,
                    mimeType = probed.mimeType,
                    width = probed.width,
                    height = probed.height,
                    durationMs = probed.durationMs,
                    sizeBytes = probed.sizeBytes,
                    originalSizeBytes = probed.sizeBytes
                )
            }

            val outFile = File(dir, "chat_video_${UUID.randomUUID()}.mp4")
            val info = VideoInfo(
                durationMs = probed.durationMs,
                width = probed.width.coerceAtLeast(1),
                height = probed.height.coerceAtLeast(1),
                rotationDegrees = 0,
                bitrate = 4_000_000,
                frameRate = null,
                isHdr = false,
                hasLocation = probed.hasLocation,
                sizeBytes = probed.sizeBytes
            )
            val plan = VideoPlan.Transcode(
                targetShortSide = CHAT_VIDEO_TARGET_SHORT_SIDE,
                bitrate = CHAT_VIDEO_TARGET_BITRATE
            )
            val transcoded = runCatching {
                StoryMediaPipeline.transcodeVideo(context, cachedUri, outFile, plan, info)
            }.getOrDefault(false)

            val finalFile = if (transcoded && outFile.exists() && outFile.length() > 0L) {
                outFile
            } else {
                outFile.delete()
                if (probed.sizeBytes <= co.znxdnd.echotalk.data.media.ChatMediaPreparer.CHAT_MEDIA_MAX_BYTES) {
                    probed.cachedSourceFile
                } else {
                    return@withContext MediaPrepStatus.Failed(
                        message = "Video exceeds the 20 MB chat limit. Try a shorter clip.",
                        recoverable = true
                    )
                }
            }
            if (finalFile.length() > co.znxdnd.echotalk.data.media.ChatMediaPreparer.CHAT_MEDIA_MAX_BYTES) {
                return@withContext MediaPrepStatus.Failed(
                    message = "Video exceeds the 20 MB chat limit. Try a shorter clip.",
                    recoverable = true
                )
            }

            MediaPrepStatus.Ready(
                preparedFile = finalFile,
                thumbnailFile = probed.thumbnailFile,
                mimeType = "video/mp4",
                width = probed.width,
                height = probed.height,
                durationMs = probed.durationMs,
                sizeBytes = finalFile.length(),
                originalSizeBytes = probed.sizeBytes,
                note = if (finalFile != probed.cachedSourceFile) "Compressed for smooth delivery" else ""
            )
        } else {
            val cachedUri = Uri.fromFile(probed.cachedSourceFile)
            if (useStoryLimits) {
                onProgress(0.45f, "Preparing story photo...")
                return@withContext when (val res = StoryMediaPipeline.preparePhoto(context, cachedUri, quality, stripLocation)) {
                    is PrepareResult.Success -> MediaPrepStatus.Ready(
                        preparedFile = res.media.file,
                        thumbnailFile = res.media.file,
                        mimeType = res.media.mimeType,
                        width = res.media.width,
                        height = res.media.height,
                        durationMs = 0L,
                        sizeBytes = res.media.sizeBytes,
                        originalSizeBytes = probed.sizeBytes,
                        note = res.media.note
                    )
                    is PrepareResult.Error -> MediaPrepStatus.Failed(res.message, recoverable = true)
                }
            }

            onProgress(0.45f, "Polishing photo...")
            prepareOrientedJpeg(
                context = context,
                sourceFile = probed.cachedSourceFile,
                maxLongSide = CHAT_PHOTO_MAX_LONG_SIDE,
                jpegQuality = ChatMediaPreparer.CHAT_IMAGE_JPEG_QUALITY,
                stripLocation = stripLocation,
                originalBytes = probed.sizeBytes
            )
        }
    }

    private fun prepareOrientedJpeg(
        context: Context,
        sourceFile: File,
        maxLongSide: Int,
        jpegQuality: Int,
        stripLocation: Boolean,
        originalBytes: Long
    ): MediaPrepStatus {
        return try {
            val dir = stagingDir(context)
            val prepared = ChatMediaPreparer.prepareChatImage(
                context = context,
                uri = Uri.fromFile(sourceFile),
                isDoodle = false
            ).getOrElse { err ->
                return MediaPrepStatus.Failed(
                    message = err.message ?: "Unsupported or corrupted image.",
                    recoverable = false
                )
            }
            val targetFile = File(dir, "img_${UUID.randomUUID()}.${prepared.extension}")
            FileOutputStream(targetFile).use { out ->
                out.write(prepared.bytes)
                out.flush()
            }
            MediaPrepStatus.Ready(
                preparedFile = targetFile,
                thumbnailFile = targetFile,
                mimeType = prepared.mimeType,
                width = prepared.width,
                height = prepared.height,
                durationMs = 0L,
                sizeBytes = targetFile.length(),
                originalSizeBytes = originalBytes
            )
        } catch (e: Exception) {
            MediaPrepStatus.Failed(e.message ?: "Failed to prepare image.")
        }
    }

    fun cleanupStagingFiles(vararg files: File?) {
        files.forEach { file ->
            if (file != null && file.exists()) {
                runCatching { file.delete() }
            }
        }
    }
}
