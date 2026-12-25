package co.znxdnd.echotalk.weather

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.isActive

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var rotation: Float,
    var spin: Float,
    var depth: Float,
    var phase: Float
)

class ParticleField(val kind: WeatherKind, count: Int, seed: Long = 42L) {
    private val rnd = Random(seed)
    val particles: MutableList<Particle> = MutableList(count.coerceAtLeast(0)) { spawn(initial = true) }

    private fun spawn(initial: Boolean): Particle {
        val depth = rnd.nextFloat()
        val (baseSpeed, baseSize) = when (kind) {
            WeatherKind.SNOW -> 0.07f to 6f
            WeatherKind.AUTUMN -> 0.10f to 12f
            WeatherKind.RAIN -> 0.95f to 1f
            WeatherKind.SPRING -> 0.08f to 10f
            WeatherKind.SUMMER -> 0.02f to 4f
        }
        return Particle(
            x = rnd.nextFloat(),
            y = if (initial) rnd.nextFloat() else -0.05f - rnd.nextFloat() * 0.1f,
            vx = (rnd.nextFloat() - 0.5f) * if (kind == WeatherKind.RAIN) 0.01f else 0.05f,
            vy = baseSpeed * (0.6f + 0.8f * depth),
            size = baseSize * (0.5f + depth),
            rotation = rnd.nextFloat() * 360f,
            spin = (rnd.nextFloat() - 0.5f) * 120f,
            depth = depth,
            phase = rnd.nextFloat() * 6.2831f
        )
    }

    fun step(dtSec: Float, timeSec: Float) {
        for (p in particles) {
            val sway = when (kind) {
                WeatherKind.SNOW, WeatherKind.SPRING -> sin(timeSec * 1.2f + p.phase) * 0.03f
                WeatherKind.AUTUMN -> sin(timeSec * 0.9f + p.phase) * 0.06f +
                    cos(timeSec * 1.5f + p.phase) * 0.02f
                WeatherKind.RAIN -> 0f
                WeatherKind.SUMMER -> cos(timeSec * 0.4f + p.phase) * 0.01f
            }
            p.x += (p.vx + sway) * dtSec
            p.y += p.vy * dtSec
            p.rotation += p.spin * dtSec
            if (p.y > 1.05f || p.x < -0.1f || p.x > 1.1f) {
                val fresh = spawn(initial = false)
                p.x = fresh.x; p.y = fresh.y; p.vx = fresh.vx; p.vy = fresh.vy
                p.size = fresh.size; p.rotation = fresh.rotation; p.spin = fresh.spin
                p.depth = fresh.depth; p.phase = fresh.phase
            }
        }
    }
}

object ShapeCache {
    private val leaf: Path by lazy {
        Path().apply {
            moveTo(0f, -12f)
            cubicTo(9f, -8f, 9f, 8f, 0f, 12f)
            cubicTo(-9f, 8f, -9f, -8f, 0f, -12f)
            close()
        }
    }

    private val petal: Path by lazy {
        Path().apply {
            for (i in 0 until 5) {
                val angle = Math.toRadians(i * 72.0)
                val cx = (cos(angle) * 6.0).toFloat()
                val cy = (sin(angle) * 6.0).toFloat()
                addOval(Rect(center = Offset(cx, cy), radius = 5f))
            }
        }
    }

    fun get(kind: WeatherKind): Path = if (kind == WeatherKind.AUTUMN) leaf else petal
}

fun weatherPalette(scheme: ColorScheme): Map<WeatherKind, List<Color>> = mapOf(
    WeatherKind.SNOW to listOf(scheme.onSurface.copy(alpha = 0.85f), scheme.surfaceVariant.copy(alpha = 0.8f)),
    WeatherKind.AUTUMN to listOf(scheme.tertiary.copy(alpha = 0.85f), scheme.secondary.copy(alpha = 0.8f), scheme.primary.copy(alpha = 0.7f)),
    WeatherKind.RAIN to listOf(scheme.primary.copy(alpha = 0.7f)),
    WeatherKind.SPRING to listOf(scheme.primary.copy(alpha = 0.82f), scheme.tertiary.copy(alpha = 0.78f)),
    WeatherKind.SUMMER to listOf(scheme.tertiaryContainer.copy(alpha = 0.72f))
)

