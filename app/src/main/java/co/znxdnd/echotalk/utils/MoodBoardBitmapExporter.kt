package co.znxdnd.echotalk.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.FileProvider
import co.znxdnd.echotalk.data.experience.MoodBoardItem
import java.io.File
import java.io.FileOutputStream

/**
 * Exports a local Mood Board snapshot as a PNG file in cacheDir/board_exports
 * for private peer sharing, recycling bitmaps promptly after compression.
 */
object MoodBoardBitmapExporter {

    fun exportMoodBoardToPngFile(
        context: Context,
        friendName: String,
        items: List<MoodBoardItem>
    ): File {
        val exportDir = File(context.cacheDir, "board_exports").apply { mkdirs() }
        val outputFile = File(exportDir, "mood_board_${System.currentTimeMillis()}.png")

        val width = 1080
        val headerHeight = 160
        val cardHeight = 136
        val spacing = 20
        val visibleItems = items.take(8)
        val height = (headerHeight + (visibleItems.size.coerceAtLeast(1) * (cardHeight + spacing)) + 80)
            .coerceIn(480, 1920)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.parseColor("#0F172A"))

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 46f
                isFakeBoldText = true
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                textSize = 28f
            }
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8FAFC")
                textSize = 30f
            }

            canvas.drawText("Our Mood Board", 56f, 84f, titlePaint)
            canvas.drawText(
                "Private board • Between you and ${friendName.ifBlank { "Friend" }}",
                56f,
                126f,
                subPaint
            )

            var topY = headerHeight.toFloat()
            if (visibleItems.isEmpty()) {
                val rect = RectF(56f, topY, (width - 56).toFloat(), topY + cardHeight)
                canvas.drawRoundRect(rect, 28f, 28f, cardPaint)
                canvas.drawText("A calm space for notes, songs, and photos.", 84f, topY + 78f, bodyPaint)
            } else {
                visibleItems.forEach { item ->
                    val rect = RectF(56f, topY, (width - 56).toFloat(), topY + cardHeight)
                    canvas.drawRoundRect(rect, 28f, 28f, cardPaint)
                    val kindLabel = item.kind.replaceFirstChar { it.uppercase() }
                    val snippet = item.textValue?.take(46) ?: kindLabel
                    canvas.drawText("$kindLabel • $snippet", 84f, topY + 62f, bodyPaint)
                    val author = if (item.isMine) "You" else item.addedByName.ifBlank { friendName }
                    canvas.drawText("Shared by $author", 84f, topY + 104f, subPaint)
                    topY += cardHeight + spacing
                }
            }

            FileOutputStream(outputFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
            }
        } finally {
            bitmap.recycle()
        }
        return outputFile
    }

    fun createShareIntent(context: Context, file: File, friendName: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Our Mood Board with ${friendName.ifBlank { "Friend" }}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
