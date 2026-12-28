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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.abs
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
    var phase: Float,
    var variant: Int = 0,
    var layer: Int = 1,
    var circularDrift: Boolean = false
)

class ParticleField(val kind: WeatherKind, count: Int, seed: Long = 42L) {
    private val rnd = Random(seed)
    private val safeCount = count.coerceAtLeast(0)
    val particles: MutableList<Particle> = MutableList(safeCount) { idx -> spawn(initial = true, index = idx) }
    var elapsedSec: Float = 0f
        private set

    private fun spawn(initial: Boolean, index: Int): Particle {
        val layer = index % 3 // 0 = far (35%), 1 = mid (65%), 2 = near (90%)
        val depth = when (layer) {
            0 -> 0.15f + rnd.nextFloat() * 0.2f
            1 -> 0.45f + rnd.nextFloat() * 0.2f
            else -> 0.78f + rnd.nextFloat() * 0.22f
        }
        val (baseSpeed, baseSize) = when (kind) {
            WeatherKind.SNOW -> 0.055f to 16f
            WeatherKind.AUTUMN -> 0.085f to 22f
            WeatherKind.RAIN -> 0.92f to 1.2f
            WeatherKind.SPRING -> 0.072f to 18f
            WeatherKind.SUMMER -> -0.025f to 14f // upward drifting dust motes
        }
        val denom = safeCount.coerceAtLeast(1).toFloat()
        val stratifiedX = ((index + rnd.nextFloat()) / denom).coerceIn(0.01f, 0.99f)
        val stratifiedY = if (initial) {
            ((index * 0.37f + rnd.nextFloat() * 0.35f) % 1f)
        } else if (kind == WeatherKind.SUMMER) {
            1.04f + rnd.nextFloat() * 0.08f
        } else {
            -0.06f - rnd.nextFloat() * 0.12f
        }
        return Particle(
            x = stratifiedX,
            y = stratifiedY,
            vx = (rnd.nextFloat() - 0.5f) * if (kind == WeatherKind.RAIN) 0.015f else 0.03f,
            vy = baseSpeed * (0.65f + 0.75f * depth),
            size = baseSize * (0.55f + 0.75f * depth),
            rotation = rnd.nextFloat() * 360f,
            spin = (rnd.nextFloat() - 0.5f) * (if (kind == WeatherKind.AUTUMN) 95f else 65f),
            depth = depth,
            phase = rnd.nextFloat() * 6.2831f,
            variant = index,
            layer = layer,
            circularDrift = kind == WeatherKind.AUTUMN && (index % 4 == 0)
        )
    }

