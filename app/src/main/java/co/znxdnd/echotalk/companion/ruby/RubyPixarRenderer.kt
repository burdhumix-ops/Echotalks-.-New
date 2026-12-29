package co.znxdnd.echotalk.companion.ruby

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin

/**
 * Pixar-level stylized 3D Canvas renderer for Ruby preserving her exact reference silhouette:
 * - Soft, plush horizontal warm-brown fawn/animal ears (rounded tip, golden-tan inner fur,
 *   soft lower tuft — NOT pointy elf ears).
 * - Center-parted crimson curly hair with twin inward temple spirals, tapered center fringe,
 *   cascading spiral ringlets, glossy anisotropic sheen ribbons, and full sculpted back curls.
 * - Subsurface-shaded peach skin, feathered radial blush, winged lashes, glossy grey/silver
 *   irises with crisp catchlights & 4-point sparkles, charcoal V-neck tunic with grey folds,
 *   white sleeve cuff on the raised waving right arm, and soft rounded mitten-hands/boots.
 */
@Composable
internal fun RubyPixarCanvas(
    frame: RubyCharacterFrame,
    yawAngleDeg: Float,
    smileOverride: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w / RubySpec.REF_WIDTH, h / RubySpec.REF_HEIGHT)
        val cx = w / 2f + frame.body.rootOffset.x * 78f * s
        val oy = (h - RubySpec.REF_HEIGHT * s) / 2f - frame.body.rootOffset.y * 78f * s
        val ox = cx - (RubySpec.REF_WIDTH * s) / 2f
        val strokeW = (RubySpec.REF_HEIGHT * 0.0085f * s).coerceAtLeast(1.8f)

        val normYaw = ((yawAngleDeg % 360f) + 360f) % 360f
        val showBack = normYaw in 95f..265f
        val sideShift = sin(Math.toRadians(normYaw.toDouble())).toFloat() * 14f * s
        val backHairSway = (frame.hair.firstOrNull { it.groupName.startsWith("Back_Lower") }?.tipRollDeg ?: 0f) * 0.55f * s
        val sideSwayL = (frame.hair.firstOrNull { it.groupName.startsWith("Left_Lower") }?.tipRollDeg ?: 0f) * 0.45f * s
        val sideSwayR = (frame.hair.firstOrNull { it.groupName.startsWith("Right_Lower") }?.tipRollDeg ?: 0f) * 0.45f * s

        val outline = Color(RubySpec.Palette.OUTLINE)
        val hairDeep = Color(RubySpec.Palette.HAIR_DEEP_SHADOW)
        val hairShadow = Color(RubySpec.Palette.HAIR_SHADOW)
        val hairPrimary = Color(RubySpec.Palette.HAIR_PRIMARY)
        val hairSheen = Color(0xFFF39C94L)
        val hairRim = Color(0xFFFFCFCAL)

        // 1. Soft Pixar studio ground contact shadow
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(cx, oy + 394 * s),
                radius = 128 * s
            ),
            topLeft = Offset(cx - 122 * s, oy + 372 * s),
            size = Size(244 * s, 44 * s)
        )

        // 2. Back hair volume (deep crimson layered curls framing shoulders & full back)
        drawBackHairVolume(ox, oy, s, backHairSway, sideSwayL, sideSwayR, strokeW, showBack, hairDeep, hairShadow, hairPrimary, hairSheen, outline)

        // 3. Soft plush horizontal warm-brown fawn/animal ears (NOT elf ears)
        val leftEarRot = frame.ears.left.rootRollDeg + frame.ears.left.midRollDeg * 0.5f
        val rightEarRot = frame.ears.right.rootRollDeg + frame.ears.right.midRollDeg * 0.5f
        rotate(degrees = leftEarRot, pivot = Offset(ox + 150 * s, oy + 148 * s)) {
            drawPlushFawnEar(ox, oy, s, isRight = false, strokeW = strokeW, outline = outline)
        }
        rotate(degrees = rightEarRot, pivot = Offset(ox + 340 * s, oy + 148 * s)) {
            drawPlushFawnEar(ox, oy, s, isRight = true, strokeW = strokeW, outline = outline)
        }

        // 4. Short stubby black boots & legs
        val leftLegSwing = frame.body.leftLeg.pitchDeg * 0.4f * s
        val rightLegSwing = frame.body.rightLeg.pitchDeg * 0.4f * s
        drawBoot(ox + 190 * s, oy + 356 * s - leftLegSwing * 0.2f, 50 * s, 36 * s, s, strokeW, outline)
        drawBoot(ox + 252 * s, oy + 356 * s - rightLegSwing * 0.2f, 50 * s, 36 * s, s, strokeW, outline)

        // 5. Rounded dark charcoal sleeveless tunic + shaded grey lower skirt folds
        drawOutfitBody(ox, oy, s, strokeW, outline)

        // 6. Left resting cream mitten hand + raised waving right arm with white cuff
        val leftLift = -frame.body.leftUpperArm.rollDeg * 0.32f * s
        val rightLift = frame.body.rightUpperArm.rollDeg * 0.32f * s
        drawMittenHand(ox + 188 * s, oy + 298 * s + leftLift, 21 * s, strokeW, outline)

        // White sleeve cuff peeking cleanly behind the waving right arm (exact reference match)
        val waveX = ox + 286 * s
        val waveY = oy + 286 * s + rightLift
        drawOval(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFDCD8D6))),
            topLeft = Offset(waveX - 24 * s, waveY - 26 * s),
            size = Size(50 * s, 54 * s)
        )
        drawOval(outline, Offset(waveX - 24 * s, waveY - 26 * s), Size(50 * s, 54 * s), style = Stroke(strokeW * 0.9f))
        drawMittenHand(waveX - 4 * s, waveY + 2 * s, 26 * s, strokeW, outline)

        if (showBack) return@Canvas

        // 7. Tilting head group: subsurface skin, blush, glossy eyes, lashes, nose, mouth, crown & spirals
        rotate(degrees = frame.body.head.rollDeg, pivot = Offset(ox + 245 * s, oy + 210 * s)) {
            val fx = ox + sideShift

            // Head base with warm Pixar subsurface peach gradient
            val faceRect = Rect(fx + 148 * s, oy + 124 * s, fx + 342 * s, oy + 280 * s)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF5F0), Color(RubySpec.Palette.SKIN_BASE), Color(0xFFE7CBC3)),
                    center = Offset(fx + 245 * s, oy + 186 * s),
                    radius = 122 * s
                ),
                topLeft = faceRect.topLeft,
                size = faceRect.size
            )
            // Soft warm chin bounce light + dark ink outline
            drawOval(
                color = outline,
                topLeft = faceRect.topLeft,
                size = faceRect.size,
                style = Stroke(strokeW)
            )

            // Feathered radial cheek blush (soft, natural, driven by RubyBlushController)
            val baseBlush = 0.24f
            val lAlpha = (baseBlush + frame.face.leftCheekBlush * 0.56f).coerceIn(0f, 0.80f)
            val rAlpha = (baseBlush + frame.face.rightCheekBlush * 0.56f).coerceIn(0f, 0.80f)
            drawFeatheredBlush(fx + 178 * s, oy + 236 * s, 32 * s, 18 * s, lAlpha)
            drawFeatheredBlush(fx + 312 * s, oy + 236 * s, 32 * s, 18 * s, rAlpha)

            // Eyes with winged lashes, charcoal->silver gradient iris, catchlights & 4-point sparkles
            val lx = fx + 202 * s
            val rx = fx + 288 * s
            val ey = oy + 210 * s
            val er = 29 * s
            val gx = frame.face.eyeLookX * 4f * s
            val gy = frame.face.eyeLookY * 3f * s
            val closed = frame.face.blinkClosure > 0.6f || frame.face.eyeSquint > 0.75f
            drawPixarEye(lx, ey, er, gx, gy, frame.face.browLeft, closed, isRight = false, s, strokeW, outline)
            drawPixarEye(rx, ey, er, gx, gy, frame.face.browRight, closed, isRight = true, s, strokeW, outline)

            // Delicate nose dot + cute rounded open smile with coral-pink tongue
            drawOval(outline, Offset(fx + 241 * s, oy + 232 * s), Size(8 * s, 5.5f * s))
            drawCuteMouth(fx + 245 * s, oy + 246 * s, s, strokeW, outline, smileOverride || frame.face.mouthOpenAmount > 0.5f, frame.face.mouthShape)

            // Iconic front crown, center part, wispy fringe & twin inward temple spirals
            val fringeSway = (frame.hair.firstOrNull { it.groupName == "Fringe_Center" }?.tipRollDeg ?: 0f) * 0.28f * s
            drawFrontCurlyHair(fx + fringeSway, oy, s, strokeW, hairDeep, hairShadow, hairPrimary, hairSheen, hairRim, outline)
        }
    }
}

