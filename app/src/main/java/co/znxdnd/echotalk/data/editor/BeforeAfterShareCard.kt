package co.znxdnd.echotalk.data.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import co.znxdnd.echotalk.data.media.compat.SafeImageDecoder
import java.io.File
import java.util.UUID

/**
 * Generates a side-by-side Before / After photo share card image with optional caption
 * and zero identifying EXIF metadata.
 */
object BeforeAfterShareCard {

    fun generate(
        context: Context,
        doc: EditDocument,
        caption: String
    ): File? {
        if (doc.mediaKind != EditorMediaKind.PHOTO) return null
        val source = when (val res = SafeImageDecoder.decodeForDisplay(context, Uri.parse(doc.sourceUri), 1080)) {
            is SafeImageDecoder.DecodeOutcome.Success -> res.bitmap
            is SafeImageDecoder.DecodeOutcome.Failure -> return null
        }

        val cardW = 1080
        val imgH = 720
        val headerH = 72
        val footerH = if (caption.isBlank()) 40 else 112
        val cardH = headerH + imgH + footerH
        val out = Bitmap.createBitmap(cardW, cardH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.parseColor("#141218"))

        val halfW = cardW / 2
        val gap = 6
        val srcRect = centerCropRect(source.width, source.height, (halfW - gap).toFloat() / imgH)
        val leftDst = Rect(0, headerH, halfW - gap / 2, headerH + imgH)
        val rightDst = Rect(halfW + gap / 2, headerH, cardW, headerH + imgH)

        // Left: Original ("Before")
        canvas.drawBitmap(source, srcRect, leftDst, Paint(Paint.FILTER_BITMAP_FLAG))

        // Right: Edited ("After")
        val editPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(
                ColorMatrix(FilterPresets.buildColorMatrix(doc.filterId, doc.filterIntensity, doc.adjustments))
            )
        }
        canvas.drawBitmap(source, srcRect, rightDst, editPaint)
        source.recycle()

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("BEFORE", halfW / 2f, headerH - 22f, labelPaint)
        canvas.drawText("AFTER", halfW + halfW / 2f, headerH - 22f, labelPaint)

        if (caption.isNotBlank()) {
            val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E6E0E9")
                textSize = 30f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(caption.take(64), cardW / 2f, headerH + imgH + 66f, capPaint)
        }

        val outDir = File(context.cacheDir, "editor_exports").apply { mkdirs() }
        val file = File(outDir, "before_after_${UUID.randomUUID()}.jpg")
        val ok = SafeImageDecoder.writeCleanBitmap(out, file, "image/jpeg", 90)
        out.recycle()
        return if (ok) file else null
    }

    private fun centerCropRect(srcW: Int, srcH: Int, targetRatio: Float): Rect {
        val srcRatio = srcW.toFloat() / srcH.coerceAtLeast(1)
        return if (srcRatio > targetRatio) {
            val newW = (srcH * targetRatio).toInt().coerceAtLeast(1)
            val left = (srcW - newW) / 2
            Rect(left, 0, left + newW, srcH)
        } else {
            val newH = (srcW / targetRatio).toInt().coerceAtLeast(1)
            val top = (srcH - newH) / 2
            Rect(0, top, srcW, top + newH)
        }
    }
}
