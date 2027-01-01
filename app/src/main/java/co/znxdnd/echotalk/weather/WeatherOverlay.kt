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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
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
    var circularDrift: Boolean = false,
    var swayFreq: Float = 1.0f,
    var swayAmp: Float = 0.02f,
    var tumblePhase: Float = 0f,
    var tumbleSpeed: Float = 1.2f,
    var glintPhase: Float = 0f,
    var windSensitivity: Float = 1.0f,
    var detailedVariant: Int = 0,
    var isHeroFlake: Boolean = false
)

/** Transient sparkle pop rendered when Aiden or Ruby catches a falling flake/leaf/petal. */
data class CatchSparkleBurst(
    val id: Long,
    val normalizedX: Float,
    val normalizedY: Float,
    var ageSec: Float = 0f,
    val durationSec: Float = 0.55f,
    val seed: Int = 0
)

class ParticleField(val kind: WeatherKind, count: Int, seed: Long = 42L) {
    private val rnd = Random(seed)
    private val safeCount = count.coerceAtLeast(0)
    val particles: MutableList<Particle> = MutableList(safeCount) { idx -> spawn(initial = true, index = idx) }
    var elapsedSec: Float = 0f
        private set

    // Sorted draw order cache (0 = far, 1 = mid, 2 = near) — zero per-frame allocations
    internal val drawOrderIndices: IntArray = buildDrawOrder()

    private fun buildDrawOrder(): IntArray {
        val far = ArrayList<Int>()
        val mid = ArrayList<Int>()
        val near = ArrayList<Int>()
        for (i in particles.indices) {
            when (particles[i].layer) {
                0 -> far.add(i)
                1 -> mid.add(i)
                else -> near.add(i)
            }
        }
        val out = IntArray(particles.size)
        var cursor = 0
        for (idx in far) out[cursor++] = idx
        for (idx in mid) out[cursor++] = idx
        for (idx in near) out[cursor++] = idx
        return out
    }

    private fun spawn(initial: Boolean, index: Int): Particle {
        val layer = index % 3 // 0 = far, 1 = mid, 2 = near
        val depth = when (layer) {
            0 -> 0.14f + rnd.nextFloat() * 0.22f
            1 -> 0.44f + rnd.nextFloat() * 0.24f
            else -> 0.78f + rnd.nextFloat() * 0.22f
        }
        val isHero = kind == WeatherKind.SNOW && layer == 2 && ((index / 3) % 3 == 0)
        val size = when (kind) {
            WeatherKind.SNOW -> {
                // Non-uniform power-law sizing: many delicate tiny flakes, rare dramatic hero ❄️ crystals
                val spread = rnd.nextFloat().pow(1.65f)
                when {
                    isHero -> 19f + rnd.nextFloat() * 7f
                    layer == 0 -> 5.5f + spread * 4.5f
                    layer == 1 -> 9.5f + spread * 6.5f
                    else -> 13.5f + spread * 7.5f
                }
            }
            WeatherKind.AUTUMN -> 22f * (0.55f + 0.75f * depth)
            WeatherKind.RAIN -> 1.2f * (0.55f + 0.75f * depth)
            WeatherKind.SPRING -> 18f * (0.55f + 0.75f * depth)
            WeatherKind.SUMMER -> 14f * (0.55f + 0.75f * depth)
        }
        val baseSpeed = when (kind) {
            WeatherKind.SNOW -> if (isHero) 0.068f else 0.044f + rnd.nextFloat() * 0.022f
            WeatherKind.AUTUMN -> 0.085f
            WeatherKind.RAIN -> 0.92f
            WeatherKind.SPRING -> 0.072f
            WeatherKind.SUMMER -> -0.025f // upward drifting dust motes
        }
        val denom = safeCount.coerceAtLeast(1).toFloat()
        val stratifiedX = ((index + rnd.nextFloat()) / denom).coerceIn(0.01f, 0.99f)
        val stratifiedY = if (initial) {
            ((index * 0.37f + rnd.nextFloat() * 0.35f) % 1f)
        } else if (kind == WeatherKind.SUMMER) {
            1.04f + rnd.nextFloat() * 0.08f
        } else {
            -0.06f - rnd.nextFloat() * 0.14f
        }
        val windSens = when (kind) {
            WeatherKind.SNOW -> when (layer) {
                0 -> 0.42f + rnd.nextFloat() * 0.18f
                1 -> 0.85f + rnd.nextFloat() * 0.25f
                else -> 1.18f + rnd.nextFloat() * 0.42f
            }
            else -> 0.6f + 0.6f * depth
        }
        return Particle(
            x = stratifiedX,
            y = stratifiedY,
            vx = (rnd.nextFloat() - 0.5f) * if (kind == WeatherKind.RAIN) 0.015f else 0.026f,
            vy = baseSpeed * (0.58f + 0.82f * depth),
            size = size,
            rotation = rnd.nextFloat() * 360f,
            spin = (rnd.nextFloat() - 0.5f) * when (kind) {
                WeatherKind.AUTUMN -> 95f
                WeatherKind.SNOW -> if (isHero) 34f else 54f
                else -> 65f
            },
            depth = depth,
            phase = rnd.nextFloat() * 6.2831f,
            variant = index,
            layer = layer,
            circularDrift = kind == WeatherKind.AUTUMN && (index % 4 == 0),
            swayFreq = 0.65f + rnd.nextFloat() * 1.15f,
            swayAmp = if (kind == WeatherKind.SNOW) {
                (0.012f + rnd.nextFloat() * 0.028f) * (0.55f + 0.55f * depth)
            } else {
                0.022f
            },
            tumblePhase = rnd.nextFloat() * 6.2831f,
            tumbleSpeed = 0.65f + rnd.nextFloat() * 1.35f,
            glintPhase = rnd.nextFloat() * 6.2831f,
            windSensitivity = windSens,
            detailedVariant = (index * 7 + rnd.nextInt(16)) % WeatherSpriteAtlas.DETAILED_SNOW_CRYSTAL_VARIANTS,
            isHeroFlake = isHero
        )
    }