private fun DrawScope.drawPlushFawnEar(
    ox: Float,
    oy: Float,
    s: Float,
    isRight: Boolean,
    strokeW: Float,
    outline: Color
) {
    val dir = if (isRight) 1f else -1f
    val baseX = ox + (if (isRight) 338f else 152f) * s
    val baseY = oy + 146f * s

    // Soft rounded horizontal-extending plush ear (NO sharp elf point!)
    val outer = Path().apply {
        moveTo(baseX, baseY - 22f * s)
        cubicTo(
            baseX + dir * 32f * s, baseY - 27f * s,
            baseX + dir * 68f * s, baseY - 20f * s,
            baseX + dir * 82f * s, baseY - 11f * s
        )
        // Blunt soft rounded tip
        cubicTo(
            baseX + dir * 89f * s, baseY - 5f * s,
            baseX + dir * 87f * s, baseY + 7f * s,
            baseX + dir * 77f * s, baseY + 11f * s
        )
        // Soft fluffy lower curve with tiny cheek tuft notch
        cubicTo(
            baseX + dir * 56f * s, baseY + 16f * s,
            baseX + dir * 34f * s, baseY + 26f * s,
            baseX + dir * 20f * s, baseY + 34f * s
        )
        cubicTo(
            baseX + dir * 8f * s, baseY + 26f * s,
            baseX + dir * 2f * s, baseY + 12f * s,
            baseX, baseY - 22f * s
        )
        close()
    }
    drawPath(
        path = outer,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF7B5230), Color(RubySpec.Palette.EAR_BASE), Color(0xFF6B4426)),
            startY = baseY - 26f * s,
            endY = baseY + 34f * s
        )
    )
    // Velvety golden-tan inner ear hollow
    val inner = Path().apply {
        moveTo(baseX + dir * 12f * s, baseY - 9f * s)
        cubicTo(
            baseX + dir * 38f * s, baseY - 12f * s,
            baseX + dir * 62f * s, baseY - 7f * s,
            baseX + dir * 69f * s, baseY - 1f * s
        )
        cubicTo(
            baseX + dir * 56f * s, baseY + 8f * s,
            baseX + dir * 30f * s, baseY + 14f * s,
            baseX + dir * 14f * s, baseY + 12f * s
        )
        close()
    }
    drawPath(
        path = inner,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFD9B07F), Color(0xFFC2905B), Color(0xFFA07043)),
            start = Offset(baseX + dir * 14f * s, baseY - 8f * s),
            end = Offset(baseX + dir * 68f * s, baseY + 10f * s)
        )
    )
    drawPath(outer, outline, style = Stroke(strokeW * 0.95f, join = StrokeJoin.Round, cap = StrokeCap.Round))
}

