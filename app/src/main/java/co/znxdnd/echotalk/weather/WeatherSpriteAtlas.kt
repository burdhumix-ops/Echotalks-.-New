package co.znxdnd.echotalk.weather

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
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
import kotlin.random.Random

enum class SnowSpriteKind {
    CRYSTAL,
    FLUFFY,
    DUST
}

/**
 * Generates white alpha-mask weather sprites into bitmaps at runtime (zero binary
 * assets). Callers tint the sprites using theme-aware colors.
 *
 * Includes:
 * - Legacy 64x64 crystal/fluffy/dust atlas (kept for compatibility with existing tests)
 * - High-resolution 128x128 non-uniform dendritic ❄️ crystal atlas (16 unique variants
 *   across stellar dendrite, fernlike, star-plate, and wind-touched asymmetric styles)
 * - Pre-softened far-layer ❄️ copies for zero-cost depth-of-field bokeh
 */
object WeatherSpriteAtlas {
    const val SNOW_CRYSTAL_VARIANTS = 8
    const val DETAILED_SNOW_CRYSTAL_VARIANTS = 16
    const val SNOW_FLUFFY_VARIANTS = 4
    const val AUTUMN_LEAF_VARIANTS = 4

    private const val SPRITE_PX = 64
    private const val DETAILED_SPRITE_PX = 128

    val snowCrystals: List<ImageBitmap> by lazy {
        List(SNOW_CRYSTAL_VARIANTS) { createSnowCrystal(it).asImageBitmap() }
    }

    val detailedSnowCrystals: List<ImageBitmap> by lazy {
        List(DETAILED_SNOW_CRYSTAL_VARIANTS) { createDetailedSnowCrystal(it, softened = false).asImageBitmap() }
    }

