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
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = p * 2.02 + float2(1.7, 9.2);
        a *= 0.5;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uResolution, float2(1.0));
    float t = uTime;
    float n1 = fbm(uv * 2.4 + float2(sin(t * 0.6), t * 0.35));
    float n2 = fbm(uv * 3.1 + float2(-t * 0.25, cos(t * 0.45)) + n1 * 0.45);
    float n3 = fbm(uv * 1.9 + float2(cos(t * 0.3), -t * 0.28) + n2 * 0.35);
    half3 col = uBase.rgb;
    col = mix(col, uSmoke1.rgb, smoothstep(0.28, 0.85, n1) * 0.85);
    col = mix(col, uSmoke2.rgb, smoothstep(0.42, 0.90, n2) * 0.62);
    col = mix(col, uSmoke3.rgb, smoothstep(0.60, 0.96, n3) * 0.36);
    return half4(col, 1.0);
}
"""

/**
 * Full-screen live smoke background.
 * Uses AGSL RuntimeShader on Android 13+ and cached radial-gradient blobs on older versions.
 * Pauses automatically when the lifecycle is not STARTED and falls back to a static gradient
 * when reduced motion is enabled.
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
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animate, batterySaver, previewLoopMs) {
        if (!animate) return@LaunchedEffect
        val frameMs = liveThemeFrameDelayMs(batterySaver)
        val stepRadPerSec = 0.035f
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
            // Static gradient fallback when reduced motion is on or paused.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(palette.base, palette.smoke1, palette.smoke2.copy(alpha = 0.65f), palette.base)
                        )
                    )
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RuntimeSmokeLayer(palette = palette, phase = phase, modifier = Modifier.matchParentSize())
        } else {
            RadialSmokeBlobsLayer(palette = palette, phase = phase, modifier = Modifier.matchParentSize())
        }

        // Top and bottom 30% black scrim so overlays, titles, and bars maintain crisp contrast.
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
    modifier: Modifier = Modifier
) {
    val shader = remember { RuntimeShader(SMOKE_AGSL_SHADER) }
    val brush = remember(shader) { ShaderBrush(shader) }
    Canvas(modifier = modifier) {
        shader.setFloatUniform("uResolution", size.width, size.height)
        shader.setFloatUniform("uTime", phase * 18f)
        shader.setFloatUniform("uBase", palette.base.red, palette.base.green, palette.base.blue, 1f)
        shader.setFloatUniform("uSmoke1", palette.smoke1.red, palette.smoke1.green, palette.smoke1.blue, 1f)
        shader.setFloatUniform("uSmoke2", palette.smoke2.red, palette.smoke2.green, palette.smoke2.blue, 1f)
        shader.setFloatUniform("uSmoke3", palette.smoke3.red, palette.smoke3.green, palette.smoke3.blue, 1f)
        drawRect(brush = brush)
    }
}

@Composable
private fun RadialSmokeBlobsLayer(
    palette: LiveThemePalette,
    phase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(palette.base)) {
        val w = size.width
        val h = size.height
        val radiusBase = max(w, h) * 0.65f
        val angle = phase * 6.283185f
        val centers = listOf(
            Offset(w * (0.30f + 0.16f * sin(angle)), h * (0.28f + 0.12f * cos(angle * 0.9f))),
            Offset(w * (0.72f + 0.15f * cos(angle * 0.8f)), h * (0.56f + 0.14f * sin(angle * 1.1f))),
            Offset(w * (0.45f + 0.18f * sin(angle * 0.7f)), h * (0.80f + 0.10f * cos(angle * 0.6f)))
        )
        val colors = listOf(palette.smoke1, palette.smoke2, palette.smoke3)
        val alphas = listOf(0.85f, 0.56f, 0.34f)
        centers.indices.forEach { i ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors[i].copy(alpha = alphas[i]), Color.Transparent),
                    center = centers[i],
                    radius = radiusBase * (0.85f + 0.12f * i)
                ),
                radius = radiusBase * (0.85f + 0.12f * i),
                center = centers[i]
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