    fun step(dtSec: Float, timeSec: Float) {
        elapsedSec = timeSec
        val wind = when (kind) {
            WeatherKind.SNOW -> sin(timeSec * 0.35f) * 0.022f
            WeatherKind.AUTUMN -> sin(timeSec * 0.4f) * 0.032f + 0.014f
            WeatherKind.SPRING -> sin(timeSec * 0.3f) * 0.02f + 0.008f
            WeatherKind.RAIN -> -0.055f
            WeatherKind.SUMMER -> sin(timeSec * 0.25f) * 0.008f
        }
        for (i in particles.indices) {
            val p = particles[i]
            val sway = when (kind) {
                WeatherKind.SNOW, WeatherKind.SPRING -> sin(timeSec * 1.1f + p.phase) * 0.024f
                WeatherKind.AUTUMN -> {
                    val pendulum = sin(timeSec * 1.0f + p.phase) * 0.045f
                    if (p.circularDrift) pendulum + cos(timeSec * 1.6f + p.phase) * 0.028f else pendulum
                }
                WeatherKind.RAIN -> 0f
                WeatherKind.SUMMER -> cos(timeSec * 0.5f + p.phase) * 0.01f
            }
            p.x += (p.vx + wind + sway) * dtSec
            p.y += p.vy * dtSec
            p.rotation += p.spin * dtSec

            val outOfBounds = if (kind == WeatherKind.SUMMER) p.y < -0.08f else p.y > 1.08f
            if (outOfBounds || p.x < -0.12f || p.x > 1.12f) {
                val fresh = spawn(initial = false, index = i)
                p.x = fresh.x; p.y = fresh.y; p.vx = fresh.vx; p.vy = fresh.vy
                p.size = fresh.size; p.rotation = fresh.rotation; p.spin = fresh.spin
                p.depth = fresh.depth; p.phase = fresh.phase; p.layer = fresh.layer
                p.circularDrift = fresh.circularDrift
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
    fun get(kind: WeatherKind): Path = leaf
}

fun weatherPalette(scheme: ColorScheme): Map<WeatherKind, List<Color>> = mapOf(
    WeatherKind.SNOW to listOf(scheme.onSurface.copy(alpha = 0.85f), scheme.surfaceVariant.copy(alpha = 0.78f)),
    WeatherKind.AUTUMN to listOf(scheme.tertiary.copy(alpha = 0.85f), scheme.secondary.copy(alpha = 0.80f), scheme.primary.copy(alpha = 0.78f)),
    WeatherKind.RAIN to listOf(scheme.primary.copy(alpha = 0.65f), scheme.secondary.copy(alpha = 0.55f)),
    WeatherKind.SPRING to listOf(scheme.primary.copy(alpha = 0.82f), scheme.tertiary.copy(alpha = 0.78f), scheme.secondaryContainer.copy(alpha = 0.85f)),
    WeatherKind.SUMMER to listOf(scheme.tertiaryContainer.copy(alpha = 0.78f), scheme.tertiary.copy(alpha = 0.72f))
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val paletteMap = remember(scheme) { weatherPalette(scheme) }
    val reusableBeamPath = remember { Path() }
    val baseCount = overrideParticleCount ?: ParticleBudget.displayCount(intensity, batterySaver, reduceMotion, tier)
    val count = (baseCount * budgetScale.coerceIn(0.3f, 1f)).toInt()
        .coerceAtLeast(if (kind != null && reduceMotion) 1 else 0)
    val field = remember(kind, count) { kind?.let { ParticleField(it, count) } }
    var frame by remember { mutableLongStateOf(0L) }
    val alpha by animateFloatAsState(
        targetValue = if (kind != null) 1f else 0f,
        animationSpec = tween(durationMillis = WeatherEffectController.FADE_MS.toInt()),
        label = "weatherFade"
    )

    LaunchedEffect(field, reduceMotion, lifecycleOwner) {
        if (field == null || reduceMotion) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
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
    }

    Canvas(modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }) {
        val redrawTick = frame
        if (field != null && redrawTick >= 0L) {
            drawWeather(field, paletteMap.getValue(field.kind), reusableBeamPath)
        }
    }
}

private fun layerAlpha(layer: Int): Float = when (layer) {
    0 -> 0.35f
    1 -> 0.65f
    else -> 0.90f
}

private fun DrawScope.drawWeather(
    field: ParticleField,
    palette: List<Color>,
    reusableBeamPath: Path
) {
    val w = size.width
    val h = size.height
    val total = field.particles.size.coerceAtLeast(1)

    when (field.kind) {
        WeatherKind.SNOW -> field.particles.forEach { p ->
            val kind = WeatherSpriteAtlas.classifySnowVariant(p.variant, total)
            val bmp = WeatherSpriteAtlas.snowBitmap(kind, p.variant)
            val px = p.x * w
            val py = p.y * h
            val basePx = (if (kind == SnowSpriteKind.DUST) p.size * 0.42f else p.size).dp.toPx()
            val alpha = layerAlpha(p.layer) * (if (kind == SnowSpriteKind.DUST) 0.7f else 1f)
            val tint = palette[p.variant % palette.size].copy(alpha = alpha)
            val dstSize = IntSize(basePx.toInt().coerceAtLeast(4), basePx.toInt().coerceAtLeast(4))
            val half = dstSize.width / 2
            rotate(degrees = if (kind == SnowSpriteKind.CRYSTAL) p.rotation else 0f, pivot = Offset(px, py)) {
                if (p.layer == 2) {
                    val haloSize = (dstSize.width * 1.25f).toInt().coerceAtLeast(6)
                    drawImage(
                        image = bmp,
                        dstOffset = IntOffset((px - haloSize / 2).toInt(), (py - haloSize / 2).toInt()),
                        dstSize = IntSize(haloSize, haloSize),
                        colorFilter = ColorFilter.tint(tint.copy(alpha = alpha * 0.25f), BlendMode.SrcIn)
                    )
                }
                drawImage(
                    image = bmp,
                    dstOffset = IntOffset(px.toInt() - half, py.toInt() - half),
                    dstSize = dstSize,
                    colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn)
                )
            }
        }
        WeatherKind.AUTUMN -> field.particles.forEach { p ->
            val bmp = WeatherSpriteAtlas.autumnLeaves[p.variant % WeatherSpriteAtlas.AUTUMN_LEAF_VARIANTS]
            val px = p.x * w
            val py = p.y * h
            val sizePx = p.size.dp.toPx()
            val tumble = cos(field.elapsedSec * 1.7f + p.phase)
            val scaleX = abs(tumble).coerceAtLeast(0.28f) * (if (tumble < 0f) -1f else 1f)
            val tint = palette[p.variant % palette.size].copy(alpha = layerAlpha(p.layer))
            val dst = sizePx.toInt().coerceAtLeast(8)
            translate(left = px, top = py) {
                rotate(degrees = p.rotation, pivot = Offset.Zero) {
                    scale(scaleX = scaleX, scaleY = 1f, pivot = Offset.Zero) {
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset(-dst / 2, -dst / 2),
                            dstSize = IntSize(dst, dst),
                            colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn)
                        )
                    }
                }
            }
        }
        WeatherKind.SPRING -> field.particles.forEach { p ->
            val bmp = WeatherSpriteAtlas.springBlossom
            val px = p.x * w
            val py = p.y * h
            val sizePx = p.size.dp.toPx()
            val flip = cos(field.elapsedSec * 1.4f + p.phase)
            val scaleY = abs(flip).coerceAtLeast(0.32f)
            val tint = palette[p.variant % palette.size].copy(alpha = layerAlpha(p.layer))
            val dst = sizePx.toInt().coerceAtLeast(8)
            translate(left = px, top = py) {
                rotate(degrees = p.rotation, pivot = Offset.Zero) {
                    scale(scaleX = 1f, scaleY = scaleY, pivot = Offset.Zero) {
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset(-dst / 2, -dst / 2),
                            dstSize = IntSize(dst, dst),
                            colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn)
                        )
                    }
                }
            }
        }
        WeatherKind.RAIN -> field.particles.forEach { p ->
            val start = Offset(p.x * w, p.y * h)
            val len = (14f + 22f * p.depth).dp.toPx()
            val dx = -len * 0.14f
            val alpha = layerAlpha(p.layer) * 0.72f
            drawLine(
                color = palette[p.variant % palette.size].copy(alpha = alpha),
                start = start,
                end = Offset(start.x + dx, start.y + len),
                strokeWidth = (0.8f + p.layer * 0.45f).dp.toPx(),
                cap = StrokeCap.Round
            )
            if (p.variant % 5 == 0 && p.y > 0.84f) {
                val t = ((p.y - 0.84f) / 0.22f).coerceIn(0f, 1f)
                val rx = (4f + 16f * t).dp.toPx()
                val ry = rx * 0.34f
                drawOval(
                    color = palette[0].copy(alpha = (1f - t) * 0.32f),
                    topLeft = Offset(start.x - rx, h - 10.dp.toPx() - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
        WeatherKind.SUMMER -> {
            val breath = 0.72f + 0.28f * sin(field.elapsedSec * 0.55f)
            val beamColor = palette[0]
            for (b in 0 until 3) {
                val x0 = w * (0.04f + b * 0.22f)
                reusableBeamPath.reset()
                reusableBeamPath.moveTo(x0, 0f)
                reusableBeamPath.lineTo(x0 + w * 0.16f, 0f)
                reusableBeamPath.lineTo(x0 + w * 0.52f, h * 0.78f)
                reusableBeamPath.lineTo(x0 + w * 0.28f, h * 0.78f)
                reusableBeamPath.close()
                drawPath(
                    path = reusableBeamPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            beamColor.copy(alpha = (0.14f + b * 0.03f) * breath),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h * 0.78f
                    )
                )
            }
            field.particles.forEach { p ->
                val bmp = WeatherSpriteAtlas.summerMote
                val px = p.x * w
                val py = p.y * h
                val dst = (p.size * 0.9f).dp.toPx().toInt().coerceAtLeast(8)
                val pulse = 0.55f + 0.45f * sin(field.elapsedSec * 1.1f + p.phase)
                val tint = palette[p.variant % palette.size].copy(alpha = layerAlpha(p.layer) * 0.45f * pulse)
                drawImage(
                    image = bmp,
                    dstOffset = IntOffset(px.toInt() - dst / 2, py.toInt() - dst / 2),
                    dstSize = IntSize(dst, dst),
                    colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn)
                )
            }
        }
    }
}
