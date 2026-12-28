package co.znxdnd.echotalk.weather

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.cos
import kotlin.math.sin

enum class SnowSpriteKind {
    CRYSTAL,
    FLUFFY,
    DUST
}

/**
 * Generates white alpha-mask weather sprites into bitmaps at runtime (zero binary
 * assets). Callers tint the sprites using `MaterialTheme.colorScheme` colors.
 */
object WeatherSpriteAtlas {
    const val SNOW_CRYSTAL_VARIANTS = 8
    const val SNOW_FLUFFY_VARIANTS = 4
    const val AUTUMN_LEAF_VARIANTS = 4

    private const val SPRITE_PX = 64

    val snowCrystals: List<ImageBitmap> by lazy {
        List(SNOW_CRYSTAL_VARIANTS) { createSnowCrystal(it).asImageBitmap() }
    }

    val snowFluffy: List<ImageBitmap> by lazy {
        List(SNOW_FLUFFY_VARIANTS) { createFluffyFlake(it).asImageBitmap() }
    }

    val snowDust: ImageBitmap by lazy { createSoftMote(SPRITE_PX).asImageBitmap() }

    val autumnLeaves: List<ImageBitmap> by lazy {
        List(AUTUMN_LEAF_VARIANTS) { createAutumnLeaf(it).asImageBitmap() }
    }

    val springBlossom: ImageBitmap by lazy { createSpringBlossom().asImageBitmap() }

    val summerMote: ImageBitmap by lazy { createSoftMote(SPRITE_PX).asImageBitmap() }

    /**
     * Exact deterministic distribution: 40% crystals, 35% fluffy flakes, 25% fine dust.
     */
    fun classifySnowVariant(index: Int, total: Int): SnowSpriteKind {
        val safeMod = ((index % 20) + 20) % 20
        return when {
            safeMod < 8 -> SnowSpriteKind.CRYSTAL
            safeMod < 15 -> SnowSpriteKind.FLUFFY
            else -> SnowSpriteKind.DUST
        }
    }

    fun snowBitmap(kind: SnowSpriteKind, variantIndex: Int): ImageBitmap = when (kind) {
        SnowSpriteKind.CRYSTAL -> snowCrystals[((variantIndex % SNOW_CRYSTAL_VARIANTS) + SNOW_CRYSTAL_VARIANTS) % SNOW_CRYSTAL_VARIANTS]
        SnowSpriteKind.FLUFFY -> snowFluffy[((variantIndex % SNOW_FLUFFY_VARIANTS) + SNOW_FLUFFY_VARIANTS) % SNOW_FLUFFY_VARIANTS]
        SnowSpriteKind.DUST -> snowDust
    }

    fun createSnowCrystal(variant: Int): Bitmap {
        val bmp = Bitmap.createBitmap(SPRITE_PX, SPRITE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = SPRITE_PX / 2f
        val cy = SPRITE_PX / 2f
        val armLen = SPRITE_PX * (0.38f + (variant % 3) * 0.03f)
        val branchFactor = 0.28f + (variant % 4) * 0.05f
        val branchAngle = Math.toRadians(48.0 + (variant % 3) * 6.0)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.0f + (variant % 2) * 0.5f
        }
        val finePaint = Paint(paint).apply {
            strokeWidth = 1.4f
            alpha = 215
        }

        for (arm in 0 until 6) {
            val theta = Math.toRadians(arm * 60.0)
            val ex = cx + (cos(theta) * armLen).toFloat()
            val ey = cy + (sin(theta) * armLen).toFloat()
            canvas.drawLine(cx, cy, ex, ey, paint)

            val branchFractions = if (variant % 2 == 0) floatArrayOf(0.45f, 0.72f) else floatArrayOf(0.38f, 0.62f, 0.82f)
            for (frac in branchFractions) {
                val bx = cx + (cos(theta) * armLen * frac).toFloat()
                val by = cy + (sin(theta) * armLen * frac).toFloat()
                val bLen = armLen * branchFactor * (1.15f - frac * 0.65f)
                for (side in listOf(-1.0, 1.0)) {
                    val bt = theta + side * branchAngle
                    val tx = bx + (cos(bt) * bLen).toFloat()
                    val ty = by + (sin(bt) * bLen).toFloat()
                    canvas.drawLine(bx, by, tx, ty, finePaint)
                }
            }
        }
        return bmp
    }

    fun createFluffyFlake(variant: Int): Bitmap {
        val bmp = Bitmap.createBitmap(SPRITE_PX, SPRITE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = SPRITE_PX / 2f
        val cy = SPRITE_PX / 2f
        val lobes = 5 + (variant % 3)
        val coreR = SPRITE_PX * 0.28f
        drawRadialPuff(canvas, cx, cy, coreR, 235)
        for (i in 0 until lobes) {
            val angle = Math.toRadians(i * (360.0 / lobes) + variant * 19.0)
            val dist = SPRITE_PX * (0.14f + (i % 2) * 0.04f)
            val px = cx + (cos(angle) * dist).toFloat()
            val py = cy + (sin(angle) * dist).toFloat()
            drawRadialPuff(canvas, px, py, SPRITE_PX * 0.19f, 165)
        }
        return bmp
    }

    fun createSoftMote(sizePx: Int): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawRadialPuff(canvas, sizePx / 2f, sizePx / 2f, sizePx * 0.48f, 255)
        return bmp
    }

