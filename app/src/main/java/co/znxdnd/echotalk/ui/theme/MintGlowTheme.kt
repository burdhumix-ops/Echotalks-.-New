package co.znxdnd.echotalk.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import co.znxdnd.echotalk.data.personalization.AnimationLevel
import co.znxdnd.echotalk.data.personalization.PerformanceMode
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.components.MotionTestHooks
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Mint Glow & Mint Glow Live palette (Kept cohesive, >= 4.5:1 WCAG contrast on all pairs)
val MintGlowBg = Color(0xFF052020)
val MintGlowSurface = Color(0xFF0B2E2D)
val MintGlowCard = Color(0xFF113B39)
val MintGlowPrimary = Color(0xFF5CFFE1)
val MintGlowSecondary = Color(0xFF2AD9BE)
val MintGlowOnPrimary = Color(0xFF031A17)
val MintGlowText = Color(0xFFEBFFFB)
val MintGlowTextMuted = Color(0xFF9AE8D8)
val MintGlowBorder = Color(0x335CFFE1)

// Translucent dark-mint glass surfaces for Mint Glow Live so smoke shows through all over
val MintGlowLiveSurface = Color(0xC90B2E2D)
val MintGlowLiveCard = Color(0xBF113B39)

// Smoke mist hues
val MintGlowSmokeDeep = Color(0xFF082725)
val MintGlowSmokeMid = Color(0xFF17574E)
val MintGlowSmokeMist = Color(0xFF33BFA3)
val MintGlowSmokeBright = Color(0xFF7DFFF0)

val MintGlowMainGradient = Brush.horizontalGradient(
    listOf(MintGlowPrimary, MintGlowSecondary)
)
val MintGlowBgGradient = Brush.verticalGradient(
    listOf(MintGlowBg, MintGlowSurface)
)
val MintGlowLiveGradient = Brush.linearGradient(
    listOf(MintGlowBg, MintGlowSmokeMid, MintGlowPrimary)
)

/**
 * Full-screen animated Mint Smoke background for AppTheme.MINT_GLOW_LIVE.
 * Renders multi-layered drifting & swirling mint mist plumes across the entire viewport
 * behind translucent cards, lists, headers, and floating bars.
 * Automatically stops infinite ticker transitions when lifecycle pauses/stops,
 * Battery Saver is active, or motion is reduced/off.
 */