@Composable
fun WeatherOverlay(
    kind: WeatherKind?,
    intensity: EffectIntensity,
    reduceMotion: Boolean,
    batterySaver: Boolean,
    tier: DeviceTier,
    modifier: Modifier = Modifier,
    overrideParticleCount: Int? = null,
    budgetScale: Float = 1f,
    onFrameDtMs: ((Float) -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val baseCount = overrideParticleCount ?: ParticleBudget.displayCount(intensity, batterySaver, reduceMotion, tier)
    val count = (baseCount * budgetScale.coerceIn(0.3f, 1f)).toInt().coerceAtLeast(if (kind != null && reduceMotion) 1 else 0)
    val field = remember(kind, count) { kind?.let { ParticleField(it, count) } }
    var frame by remember { mutableLongStateOf(0L) }
    val alpha by animateFloatAsState(
        targetValue = if (kind != null) 1f else 0f,
        animationSpec = tween(durationMillis = WeatherEffectController.FADE_MS.toInt()),
        label = "weatherFade"
    )

    LaunchedEffect(field, reduceMotion) {
        if (field == null || reduceMotion) return@LaunchedEffect
        var last = 0L
        var time = 0f
        while (isActive) {
            withFrameNanos { now ->
                val rawDtSec = if (last == 0L) 0f else ((now - last) / 1_000_000_000f)
                val dt = rawDtSec.coerceAtMost(0.05f)
                last = now
                time += dt
                field.step(dt, time)
                frame++
                if (rawDtSec > 0f) onFrameDtMs?.invoke(rawDtSec * 1000f)
            }
        }
    }

    Canvas(modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }) {
        val redrawTick = frame
        if (field != null && redrawTick >= 0L) drawWeather(field, scheme)
    }
}

private fun DrawScope.drawWeather(field: ParticleField, scheme: ColorScheme) {
    val w = size.width
    val h = size.height
    val palette = weatherPalette(scheme).getValue(field.kind)
    when (field.kind) {
        WeatherKind.SNOW -> field.particles.forEach { p ->
            drawCircle(
                color = palette[0].copy(alpha = 0.35f + 0.5f * p.depth),
                radius = p.size.dp.toPx() / 2f,
                center = Offset(p.x * w, p.y * h)
            )
        }
        WeatherKind.RAIN -> {
            field.particles.forEachIndexed { idx, p ->
                val start = Offset(p.x * w, p.y * h)
                drawLine(
                    color = palette[0].copy(alpha = 0.25f + 0.4f * p.depth),
                    start = start,
                    end = Offset(start.x - 4.dp.toPx(), start.y + (10f + 14f * p.depth).dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
                if (idx % 6 == 0 && p.y > 0.85f) {
                    val rippleR = ((p.y - 0.85f) / 0.2f * 10f).coerceIn(2f, 10f).dp.toPx()
                    drawCircle(
                        color = palette[0].copy(alpha = 0.22f * (1f - (p.y - 0.85f) / 0.2f).coerceIn(0f, 1f)),
                        radius = rippleR,
                        center = Offset(p.x * w, h - 8.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }
        WeatherKind.AUTUMN, WeatherKind.SPRING -> {
            val path = ShapeCache.get(field.kind)
            field.particles.forEachIndexed { i, p ->
                translate(left = p.x * w, top = p.y * h) {
                    rotate(degrees = p.rotation, pivot = Offset.Zero) {
                        scale(scale = p.size.dp.toPx() / 24f, pivot = Offset.Zero) {
                            drawPath(
                                path = path,
                                color = palette[i % palette.size].copy(alpha = 0.55f + 0.35f * p.depth)
                            )
                        }
                    }
                }
            }
        }
        WeatherKind.SUMMER -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(palette[0], Color.Transparent),
                    startY = 0f,
                    endY = h * 0.6f
                )
            )
            field.particles.forEach { p ->
                drawCircle(
                    color = palette[0].copy(alpha = 0.25f),
                    radius = 2.dp.toPx(),
                    center = Offset(p.x * w, p.y * h)
                )
            }
        }
    }
}