    fun step(dtSec: Float, timeSec: Float) {
        elapsedSec = timeSec
        // Natural layered breeze: slow base gust + secondary eddy ripple (never robotic curtain sync)
        val gust = when (kind) {
            WeatherKind.SNOW -> sin(timeSec * 0.28f) * 0.020f + sin(timeSec * 0.73f + 1.4f) * 0.010f
            WeatherKind.AUTUMN -> sin(timeSec * 0.4f) * 0.032f + 0.014f
            WeatherKind.SPRING -> sin(timeSec * 0.3f) * 0.02f + 0.008f
            WeatherKind.RAIN -> -0.055f
            WeatherKind.SUMMER -> sin(timeSec * 0.25f) * 0.008f
        }
        for (i in particles.indices) {
            val p = particles[i]
            val sway = when (kind) {
                WeatherKind.SNOW -> {
                    val primary = sin(timeSec * p.swayFreq + p.phase) * p.swayAmp
                    val flutter = cos(timeSec * (p.swayFreq * 1.9f) + p.tumblePhase) * (p.swayAmp * 0.32f)
                    primary + flutter
                }
                WeatherKind.SPRING -> sin(timeSec * p.swayFreq + p.phase) * 0.024f
                WeatherKind.AUTUMN -> {
                    val pendulum = sin(timeSec * 1.0f + p.phase) * 0.045f
                    if (p.circularDrift) pendulum + cos(timeSec * 1.6f + p.phase) * 0.028f else pendulum
                }
                WeatherKind.RAIN -> 0f
                WeatherKind.SUMMER -> cos(timeSec * 0.5f + p.phase) * 0.01f
            }
            // Flakes briefly slow/float upward a tiny fraction when air currents catch their wide faces
            val verticalFloat = if (kind == WeatherKind.SNOW) {
                1f - 0.16f * sin(timeSec * p.tumbleSpeed + p.tumblePhase)
            } else {
                1f
            }
            p.x += (p.vx + gust * p.windSensitivity + sway) * dtSec
            p.y += p.vy * verticalFloat * dtSec
            p.rotation += p.spin * dtSec

            val outOfBounds = if (kind == WeatherKind.SUMMER) p.y < -0.08f else p.y > 1.08f
            if (outOfBounds || p.x < -0.12f || p.x > 1.12f) {
                val fresh = spawn(initial = false, index = i)
                p.x = fresh.x; p.y = fresh.y; p.vx = fresh.vx; p.vy = fresh.vy
                p.size = fresh.size; p.rotation = fresh.rotation; p.spin = fresh.spin
                p.depth = fresh.depth; p.phase = fresh.phase; p.layer = fresh.layer
                p.circularDrift = fresh.circularDrift
                p.swayFreq = fresh.swayFreq; p.swayAmp = fresh.swayAmp
                p.tumblePhase = fresh.tumblePhase; p.tumbleSpeed = fresh.tumbleSpeed
                p.glintPhase = fresh.glintPhase; p.windSensitivity = fresh.windSensitivity
                p.detailedVariant = fresh.detailedVariant; p.isHeroFlake = fresh.isHeroFlake
            }
        }
    }

