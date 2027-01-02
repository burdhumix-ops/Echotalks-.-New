package co.znxdnd.echotalk.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.motion.EchoMotion
import co.znxdnd.echotalk.ui.motion.isBatterySaverOn
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Exact palette specification for the five live smoke themes (Section 5). */
data class LiveThemePalette(
    val theme: AppTheme,
    val name: String,
    val base: Color,
    val smoke1: Color,
    val smoke2: Color,
    val smoke3: Color,
    val onBackground: Color = Color.White,
    val onSurface: Color = Color(0xFFF5F5F7),
    val onSurfaceVariant: Color = Color(0xFFD2D4DC),
    val surface: Color = Color(0xFF141418).copy(alpha = LiveThemeSpecs.LIVE_SURFACE_ALPHA)
)

object LiveThemeSpecs {
    const val LIVE_SURFACE_ALPHA: Float = 0.85f
    const val SCRIM_ALPHA: Float = 0.30f
    const val NORMAL_FPS: Int = 30
    const val BATTERY_SAVER_FPS: Int = 15
    const val GALLERY_PREVIEW_LOOP_MS: Long = 2000L
    const val MIN_BODY_CONTRAST: Float = 4.5f
    val DEFAULT_THEME: AppTheme = AppTheme.BLACK
    val BLACK_BACKGROUND: Color = Color(0xFF000000)
    val BLACK_TEXT: Color = Color(0xFFFFFFFF)
}

object LiveThemePalettes {
    val EmberSmoke = LiveThemePalette(
        theme = AppTheme.EMBER_SMOKE,
        name = "Ember Smoke",
        base = Color(0xFF0B0604),
        smoke1 = Color(0xFF3A1A0E),
        smoke2 = Color(0xFF7A2E12),
        smoke3 = Color(0xFFD9642B),
        surface = Color(0xFF1D100A).copy(alpha = LiveThemeSpecs.LIVE_SURFACE_ALPHA)
    )

    val OceanHaze = LiveThemePalette(
        theme = AppTheme.OCEAN_HAZE,
        name = "Ocean Haze",
        base = Color(0xFF04101C),
        smoke1 = Color(0xFF0E3B5C),
        smoke2 = Color(0xFF1F6F8B),
        smoke3 = Color(0xFF7FD1E6),
        surface = Color(0xFF0B1F30).copy(alpha = LiveThemeSpecs.LIVE_SURFACE_ALPHA)
    )

    val VioletDusk = LiveThemePalette(
        theme = AppTheme.VIOLET_DUSK,
        name = "Violet Dusk",
        base = Color(0xFF0A0614),
        smoke1 = Color(0xFF2B1A4D),
        smoke2 = Color(0xFF5B2A86),
        smoke3 = Color(0xFFC084FC),
        surface = Color(0xFF19102A).copy(alpha = LiveThemeSpecs.LIVE_SURFACE_ALPHA)
    )

    val ForestMist = LiveThemePalette(
        theme = AppTheme.FOREST_MIST,
        name = "Forest Mist",
        base = Color(0xFF05100A),
        smoke1 = Color(0xFF123B26),
        smoke2 = Color(0xFF2F6B4A),
        smoke3 = Color(0xFF9BD5B0),
        surface = Color(0xFF0C1E14).copy(alpha = LiveThemeSpecs.LIVE_SURFACE_ALPHA)
    )

    val RoseCloud = LiveThemePalette(
        theme = AppTheme.ROSE_CLOUD,
        name = "Rose Cloud",
        base = Color(0xFF120609),
        smoke1 = Color(0xFF4A1B2E),
        smoke2 = Color(0xFF8C2F55),
        smoke3 = Color(0xFFF5A3C2),
        surface = Color(0xFF240F17).copy(alpha = LiveThemeSpecs.LIVE_SURFACE_ALPHA)
    )

    val all: List<LiveThemePalette> = listOf(
        EmberSmoke,
        OceanHaze,
        VioletDusk,
        ForestMist,
        RoseCloud
    )

    fun forTheme(theme: AppTheme): LiveThemePalette? =
        all.firstOrNull { it.theme == theme }
}