private fun DrawScope.drawBackHairVolume(
    ox: Float,
    oy: Float,
    s: Float,
    sway: Float,
    swayL: Float,
    swayR: Float,
    strokeW: Float,
    showBack: Boolean,
    hairDeep: Color,
    hairShadow: Color,
    hairPrimary: Color,
    hairSheen: Color,
    outline: Color
) {
    // Rich billowing side & lower curly ringlets matching the reference silhouette
    val curls = listOf(
        Triple(122f, 204f, 44f), Triple(102f, 260f, 46f), Triple(132f, 326f, 52f),
        Triple(366f, 206f, 44f), Triple(382f, 264f, 48f), Triple(348f, 330f, 54f),
        Triple(178f, 344f, 48f), Triple(308f, 344f, 48f)
    )
    curls.forEachIndexed { idx, (px, py, r) ->
        val localSway = if (idx < 3) swayL else swayR
        val center = Offset(ox + px * s + localSway, oy + py * s)
        drawCircle(hairDeep, (r + 3f) * s, center)
        drawCircle(outline, (r + 3f) * s, center, style = Stroke(strokeW * 0.9f))
    }

    val mainBack = Path().apply {
        moveTo(ox + 124 * s, oy + 120 * s)
        cubicTo(ox + 104 * s, oy + 205 * s, ox + 90 * s + swayL, oy + 318 * s, ox + 150 * s + sway, oy + 362 * s)
        cubicTo(ox + 210 * s, oy + 392 * s, ox + 286 * s, oy + 392 * s, ox + 344 * s + sway, oy + 360 * s)
        cubicTo(ox + 398 * s + swayR, oy + 312 * s, ox + 382 * s, oy + 195 * s, ox + 364 * s, oy + 118 * s)
        close()
    }
    drawPath(
        path = mainBack,
        brush = Brush.verticalGradient(
            colors = listOf(hairPrimary, hairShadow, hairDeep),
            startY = oy + 80 * s,
            endY = oy + 388 * s
        )
    )
    drawPath(mainBack, outline, style = Stroke(strokeW))

    if (showBack) {
        // Complete sculpted rear corkscrew ringlets (Upper, Middle, Lower rows)
        for (row in 0..2) {
            for (col in -2..2) {
                val r = (36 + row * 5) * s
                val cx = ox + (245 + col * 47) * s + sway * (0.35f + row * 0.25f)
                val cy = oy + (122 + row * 82) * s
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(hairSheen.copy(alpha = 0.7f), hairPrimary, hairShadow, hairDeep),
                        center = Offset(cx - r * 0.26f, cy - r * 0.28f),
                        radius = r * 1.15f
                    ),
                    radius = r,
                    center = Offset(cx, cy)
                )
                drawCircle(outline, r, Offset(cx, cy), style = Stroke(strokeW * 0.85f))
            }
        }
    }
}

