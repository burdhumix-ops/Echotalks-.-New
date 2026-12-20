package co.znxdnd.echotalk.data.media.compat

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import java.io.File

/**
 * Real-format media inspector. Never trusts filename extensions.
 * Uses [MediaExtractor] for video/audio tracks and [ImageDecoder] (API 28+) /
 * [BitmapFactory] bounds decode (API 24-27) for images.
 */
object MediaProbe {

    fun probeUri(context: Context, uri: Uri, maxDurationMs: Long = 0L): ProbeResult {
        val sizeBytes = MediaContainerSniffer.resolveSizeBytes(context, uri)
        val header = MediaContainerSniffer.readMagicHeader(context, uri)
        val sniffedMime = MediaContainerSniffer.sniffContainerMime(header)
        val resolverMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()

        return if (MediaContainerSniffer.isImageHeader(sniffedMime) ||
            (sniffedMime == null && resolverMime?.startsWith("image/") == true)
        ) {
            probeImageUri(context, uri, sniffedMime ?: resolverMime, sizeBytes, header)
        } else {
            probeAvUri(context, uri, sniffedMime ?: resolverMime, sizeBytes, maxDurationMs)
        }
    }

    fun probeFile(file: File, maxDurationMs: Long = 0L): ProbeResult {
        if (!file.exists() || !file.isFile) {
            return ProbeResult(ok = false, kind = ProbedMediaKind.UNKNOWN, reasonCode = MediaReasonCode.CORRUPT_FILE)
        }
        val sizeBytes = file.length()
        val header = MediaContainerSniffer.readMagicHeader(file)
        val sniffedMime = MediaContainerSniffer.sniffContainerMime(header)

        return if (MediaContainerSniffer.isImageHeader(sniffedMime)) {
            probeImageFile(file, sniffedMime, sizeBytes, header)
        } else {
            probeAvFile(file, sniffedMime, sizeBytes, maxDurationMs)
        }
    }

