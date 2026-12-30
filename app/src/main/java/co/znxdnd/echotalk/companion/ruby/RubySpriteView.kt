package co.znxdnd.echotalk.companion.ruby

import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sin

// Exact colors sampled directly from ruby_companion_cutout.png.
private val RUBY_EXACT_CHEEK_SKIN = Color(0xFFF2DFD9)
private val RUBY_BLUSH_GLOW = Color(0xFFE68179)
private val RUBY_MOUTH_TONGUE = Color(0xFFE68179)
private val RUBY_CONTACT_SHADOW = Color(0xFF1A1014)

// Exact measured eye & mouth anchors on the 490x450 cutout.
private const val BLINK_LEFT_EYE_CX = 0.286f
private const val BLINK_RIGHT_EYE_CX = 0.512f
private const val BLINK_EYE_CY = 0.424f
private const val BLINK_LEFT_EYE_W = 0.138f
private const val BLINK_RIGHT_EYE_W = 0.140f
private const val BLINK_LEFT_EYE_H = 0.126f
private const val BLINK_RIGHT_EYE_H = 0.124f

private const val MOUTH_EXACT_CX = 0.382f
private const val MOUTH_EXACT_CY = 0.528f

/**
 * Pixel-exact living mesh-warp renderer for Ruby (490 x 450 canonical reference cutout).
 *
 * Uses a zero-allocation hardware-accelerated 20x20 [drawBitmapMesh] deformer driven by:
 * - [RubyCoilHairEngine]: 12 Merida-inspired non-linear coil-spring curl zones with
 *   volume-preserving squash/flare, soft neighbor clumping, and eye/shoulder protection
 * - [RubyCharacterFrame]: 3-bone independent plush fawn ear bounce, grounded breathing,
 *   squash-and-stretch, curved winged blink lids, talking mouth shapes, tap-gaze sparkle
 *   follow, and event-driven radial cheek blush
 *
 * At rest or under [reducedMotion], vertex coordinates match the unmodified reference image
 * bit-for-bit and zero facial overlays are drawn.
 */
