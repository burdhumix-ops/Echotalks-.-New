package co.znxdnd.echotalk.data.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.net.Uri
import co.znxdnd.echotalk.data.media.compat.MediaFormatRules
import co.znxdnd.echotalk.data.media.compat.MediaProbe
import co.znxdnd.echotalk.data.media.compat.OutputPlan
import co.znxdnd.echotalk.data.media.compat.OutputVerifier
import co.znxdnd.echotalk.data.media.compat.ProbedMediaKind
import co.znxdnd.echotalk.data.media.compat.SafeImageDecoder
import co.znxdnd.echotalk.data.media.compat.VerifyResult
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Renders edited photo documents cleanly using [SafeImageDecoder], applies
 * orientation/crop/filters/overlays, strips EXIF metadata, and verifies output.
 */
internal object EditImageRenderer {

    fun renderImage(
        context: Context,
        sourceUri: Uri,
        doc: EditDocument,
        plan: OutputPlan.EncodeImage,
        outDir: File,
        onProgress: (Float) -> Unit
    ): RenderOutcome {
        onProgress(0.15f)
        val maxSide = plan.maxLongSide ?: MediaFormatRules.MAX_DIMENSION_PX
        val decoded = when (val res = SafeImageDecoder.decodeForDisplay(context, sourceUri, maxSide)) {
            is SafeImageDecoder.DecodeOutcome.Success -> res.bitmap
            is SafeImageDecoder.DecodeOutcome.Failure -> return RenderOutcome.Failure(res.userMessage)
        }
        onProgress(0.45f)

        val transformed = transformBitmap(decoded, doc)
        if (transformed !== decoded) decoded.recycle()

        val outputBitmap = Bitmap.createBitmap(transformed.width, transformed.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val cm = ColorMatrix(FilterPresets.buildColorMatrix(doc.filterId, doc.filterIntensity, doc.adjustments))
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(transformed, 0f, 0f, paint)
        transformed.recycle()

        drawStrokesAndLayers(canvas, doc, outputBitmap.width.toFloat(), outputBitmap.height.toFloat())
        onProgress(0.8f)

        val ext = if (plan.outputMime == "image/png") "png" else "jpg"
        val outFile = File(outDir, "edit_${UUID.randomUUID()}.$ext")
        val ok = SafeImageDecoder.writeCleanBitmap(outputBitmap, outFile, plan.outputMime, plan.jpegQuality ?: 92)
        val w = outputBitmap.width
        val h = outputBitmap.height
        outputBitmap.recycle()

        if (!ok) {
            outFile.delete()
            return RenderOutcome.Failure(VerifyResult.VERIFY_FAILURE_MESSAGE)
        }
        return when (val v = OutputVerifier.verify(MediaProbe.probeFile(outFile), ProbedMediaKind.IMAGE)) {
            is VerifyResult.Verified -> {
                onProgress(1f)
                RenderOutcome.Success(outFile, plan.outputMime, w, h, 0L, outFile.length())
            }
            is VerifyResult.Failed -> {
                outFile.delete()
                RenderOutcome.Failure(v.userMessage)
            }
        }
    }

    private fun transformBitmap(src: Bitmap, doc: EditDocument): Bitmap {
        val m = Matrix()
        if (doc.rotationDeg != 0) m.postRotate(doc.rotationDeg.toFloat())
        if (doc.flipHorizontal || doc.flipVertical) {
            m.postScale(if (doc.flipHorizontal) -1f else 1f, if (doc.flipVertical) -1f else 1f)
        }
        val rotated = if (!m.isIdentity) Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true) else src
        if (doc.cropRect.isFull) return rotated
        val l = (doc.cropRect.left * rotated.width).roundToInt().coerceIn(0, rotated.width - 1)
        val t = (doc.cropRect.top * rotated.height).roundToInt().coerceIn(0, rotated.height - 1)
        val r = (doc.cropRect.right * rotated.width).roundToInt().coerceIn(l + 1, rotated.width)
        val b = (doc.cropRect.bottom * rotated.height).roundToInt().coerceIn(t + 1, rotated.height)
        val cropped = Bitmap.createBitmap(rotated, l, t, (r - l).coerceAtLeast(1), (b - t).coerceAtLeast(1))
        if (rotated !== src) rotated.recycle()
        return cropped
    }

    private fun drawStrokesAndLayers(canvas: Canvas, doc: EditDocument, w: Float, h: Float) {
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        doc.drawingStrokes.filterNot { it.isEraser }.forEach { stroke ->
            if (stroke.points.size < 2) return@forEach
            val path = Path().apply {
                moveTo(stroke.points.first().x * w, stroke.points.first().y * h)
                stroke.points.drop(1).forEach { lineTo(it.x * w, it.y * h) }
            }
            strokePaint.color = stroke.colorArgb.toInt()
            strokePaint.strokeWidth = stroke.widthPx * (w / 400f).coerceAtLeast(1f)
            canvas.drawPath(path, strokePaint)
        }
        doc.textLayers.forEach { layer ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.colorArgb.toInt()
                textSize = layer.sizeSp * layer.scale * (w / 360f).coerceAtLeast(1f)
                textAlign = when (layer.align) {
                    EditorTextAlign.LEFT -> Paint.Align.LEFT
                    EditorTextAlign.CENTER -> Paint.Align.CENTER
                    EditorTextAlign.RIGHT -> Paint.Align.RIGHT
                }
                typeface = when (layer.fontStyle) {
                    EditorTextFontStyle.CLASSIC -> Typeface.SERIF
                    EditorTextFontStyle.BOLD_POP -> Typeface.DEFAULT_BOLD
                    EditorTextFontStyle.MONO -> Typeface.MONOSPACE
                    EditorTextFontStyle.MODERN -> Typeface.SANS_SERIF
                }
            }
            canvas.save()
            canvas.translate(layer.x * w, layer.y * h)
            canvas.rotate(layer.rotationDeg)
            canvas.drawText(layer.text, 0f, 0f, paint)
            canvas.restore()
        }
        doc.stickerLayers.filter { it.isEmoji }.forEach { st ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 48f * st.scale * (w / 360f).coerceAtLeast(1f)
                textAlign = Paint.Align.CENTER
            }
            canvas.save()
            canvas.translate(st.x * w, st.y * h)
            canvas.rotate(st.rotationDeg)
            canvas.drawText(st.stickerRef, 0f, 0f, paint)
            canvas.restore()
        }
    }
}
