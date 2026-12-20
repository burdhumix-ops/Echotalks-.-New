package co.znxdnd.echotalk.data.editor

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Crop
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import co.znxdnd.echotalk.data.media.compat.MediaProbe
import co.znxdnd.echotalk.data.media.compat.OutputPlan
import co.znxdnd.echotalk.data.media.compat.OutputPlanner
import co.znxdnd.echotalk.data.media.compat.OutputVerifier
import co.znxdnd.echotalk.data.media.compat.ProbedMediaKind
import co.znxdnd.echotalk.data.media.compat.VerifyResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.roundToInt

sealed interface RenderOutcome {
    data class Success(
        val file: File,
        val mimeType: String,
        val width: Int,
        val height: Int,
        val durationMs: Long,
        val sizeBytes: Long
    ) : RenderOutcome

    data class Failure(val userMessage: String) : RenderOutcome
}

/**
 * Renders an [EditDocument] into a verified, privacy-clean output file
 * (never modifying the source file and always stripping location metadata).
 */
object EditRenderer {

    suspend fun render(
        context: Context,
        doc: EditDocument,
        preset: ExportPreset,
        onProgress: (Float) -> Unit = {}
    ): RenderOutcome = withContext(Dispatchers.IO) {
        val validation = EditRules.validate(doc)
        if (!validation.isValid) {
            return@withContext RenderOutcome.Failure(validation.errors.first())
        }

        val sourceUri = Uri.parse(doc.sourceUri)
        val probe = MediaProbe.probeUri(context, sourceUri)
        if (!probe.ok) {
            return@withContext RenderOutcome.Failure(probe.userMessage)
        }

        val outDir = File(context.cacheDir, "editor_exports").apply { mkdirs() }
        val plan = OutputPlanner.planFor(probe, doc, preset)

        when (plan) {
            is OutputPlan.Reject -> RenderOutcome.Failure(plan.reasonCode.userMessage)
            is OutputPlan.EncodeImage -> EditImageRenderer.renderImage(context, sourceUri, doc, plan, outDir, onProgress)
            is OutputPlan.TranscodeAudioM4a -> renderAudio(context, sourceUri, doc, outDir, onProgress)
            is OutputPlan.RemuxVideoMp4 -> renderVideo(
                context, sourceUri, doc,
                OutputPlan.TranscodeVideoMp4(maxShortSide = null, videoBitrateBps = null),
                outDir, onProgress, isRemux = true
            )
            is OutputPlan.TranscodeVideoMp4 -> renderVideo(context, sourceUri, doc, plan, outDir, onProgress, isRemux = false)
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun renderVideo(
        context: Context,
        sourceUri: Uri,
        doc: EditDocument,
        plan: OutputPlan.TranscodeVideoMp4,
        outDir: File,
        onProgress: (Float) -> Unit,
        isRemux: Boolean
    ): RenderOutcome {
        val outFile = File(outDir, "edit_${UUID.randomUUID()}.mp4")
        val startMs = doc.trimStartMs.coerceAtLeast(0L)
        val endMs = doc.effectiveEndMs.takeIf { it > startMs }
        val clipBuilder = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs)
        if (endMs != null) clipBuilder.setEndPositionMs(endMs)
        val mediaItem = MediaItem.Builder()
            .setUri(sourceUri)
            .setClippingConfiguration(clipBuilder.build())
            .build()

        val videoEffects = mutableListOf<Effect>()
        if (!doc.cropRect.isFull) {
            val l = doc.cropRect.left * 2f - 1f
            val r = doc.cropRect.right * 2f - 1f
            val t = 1f - doc.cropRect.top * 2f
            val b = 1f - doc.cropRect.bottom * 2f
            videoEffects.add(Crop(l, r, b, t))
        }
        if (doc.rotationDeg != 0 || doc.flipHorizontal || doc.flipVertical) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(-doc.rotationDeg.toFloat())
                    .setScale(if (doc.flipHorizontal) -1f else 1f, if (doc.flipVertical) -1f else 1f)
                    .build()
            )
        }
        if (doc.filterId != "original" || !doc.adjustments.isIdentity) {
            val matrix = FilterPresets.buildColorMatrix(doc.filterId, doc.filterIntensity, doc.adjustments)
            videoEffects.add(RgbMatrix { _, _ -> toColumnMajor4x4(matrix) })
        }
        plan.maxShortSide?.let { shortSide ->
            val rot90 = doc.rotationDeg == 90 || doc.rotationDeg == 270
            val dw = if (rot90) doc.sourceHeight else doc.sourceWidth
            val dh = if (rot90) doc.sourceWidth else doc.sourceHeight
            val targetH = if (dh > dw && dw > 0) {
                val raw = (shortSide.toFloat() * dh.toFloat() / dw.toFloat()).roundToInt()
                if (raw % 2 != 0) raw + 1 else raw
            } else {
                shortSide
            }
            videoEffects.add(Presentation.createForHeight(targetH))
        }