@Composable
fun RubySpriteView(
    cutoutResId: Int,
    frame: RubyCharacterFrame,
    elapsedTimeSec: Float = 0f,
    moodTiltDeg: Float = 0f,
    bodyAction: String = "Idle",
    reducedMotion: Boolean = false,
    coilEngine: RubyCoilHairEngine? = null,
    meshTick: Long = 0L,
    gazeX: Float = 0f,
    gazeY: Float = 0f,
    gazeStrength: Float = 0f,
    showContactShadow: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val aspectRatio = RubySpec.REF_WIDTH.toFloat() / RubySpec.REF_HEIGHT.toFloat()

    // Reusable zero-GC mesh deformation resources
    val deformer = remember { RubyMeshDeformer() }
    val vertsBuffer = remember(deformer) { deformer.allocateVertexBuffer() }
    val localCoil = remember { RubyCoilHairEngine() }
    val activeCoil = coilEngine ?: localCoil
    val meshPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            isDither = true
        }
    }

    // Decode exact unmodified cutout bitmap once per resource id (recycle cleanly on dispose).
    val cutoutBitmap = remember(context, cutoutResId) {
        if (cutoutResId == 0) {
            null
        } else {
            runCatching {
                val opts = BitmapFactory.Options().apply {
                    inScaled = false // Preserve exact 490x450 source pixels on every screen density
                    inMutable = false
                }
                BitmapFactory.decodeResource(context.resources, cutoutResId, opts)
            }.getOrNull()
        }
    }
    DisposableEffect(cutoutBitmap) {
        onDispose {
            if (cutoutBitmap != null && !cutoutBitmap.isRecycled) {
                runCatching { cutoutBitmap.recycle() }
            }
        }
    }

    val t = elapsedTimeSec
    val directorTilt = if (reducedMotion) 0f else (frame.body.head.rollDeg * 0.42f).coerceIn(-6f, 6f)
    val swayRotZ = when {
        reducedMotion -> 0f
        bodyAction == "Dance" -> sin(t * 7.5f) * 4.8f + directorTilt * 0.45f + moodTiltDeg
        bodyAction == "Wave" -> sin(t * 5.2f) * 2.6f + directorTilt * 0.5f + moodTiltDeg
        bodyAction == "Sleep" -> sin(t * 0.9f) * 1.4f + 2.8f + moodTiltDeg
        else -> directorTilt * 0.65f + sin(t * 1.25f) * 0.6f + moodTiltDeg
    }
    val directorLiftPx = if (reducedMotion) 0f else (-frame.body.rootOffset.y * 28f).coerceIn(-24f, 10f)
    val hopOffsetY = when {
        reducedMotion -> 0f
        bodyAction == "Hop" -> -abs(sin(t * 6.2f)) * 18f + directorLiftPx * 0.4f
        bodyAction == "Dance" -> -abs(sin(t * 7.5f)) * 8.5f + directorLiftPx * 0.3f
        else -> directorLiftPx * 0.25f
    }

    val blinkClosed = !reducedMotion && frame.face.blinkClosure >= 0.72f
    val blushAlpha = if (reducedMotion) 0f else {
        if (frame.face.blushIntensity > 0.08f) {
            ((frame.face.blushIntensity - 0.08f) * 0.48f).coerceIn(0f, 0.34f)
        } else 0f
    }
    val talkingMouthActive = !reducedMotion && (
        (frame.state == RubyAnimState.TALKING && frame.face.mouthOpenAmount >= 0.42f) ||
            (frame.face.mouthShape == RubyMouthShape.SURPRISED_O && frame.face.mouthOpenAmount >= 0.55f)
        )
    val gazeActive = !reducedMotion && !blinkClosed && gazeStrength > 0.05f
    val faceOffsetYNorm = deformer.faceAnchorOffsetY(
        normY = BLINK_EYE_CY,
        body = frame.body,
        elapsedTimeSec = t,
        reducedMotion = reducedMotion
    )
    val shadowScale = RubyLivingMoodRules.computeContactShadowScale(hopOffsetY, frame.body.rootOffset.y)
    val shadowAlpha = RubyLivingMoodRules.computeContactShadowAlpha(hopOffsetY, frame.body.rootOffset.y)

    Box(
        modifier = modifier.aspectRatio(aspectRatio),
        contentAlignment = Alignment.Center
    ) {
        // Grounded soft contact shadow stays on the floor even when Ruby hops upward.
        if (cutoutResId != 0 && showContactShadow && !reducedMotion) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("ruby_contact_shadow")
            ) {
                val shadowW = size.width * 0.44f * shadowScale
                val shadowH = size.height * 0.055f * shadowScale
                val cx = size.width * RubyMeshDeformer.PIVOT_X
                val cy = size.height * 0.966f
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(RUBY_CONTACT_SHADOW.copy(alpha = shadowAlpha), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = shadowW * 0.52f
                    ),
                    topLeft = Offset(cx - shadowW * 0.5f, cy - shadowH * 0.5f),
                    size = Size(shadowW, shadowH)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Pivot directly between Ruby's boots so her feet remain planted during sway/bounce.
                    transformOrigin = TransformOrigin(RubyMeshDeformer.PIVOT_X, RubyMeshDeformer.PIVOT_Y)
                    rotationZ = swayRotZ
                    translationY = hopOffsetY
                },
            contentAlignment = Alignment.Center
        ) {
            if (cutoutResId != 0) {
                if (cutoutBitmap != null && !cutoutBitmap.isRecycled) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("ruby_sprite_image")
                    ) {
                        @Suppress("UNUSED_VARIABLE")
                        val tickRead = meshTick
                        deformer.deformInto(
                            outVerts = vertsBuffer,
                            widthPx = size.width,
                            heightPx = size.height,
                            coilEngine = activeCoil,
                            ears = frame.ears,
                            body = frame.body,
                            elapsedTimeSec = t,
                            reducedMotion = reducedMotion
                        )
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawBitmapMesh(
                                cutoutBitmap,
                                deformer.meshWidth,
                                deformer.meshHeight,
                                vertsBuffer,
                                0,
                                null,
                                0,
                                meshPaint
                            )
                        }
                    }
                } else {
                    Image(
                        painter = painterResource(id = cutoutResId),
                        contentDescription = "${RubySpec.NAME} ${RubySpec.LABEL}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("ruby_sprite_image")
                    )
                }

                // Event-driven blush glow (strictly hidden at rest)
                if (blushAlpha > 0.005f) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("ruby_sprite_blush_overlay")
                    ) {
                        val blushRadius = size.width * 0.070f
                        val blushY = size.height * (RubySpec.BLUSH_Y + faceOffsetYNorm)
                        val leftCenter = Offset(size.width * RubySpec.LEFT_BLUSH_X, blushY)
                        val rightCenter = Offset(size.width * RubySpec.RIGHT_BLUSH_X, blushY)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(RUBY_BLUSH_GLOW.copy(alpha = blushAlpha), Color.Transparent),
                                center = leftCenter,
                                radius = blushRadius
                            ),
                            radius = blushRadius,
                            center = leftCenter
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(RUBY_BLUSH_GLOW.copy(alpha = blushAlpha), Color.Transparent),
                                center = rightCenter,
                                radius = blushRadius
                            ),
                            radius = blushRadius,
                            center = rightCenter
                        )
                    }
                }

                // Subtle tap-gaze sparkle glint strictly following active touch (zero overlay at rest)
                if (gazeActive) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("ruby_sprite_gaze_overlay")
                    ) {
                        val shiftX = gazeX.coerceIn(-1f, 1f) * size.width * 0.015f
                        val shiftY = gazeY.coerceIn(-1f, 1f) * size.height * 0.012f
                        val eyeY = size.height * (BLINK_EYE_CY + faceOffsetYNorm)
                        val glintR = (size.width * 0.010f).coerceAtLeast(1.8f)
                        val glintAlpha = (gazeStrength * 0.72f).coerceIn(0f, 0.72f)
                        val leftPt = Offset(size.width * BLINK_LEFT_EYE_CX + shiftX, eyeY - size.height * 0.018f + shiftY)
                        val rightPt = Offset(size.width * BLINK_RIGHT_EYE_CX + shiftX, eyeY - size.height * 0.018f + shiftY)
                        drawCircle(color = Color.White.copy(alpha = glintAlpha), radius = glintR, center = leftPt)
                        drawCircle(color = Color.White.copy(alpha = glintAlpha), radius = glintR, center = rightPt)
                    }
                }

                // Expressive talking / surprised mouth overlay (strictly hidden at rest)
                if (talkingMouthActive) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("ruby_sprite_mouth_overlay")
                    ) {
                        val mx = size.width * MOUTH_EXACT_CX
                        val my = size.height * (MOUTH_EXACT_CY + faceOffsetYNorm)
                        val coverW = size.width * 0.088f
                        val coverH = size.height * 0.068f
                        val strokeW = (size.height * 0.0105f).coerceAtLeast(1.6f)
                        val inkColor = Color(RubySpec.Palette.OUTLINE)

                        drawOval(
                            color = RUBY_EXACT_CHEEK_SKIN,
                            topLeft = Offset(mx - coverW * 0.5f, my - coverH * 0.48f),
                            size = Size(coverW, coverH)
                        )
                        val openFactor = frame.face.mouthOpenAmount.coerceIn(0.35f, 1f)
                        val mouthW = size.width * (if (frame.face.mouthShape == RubyMouthShape.SURPRISED_O) 0.044f else 0.056f)
                        val mouthH = size.height * (0.026f + openFactor * 0.030f)
                        drawOval(
                            color = RUBY_MOUTH_TONGUE,
                            topLeft = Offset(mx - mouthW * 0.5f, my - mouthH * 0.42f),
                            size = Size(mouthW, mouthH)
                        )
                        drawOval(
                            color = inkColor,
                            topLeft = Offset(mx - mouthW * 0.5f, my - mouthH * 0.42f),
                            size = Size(mouthW, mouthH),
                            style = Stroke(width = strokeW)
                        )
                    }
                }

                // Skin-matched curved winged blink lids (strictly hidden when eyes open)
                if (blinkClosed) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("ruby_sprite_blink_overlay")
                    ) {
                        val strokeWidth = (size.height * 0.0155f).coerceAtLeast(2.2f)
                        val eyeY = size.height * (BLINK_EYE_CY + faceOffsetYNorm)
                        val leftCx = size.width * BLINK_LEFT_EYE_CX
                        val rightCx = size.width * BLINK_RIGHT_EYE_CX
                        val leftW = size.width * BLINK_LEFT_EYE_W
                        val rightW = size.width * BLINK_RIGHT_EYE_W
                        val leftH = size.height * BLINK_LEFT_EYE_H
                        val rightH = size.height * BLINK_RIGHT_EYE_H
                        val inkColor = Color(RubySpec.Palette.OUTLINE)

                        drawOval(
                            color = RUBY_EXACT_CHEEK_SKIN,
                            topLeft = Offset(leftCx - leftW * 0.50f, eyeY - leftH * 0.50f),
                            size = Size(leftW, leftH)
                        )
                        drawOval(
                            color = RUBY_EXACT_CHEEK_SKIN,
                            topLeft = Offset(rightCx - rightW * 0.50f, eyeY - rightH * 0.50f),
                            size = Size(rightW, rightH)
                        )

                        val leftLash = Path().apply {
                            moveTo(leftCx - leftW * 0.45f, eyeY - leftH * 0.10f)
                            quadraticTo(
                                leftCx,
                                eyeY + leftH * 0.25f,
                                leftCx + leftW * 0.43f,
                                eyeY + leftH * 0.02f
                            )
                        }
                        val rightLash = Path().apply {
                            moveTo(rightCx - rightW * 0.43f, eyeY + rightH * 0.02f)
                            quadraticTo(
                                rightCx,
                                eyeY + rightH * 0.25f,
                                rightCx + rightW * 0.45f,
                                eyeY - rightH * 0.10f
                            )
                        }
                        drawPath(
                            path = leftLash,
                            color = inkColor,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = rightLash,
                            color = inkColor,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(10.dp)
                        .testTag("ruby_sprite_placeholder"),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${RubySpec.NAME} Sprite Placeholder",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                    Text(
                        text = "Add res/drawable/${RubySpec.CUTOUT_DRAWABLE_NAME}.png",
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }
        }
    }
}