    /**
     * Picks a visible foreground or mid-ground particle position in normalized [0..1] coords
     * so Aiden and Ruby can chase and catch actual falling flakes on screen!
     */
    fun pickChaseTargetNormalized(): Offset? {
        if (particles.isEmpty()) return null
        val preferred = particles.filter { p ->
            p.layer >= 1 && p.x in 0.12f..0.88f && p.y in 0.14f..0.72f
        }
        val pool = if (preferred.isNotEmpty()) preferred else particles
        val target = pool.maxByOrNull { (if (it.isHeroFlake) 10f else 0f) + it.depth } ?: return null
        return Offset(target.x.coerceIn(0.08f, 0.92f), target.y.coerceIn(0.12f, 0.78f))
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

fun weatherPalette(scheme: ColorScheme): Map<WeatherKind, List<Color>> {
    val isDarkSurface = scheme.surface.luminance() < 0.5f
    val snowColors = if (isDarkSurface) {
        listOf(
            Color(0xFFFFFFFF).copy(alpha = 0.94f),
            Color(0xFFDCEEFF).copy(alpha = 0.88f),
            Color(0xFFEAF5FF).copy(alpha = 0.92f)
        )
    } else {
        // On light backgrounds, keep bright crisp frost-white flakes paired with an icy-blue backing shadow
        listOf(
            Color(0xFFFFFFFF).copy(alpha = 0.93f),
            Color(0xFFF0F7FF).copy(alpha = 0.90f),
            Color(0xFF9AC5EB).copy(alpha = 0.82f)
        )
    }
    return mapOf(
        WeatherKind.SNOW to snowColors,
        WeatherKind.AUTUMN to listOf(scheme.tertiary.copy(alpha = 0.88f), scheme.secondary.copy(alpha = 0.82f), scheme.primary.copy(alpha = 0.78f)),
        WeatherKind.RAIN to listOf(scheme.primary.copy(alpha = 0.68f), scheme.secondary.copy(alpha = 0.58f)),
        WeatherKind.SPRING to listOf(scheme.primary.copy(alpha = 0.85f), scheme.tertiary.copy(alpha = 0.80f), scheme.secondaryContainer.copy(alpha = 0.88f)),
        WeatherKind.SUMMER to listOf(scheme.tertiaryContainer.copy(alpha = 0.82f), scheme.tertiary.copy(alpha = 0.74f))
    )
}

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
    catchBurstEvent: Pair<Long, Offset>? = null,
    rainVariant: RainVariant = RainVariant.CAR_WINDSHIELD,
    rainSessionId: Long = 0L,
    puddleOnlyAftermath: Boolean = false,
    uiObstaclesNormalized: List<Rect> = emptyList(),
    bottomBarRectNormalized: Rect? = null,
    puddleSplashEvents: List<Pair<Long, Float>> = emptyList(),
    surfaceSnapshotProvider: (() -> RainUiSurfaceSnapshot)? = null,
    puddleSplashYNormalized: Float? = null,
    secondaryPuddleRectNormalized: Rect? = null,
    onFrameDtMs: ((Float) -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val isDarkSurface = scheme.surface.luminance() < 0.5f
    val lifecycleOwner = LocalLifecycleOwner.current
    val paletteMap = remember(scheme) { weatherPalette(scheme) }
    val reusableBeamPath = remember { Path() }
    val baseCount = overrideParticleCount ?: ParticleBudget.displayCount(intensity, batterySaver, reduceMotion, tier)
    val count = (baseCount * budgetScale.coerceIn(0.3f, 1f)).toInt()
        .coerceAtLeast(if (kind != null && reduceMotion) 1 else 0)
    val field = remember(kind, count) {
        if (kind == null || kind == WeatherKind.RAIN) null else ParticleField(kind, count)
    }
    val rainSim = remember(kind == WeatherKind.RAIN, rainSessionId, rainVariant, count, reduceMotion) {
        if (kind == WeatherKind.RAIN) {
            RainPhysicsSimulation(
                variant = rainVariant,
                count = count,
                seed = rainSessionId * 97L + 108L
            ).also { sim ->
                if (reduceMotion) {
                    sim.puddleLevel = 0.55f
                }
            }
        } else {
            null
        }
    }

    val latestObstacles by rememberUpdatedState(uiObstaclesNormalized)
    val latestBottomBar by rememberUpdatedState(bottomBarRectNormalized)
    val latestAftermath by rememberUpdatedState(puddleOnlyAftermath)
    val latestSplashes by rememberUpdatedState(puddleSplashEvents)
    val latestSnapshotProvider by rememberUpdatedState(surfaceSnapshotProvider)
    val latestSplashYOverride by rememberUpdatedState(puddleSplashYNormalized)
    val latestSecondaryPuddle by rememberUpdatedState(secondaryPuddleRectNormalized)
    var polledSnapshot by remember(rainSessionId) { mutableStateOf<RainUiSurfaceSnapshot?>(null) }

    val catchBursts = remember { mutableStateListOf<CatchSparkleBurst>() }
    var lastBurstId by remember { mutableLongStateOf(0L) }
    var frame by remember { mutableLongStateOf(0L) }
    val alpha by animateFloatAsState(
        targetValue = if (kind != null) 1f else 0f,
        animationSpec = tween(durationMillis = WeatherEffectController.FADE_MS.toInt()),
        label = "weatherFade"
    )

    LaunchedEffect(catchBurstEvent) {
        val evt = catchBurstEvent ?: return@LaunchedEffect
        if (evt.first != lastBurstId && !reduceMotion) {
            lastBurstId = evt.first
            if (catchBursts.size > 6) catchBursts.removeAt(0)
            catchBursts.add(
                CatchSparkleBurst(
                    id = evt.first,
                    normalizedX = evt.second.x.coerceIn(0.06f, 0.94f),
                    normalizedY = evt.second.y.coerceIn(0.08f, 0.92f),
                    seed = (evt.first and 0x7FFF).toInt()
                )
            )
        }
    }

    LaunchedEffect(field, rainSim, reduceMotion, lifecycleOwner) {
        if ((field == null && rainSim == null) || reduceMotion) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = 0L
            var time = 0f
            var localTick = 0
            while (isActive) {
                withFrameNanos { now ->
                    val rawDtSec = if (last == 0L) 0f else ((now - last) / 1_000_000_000f)
                    val dt = rawDtSec.coerceAtMost(0.05f)
                    last = now
                    time += dt
                    if (rainSim != null && (localTick % 8 == 0)) {
                        latestSnapshotProvider?.invoke()?.let { polledSnapshot = it }
                    }
                    localTick++
                    field?.step(dt, time)
                    val effectiveObstacles = polledSnapshot?.obstacles ?: latestObstacles
                    val effectiveBottomBar = polledSnapshot?.bottomBarRect ?: latestBottomBar
                    rainSim?.step(
                        dtSec = dt,
                        obstacles = effectiveObstacles,
                        bottomBarRect = effectiveBottomBar,
                        puddleOnlyAftermath = latestAftermath,
                        incomingSplashes = latestSplashes,
                        puddleSplashYOverride = latestSplashYOverride
                    )
                    if (catchBursts.isNotEmpty()) {
                        var idx = catchBursts.lastIndex
                        while (idx >= 0) {
                            val b = catchBursts[idx]
                            val nextAge = b.ageSec + dt
                            if (nextAge >= b.durationSec) {
                                catchBursts.removeAt(idx)
                            } else {
                                catchBursts[idx] = b.copy(ageSec = nextAge)
                            }
                            idx--
                        }
                    }
                    frame++
                    if (rawDtSec > 0f) onFrameDtMs?.invoke(rawDtSec * 1000f)
                }
            }
        }
    }

    Canvas(modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }) {
        val redrawTick = frame
        if (redrawTick >= 0L) {
            if (rainSim != null) {
                rainSim.render(
                    drawScope = this,
                    palette = paletteMap.getValue(WeatherKind.RAIN),
                    isDarkSurface = isDarkSurface,
                    bottomBarRect = polledSnapshot?.bottomBarRect ?: latestBottomBar,
                    reusablePath = reusableBeamPath,
                    puddleOnlyAftermath = latestAftermath,
                    secondaryPuddleRect = latestSecondaryPuddle
                )
            } else if (field != null) {
                drawWeather(
                    field = field,
                    palette = paletteMap.getValue(field.kind),
                    isDarkSurface = isDarkSurface,
                    reusableBeamPath = reusableBeamPath,
                    catchBursts = catchBursts
                )
            }
        }
    }
}