        val audioProcessors = emptyList<AudioProcessor>()
        val editedBuilder = EditedMediaItem.Builder(mediaItem)
            .setRemoveAudio(doc.videoVolume == 0)
            .setEffects(Effects(audioProcessors, videoEffects))

        val ok = runTransformer(
            context = context,
            item = editedBuilder.build(),
            outputFile = outFile,
            videoBitrate = if (isRemux) null else plan.videoBitrateBps,
            onProgress = onProgress
        )
        if (!ok) {
            outFile.delete()
            return RenderOutcome.Failure(VerifyResult.VERIFY_FAILURE_MESSAGE)
        }
        val maxDur = EditRules.maxDurationMsFor(doc.targetPurpose, EditorMediaKind.VIDEO)
        return when (val v = OutputVerifier.verify(MediaProbe.probeFile(outFile, maxDur), ProbedMediaKind.VIDEO, maxDur)) {
            is VerifyResult.Verified -> RenderOutcome.Success(
                file = outFile,
                mimeType = "video/mp4",
                width = v.probe.width,
                height = v.probe.height,
                durationMs = v.probe.durationMs,
                sizeBytes = outFile.length()
            )
            is VerifyResult.Failed -> {
                outFile.delete()
                RenderOutcome.Failure(v.userMessage)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun renderAudio(
        context: Context,
        sourceUri: Uri,
        doc: EditDocument,
        outDir: File,
        onProgress: (Float) -> Unit
    ): RenderOutcome {
        val outFile = File(outDir, "edit_${UUID.randomUUID()}.m4a")
        val clipBuilder = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(doc.trimStartMs.coerceAtLeast(0L))
        if (doc.effectiveEndMs > doc.trimStartMs) clipBuilder.setEndPositionMs(doc.effectiveEndMs)
        val item = EditedMediaItem.Builder(
            MediaItem.Builder().setUri(sourceUri).setClippingConfiguration(clipBuilder.build()).build()
        ).setRemoveVideo(true).build()
        val ok = runTransformer(context, item, outFile, videoBitrate = null, onProgress = onProgress)
        if (!ok) {
            outFile.delete()
            return RenderOutcome.Failure(VerifyResult.VERIFY_FAILURE_MESSAGE)
        }
        return when (val v = OutputVerifier.verify(MediaProbe.probeFile(outFile), ProbedMediaKind.AUDIO)) {
            is VerifyResult.Verified -> RenderOutcome.Success(outFile, "audio/mp4", 0, 0, v.probe.durationMs, outFile.length())
            is VerifyResult.Failed -> {
                outFile.delete()
                RenderOutcome.Failure(v.userMessage)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun runTransformer(
        context: Context,
        item: EditedMediaItem,
        outputFile: File,
        videoBitrate: Int?,
        onProgress: (Float) -> Unit
    ): Boolean = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val encoderBuilder = DefaultEncoderFactory.Builder(context)
            if (videoBitrate != null && videoBitrate > 0) {
                encoderBuilder.setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder().setBitrate(videoBitrate).build()
                )
            }
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderBuilder.build())
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        onProgress(1f)
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        if (cont.isActive) cont.resume(false)
                    }
                })
                .build()
            cont.invokeOnCancellation { transformer.cancel() }
            transformer.start(Composition.Builder(EditedMediaItemSequence(item)).build(), outputFile.absolutePath)
        }
    }

    /** Converts Android row-major 4x5 ColorMatrix into OpenGL column-major 4x4 matrix. */
    private fun toColumnMajor4x4(cm20: FloatArray): FloatArray = floatArrayOf(
        cm20[0], cm20[5], cm20[10], 0f,
        cm20[1], cm20[6], cm20[11], 0f,
        cm20[2], cm20[7], cm20[12], 0f,
        cm20[4] / 255f, cm20[9] / 255f, cm20[14] / 255f, 1f
    )
}