private fun DrawScope.drawFrontCurlyHair(
    ox: Float,
    oy: Float,
    s: Float,
    strokeW: Float,
    hairDeep: Color,
    hairShadow: Color,
    hairPrimary: Color,
    hairSheen: Color,
    hairRim: Color,
    outline: Color
) {
    // Center-parted billowing crimson crown
    val crown = Path().apply {
        moveTo(ox + 245 * s, oy + 62 * s)
        cubicTo(ox + 216 * s, oy + 36 * s, ox + 152 * s, oy + 54 * s, ox + 132 * s, oy + 114 * s)
        cubicTo(ox + 110 * s, oy + 144 * s, ox + 114 * s, oy + 186 * s, ox + 146 * s, oy + 190 * s)
        cubicTo(ox + 156 * s, oy + 158 * s, ox + 178 * s, oy + 148 * s, ox + 198 * s, oy + 144 * s)
        cubicTo(ox + 216 * s, oy + 162 * s, ox + 228 * s, oy + 194 * s, ox + 245 * s, oy + 198 * s)
        cubicTo(ox + 260 * s, oy + 192 * s, ox + 268 * s, oy + 158 * s, ox + 286 * s, oy + 146 * s)
        cubicTo(ox + 312 * s, oy + 148 * s, ox + 332 * s, oy + 162 * s, ox + 344 * s, oy + 188 * s)
        cubicTo(ox + 372 * s, oy + 180 * s, ox + 378 * s, oy + 138 * s, ox + 358 * s, oy + 112 * s)
        cubicTo(ox + 340 * s, oy + 52 * s, ox + 276 * s, oy + 36 * s, ox + 245 * s, oy + 62 * s)
        close()
    }
    drawPath(
        path = crown,
        brush = Brush.verticalGradient(
            colors = listOf(hairPrimary, hairPrimary, hairShadow, hairDeep),
            startY = oy + 46 * s,
            endY = oy + 198 * s
        )
    )
    // Glossy Pixar anisotropic hair sheen ribbons across left & right crown arches
    drawOval(hairSheen.copy(alpha = 0.62f), Offset(ox + 158 * s, oy + 72 * s), Size(68 * s, 20 * s))
    drawOval(hairRim.copy(alpha = 0.40f), Offset(ox + 172 * s, oy + 74 * s), Size(32 * s, 8 * s))
    drawOval(hairSheen.copy(alpha = 0.62f), Offset(ox + 264 * s, oy + 72 * s), Size(68 * s, 20 * s))
    drawOval(hairRim.copy(alpha = 0.40f), Offset(ox + 280 * s, oy + 74 * s), Size(32 * s, 8 * s))
    drawPath(crown, outline, style = Stroke(strokeW, join = StrokeJoin.Round, cap = StrokeCap.Round))

    // Signature twin inward temple spiral curls framing Ruby's forehead (exact reference match)
    drawArc(outline, 20f, 275f, false, Offset(ox + 152 * s, oy + 118 * s), Size(38 * s, 38 * s), style = Stroke(strokeW * 0.9f, cap = StrokeCap.Round))
    drawArc(outline, 245f, 275f, false, Offset(ox + 300 * s, oy + 118 * s), Size(38 * s, 38 * s), style = Stroke(strokeW * 0.9f, cap = StrokeCap.Round))
}