private fun layerAlpha(layer: Int): Float = when (layer) {
    0 -> 0.40f
    1 -> 0.70f
    else -> 0.95f
}

private fun edgeFadeAlpha(yNorm: Float): Float {
    val topFade = ((yNorm + 0.04f) / 0.14f).coerceIn(0f, 1f)
    val bottomFade = ((1.06f - yNorm) / 0.16f).coerceIn(0f, 1f)
    return topFade * bottomFade
}

private fun DrawScope.drawWeather(
    field: ParticleField,
    palette: List<Color>,
    isDarkSurface: Boolean,
    reusableBeamPath: Path,
    catchBursts: List<CatchSparkleBurst>
) {
    val w = size.width
    val h = size.height
    val timeSec = field.elapsedSec
    val ordered = field.drawOrderIndices

    when (field.kind) {
        WeatherKind.SNOW -> {
            // Subtle icy atmospheric bottom sheen to ground the snowfall in the chat window
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(if (isDarkSurface) 0x16DCEEFF else 0x1F8CBCE6)
                    ),
                    startY = h * 0.86f,
                    endY = h
                ),
                topLeft = Offset(0f, h * 0.86f),
                size = Size(w, h * 0.14f)
            )

            // Draw strictly back-to-front (far -> mid -> near) with smooth sub-pixel floating-point transforms
            for (idx in ordered) {
                val p = field.particles[idx]
                val snowKind = WeatherSpriteAtlas.classifyRealisticSnowKind(p.variant)
                val useSoftFar = p.layer == 0 && snowKind == SnowSpriteKind.CRYSTAL
                val bmp = WeatherSpriteAtlas.detailedSnowBitmap(
                    kind = snowKind,
                    variantIndex = if (snowKind == SnowSpriteKind.CRYSTAL) p.detailedVariant else p.variant,
                    softened = useSoftFar
                )
                val px = p.x * w
                val py = p.y * h
                val baseDp = if (snowKind == SnowSpriteKind.DUST) (p.size * 0.42f).coerceAtLeast(3.5f) else p.size
                val sizePx = baseDp.dp.toPx().coerceAtLeast(4f)
                val edgeFade = edgeFadeAlpha(p.y)

                // Subtle icy glint when a rotating crystal briefly catches the light face-on
                val glintWave = sin(timeSec * (p.tumbleSpeed * 1.4f) + p.glintPhase)
                val glintBoost = if (snowKind == SnowSpriteKind.CRYSTAL && glintWave > 0.86f) {
                    (glintWave - 0.86f) / 0.14f * 0.22f
                } else 0f
                val effectiveAlpha = (layerAlpha(p.layer) *
                    (if (snowKind == SnowSpriteKind.DUST) 0.72f else 1f) *
                    edgeFade + glintBoost).coerceIn(0f, 1f)
                if (effectiveAlpha <= 0.01f) continue

                val tintBase = palette[p.variant % palette.size]
                val tint = tintBase.copy(alpha = effectiveAlpha)

                // Gentle 3D tumble squash so flakes turn in air currents instead of spinning flat
                val tumbleCos = cos(timeSec * p.tumbleSpeed + p.tumblePhase)
                val scaleX = if (snowKind == SnowSpriteKind.CRYSTAL) {
                    (0.58f + 0.42f * abs(tumbleCos)) * (if (p.isHeroFlake) 1.0f else 0.96f)
                } else 1f
                val scaleY = if (snowKind == SnowSpriteKind.CRYSTAL) {
                    0.82f + 0.18f * abs(sin(timeSec * (p.tumbleSpeed * 0.8f) + p.tumblePhase))
                } else 1f

                val drawDim = sizePx.toInt().coerceAtLeast(4)
                val half = drawDim / 2

                withTransform({
                    translate(left = px, top = py)
                    if (snowKind == SnowSpriteKind.CRYSTAL) {
                        rotate(degrees = p.rotation, pivot = Offset.Zero)
                        scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero)
                    }
                }) {
                    // On light themes, draw a very faint cool slate-blue rim slightly below so bright white flakes pop cleanly
                    if (!isDarkSurface && p.layer >= 1 && snowKind == SnowSpriteKind.CRYSTAL) {
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset(-half, -half + 1),
                            dstSize = IntSize(drawDim, drawDim),
                            colorFilter = ColorFilter.tint(Color(0xFF5D90BF).copy(alpha = effectiveAlpha * 0.36f), BlendMode.SrcIn)
                        )
                    }
                    // Soft frost aura on foreground hero ❄️ crystals
                    if (p.layer == 2 && snowKind == SnowSpriteKind.CRYSTAL) {
                        val haloDim = (drawDim * (if (p.isHeroFlake) 1.42f else 1.24f)).toInt().coerceAtLeast(6)
                        val haloHalf = haloDim / 2
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset(-haloHalf, -haloHalf),
                            dstSize = IntSize(haloDim, haloDim),
                            colorFilter = ColorFilter.tint(
                                (if (isDarkSurface) Color(0xFFD6ECFF) else Color(0xFF9AC5EB))
                                    .copy(alpha = effectiveAlpha * (if (p.isHeroFlake) 0.36f else 0.24f)),
                                BlendMode.SrcIn
                            )
                        )
                    }
                    drawImage(
                        image = bmp,
                        dstOffset = IntOffset(-half, -half),
                        dstSize = IntSize(drawDim, drawDim),
                        colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn)
                    )
                }
            }
        }

        WeatherKind.AUTUMN -> {
            for (idx in ordered) {
                val p = field.particles[idx]
                val bmp = WeatherSpriteAtlas.autumnLeaves[p.variant % WeatherSpriteAtlas.AUTUMN_LEAF_VARIANTS]
                val px = p.x * w
                val py = p.y * h
                val sizePx = p.size.dp.toPx()
                val tumble = cos(timeSec * 1.7f + p.phase)
                val scaleX = abs(tumble).coerceAtLeast(0.28f) * (if (tumble < 0f) -1f else 1f)
                val tint = palette[p.variant % palette.size].copy(alpha = (layerAlpha(p.layer) * edgeFadeAlpha(p.y)).coerceIn(0f, 1f))
                val dst = sizePx.toInt().coerceAtLeast(8)
                withTransform({
                    translate(left = px, top = py)
                    rotate(degrees = p.rotation, pivot = Offset.Zero)
                    scale(scaleX = scaleX, scaleY = 1f, pivot = Offset.Zero)
                }) {
                    drawImage(
                        image = bmp,
                        dstOffset = IntOffset(-dst / 2, -dst / 2),
                        dstSize = IntSize(dst, dst),
                        colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn)
                    )
                }
            }
        }

        WeatherKind.SPRING -> {
            for (idx in ordered) {
                val p = field.particles[idx]
                val bmp = WeatherSpriteAtlas.springBlossom
                val px = p.x * w
                val py = p.y * h
                val sizePx = p.size.dp.toPx()
                val flip = cos(timeSec * 1.4f + p.phase)
                val scaleY = abs(flip).coerceAtLeast(0.32f)
                val tint = palette[p.variant % palette.size].copy(alpha = (layerAlpha(p.layer) * edgeFadeAlpha(p.y)).coerceIn(0f, 1f))
                val dst = sizePx.toInt().coerceAtLeast(8)
                withTransform({
                    translate(left = px, top = py)
                    rotate(degrees = p.rotation, pivot = Offset.Zero)
                    scale(scaleX = 1f, scaleY = scaleY, pivot = Offset.Zero)
                }) {
                    drawImage(
                        image = bmp,
                        dstOffset = IntOffset(-dst / 2, -dst / 2),
                        dstSize = IntSize(dst, dst),
                        colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn)
                    )
                }
            }
        }

        WeatherKind.RAIN -> {
            for (idx in ordered) {
                val p = field.particles[idx]
                val start = Offset(p.x * w, p.y * h)
                val len = (14f + 22f * p.depth).dp.toPx()
                val dx = -len * 0.14f
                val a = (layerAlpha(p.layer) * 0.72f * edgeFadeAlpha(p.y)).coerceIn(0f, 1f)
                drawLine(
                    color = palette[p.variant % palette.size].copy(alpha = a),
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
        }

        WeatherKind.SUMMER -> {
            val breath = 0.72f + 0.28f * sin(timeSec * 0.55f)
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
            for (idx in ordered) {
                val p = field.particles[idx]
                val bmp = WeatherSpriteAtlas.summerMote
                val px = p.x * w
                val py = p.y * h
                val dst = (p.size * 0.9f).dp.toPx().toInt().coerceAtLeast(8)
                val pulse = 0.55f + 0.45f * sin(timeSec * 1.1f + p.phase)
                val tint = palette[p.variant % palette.size].copy(
                    alpha = (layerAlpha(p.layer) * 0.45f * pulse * edgeFadeAlpha(p.y)).coerceIn(0f, 1f)
                )
                withTransform({ translate(left = px, top = py) }) {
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

    // Playful sparkling catch-pop burst whenever Aiden or Ruby catches a falling flake!
    if (catchBursts.isNotEmpty()) {
        val sparkColor = when (field.kind) {
            WeatherKind.SNOW -> if (isDarkSurface) Color(0xFFFFFFFF) else Color(0xFF70B2EB)
            else -> palette.first()
        }
        val sparkBmp = WeatherSpriteAtlas.snowDust
        for (burst in catchBursts) {
            val t = (burst.ageSec / burst.durationSec).coerceIn(0f, 1f)
            val easeOut = 1f - (1f - t) * (1f - t)
            val fade = (1f - t).coerceIn(0f, 1f)
            val cx = burst.normalizedX * w
            val cy = burst.normalizedY * h
            val ringRadius = (10f + 26f * easeOut).dp.toPx()

            drawCircle(
                color = sparkColor.copy(alpha = fade * 0.45f),
                radius = ringRadius,
                center = Offset(cx, cy),
                style = Stroke(width = (2.2f * (1f - t * 0.6f)).dp.toPx())
            )
            val sparkSize = (6f + 4f * (1f - t)).dp.toPx().toInt().coerceAtLeast(4)
            val sparkHalf = sparkSize / 2
            for (k in 0 until 6) {
                val angle = (k * (PI / 3.0)) + (burst.seed * 0.45)
                val dist = ringRadius * (0.92f + 0.16f * sin(k * 1.9 + burst.seed))
                val sx = cx + (cos(angle) * dist).toFloat()
                val sy = cy + (sin(angle) * dist).toFloat()
                withTransform({ translate(left = sx, top = sy) }) {
                    drawImage(
                        image = sparkBmp,
                        dstOffset = IntOffset(-sparkHalf, -sparkHalf),
                        dstSize = IntSize(sparkSize, sparkSize),
                        colorFilter = ColorFilter.tint(sparkColor.copy(alpha = fade * 0.92f), BlendMode.SrcIn)
                    )
                }
            }
        }
    }
}