/** WCAG contrast ratio between two opaque colors. */
fun themeContrastRatio(foreground: Color, background: Color): Float {
    val l1 = foreground.luminance()
    val l2 = background.luminance()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

fun meetsBodyTextContrast(foreground: Color, background: Color): Boolean =
    themeContrastRatio(foreground, background) >= LiveThemeSpecs.MIN_BODY_CONTRAST

/** Returns the target frame delay (ms) honoring battery saver mode. */
fun liveThemeFrameDelayMs(batterySaver: Boolean): Long {
    val fps = if (batterySaver) LiveThemeSpecs.BATTERY_SAVER_FPS else LiveThemeSpecs.NORMAL_FPS
    return (1000L / fps).coerceAtLeast(33L)
}

/** Returns whether the live theme animation loop should currently tick. */
fun shouldAnimateLiveTheme(
    isStarted: Boolean,
    reducedMotion: Boolean,
    isVisible: Boolean = true
): Boolean = isStarted && !reducedMotion && isVisible

private const val SMOKE_AGSL_SHADER = """
uniform float2 uResolution;
uniform float uTime;
uniform float2 uParallax;
uniform float3 uGyro4D;
uniform half4 uBase;
uniform half4 uSmoke1;
uniform half4 uSmoke2;
uniform half4 uSmoke3;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453123);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i + float2(0.0, 0.0)), hash(i + float2(1.0, 0.0)), u.x),
        mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x),
        u.y
    );
}

float fbm(float2 p) {
    float v = 0.0;
    float a = 0.5;
    float2 shift = float2(19.3, 7.1);
    for (int i = 0; i < 5; i++) {
        v += a * noise(p);
        p = p * 2.03 + shift;
        a *= 0.5;
    }
    return v;
}

float2 rot2(float2 p, float a) {
    float s = sin(a);
    float c = cos(a);
    return float2(p.x * c - p.y * s, p.x * s + p.y * c);
}

half4 main(float2 fragCoord) {
    float2 res = max(uResolution, float2(1.0));
    float2 uv = fragCoord / res;
    float aspect = res.x / res.y;
    float2 pUv = float2(uv.x * aspect, uv.y);

    float t = uTime;
    float depthZ = uGyro4D.x;
    float curlWarp = uGyro4D.y;
    float energy = uGyro4D.z;

    // Gentle buoyant flow direction subtly steered by 4D device tilt
    float2 wind = float2(uParallax.x * 0.28 + sin(t * 0.22) * 0.08, -t * 0.34 + uParallax.y * 0.14);

    // Layer 1: Far velvet atmospheric haze
    float2 farUv = pUv * (1.75 + depthZ * 0.06) + uParallax * 0.12 + float2(0.0, -t * 0.16);
    float farVeil = fbm(farUv);

    // Layer 2: Two-stage domain-warped curl smoke (ribbony volumetric billows)
    float2 midUv = pUv * (2.35 + depthZ * 0.12) + uParallax * 0.32 + wind;
    float2 q = float2(
        fbm(midUv + float2(0.0, 0.0)),
        fbm(midUv + float2(5.2, 1.3))
    );
    float swirlAngle = (curlWarp * 0.55 + sin(t * 0.18) * 0.20) + (q.x - q.y) * 1.15;
    float2 curled = rot2(midUv + q * 1.85, swirlAngle * 0.32);
    float midBody = fbm(curled + float2(1.7, -t * 0.28));

    // Layer 3: Foreground backlit curl ridges & luminous rims
    float2 nearUv = pUv * (3.1 + depthZ * 0.18) + uParallax * 0.54 + q * 1.35 + float2(0.0, -t * 0.44);
    float nearWisp = fbm(nearUv + curlWarp * 0.45);
    float ridge = pow(clamp(nearWisp * 1.25 - 0.18, 0.0, 1.0), 1.65);

    // Subtle specular silk sheen that sweeps smoothly opposite gyro tilt
    float2 sheenPos = uv - float2(0.5 - uParallax.x * 0.25, 0.42 - uParallax.y * 0.22);
    float specularHalo = exp(-dot(sheenPos, sheenPos) * (2.6 - depthZ * 0.4)) * (0.22 + energy * 0.28);

    // Compose rich multi-tone volumetric smoke while preserving deep dark base readability
    half3 col = uBase.rgb;
    col = mix(col, uSmoke1.rgb, smoothstep(0.22, 0.80, farVeil) * 0.90);
    col = mix(col, uSmoke2.rgb, smoothstep(0.32, 0.86, midBody) * 0.78);
    col = mix(col, uSmoke3.rgb, smoothstep(0.46, 0.95, ridge) * (0.56 + energy * 0.14));
    col += uSmoke3.rgb * specularHalo * smoothstep(0.25, 0.85, midBody);

    // Soft glowing floor hearth mist rising from the lower edge
    float hearth = smoothstep(0.55, 1.02, uv.y) * smoothstep(0.25, 0.82, midBody);
    col = mix(col, uSmoke2.rgb * 1.15, hearth * 0.34);

    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

private data class SmokeMoteSeed(
    val x: Float,
    val phaseOffset: Float,
    val speed: Float,
    val radiusDp: Float,
    val depthFactor: Float,
    val driftFreq: Float,
    val alpha: Float
)

private val SMOKE_MOTE_SEEDS = List(26) { i ->
    val f = (i * 0.6180339887f) % 1f
    val g = ((i * 1.32471795f) + 0.17f) % 1f
    SmokeMoteSeed(
        x = (0.06f + 0.88f * f),
        phaseOffset = g,
        speed = 0.032f + (i % 5) * 0.008f,
        radiusDp = 1.6f + (i % 4) * 0.95f,
        depthFactor = 0.45f + (i % 3) * 0.28f,
        driftFreq = 1.4f + (i % 4) * 0.45f,
        alpha = 0.22f + (i % 4) * 0.09f
    )
}

/**
 * Full-screen 4D gyroscope live curl smoke background.
 * Uses domain-warped 5-octave AGSL RuntimeShader on Android 13+ and rich layered plumes on older Androids.
 * Pauses automatically when the lifecycle is not STARTED and falls back gracefully on reduced motion.
 */
@Composable
fun LiveThemeBackground(
    palette: LiveThemePalette,
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
    previewLoopMs: Long? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val reducedMotion = remember(context) { EchoMotion.reduceMotion(context) }
    val batterySaver = remember(context) { isBatterySaverOn(context) }
    val animate = shouldAnimateLiveTheme(isStarted = isStarted, reducedMotion = reducedMotion, isVisible = isVisible)
    val gyro4D by rememberGyroscope4DState(enabled = animate && !batterySaver && previewLoopMs == null)
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animate, batterySaver, previewLoopMs) {
        if (!animate) return@LaunchedEffect
        val frameMs = liveThemeFrameDelayMs(batterySaver)
        val stepRadPerSec = 0.055f
        while (isActive) {
            delay(frameMs)
            phase = if (previewLoopMs != null && previewLoopMs > 0L) {
                (phase + (frameMs.toFloat() / previewLoopMs.toFloat())) % 1f
            } else {
                phase + (frameMs / 1000f) * stepRadPerSec
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().testTag("live_theme_background_${palette.theme.id}")) {
        if (!animate) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(palette.base, palette.smoke1, palette.smoke2.copy(alpha = 0.72f), palette.base)
                        )
                    )
            )
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                RuntimeSmokeLayer(
                    palette = palette,
                    phase = phase,
                    gyro = gyro4D,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                RadialSmokeBlobsLayer(
                    palette = palette,
                    phase = phase,
                    gyro = gyro4D,
                    modifier = Modifier.matchParentSize()
                )
            }
            if (previewLoopMs == null) {
                SmokeEmberMotesLayer(
                    palette = palette,
                    phase = phase,
                    gyro = gyro4D,
                    batterySaver = batterySaver,
                    modifier = Modifier.matchParentSize()
                )
            }
        }

        // Top and bottom 30% dark scrim so bars and headers maintain crisp >= 4.5:1 contrast.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = LiveThemeSpecs.SCRIM_ALPHA),
                        0.28f to Color.Transparent,
                        0.72f to Color.Transparent,
                        1f to Color.Black.copy(alpha = LiveThemeSpecs.SCRIM_ALPHA)
                    )
                )
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun RuntimeSmokeLayer(
    palette: LiveThemePalette,
    phase: Float,
    gyro: Gyroscope4DState,
    modifier: Modifier = Modifier
) {
    val shader = remember { RuntimeShader(SMOKE_AGSL_SHADER) }
    val brush = remember(shader) { ShaderBrush(shader) }
    Canvas(modifier = modifier) {
        shader.setFloatUniform("uResolution", size.width, size.height)
        shader.setFloatUniform("uTime", phase * 18f)
        shader.setFloatUniform("uParallax", gyro.tiltX, gyro.tiltY)
        shader.setFloatUniform("uGyro4D", gyro.depthZ, gyro.curlWarp, gyro.energy)
        shader.setFloatUniform("uBase", palette.base.red, palette.base.green, palette.base.blue, 1f)
        shader.setFloatUniform("uSmoke1", palette.smoke1.red, palette.smoke1.green, palette.smoke1.blue, 1f)
        shader.setFloatUniform("uSmoke2", palette.smoke2.red, palette.smoke2.green, palette.smoke2.blue, 1f)
        shader.setFloatUniform("uSmoke3", palette.smoke3.red, palette.smoke3.green, palette.smoke3.blue, 1f)
        drawRect(brush = brush)
    }
}

@Composable
private fun SmokeEmberMotesLayer(
    palette: LiveThemePalette,
    phase: Float,
    gyro: Gyroscope4DState,
    batterySaver: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val step = if (batterySaver) 2 else 1
        val nearPx = Gyro4DSpecs.NEAR_SHIFT_DP * density
        val t = phase * 18f
        for (i in SMOKE_MOTE_SEEDS.indices step step) {
            val m = SMOKE_MOTE_SEEDS[i]
            val progress = (m.phaseOffset + phase * (m.speed * 14f)) % 1f
            val riseY = (1f - progress) * h
            val swayX = sin((t * 0.45f * m.driftFreq + i).toDouble()).toFloat() * (14f * density) +
                gyro.curlWarp * 18f * m.depthFactor * density
            val cx = (m.x * w + swayX + gyro.tiltX * nearPx * m.depthFactor)
            val cy = (riseY + gyro.tiltY * nearPx * m.depthFactor)
            val fadeEdge = sin(progress * Math.PI).toFloat().coerceIn(0f, 1f)
            val boost = 1f + gyro.energy * 0.35f
            val r = m.radiusDp * density * (1f + gyro.depthZ * 0.12f * m.depthFactor)
            val coreAlpha = (m.alpha * fadeEdge * boost).coerceIn(0f, 0.72f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.smoke3.copy(alpha = coreAlpha), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r * 4.5f
                ),
                radius = r * 4.5f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = palette.smoke3.copy(alpha = (coreAlpha * 1.15f).coerceAtMost(0.85f)),
                radius = r,
                center = Offset(cx, cy)
            )
        }
    }
}

@Composable
private fun RadialSmokeBlobsLayer(
    palette: LiveThemePalette,
    phase: Float,
    gyro: Gyroscope4DState,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(palette.base)) {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val radiusBase = max(w, h) * (0.68f + gyro.depthZ * 0.04f)
        val angle = phase * 6.283185f + gyro.curlWarp * 0.45f
        val shiftFar = Gyro4DSpecs.FAR_SHIFT_DP * density
        val shiftMid = Gyro4DSpecs.MID_SHIFT_DP * density
        val shiftNear = Gyro4DSpecs.NEAR_SHIFT_DP * density

        val plumes = listOf(
            Triple(
                Offset(w * (0.24f + 0.18f * sin(angle * 0.7f)) + gyro.tiltX * shiftFar, h * (0.24f + 0.12f * cos(angle * 0.6f)) + gyro.tiltY * shiftFar),
                palette.smoke1, 0.88f
            ),
            Triple(
                Offset(w * (0.76f + 0.16f * cos(angle * 0.8f)) + gyro.tiltX * shiftFar, h * (0.44f + 0.14f * sin(angle * 0.9f)) + gyro.tiltY * shiftFar),
                palette.smoke1, 0.80f
            ),
            Triple(
                Offset(w * (0.48f + 0.20f * sin(angle * 1.1f)) + gyro.tiltX * shiftMid, h * (0.36f + 0.14f * cos(angle * 0.8f)) + gyro.tiltY * shiftMid),
                palette.smoke2, 0.68f
            ),
            Triple(
                Offset(w * (0.26f + 0.16f * cos(angle * 0.9f)) + gyro.tiltX * shiftMid, h * (0.74f + 0.12f * sin(angle * 0.7f)) + gyro.tiltY * shiftMid),
                palette.smoke2, 0.64f
            ),
            Triple(
                Offset(w * (0.68f + 0.18f * sin(angle * 1.2f)) + gyro.tiltX * shiftNear, h * (0.68f + 0.10f * cos(angle)) + gyro.tiltY * shiftNear),
                palette.smoke3, 0.44f + gyro.energy * 0.10f
            ),
            Triple(
                Offset(w * (0.38f + 0.14f * cos(angle * 1.3f)) + gyro.tiltX * shiftNear, h * (0.88f - 0.08f * sin(angle * 0.8f)) + gyro.tiltY * shiftNear),
                palette.smoke3, 0.38f + gyro.energy * 0.10f
            )
        )
        plumes.forEachIndexed { idx, (center, color, alpha) ->
            val r = radiusBase * (0.78f + (idx % 3) * 0.16f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha.coerceIn(0f, 0.92f)), Color.Transparent),
                    center = center,
                    radius = r
                ),
                radius = r,
                center = center
            )
        }
    }
}

/** 2-second loop preview card that pauses automatically when not visible in the gallery. */
@Composable
fun LiveThemeGalleryPreview(
    palette: LiveThemePalette,
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    LiveThemeBackground(
        palette = palette,
        isVisible = isVisible,
        previewLoopMs = LiveThemeSpecs.GALLERY_PREVIEW_LOOP_MS,
        modifier = modifier.testTag("live_theme_preview_${palette.theme.id}")
    )
}