    val detailedSnowCrystalsSoft: List<ImageBitmap> by lazy {
        List(DETAILED_SNOW_CRYSTAL_VARIANTS) { createDetailedSnowCrystal(it, softened = true).asImageBitmap() }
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
     * Legacy deterministic distribution: 40% crystals, 35% fluffy flakes, 25% fine dust.
     */
    fun classifySnowVariant(index: Int, total: Int): SnowSpriteKind {
        val safeMod = ((index % 20) + 20) % 20
        return when {
            safeMod < 8 -> SnowSpriteKind.CRYSTAL
            safeMod < 15 -> SnowSpriteKind.FLUFFY
            else -> SnowSpriteKind.DUST
        }
    }

    /**
     * Realistic ❄️ snow distribution for live rendering:
     * 72% crisp non-uniform dendritic crystals, 18% fluffy clusters, 10% ice-glint dust.
     */
    fun classifyRealisticSnowKind(index: Int): SnowSpriteKind {
        val safeMod = ((index % 50) + 50) % 50
        return when {
            safeMod < 36 -> SnowSpriteKind.CRYSTAL
            safeMod < 45 -> SnowSpriteKind.FLUFFY
            else -> SnowSpriteKind.DUST
        }
    }

    fun snowBitmap(kind: SnowSpriteKind, variantIndex: Int): ImageBitmap = when (kind) {
        SnowSpriteKind.CRYSTAL -> snowCrystals[((variantIndex % SNOW_CRYSTAL_VARIANTS) + SNOW_CRYSTAL_VARIANTS) % SNOW_CRYSTAL_VARIANTS]
        SnowSpriteKind.FLUFFY -> snowFluffy[((variantIndex % SNOW_FLUFFY_VARIANTS) + SNOW_FLUFFY_VARIANTS) % SNOW_FLUFFY_VARIANTS]
        SnowSpriteKind.DUST -> snowDust
    }

    fun detailedSnowBitmap(
        kind: SnowSpriteKind,
        variantIndex: Int,
        softened: Boolean
    ): ImageBitmap = when (kind) {
        SnowSpriteKind.CRYSTAL -> {
            val pool = if (softened) detailedSnowCrystalsSoft else detailedSnowCrystals
            val idx = ((variantIndex % DETAILED_SNOW_CRYSTAL_VARIANTS) + DETAILED_SNOW_CRYSTAL_VARIANTS) % DETAILED_SNOW_CRYSTAL_VARIANTS
            pool[idx]
        }
        SnowSpriteKind.FLUFFY -> {
            val idx = ((variantIndex % SNOW_FLUFFY_VARIANTS) + SNOW_FLUFFY_VARIANTS) % SNOW_FLUFFY_VARIANTS
            snowFluffy[idx]
        }
        SnowSpriteKind.DUST -> snowDust
    }

    /**
     * Generates a rich, crisp, naturally non-uniform ❄️ crystal sprite at [sizePx]x[sizePx].
     * Each variant blends subtle per-arm asymmetry, hexagonal core plates, tapered dendritic
     * arms, angled V-branches, tertiary feather barbs, and diamond spear tips so flakes
     * look unmistakably like real ❄️ crystals instead of identical lines.
     */
    fun createDetailedSnowCrystal(
        variant: Int,
        sizePx: Int = DETAILED_SPRITE_PX,
        softened: Boolean = false
    ): Bitmap {
        val safeSize = sizePx.coerceAtLeast(32)
        val bmp = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = safeSize / 2f
        val cy = safeSize / 2f
        val scale = safeSize / 128f
        val rnd = Random(1337L + variant * 7919L)

        // 4 distinct snowflake architectures across 16 variants
        val crystalArch = ((variant % 4) + 4) % 4
        val baseArmLen = safeSize * (0.39f + rnd.nextFloat() * 0.055f)
        val baseBranchAngleDeg = when (crystalArch) {
            0 -> 50f + rnd.nextFloat() * 8f     // Classic stellar dendrite (❄️)
            1 -> 56f + rnd.nextFloat() * 10f    // Fernlike dendrite
            2 -> 42f + rnd.nextFloat() * 8f     // Hexagonal star plate
            else -> 48f + rnd.nextFloat() * 14f // Wind-touched asymmetric crystal
        }
        val armStrokeW = when (crystalArch) {
            0 -> (3.6f + rnd.nextFloat() * 0.8f) * scale
            1 -> (2.8f + rnd.nextFloat() * 0.6f) * scale
            2 -> (4.0f + rnd.nextFloat() * 0.9f) * scale
            else -> (3.1f + rnd.nextFloat() * 1.1f) * scale
        }

        // Subtle frosted core glow behind crisp geometry
        drawRadialPuff(canvas, cx, cy, safeSize * 0.24f, if (softened) 95 else 110)

        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            style = if (crystalArch == 2) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
            strokeWidth = (if (crystalArch == 2) 2.2f else 3.0f) * scale
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            if (softened) {
                alpha = 185
                maskFilter = BlurMaskFilter(2.2f * scale, BlurMaskFilter.Blur.NORMAL)
            }
        }
        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            this.style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = armStrokeW
            if (softened) {
                alpha = 190
                maskFilter = BlurMaskFilter(2.5f * scale, BlurMaskFilter.Blur.NORMAL)
            }
        }
        val branchPaint = Paint(mainPaint).apply {
            strokeWidth = (armStrokeW * 0.68f).coerceAtLeast(1.4f * scale)
            alpha = if (softened) 165 else 240
        }
        val barbPaint = Paint(mainPaint).apply {
            strokeWidth = (armStrokeW * 0.44f).coerceAtLeast(1.0f * scale)
            alpha = if (softened) 130 else 210
        }
        val fillTipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            this.style = Paint.Style.FILL
            if (softened) {
                alpha = 175
                maskFilter = BlurMaskFilter(2.0f * scale, BlurMaskFilter.Blur.NORMAL)
            }
        }

        // 1) Central hexagonal plate / hollow ice ring
        val innerHexR = safeSize * (when (crystalArch) {
            2 -> 0.135f + rnd.nextFloat() * 0.025f
            0 -> 0.082f + rnd.nextFloat() * 0.020f
            else -> 0.068f + rnd.nextFloat() * 0.022f
        })
        val hexPath = Path()
        val globalTwistRad = Math.toRadians((rnd.nextFloat() * 12f - 6f).toDouble())
        for (i in 0 until 6) {
            val a = globalTwistRad + Math.toRadians(i * 60.0)
            val rx = cx + (cos(a) * innerHexR).toFloat()
            val ry = cy + (sin(a) * innerHexR).toFloat()
            if (i == 0) hexPath.moveTo(rx, ry) else hexPath.lineTo(rx, ry)
        }
        hexPath.close()
        canvas.drawPath(hexPath, corePaint)

        // Optional inner jewel hexagon on star plates and classic crystals
        if (crystalArch == 0 || crystalArch == 2) {
            val innerDotR = innerHexR * 0.45f
            val dotHex = Path()
            for (i in 0 until 6) {
                val a = globalTwistRad + Math.toRadians(i * 60.0)
                val rx = cx + (cos(a) * innerDotR).toFloat()
                val ry = cy + (sin(a) * innerDotR).toFloat()
                if (i == 0) dotHex.moveTo(rx, ry) else dotHex.lineTo(rx, ry)
            }
            dotHex.close()
            canvas.drawPath(dotHex, fillTipPaint)
        }

        // 2) Six primary arms with subtle natural asymmetry (real flakes aren't robot-identical!)
        val asymScale = if (crystalArch == 3) 0.12f else 0.045f
        val angleJitterDeg = if (crystalArch == 3) 3.4f else 1.1f
        val primaryBranchFractions = when (crystalArch) {
            0 -> floatArrayOf(0.36f, 0.58f, 0.78f)
            1 -> floatArrayOf(0.26f, 0.41f, 0.56f, 0.71f, 0.85f)
            2 -> floatArrayOf(0.34f, 0.62f, 0.82f)
            else -> floatArrayOf(0.33f, 0.55f, 0.77f)
        }

        for (arm in 0 until 6) {
            val armJitter = (rnd.nextFloat() * 2f - 1f) * angleJitterDeg
            val theta = globalTwistRad + Math.toRadians(arm * 60.0 + armJitter)
            val lenFactor = 1f + (rnd.nextFloat() * 2f - 1f) * asymScale
            val armLen = baseArmLen * lenFactor

            val ex = cx + (cos(theta) * armLen).toFloat()
            val ey = cy + (sin(theta) * armLen).toFloat()

            // Thickened spine from center out to 65%, tapering cleanly to tip
            val midX = cx + (cos(theta) * armLen * 0.65f).toFloat()
            val midY = cy + (sin(theta) * armLen * 0.65f).toFloat()
            canvas.drawLine(cx, cy, midX, midY, mainPaint)
            canvas.drawLine(midX, midY, ex, ey, branchPaint)

            // Diamond / spearhead tip crystal on classic & star-plate styles
            if (crystalArch == 0 || crystalArch == 2 || rnd.nextFloat() < 0.55f) {
                val tipLen = (6.5f + rnd.nextFloat() * 3.5f) * scale
                val tipWidth = (3.4f + rnd.nextFloat() * 1.6f) * scale
                val perpX = (-sin(theta)).toFloat()
                val perpY = cos(theta).toFloat()
                val backX = ex - (cos(theta) * tipLen).toFloat()
                val backY = ey - (sin(theta) * tipLen).toFloat()
                val tipPath = Path().apply {
                    moveTo(ex + (cos(theta) * 2.5f * scale).toFloat(), ey + (sin(theta) * 2.5f * scale).toFloat())
                    lineTo(backX + perpX * tipWidth, backY + perpY * tipWidth)
                    lineTo(ex - (cos(theta) * tipLen * 1.55f).toFloat(), ey - (sin(theta) * tipLen * 1.55f).toFloat())
                    lineTo(backX - perpX * tipWidth, backY - perpY * tipWidth)
                    close()
                }
                canvas.drawPath(tipPath, fillTipPaint)
            }

            // Secondary angled V-branches with gentle per-side variation
            for ((bIdx, frac) in primaryBranchFractions.withIndex()) {
                val bx = cx + (cos(theta) * armLen * frac).toFloat()
                val by = cy + (sin(theta) * armLen * frac).toFloat()
                val envelope = when (crystalArch) {
                    1 -> (1.12f - frac * 0.62f).coerceIn(0.28f, 0.95f)
                    2 -> if (bIdx == 0) 0.55f else 0.72f * (1.25f - frac * 0.55f)
                    else -> (1.16f - frac * 0.68f).coerceIn(0.32f, 0.92f)
                }
                val baseBLen = armLen * (when (crystalArch) {
                    1 -> 0.34f
                    2 -> 0.30f
                    else -> 0.36f
                }) * envelope

                for (side in -1..1 step 2) {
                    val sideLen = baseBLen * (1f + (rnd.nextFloat() * 2f - 1f) * asymScale)
                    val bAngle = Math.toRadians((baseBranchAngleDeg + (rnd.nextFloat() * 4f - 2f)).toDouble())
                    val bt = theta + side * bAngle
                    val tx = bx + (cos(bt) * sideLen).toFloat()
                    val ty = by + (sin(bt) * sideLen).toFloat()
                    canvas.drawLine(bx, by, tx, ty, branchPaint)

                    // Tiny tertiary feather barbs on fernlike & classic hero branches
                    if ((crystalArch == 0 || crystalArch == 1) && bIdx < primaryBranchFractions.size - 1 && sideLen > 12f * scale) {
                        val barbOriginFrac = 0.52f
                        val ox = bx + (cos(bt) * sideLen * barbOriginFrac).toFloat()
                        val oy = by + (sin(bt) * sideLen * barbOriginFrac).toFloat()
                        val barbLen = sideLen * 0.36f
                        for (subSide in -1..1 step 2) {
                            val subT = bt + subSide * Math.toRadians(52.0)
                            canvas.drawLine(
                                ox,
                                oy,
                                ox + (cos(subT) * barbLen).toFloat(),
                                oy + (sin(subT) * barbLen).toFloat(),
                                barbPaint
                            )
                        }
                    }

                    // Delicate ice bead at select branch tips
                    if (crystalArch == 2 && bIdx == 1) {
                        canvas.drawCircle(tx, ty, 2.3f * scale, fillTipPaint)
                    }
                }
            }
        }

        return bmp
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
        val coreR = SPRITE_PX * 0.25f
        drawRadialPuff(canvas, cx, cy, coreR, 235)
        for (i in 0 until lobes) {
            val angle = Math.toRadians(i * (360.0 / lobes) + variant * 19.0)
            val dist = SPRITE_PX * (0.14f + (i % 2) * 0.045f)
            val px = cx + (cos(angle) * dist).toFloat()
            val py = cy + (sin(angle) * dist).toFloat()
            drawRadialPuff(canvas, px, py, SPRITE_PX * 0.17f, 165)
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
        val leafPath = Path()
        when (variant % AUTUMN_LEAF_VARIANTS) {
            0 -> {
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
            1 -> {
                leafPath.moveTo(cx, 5f)
                leafPath.cubicTo(cx + 10f, 10f, cx + 18f, 16f, cx + 13f, 23f)
                leafPath.cubicTo(cx + 23f, 27f, cx + 22f, 37f, cx + 12f, 40f)
                leafPath.cubicTo(cx + 16f, 46f, cx + 9f, 52f, cx, 55f)
                leafPath.cubicTo(cx - 9f, 52f, cx - 16f, 46f, cx - 12f, 40f)
                leafPath.cubicTo(cx - 22f, 37f, cx - 23f, 27f, cx - 13f, 23f)
                leafPath.cubicTo(cx - 18f, 16f, cx - 10f, 10f, cx, 5f)
                leafPath.close()
            }
            2 -> {
                leafPath.moveTo(cx, 6f)
                leafPath.cubicTo(cx + 19f, 18f, cx + 19f, 44f, cx, 54f)
                leafPath.cubicTo(cx - 19f, 44f, cx - 19f, 18f, cx, 6f)
                leafPath.close()
            }
            else -> {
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
                lineTo(cx, cy - 22f)
                lineTo(cx + 2.2f, cy - 27f)
                cubicTo(cx + 10f, cy - 26f, cx + 11f, cy - 11f, cx, cy - 3f)
                close()
            }
            canvas.drawPath(petal, paint)
            canvas.restore()
        }
        val centerCut = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(110, 255, 255, 255)
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)
        }
        canvas.drawCircle(cx, cy, 4.5f, centerCut)
        return bmp
    }
}