    private fun probeImageUri(
        context: Context,
        uri: Uri,
        fallbackMime: String?,
        sizeBytes: Long,
        header: ByteArray
    ): ProbeResult {
        val isGif = fallbackMime == "image/gif" || (header.size >= 6 &&
            String(header, 0, 6, Charsets.US_ASCII).startsWith("GIF8"))
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                var w = 0
                var h = 0
                var mime = fallbackMime
                var animated = false
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                    w = info.size.width
                    h = info.size.height
                    mime = info.mimeType.ifBlank { fallbackMime }
                    animated = info.isAnimated
                    decoder.setTargetSize(1, 1)
                }
                MediaFormatRules.evaluateProbe(
                    ProbedMediaKind.IMAGE, mime, null, null, w, h, 0, 0L, sizeBytes,
                    hasAlpha = mime.equals("image/png", true) || mime.equals("image/webp", true),
                    isAnimatedGif = isGif && animated
                )
            } else {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                val mime = opts.outMimeType ?: fallbackMime
                MediaFormatRules.evaluateProbe(
                    ProbedMediaKind.IMAGE, mime, null, null, opts.outWidth, opts.outHeight, 0, 0L, sizeBytes,
                    hasAlpha = mime.equals("image/png", true),
                    isAnimatedGif = isGif
                )
            }
        } catch (_: Exception) {
            ProbeResult(ok = false, kind = ProbedMediaKind.IMAGE, sizeBytes = sizeBytes, reasonCode = MediaReasonCode.CORRUPT_FILE)
        }
    }

    private fun probeImageFile(
        file: File,
        fallbackMime: String?,
        sizeBytes: Long,
        header: ByteArray
    ): ProbeResult {
        val isGif = fallbackMime == "image/gif" || (header.size >= 6 &&
            String(header, 0, 6, Charsets.US_ASCII).startsWith("GIF8"))
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                var w = 0
                var h = 0
                var mime = fallbackMime
                var animated = false
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, info, _ ->
                    w = info.size.width
                    h = info.size.height
                    mime = info.mimeType.ifBlank { fallbackMime }
                    animated = info.isAnimated
                    decoder.setTargetSize(1, 1)
                }
                MediaFormatRules.evaluateProbe(
                    ProbedMediaKind.IMAGE, mime, null, null, w, h, 0, 0L, sizeBytes,
                    hasAlpha = mime.equals("image/png", true),
                    isAnimatedGif = isGif && animated
                )
            } else {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                val mime = opts.outMimeType ?: fallbackMime
                MediaFormatRules.evaluateProbe(
                    ProbedMediaKind.IMAGE, mime, null, null, opts.outWidth, opts.outHeight, 0, 0L, sizeBytes,
                    hasAlpha = mime.equals("image/png", true),
                    isAnimatedGif = isGif
                )
            }
        } catch (_: Exception) {
            ProbeResult(ok = false, kind = ProbedMediaKind.IMAGE, sizeBytes = sizeBytes, reasonCode = MediaReasonCode.CORRUPT_FILE)
        }
    }

    private fun probeAvUri(context: Context, uri: Uri, containerMime: String?, sizeBytes: Long, maxDurationMs: Long): ProbeResult {
        val extractor = MediaExtractor()
        val retriever = MediaMetadataRetriever()
        return try {
            extractor.setDataSource(context, uri, null)
            runCatching { retriever.setDataSource(context, uri) }
            inspectAvTracks(extractor, retriever, containerMime, sizeBytes, maxDurationMs)
        } catch (_: SecurityException) {
            ProbeResult(ok = false, kind = ProbedMediaKind.UNKNOWN, sizeBytes = sizeBytes, isDrmProtected = true, reasonCode = MediaReasonCode.DRM_PROTECTED)
        } catch (_: Exception) {
            val code = if (containerMime == null) MediaReasonCode.UNSUPPORTED_FORMAT else MediaReasonCode.CORRUPT_FILE
            val kind = if (containerMime == null) ProbedMediaKind.UNKNOWN else ProbedMediaKind.VIDEO
            ProbeResult(ok = false, kind = kind, mimeType = containerMime, sizeBytes = sizeBytes, reasonCode = code)
        } finally {
            runCatching { extractor.release() }
            runCatching { retriever.release() }
        }
    }

    private fun probeAvFile(file: File, containerMime: String?, sizeBytes: Long, maxDurationMs: Long): ProbeResult {
        val extractor = MediaExtractor()
        val retriever = MediaMetadataRetriever()
        return try {
            extractor.setDataSource(file.absolutePath)
            runCatching { retriever.setDataSource(file.absolutePath) }
            inspectAvTracks(extractor, retriever, containerMime, sizeBytes, maxDurationMs)
        } catch (_: Exception) {
            ProbeResult(ok = false, kind = ProbedMediaKind.UNKNOWN, sizeBytes = sizeBytes, reasonCode = MediaReasonCode.CORRUPT_FILE)
        } finally {
            runCatching { extractor.release() }
            runCatching { retriever.release() }
        }
    }

    private fun inspectAvTracks(
        extractor: MediaExtractor,
        retriever: MediaMetadataRetriever,
        containerMime: String?,
        sizeBytes: Long,
        maxDurationMs: Long
    ): ProbeResult {
        var videoMime: String? = null
        var audioMime: String? = null
        var width = 0
        var height = 0
        var rotation = 0
        var durationUs = 0L

        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME)?.lowercase() ?: continue
            if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                durationUs = maxOf(durationUs, fmt.getLong(MediaFormat.KEY_DURATION))
            }
            if (mime.startsWith("video/") && videoMime == null) {
                videoMime = mime
                if (fmt.containsKey(MediaFormat.KEY_WIDTH)) width = fmt.getInteger(MediaFormat.KEY_WIDTH)
                if (fmt.containsKey(MediaFormat.KEY_HEIGHT)) height = fmt.getInteger(MediaFormat.KEY_HEIGHT)
                if (fmt.containsKey(MediaFormat.KEY_ROTATION)) rotation = fmt.getInteger(MediaFormat.KEY_ROTATION)
            } else if (mime.startsWith("audio/") && audioMime == null) {
                audioMime = mime
            }
        }

        val rDur = runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() }.getOrNull() ?: 0L
        val durationMs = maxOf(durationUs / 1000L, rDur)
        if (width <= 0) width = runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() }.getOrNull() ?: 0
        if (height <= 0) height = runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() }.getOrNull() ?: 0
        if (rotation == 0) rotation = runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() }.getOrNull() ?: 0

        val kind = when {
            videoMime != null -> ProbedMediaKind.VIDEO
            audioMime != null -> ProbedMediaKind.AUDIO
            else -> ProbedMediaKind.UNKNOWN
        }
        val effectiveMime = containerMime
            ?: runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) }.getOrNull()
            ?: videoMime ?: audioMime

        return MediaFormatRules.evaluateProbe(kind, effectiveMime, videoMime, audioMime, width, height, rotation, durationMs, sizeBytes, maxDurationMs = maxDurationMs)
    }
}