private fun DrawScope.drawPixarEye(
    cx: Float,
    cy: Float,
    r: Float,
    gx: Float,
    gy: Float,
    brow: Float,
    closed: Boolean,
    isRight: Boolean,
    s: Float,
    strokeW: Float,
    outline: Color
) {
    val dir = if (isRight) 1f else -1f
    val browY = cy - r * 1.48f - brow * 5f * s
    drawLine(outline, Offset(cx - r * 0.55f, browY), Offset(cx + r * 0.55f, browY - dir * 2f * s), strokeW * 1.0f, StrokeCap.Round)

    if (closed) {
        drawArc(outline, 10f, 160f, false, Offset(cx - r * 0.9f, cy - r * 0.2f), Size(r * 1.8f, r * 0.7f), style = Stroke(strokeW * 1.3f, cap = StrokeCap.Round))
        return
    }

    // Crisp sclera
    drawCircle(Color(RubySpec.Palette.EYE_SCLERA), r, Offset(cx, cy))
    // Multi-stop charcoal -> silver-mist iris gradient
    val ir = r * 0.86f
    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF282628), Color(RubySpec.Palette.EYE_IRIS_DARK), Color(RubySpec.Palette.EYE_IRIS_LIGHT), Color(0xFFD5D4D5)),
            startY = cy - ir,
            endY = cy + ir
        ),
        radius = ir,
        center = Offset(cx + gx, cy + gy)
    )
    // Deep glossy pupil
    drawCircle(Color(RubySpec.Palette.EYE_PUPIL), r * 0.42f, Offset(cx + gx, cy + gy - 1f * s))
    // Big crisp upper-left starlight catchlight + lower-right dot + 4-point sparkle
    drawOval(Color.White, Offset(cx + gx - r * 0.48f, cy + gy - r * 0.50f), Size(r * 0.42f, r * 0.38f))
    drawCircle(Color.White, r * 0.14f, Offset(cx + gx + r * 0.30f, cy + gy + r * 0.28f))
    val spx = cx + gx + r * 0.22f
    val spy = cy + gy - r * 0.24f
    drawLine(Color.White, Offset(spx - 4 * s, spy), Offset(spx + 4 * s, spy), 1.6f * s, StrokeCap.Round)
    drawLine(Color.White, Offset(spx, spy - 4 * s), Offset(spx, spy + 4 * s), 1.6f * s, StrokeCap.Round)

    // Thick cute upper lash arch with winged outer flick
    drawArc(outline, 195f, 150f, false, Offset(cx - r * 1.02f, cy - r * 1.06f), Size(r * 2.04f, r * 1.95f), style = Stroke(strokeW * 1.65f, cap = StrokeCap.Round))
    drawLine(
        outline,
        Offset(cx + dir * r * 0.88f, cy - r * 0.36f),
        Offset(cx + dir * r * 1.24f, cy - r * 0.68f),
        strokeW * 1.35f,
        StrokeCap.Round
    )
    drawCircle(outline, r, Offset(cx, cy), style = Stroke(strokeW * 0.72f))
}