    private fun drawRadialPuff(canvas: Canvas, cx: Float, cy: Float, radius: Float, centerAlpha: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(
                    AndroidColor.argb(centerAlpha, 255, 255, 255),
                    AndroidColor.argb((centerAlpha * 0.45f).toInt(), 255, 255, 255),
                    AndroidColor.argb(0, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    fun createAutumnLeaf(variant: Int): Bitmap {
        val bmp = Bitmap.createBitmap(SPRITE_PX, SPRITE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = SPRITE_PX / 2f
        val cy = SPRITE_PX / 2f
        val leafPath = Path()
        when (variant % AUTUMN_LEAF_VARIANTS) {
            0 -> { // Lobed maple-style leaf
                leafPath.moveTo(cx, 6f)
                leafPath.lineTo(cx + 8f, 19f)
                leafPath.lineTo(cx + 22f, 17f)
                leafPath.lineTo(cx + 15f, 30f)
                leafPath.lineTo(cx + 24f, 40f)
                leafPath.lineTo(cx + 9f, 42f)
                leafPath.lineTo(cx, 54f)
                leafPath.lineTo(cx - 9f, 42f)
                leafPath.lineTo(cx - 24f, 40f)
                leafPath.lineTo(cx - 15f, 30f)
                leafPath.lineTo(cx - 22f, 17f)
                leafPath.lineTo(cx - 8f, 19f)
                leafPath.close()
            }
            1 -> { // Scalloped oak-style leaf
                leafPath.moveTo(cx, 5f)
                leafPath.cubicTo(cx + 10f, 10f, cx + 18f, 16f, cx + 13f, 23f)
                leafPath.cubicTo(cx + 23f, 27f, cx + 22f, 37f, cx + 12f, 40f)
                leafPath.cubicTo(cx + 16f, 46f, cx + 9f, 52f, cx, 55f)
                leafPath.cubicTo(cx - 9f, 52f, cx - 16f, 46f, cx - 12f, 40f)
                leafPath.cubicTo(cx - 22f, 37f, cx - 23f, 27f, cx - 13f, 23f)
                leafPath.cubicTo(cx - 18f, 16f, cx - 10f, 10f, cx, 5f)
                leafPath.close()
            }
            2 -> { // Oval birch-style leaf
                leafPath.moveTo(cx, 6f)
                leafPath.cubicTo(cx + 19f, 18f, cx + 19f, 44f, cx, 54f)
                leafPath.cubicTo(cx - 19f, 44f, cx - 19f, 18f, cx, 6f)
                leafPath.close()
            }
            else -> { // Pointed lance leaf
                leafPath.moveTo(cx, 4f)
                leafPath.cubicTo(cx + 12f, 18f, cx + 11f, 42f, cx, 56f)
                leafPath.cubicTo(cx - 11f, 42f, cx - 12f, 18f, cx, 4f)
                leafPath.close()
            }
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawPath(leafPath, fillPaint)

        // Midrib and lateral veins
        val veinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(120, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            strokeCap = Paint.Cap.ROUND
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)
        }
        canvas.drawLine(cx, 11f, cx, 59f, veinPaint)
        for (vy in floatArrayOf(21f, 31f, 41f)) {
            val spread = if (vy == 31f) 11f else 8f
            canvas.drawLine(cx, vy + 4f, cx + spread, vy - 2f, veinPaint)
            canvas.drawLine(cx, vy + 4f, cx - spread, vy - 2f, veinPaint)
        }
        return bmp
    }

    fun createSpringBlossom(): Bitmap {
        val bmp = Bitmap.createBitmap(SPRITE_PX, SPRITE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = SPRITE_PX / 2f
        val cy = SPRITE_PX / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            style = Paint.Style.FILL
        }
        for (i in 0 until 5) {
            val angle = i * 72f
            canvas.save()
            canvas.rotate(angle, cx, cy)
            val petal = Path().apply {
                moveTo(cx, cy - 3f)
                cubicTo(cx - 11f, cy - 11f, cx - 10f, cy - 26f, cx - 2.2f, cy - 27f)
                lineTo(cx, cy - 22f) // gentle blossom notch
                lineTo(cx + 2.2f, cy - 27f)
                cubicTo(cx + 10f, cy - 26f, cx + 11f, cy - 11f, cx, cy - 3f)
                close()
            }
            canvas.drawPath(petal, paint)
            canvas.restore()
        }
        // Subtle hollow center cutout
        val centerCut = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(110, 255, 255, 255)
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)
        }
        canvas.drawCircle(cx, cy, 4.5f, centerCut)
        return bmp
    }
}