@Composable
fun MintGlowSmokeBackground(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val personalizationManager = remember(context) { PersonalizationManager.getInstance(context) }
    val pConfig by personalizationManager.config.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val isLifecycleActive = lifecycleState.isAtLeast(Lifecycle.State.STARTED)

    val motionEnabled = isLifecycleActive &&
        !EchoAnimations.isMotionReduced() &&
        !MotionTestHooks.isMotionPaused &&
        pConfig.animationLevel != AnimationLevel.OFF &&
        pConfig.performanceMode != PerformanceMode.BATTERY_SAVER
    val gyro4D by rememberGyroscope4DState(enabled = motionEnabled)

    val driftA: Float
    val driftB: Float
    val swirl: Float
    if (motionEnabled) {
        val transition = rememberInfiniteTransition(label = "MintGlowSmokeFlow")
        val a by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "smokeDriftA"
        )
        val b by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "smokeDriftB"
        )
        val s by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "smokeSwirl"
        )
        driftA = a
        driftB = b
        swirl = s
    } else {
        driftA = 0.35f
        driftB = 0.65f
        swirl = 0.25f
    }

    Canvas(modifier = modifier) {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val maxDim = maxOf(w, h) * (1f + gyro4D.depthZ * 0.04f)
        val farPx = Gyro4DSpecs.FAR_SHIFT_DP * density
        val midPx = Gyro4DSpecs.MID_SHIFT_DP * density
        val nearPx = Gyro4DSpecs.NEAR_SHIFT_DP * density

        val radA = (driftA * 2f * PI).toFloat() + gyro4D.curlWarp * 0.40f
        val radB = (driftB * 2f * PI).toFloat() - gyro4D.curlWarp * 0.28f
        val radS = (swirl * 2f * PI).toFloat()
        val glowBoost = 1f + gyro4D.energy * 0.22f

        // 1. Deep dark pine-jade atmospheric canvas base
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to Color(0xFF031515),
                0.50f to MintGlowBg,
                1.00f to Color(0xFF062523)
            )
        )

        // 2. Broad rising mist veil sweeping across the full width (far depth parallax)
        drawRect(
            brush = Brush.linearGradient(
                0.00f to MintGlowSmokeMid.copy(alpha = 0.38f),
                0.35f to MintGlowSmokeMist.copy(alpha = 0.16f),
                0.68f to MintGlowPrimary.copy(alpha = 0.24f),
                1.00f to MintGlowSmokeMid.copy(alpha = 0.44f),
                start = Offset(w * (0.15f + 0.10f * sin(radS)) + gyro4D.tiltX * farPx, 0f),
                end = Offset(w * (0.85f - 0.10f * cos(radS)) - gyro4D.tiltX * farPx, h)
            )
        )

        // 3. Upper-left curling mint smoke plume (mid depth)
        drawRect(
            brush = Brush.radialGradient(
                0.00f to MintGlowSmokeBright.copy(alpha = (0.34f * glowBoost).coerceAtMost(0.55f)),
                0.34f to MintGlowPrimary.copy(alpha = 0.24f),
                0.68f to MintGlowSmokeMist.copy(alpha = 0.12f),
                1.00f to Color.Transparent,
                center = Offset(
                    w * (0.18f + 0.12f * cos(radA)) + gyro4D.tiltX * midPx,
                    h * (0.16f + 0.08f * sin(radB)) + gyro4D.tiltY * midPx
                ),
                radius = maxDim * 0.65f
            )
        )

        // 4. Upper-right drifting emerald-mint haze (mid depth)
        drawRect(
            brush = Brush.radialGradient(
                0.00f to MintGlowPrimary.copy(alpha = 0.32f),
                0.40f to MintGlowSmokeMist.copy(alpha = 0.19f),
                0.76f to MintGlowSmokeMid.copy(alpha = 0.09f),
                1.00f to Color.Transparent,
                center = Offset(
                    w * (0.82f - 0.14f * sin(radS)) + gyro4D.tiltX * midPx,
                    h * (0.22f + 0.10f * cos(radA)) + gyro4D.tiltY * midPx
                ),
                radius = maxDim * 0.62f
            )
        )

        // 5. Center luminous swirling smoke cloud (near depth)
        drawRect(
            brush = Brush.radialGradient(
                0.00f to MintGlowSmokeBright.copy(alpha = (0.30f * glowBoost).coerceAtMost(0.52f)),
                0.38f to MintGlowSecondary.copy(alpha = 0.22f),
                0.72f to MintGlowSmokeMid.copy(alpha = 0.12f),
                1.00f to Color.Transparent,
                center = Offset(
                    w * (0.50f + 0.16f * sin(radA)) + gyro4D.tiltX * nearPx,
                    h * (0.48f - 0.10f * cos(radB)) + gyro4D.tiltY * nearPx
                ),
                radius = maxDim * 0.72f
            )
        )

        // 6. Mid-left curling wisp
        drawRect(
            brush = Brush.radialGradient(
                0.00f to MintGlowSmokeMist.copy(alpha = 0.34f),
                0.45f to MintGlowPrimary.copy(alpha = 0.18f),
                0.82f to Color.Transparent,
                center = Offset(
                    w * (0.12f + 0.14f * cos(radS)) + gyro4D.tiltX * nearPx,
                    h * (0.64f + 0.12f * sin(radA)) + gyro4D.tiltY * nearPx
                ),
                radius = maxDim * 0.56f
            )
        )

        // 7. Lower-right billowing mint fog
        drawRect(
            brush = Brush.radialGradient(
                0.00f to MintGlowSmokeBright.copy(alpha = 0.38f),
                0.36f to MintGlowPrimary.copy(alpha = 0.24f),
                0.72f to MintGlowSmokeMid.copy(alpha = 0.13f),
                1.00f to Color.Transparent,
                center = Offset(
                    w * (0.78f - 0.15f * cos(radB)) + gyro4D.tiltX * nearPx,
                    h * (0.82f - 0.09f * sin(radS)) + gyro4D.tiltY * nearPx
                ),
                radius = maxDim * 0.68f
            )
        )

        // 8. Bottom rising phosphor mint floor vapor + delicate floating mist sparks
        drawRect(
            brush = Brush.radialGradient(
                0.00f to MintGlowPrimary.copy(alpha = 0.34f),
                0.42f to MintGlowSmokeMist.copy(alpha = 0.19f),
                0.80f to Color.Transparent,
                center = Offset(
                    w * (0.34f + 0.18f * sin(radB)) + gyro4D.tiltX * midPx,
                    h * (0.94f - 0.06f * cos(radA)) + gyro4D.tiltY * midPx
                ),
                radius = maxDim * 0.60f
            )
        )
        for (i in 0 until 14) {
            val prog = ((i * 0.29f) + swirl) % 1f
            val px = w * ((0.10f + (i * 0.064f)) % 0.90f) + sin(radA + i).toFloat() * 12f * density + gyro4D.tiltX * nearPx
            val py = (1f - prog) * h + gyro4D.tiltY * nearPx
            val alpha = (0.36f * sin(prog * PI).toFloat() * glowBoost).coerceIn(0f, 0.55f)
            drawCircle(
                color = MintGlowSmokeBright.copy(alpha = alpha),
                radius = (1.8f + (i % 3) * 0.8f) * density,
                center = Offset(px, py)
            )
        }
    }
}