private fun DrawScope.drawFeatheredBlush(cx: Float, cy: Float, rx: Float, ry: Float, alpha: Float) {
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(RubySpec.Palette.BLUSH).copy(alpha = alpha), Color(RubySpec.Palette.BLUSH).copy(alpha = alpha * 0.35f), Color.Transparent),
            center = Offset(cx, cy),
            radius = rx
        ),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f)
    )
}

private fun DrawScope.drawCuteMouth(mx: Float, my: Float, s: Float, strokeW: Float, outline: Color, openSmile: Boolean, shape: RubyMouthShape) {
    if (shape == RubyMouthShape.SURPRISED_O) {
        drawCircle(Color(RubySpec.Palette.MOUTH_TONGUE), 8 * s, Offset(mx, my + 4 * s))
        drawCircle(outline, 8 * s, Offset(mx, my + 4 * s), style = Stroke(strokeW * 0.8f))
        return
    }
    val w = if (openSmile) 28f * s else 22f * s
    val h = if (openSmile) 22f * s else 14f * s
    drawArc(Color(0xFF8B3B3A), 0f, 180f, true, Offset(mx - w / 2f, my - h * 0.35f), Size(w, h))
    drawArc(Color(RubySpec.Palette.MOUTH_TONGUE), 18f, 144f, true, Offset(mx - w * 0.42f, my - h * 0.08f), Size(w * 0.84f, h * 0.72f))
    drawArc(outline, 0f, 180f, false, Offset(mx - w / 2f, my - h * 0.35f), Size(w, h), style = Stroke(strokeW * 0.85f, cap = StrokeCap.Round))
}

private fun DrawScope.drawOutfitBody(ox: Float, oy: Float, s: Float, strokeW: Float, outline: Color) {
    // Upper dark charcoal sleeveless V-neck top
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF3A3B3D), Color(RubySpec.Palette.TOP_BASE), Color(0xFF161718))),
        topLeft = Offset(ox + 184 * s, oy + 266 * s),
        size = Size(124 * s, 54 * s),
        cornerRadius = CornerRadius(18 * s)
    )
    // Lower shaded grey banded tunic skirt (3 smooth horizontal tonal folds)
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF121314), Color(RubySpec.Palette.TOP_BAND), Color(0xFF6B6968), Color(0xFF3A3939))
        ),
        topLeft = Offset(ox + 180 * s, oy + 312 * s),
        size = Size(132 * s, 52 * s),
        cornerRadius = CornerRadius(14 * s)
    )
    // Crisp fold seam & outer contour
    drawLine(outline, Offset(ox + 182 * s, oy + 314 * s), Offset(ox + 310 * s, oy + 314 * s), strokeW * 1.1f)
    drawRoundRect(outline, Offset(ox + 180 * s, oy + 312 * s), Size(132 * s, 52 * s), CornerRadius(14 * s), style = Stroke(strokeW * 0.95f))
    drawRoundRect(outline, Offset(ox + 184 * s, oy + 266 * s), Size(124 * s, 54 * s), CornerRadius(18 * s), style = Stroke(strokeW * 0.95f))
}

private fun DrawScope.drawMittenHand(cx: Float, cy: Float, r: Float, strokeW: Float, outline: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF6F1), Color(RubySpec.Palette.SKIN_BASE), Color(0xFFE3C3BA)),
            center = Offset(cx - r * 0.25f, cy - r * 0.25f),
            radius = r * 1.35f
        ),
        radius = r,
        center = Offset(cx, cy)
    )
    drawCircle(outline, r, Offset(cx, cy), style = Stroke(strokeW * 0.92f))
}

private fun DrawScope.drawBoot(x: Float, y: Float, w: Float, h: Float, s: Float, strokeW: Float, outline: Color) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF232224), Color(RubySpec.Palette.BOTTOMS), Color(RubySpec.Palette.SHOES))),
        topLeft = Offset(x, y),
        size = Size(w, h),
        cornerRadius = CornerRadius(12 * s)
    )
    drawRoundRect(outline, Offset(x, y), Size(w, h), CornerRadius(12 * s), style = Stroke(strokeW * 0.9f))
}
