package co.znxdnd.echotalk.weather

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Three distinct rain personalities cycled or matched across triggers so repeat rain emojis
 * always feel fresh instead of repeating the same static loop.
 */
enum class RainVariant(
    val displayLabel: String,
    val baseWindAngle: Float,
    val rainRateScale: Float,
    val glassBeadDensity: Float,
    val hasSoftSkyGlow: Boolean,
    val isSunshower: Boolean
) {
    CAR_WINDSHIELD(
        displayLabel = "Car Windshield Shower",
        baseWindAngle = 0.21f,
        rainRateScale = 1.0f,
        glassBeadDensity = 1.0f,
        hasSoftSkyGlow = false,
        isSunshower = false
    ),
    SUNSHOWER_MIST(
        displayLabel = "Sunshower Mist",
        baseWindAngle = 0.11f,
        rainRateScale = 0.78f,
        glassBeadDensity = 1.25f,
        hasSoftSkyGlow = false,
        isSunshower = true
    ),
    TWILIGHT_CLOUDBURST(
        displayLabel = "Twilight Cloudburst",
        baseWindAngle = 0.27f,
        rainRateScale = 1.25f,
        glassBeadDensity = 1.15f,
        hasSoftSkyGlow = true,
        isSunshower = false
    );

    companion object {
        /**
         * Resolves a distinct variant per trigger count while honoring explicit weather emoji nuances
         * on first trigger (e.g. 🌦️ favors Sunshower, ⛈️ favors Cloudburst, 🌧️/💧 favors Windshield).
         */
        fun pickForTrigger(messageText: String, triggerCount: Int): RainVariant {
            val cleaned = messageText.replace("\uFE0F", "")
            val baseOffset = when {
                "\uD83C\uDF26" in cleaned -> SUNSHOWER_MIST.ordinal // 🌦️
                "\u26C8" in cleaned -> TWILIGHT_CLOUDBURST.ordinal   // ⛈️
                else -> CAR_WINDSHIELD.ordinal                       // 🌧️ or 💧
            }
            val safeCount = triggerCount.coerceAtLeast(0)
            return entries[(baseOffset + safeCount) % entries.size]
        }
    }
}

internal data class RainCloudPuff(
    var x: Float,
    val y: Float,
    val rx: Float,
    val ry: Float,
    val speed: Float,
    val alphaScale: Float,
    val phase: Float
)

internal data class RainStreak(
    var x: Float,
    var y: Float,
    var prevY: Float,
    var vx: Float,
    var vy: Float,
    val mass: Float,
    val layer: Int,
    val lengthNorm: Float,
    var active: Boolean = true
)

internal data class TrailSample(val x: Float, val y: Float, val ageSec: Float)

internal data class GlassDroplet(
    var x: Float,
    var y: Float,
    var mass: Float,
    var vy: Float,
    var vxWobble: Float,
    val wobbleFreq: Float,
    val wobblePhase: Float,
    var sliding: Boolean,
    var stallCooldownSec: Float,
    var stallActiveSec: Float,
    var ageSec: Float,
    var active: Boolean = true,
    val trail: MutableList<TrailSample> = ArrayList(12)
)

internal data class SplashMicroDrop(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var ageSec: Float,
    val maxAgeSec: Float,
    val radiusDp: Float
)

internal data class SurfaceImpactRipple(
    val x: Float,
    val y: Float,
    var ageSec: Float,
    val maxAgeSec: Float,
    val maxRadiusDp: Float,
    val strength: Float = 1f
)

/**
 * Stateful, non-looping physical simulation for live rain:
 * - Multi-phase storm arc (cloud roll-in -> peak shower -> tapering dry-out -> lingering puddle)
 * - Gravity + wind drag + UI message bubble collisions & rounded-edge deflection
 * - Car-windshield / mirror glass condensation beads that gain mass, break static friction,
 *   coalesce with smaller beads, and race downward leaving wet trails
 * - Collected bottom-bar rainwater puddle with wave impulses & companion stomp splashes
 */
class RainPhysicsSimulation(
    val variant: RainVariant,
    count: Int,
    seed: Long = 108L
) {
    private val rnd = Random(seed)

    var elapsedSec: Float = 0f
        private set
    var puddleLevel: Float = 0f
        internal set
    var cloudPresence: Float = 0f
        private set
    var stormGlow: Float = 0f
        private set

    private var waveEnergy: Float = 0f
    private var waveOriginX: Float = 0.5f

    internal val clouds: List<RainCloudPuff> = List(7) { idx ->
        RainCloudPuff(
            x = (idx / 6f) * 1.16f - 0.08f,
            y = 0.015f + (idx % 3) * 0.018f,
            rx = 0.14f + rnd.nextFloat() * 0.10f,
            ry = 0.036f + rnd.nextFloat() * 0.022f,
            speed = (0.010f + rnd.nextFloat() * 0.012f) * if (variant.baseWindAngle > 0.15f) 1f else 0.7f,
            alphaScale = 0.65f + rnd.nextFloat() * 0.35f,
            phase = rnd.nextFloat() * 6.283f
        )
    }

    private val streakBudget = (count * variant.rainRateScale).toInt().coerceIn(14, 150)
    internal val streaks: MutableList<RainStreak> = MutableList(streakBudget) { idx ->
        spawnStreak(index = idx, initialStagger = true)
    }

    private val maxGlassDroplets = (22 * variant.glassBeadDensity).toInt().coerceIn(10, 42)
    internal val glassDroplets: MutableList<GlassDroplet> = MutableList(maxGlassDroplets / 2) {
        spawnGlassDroplet(staggered = true)
    }
    private var glassSpawnAccumSec = 0f

    internal val splashDrops: MutableList<SplashMicroDrop> = ArrayList(48)
    internal val surfaceRipples: MutableList<SurfaceImpactRipple> = ArrayList(32)
    private val seenSplashIds = HashSet<Long>()

    private fun spawnStreak(index: Int, initialStagger: Boolean): RainStreak {
        val layer = index % 3
        val mass = when (layer) {
            0 -> 0.45f + rnd.nextFloat() * 0.25f
            1 -> 0.75f + rnd.nextFloat() * 0.35f
            else -> 1.10f + rnd.nextFloat() * 0.45f
        }
        val startY = if (initialStagger) {
            -0.06f - (index / streakBudget.toFloat()) * 0.75f
        } else {
            -0.04f - rnd.nextFloat() * 0.16f
        }
        val startVy = when (layer) {
            0 -> 0.58f + rnd.nextFloat() * 0.16f
            1 -> 0.92f + rnd.nextFloat() * 0.24f
            else -> 1.28f + rnd.nextFloat() * 0.34f
        }
        return RainStreak(
            x = -0.10f + rnd.nextFloat() * 1.18f,
            y = startY,
            prevY = startY,
            vx = variant.baseWindAngle * startVy * 0.65f,
            vy = startVy,
            mass = mass,
            layer = layer,
            lengthNorm = when (layer) {
                0 -> 0.022f + rnd.nextFloat() * 0.014f
                1 -> 0.036f + rnd.nextFloat() * 0.020f
                else -> 0.052f + rnd.nextFloat() * 0.026f
            },
            active = true
        )
    }

    private fun spawnGlassDroplet(staggered: Boolean): GlassDroplet {
        val mass = if (staggered) 0.18f + rnd.nextFloat() * 0.42f else 0.16f + rnd.nextFloat() * 0.34f
        return GlassDroplet(
            x = 0.06f + rnd.nextFloat() * 0.88f,
            y = 0.06f + rnd.nextFloat() * 0.72f,
            mass = mass,
            vy = 0f,
            vxWobble = (rnd.nextFloat() - 0.5f) * 0.012f,
            wobbleFreq = 1.4f + rnd.nextFloat() * 1.8f,
            wobblePhase = rnd.nextFloat() * 6.283f,
            sliding = mass > 0.68f,
            stallCooldownSec = 0.6f + rnd.nextFloat() * 1.8f,
            stallActiveSec = 0f,
            ageSec = if (staggered) rnd.nextFloat() * 0.9f else 0f,
            active = true
        )
    }

    /** Triggers a companion or tap splash directly on the collected bottom-bar rainwater puddle. */
    fun emitPuddleSplash(
        normalizedX: Float,
        collectY: Float,
        strength: Float = 1.0f
    ) {
        val x = normalizedX.coerceIn(0.06f, 0.94f)
        val y = collectY.coerceIn(0.14f, 0.995f)
        waveEnergy = (waveEnergy + 0.55f * strength).coerceAtMost(1.3f)
        waveOriginX = x
        if (surfaceRipples.size < 40) {
            surfaceRipples.add(
                SurfaceImpactRipple(
                    x = x,
                    y = y,
                    ageSec = 0f,
                    maxAgeSec = 0.72f,
                    maxRadiusDp = 24f * strength.coerceIn(0.7f, 1.4f),
                    strength = strength
                )
            )
        }
        val dropCount = (8 * strength).toInt().coerceIn(5, 14)
        for (i in 0 until dropCount) {
            if (splashDrops.size >= 72) break
            val spread = (rnd.nextFloat() - 0.5f) * 0.34f * strength
            val upward = -(0.22f + rnd.nextFloat() * 0.28f) * strength
            splashDrops.add(
                SplashMicroDrop(
                    x = x + (rnd.nextFloat() - 0.5f) * 0.025f,
                    y = y - 0.004f,
                    vx = spread,
                    vy = upward,
                    ageSec = 0f,
                    maxAgeSec = 0.42f + rnd.nextFloat() * 0.24f,
                    radiusDp = 1.6f + rnd.nextFloat() * 1.8f
                )
            )
        }
    }

    fun step(
        dtSec: Float,
        obstacles: List<Rect>,
        bottomBarRect: Rect?,
        puddleOnlyAftermath: Boolean,
        incomingSplashes: List<Pair<Long, Float>> = emptyList(),
        puddleSplashYOverride: Float? = null
    ) {
        val dt = dtSec.coerceIn(0f, 0.05f)
        elapsedSec += dt

        val collectY = (bottomBarRect?.top ?: 0.995f).coerceIn(0.60f, 0.996f)
        val collectLeft = ((bottomBarRect?.left ?: 0.02f) + 0.025f).coerceIn(0.02f, 0.40f)
        val collectRight = ((bottomBarRect?.right ?: 0.98f) - 0.025f).coerceIn(0.60f, 0.98f)
        val splashTargetY = (puddleSplashYOverride ?: collectY).coerceIn(0.14f, 0.996f)

        // Consume newly emitted companion puddle stomp/hop splash events once each
        for ((splashId, normX) in incomingSplashes) {
            if (seenSplashIds.add(splashId)) {
                val clampedX = normX.coerceIn(collectLeft + 0.02f, collectRight - 0.02f)
                emitPuddleSplash(clampedX, splashTargetY, strength = 1.15f)
            }
        }

        // Progressive non-looping storm intensity curve (clouds & shower never loop flatly)
        val rainSpawnFactor = if (puddleOnlyAftermath) {
            0f
        } else {
            when {
                elapsedSec < 1.1f -> (elapsedSec / 1.1f).coerceIn(0f, 1f)
                elapsedSec < 5.3f -> 1f
                elapsedSec < 7.0f -> (1f - (elapsedSec - 5.3f) / 1.7f).coerceIn(0f, 1f)
                else -> 0f
            }
        }

        cloudPresence = if (puddleOnlyAftermath) {
            (cloudPresence - dt * 1.1f).coerceAtLeast(0f)
        } else {
            when {
                elapsedSec < 1.3f -> (elapsedSec / 1.3f).coerceIn(0f, 1f)
                elapsedSec < 5.6f -> 1f
                elapsedSec < 7.2f -> (1f - (elapsedSec - 5.6f) / 1.6f).coerceIn(0f, 1f)
                else -> 0f
            }
        }

        // Subtle calm distant cloud glow for TWILIGHT_CLOUDBURST around peak shower (never harsh strobe)
        stormGlow = if (variant.hasSoftSkyGlow && !puddleOnlyAftermath && elapsedSec in 2.2f..5.0f) {
            val s1 = sin((elapsedSec - 2.2f) * 3.1f).coerceAtLeast(0f)
            val s2 = sin((elapsedSec - 3.6f) * 4.4f).coerceAtLeast(0f)
            (s1 * s1 * 0.24f + s2 * s2 * 0.16f).coerceIn(0f, 0.28f)
        } else {
            (stormGlow - dt * 1.5f).coerceAtLeast(0f)
        }

        for (c in clouds) {
            c.x += c.speed * dt
            if (c.x - c.rx > 1.08f) c.x = -c.rx - 0.05f
        }

        // Dynamic wind gust shared across all falling streaks for coherent physical slant
        val windX = variant.baseWindAngle + sin(elapsedSec * 0.85f) * 0.055f + cos(elapsedSec * 1.7f) * 0.025f
        val gravityY = 1.65f

        // 1. Update falling rain streaks & collide accurately against UI message cards + bottom bar
        for (i in streaks.indices) {
            val s = streaks[i]
            if (!s.active) {
                if (rainSpawnFactor > 0.05f && rnd.nextFloat() < rainSpawnFactor) {
                    val fresh = spawnStreak(index = i, initialStagger = false)
                    streaks[i] = fresh
                }
                continue
            }

            s.prevY = s.y
            val depthMul = 0.55f + s.layer * 0.32f
            val targetVx = windX * s.vy * (0.72f + 0.12f * s.layer)
            s.vx += (targetVx - s.vx) * (4.5f * dt).coerceAtMost(1f)
            val terminalVy = (0.78f + s.layer * 0.42f) * (0.85f + s.mass * 0.2f) *
                (if (variant == RainVariant.TWILIGHT_CLOUDBURST) 1.15f else 1f)
            s.vy = (s.vy + gravityY * depthMul * dt * 0.35f).coerceAtMost(terminalVy)

            s.x += s.vx * dt
            s.y += s.vy * dt

            // UI message obstacle collision (mid & near drops bounce off rounded card top edges!)
            var collided = false
            if (s.layer >= 1 && obstacles.isNotEmpty()) {
                for (obsIdx in obstacles.indices) {
                    val rect = obstacles[obsIdx]
                    if (rect.width <= 0.04f || rect.height <= 0.02f) continue
                    val crossedTop = s.prevY <= rect.top + 0.008f && s.y >= rect.top - 0.004f
                    if (crossedTop && s.x in rect.left..rect.right) {
                        val edgeMargin = 0.042f.coerceAtMost(rect.width * 0.2f)
                        if (s.x < rect.left + edgeMargin || s.x > rect.right - edgeMargin) {
                            // Deflect water around rounded corner instead of vanishing
                            val pushDir = if (s.x < (rect.left + rect.right) * 0.5f) -1f else 1f
                            s.vx = pushDir * 0.12f
                            s.vy *= 0.48f
                            s.x = if (pushDir < 0f) rect.left - 0.004f else rect.right + 0.004f
                        } else {
                            emitUiSurfaceSplash(s.x, rect.top, strength = 0.65f)
                            collided = true
                        }
                        break
                    }
                }
            }

            if (collided) {
                s.active = false
                continue
            }

            // Bottom bar water collection & splash collision
            if (s.y >= collectY) {
                if (s.x in collectLeft..collectRight) {
                    val gain = (0.0055f + s.mass * 0.003f) * if (s.layer == 2) 1.25f else 0.75f
                    puddleLevel = (puddleLevel + gain).coerceAtMost(1.0f)
                    if (s.layer == 2 || (s.layer == 1 && rnd.nextFloat() < 0.28f)) {
                        emitUiSurfaceSplash(s.x, collectY, strength = if (s.layer == 2) 0.78f else 0.45f)
                    }
                    waveEnergy = (waveEnergy + 0.025f * s.mass).coerceAtMost(1.0f)
                }
                s.active = false
            } else if (s.y > 1.06f || s.x < -0.18f || s.x > 1.18f) {
                s.active = false
            }
        }

        // 2. Car-windshield / mirror droplets: condense, overcome surface tension, coalesce, trail & evaporate
        if (rainSpawnFactor > 0.2f && glassDroplets.size < maxGlassDroplets) {
            glassSpawnAccumSec += dt * rainSpawnFactor
            if (glassSpawnAccumSec >= 0.22f) {
                glassSpawnAccumSec = 0f
                glassDroplets.add(spawnGlassDroplet(staggered = false))
            }
        }

        val criticalMass = 0.72f
        for (i in glassDroplets.indices) {
            val d = glassDroplets[i]
            if (!d.active) continue
            d.ageSec += dt

            // Fade aged wet trail points smoothly
            if (d.trail.isNotEmpty()) {
                var ti = d.trail.lastIndex
                while (ti >= 0) {
                    val old = d.trail[ti]
                    val nextAge = old.ageSec + dt
                    if (nextAge >= 0.95f) {
                        d.trail.removeAt(ti)
                    } else {
                        d.trail[ti] = old.copy(ageSec = nextAge)
                    }
                    ti--
                }
            }

            if (puddleOnlyAftermath) {
                // During aftermath, glass beads gently stop & evaporate off the glass
                d.vy *= (1f - 5f * dt).coerceAtLeast(0f)
                d.mass -= dt * 0.26f
                if (d.mass <= 0.06f) d.active = false
                continue
            }

            // Collect fine ambient condensation until gravity beats surface tension
            d.mass = (d.mass + dt * (0.08f + rainSpawnFactor * 0.14f)).coerceAtMost(2.2f)
            if (!d.sliding && d.mass >= criticalMass) {
                d.sliding = true
                d.vy = 0.045f + (d.mass - criticalMass) * 0.08f
            }

            if (d.sliding) {
                d.stallCooldownSec -= dt
                if (d.stallActiveSec > 0f) {
                    d.stallActiveSec -= dt
                    d.vy *= (1f - 7f * dt).coerceAtLeast(0f)
                } else if (d.stallCooldownSec <= 0f && d.mass < 1.35f) {
                    d.stallActiveSec = 0.18f + rnd.nextFloat() * 0.25f
                    d.stallCooldownSec = 0.9f + rnd.nextFloat() * 1.4f
                } else {
                    // Net downward pull vs viscous glass film drag
                    val netAccel = (0.38f * d.mass) - (d.vy * 1.65f)
                    d.vy = (d.vy + netAccel * dt).coerceIn(0.02f, 0.42f)
                }

                val prevX = d.x
                val prevY = d.y
                val wobble = sin(elapsedSec * d.wobbleFreq + d.wobblePhase) * 0.012f
                d.x = (d.x + (d.vxWobble + wobble + windX * 0.025f) * dt).coerceIn(0.03f, 0.97f)
                d.y += d.vy * dt

                val movedDist = hypot(d.x - prevX, d.y - prevY)
                if (movedDist > 0.004f) {
                    if (d.trail.size >= 11) d.trail.removeAt(0)
                    d.trail.add(TrailSample(prevX, prevY, 0f))
                }

                // Coalesce smaller beads ahead on the windshield!
                val mergeRadius = 0.022f + d.mass * 0.012f
                for (j in glassDroplets.indices) {
                    if (i == j) continue
                    val other = glassDroplets[j]
                    if (!other.active || other.mass > d.mass) continue
                    if (abs(other.x - d.x) < mergeRadius && abs(other.y - d.y) < mergeRadius) {
                        val totalMass = (d.mass + other.mass * 0.72f).coerceAtMost(2.5f)
                        d.vy = ((d.vy * d.mass + other.vy * other.mass) / totalMass).coerceAtLeast(0.09f)
                        d.mass = totalMass
                        other.active = false
                    }
                }
            }

            if (d.y >= collectY) {
                if (d.x in collectLeft..collectRight) {
                    puddleLevel = (puddleLevel + d.mass * 0.016f).coerceAtMost(1.0f)
                    emitUiSurfaceSplash(d.x, collectY, strength = (0.55f + d.mass * 0.25f).coerceAtMost(1.1f))
                }
                d.active = false
            }
        }
        glassDroplets.removeAll { !it.active && it.trail.isEmpty() }

        // 3. Ballistic splash micro-droplets
        var si = splashDrops.lastIndex
        while (si >= 0) {
            val drop = splashDrops[si]
            drop.ageSec += dt
            if (drop.ageSec >= drop.maxAgeSec) {
                splashDrops.removeAt(si)
            } else {
                drop.vy += 1.45f * dt
                drop.x += drop.vx * dt
                drop.y += drop.vy * dt
            }
            si--
        }

        // 4. Expanding surface ripples
        var ri = surfaceRipples.lastIndex
        while (ri >= 0) {
            val r = surfaceRipples[ri]
            r.ageSec += dt
            if (r.ageSec >= r.maxAgeSec) {
                surfaceRipples.removeAt(ri)
            }
            ri--
        }

        // 5. Puddle wave damping & gentle aftermath evaporation
        waveEnergy = (waveEnergy - dt * 0.42f).coerceAtLeast(0f)
        if (puddleOnlyAftermath) {
            // Stay full for companion splash play, then gently evaporate near end of aftermath
            val drainStart = 10.6f
            if (elapsedSec > drainStart) {
                puddleLevel = (puddleLevel - dt * 0.48f).coerceAtLeast(0f)
            } else {
                puddleLevel = puddleLevel.coerceAtLeast(0.32f)
            }
        }
    }

    private fun emitUiSurfaceSplash(x: Float, y: Float, strength: Float) {
        if (surfaceRipples.size < 36) {
            surfaceRipples.add(
                SurfaceImpactRipple(
                    x = x,
                    y = y,
                    ageSec = 0f,
                    maxAgeSec = 0.48f,
                    maxRadiusDp = 12f * strength,
                    strength = strength
                )
            )
        }
        val count = if (strength >= 0.7f) 3 else 2
        repeat(count) {
            if (splashDrops.size < 64) {
                splashDrops.add(
                    SplashMicroDrop(
                        x = x,
                        y = y - 0.002f,
                        vx = (rnd.nextFloat() - 0.5f) * 0.16f * strength,
                        vy = -(0.12f + rnd.nextFloat() * 0.14f) * strength,
                        ageSec = 0f,
                        maxAgeSec = 0.28f + rnd.nextFloat() * 0.12f,
                        radiusDp = 1.2f + rnd.nextFloat() * 0.9f
                    )
                )
            }
        }
    }

    fun render(
        drawScope: DrawScope,
        palette: List<Color>,
        isDarkSurface: Boolean,
        bottomBarRect: Rect?,
        reusablePath: Path,
        puddleOnlyAftermath: Boolean,
        secondaryPuddleRect: Rect? = null
    ) = with(drawScope) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@with

        val accentWater = if (isDarkSurface) Color(0xFFBFE3FF) else Color(0xFF4F82B2)
        val cloudBaseColor = when {
            variant.isSunshower -> if (isDarkSurface) Color(0xFF6B7F94) else Color(0xFFAABCCF)
            variant == RainVariant.TWILIGHT_CLOUDBURST -> if (isDarkSurface) Color(0xFF28364A) else Color(0xFF708399)
            else -> if (isDarkSurface) Color(0xFF415268) else Color(0xFF8CA0B5)
        }

        // A. Drifting storm clouds & subtle sky glow at the top edge
        if (cloudPresence > 0.02f && !puddleOnlyAftermath) {
            val hazeHeight = h * 0.18f
            val glowAdd = stormGlow * (if (isDarkSurface) 0.35f else 0.20f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        cloudBaseColor.copy(alpha = (0.34f * cloudPresence).coerceIn(0f, 0.45f)),
                        Color(0xFFD6EAFF).copy(alpha = glowAdd * cloudPresence),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = hazeHeight
                ),
                topLeft = Offset.Zero,
                size = Size(w, hazeHeight)
            )
            for (c in clouds) {
                val cx = c.x * w
                val cy = c.y * h
                val rx = c.rx * w
                val ry = c.ry * h
                val driftAlpha = (0.28f * c.alphaScale * cloudPresence).coerceIn(0f, 0.42f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            cloudBaseColor.copy(alpha = driftAlpha),
                            cloudBaseColor.copy(alpha = driftAlpha * 0.45f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = rx
                    ),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f)
                )
            }
        }

        // B. Multi-depth falling rain streaks (only active while storm has active drops)
        if (!puddleOnlyAftermath) {
            for (s in streaks) {
                if (!s.active) continue
                val startX = s.x * w
                val startY = s.y * h
                val dx = -s.vx * (s.lengthNorm * 1.15f) * h
                val dy = -s.lengthNorm * h
                val baseA = when (s.layer) {
                    0 -> 0.26f
                    1 -> 0.48f
                    else -> 0.72f
                }
                val edgeA = ((startY / (h * 0.08f)).coerceIn(0f, 1f)) * (1f - ((startY - h * 0.96f) / (h * 0.08f)).coerceIn(0f, 1f))
                val dropColor = if (s.layer == 2) {
                    accentWater.copy(alpha = (baseA * edgeA).coerceIn(0f, 1f))
                } else {
                    palette[s.layer % palette.size].copy(alpha = (baseA * edgeA).coerceIn(0f, 1f))
                }
                drawLine(
                    color = dropColor,
                    start = Offset(startX, startY),
                    end = Offset(startX + dx, startY + dy),
                    strokeWidth = (0.75f + s.layer * 0.48f).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // C. UI-aligned rainwater puddle along the top edge of the bottom bar / dock
        val collectYNorm = (bottomBarRect?.top ?: 0.995f).coerceIn(0.60f, 0.996f)
        val collectLeftNorm = ((bottomBarRect?.left ?: 0.02f) + 0.025f).coerceIn(0.02f, 0.40f)
        val collectRightNorm = ((bottomBarRect?.right ?: 0.98f) - 0.025f).coerceIn(0.60f, 0.98f)
        val poolY = collectYNorm * h
        val poolLeft = collectLeftNorm * w
        val poolRight = collectRightNorm * w
        val poolW = (poolRight - poolLeft).coerceAtLeast(24f)

        if (puddleLevel > 0.015f) {
            val maxDepthPx = (if (bottomBarRect != null) 6.5f else 5.5f).dp.toPx()
            val depthPx = (maxDepthPx * puddleLevel.coerceIn(0f, 1f)).coerceAtLeast(1.5f)
            val cornerR = depthPx * 0.95f

            // Subtle wave undulation driven by real drops and Aiden/Ruby splashes
            val centerWaveAmp = (waveEnergy * 1.4f).dp.toPx()
            reusablePath.reset()
            reusablePath.addRoundRect(
                RoundRect(
                    left = poolLeft,
                    top = poolY - depthPx,
                    right = poolRight,
                    bottom = poolY + 0.5f,
                    topLeftCornerRadius = CornerRadius(cornerR, cornerR),
                    topRightCornerRadius = CornerRadius(cornerR, cornerR),
                    bottomLeftCornerRadius = CornerRadius(1f, 1f),
                    bottomRightCornerRadius = CornerRadius(1f, 1f)
                )
            )
            drawPath(
                path = reusablePath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentWater.copy(alpha = if (isDarkSurface) 0.34f else 0.28f),
                        accentWater.copy(alpha = if (isDarkSurface) 0.52f else 0.42f)
                    ),
                    startY = poolY - depthPx,
                    endY = poolY
                )
            )

            // Crisp optical top water meniscus line with subtle wave shimmer
            val waveSegments = 18
            reusablePath.reset()
            val originPx = waveOriginX * w
            for (k in 0..waveSegments) {
                val frac = k / waveSegments.toFloat()
                val wx = poolLeft + 4f + frac * (poolW - 8f)
                val distFade = (1f - abs(wx - originPx) / (poolW * 0.65f)).coerceIn(0.15f, 1f)
                val dy = if (centerWaveAmp > 0.05f) {
                    sin(frac * 18f - elapsedSec * 12f) * centerWaveAmp * distFade
                } else 0f
                val wy = poolY - depthPx + dy
                if (k == 0) reusablePath.moveTo(wx, wy) else reusablePath.lineTo(wx, wy)
            }
            drawPath(
                path = reusablePath,
                color = Color.White.copy(alpha = (0.38f * puddleLevel + waveEnergy * 0.22f).coerceIn(0f, 0.72f)),
                style = Stroke(width = 1.15f.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // C2. Optional companion stage-sill puddle film (e.g. under Ruby's feet in RubyChatScreen)
        if (secondaryPuddleRect != null && puddleLevel > 0.02f) {
            val sillY = (secondaryPuddleRect.bottom.coerceIn(0.14f, 0.55f)) * h
            val sillL = (secondaryPuddleRect.left.coerceIn(0.04f, 0.45f)) * w
            val sillR = (secondaryPuddleRect.right.coerceIn(0.55f, 0.96f)) * w
            val sillDepth = (4.0f.dp.toPx() * puddleLevel.coerceIn(0f, 1f)).coerceAtLeast(1.2f)
            val sillCorner = sillDepth * 0.9f
            reusablePath.reset()
            reusablePath.addRoundRect(
                RoundRect(
                    left = sillL,
                    top = sillY - sillDepth,
                    right = sillR,
                    bottom = sillY + 0.5f,
                    topLeftCornerRadius = CornerRadius(sillCorner, sillCorner),
                    topRightCornerRadius = CornerRadius(sillCorner, sillCorner),
                    bottomLeftCornerRadius = CornerRadius(1f, 1f),
                    bottomRightCornerRadius = CornerRadius(1f, 1f)
                )
            )
            drawPath(
                path = reusablePath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentWater.copy(alpha = if (isDarkSurface) 0.26f else 0.22f),
                        accentWater.copy(alpha = if (isDarkSurface) 0.44f else 0.36f)
                    ),
                    startY = sillY - sillDepth,
                    endY = sillY
                )
            )
            drawLine(
                color = Color.White.copy(alpha = (0.34f * puddleLevel + waveEnergy * 0.20f).coerceIn(0f, 0.65f)),
                start = Offset(sillL + 6f, sillY - sillDepth),
                end = Offset(sillR - 6f, sillY - sillDepth),
                strokeWidth = 1.0f.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // D. Expanding surface & UI-card elliptical crown ripples
        for (r in surfaceRipples) {
            val t = (r.ageSec / r.maxAgeSec).coerceIn(0f, 1f)
            val ease = 1f - (1f - t) * (1f - t)
            val alpha = (1f - t) * 0.58f * r.strength
            val rx = (2.5f + r.maxRadiusDp * ease).dp.toPx()
            val ry = rx * 0.28f
            val cx = r.x * w
            val cy = r.y * h
            drawOval(
                color = accentWater.copy(alpha = alpha.coerceIn(0f, 0.85f)),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = (1.25f - t * 0.6f).dp.toPx())
            )
        }

        // E. Flying ballistic splash micro-droplets from UI cards and companion stomps
        for (drop in splashDrops) {
            val t = (drop.ageSec / drop.maxAgeSec).coerceIn(0f, 1f)
            val alpha = (1f - t) * 0.85f
            val cx = drop.x * w
            val cy = drop.y * h
            val rad = drop.radiusDp.dp.toPx()
            drawCircle(
                color = accentWater.copy(alpha = alpha),
                radius = rad,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.75f),
                radius = rad * 0.45f,
                center = Offset(cx - rad * 0.25f, cy - rad * 0.25f)
            )
        }

        // F. Car-glass / mirror droplets (meniscus rim + caustic glow + top specular glint + wet trail)
        for (d in glassDroplets) {
            if (d.trail.size >= 2) {
                for (ti in 1 until d.trail.size) {
                    val prev = d.trail[ti - 1]
                    val curr = d.trail[ti]
                    val trailAlpha = (1f - curr.ageSec / 0.95f).coerceIn(0f, 1f) * 0.26f
                    if (trailAlpha > 0.01f) {
                        drawLine(
                            color = accentWater.copy(alpha = trailAlpha),
                            start = Offset(prev.x * w, prev.y * h),
                            end = Offset(curr.x * w, curr.y * h),
                            strokeWidth = (1.2f * (1f - curr.ageSec * 0.6f)).dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
            if (!d.active) continue
            val gx = d.x * w
            val gy = d.y * h
            val radPx = (2.1f + d.mass * 2.3f).coerceIn(2.0f, 6.2f).dp.toPx()
            val fadeAlpha = (d.mass / 0.4f).coerceIn(0.25f, 1f) * if (puddleOnlyAftermath) 0.75f else 1f
            val sagH = if (d.sliding) radPx * 1.24f else radPx * 1.08f
            val sagW = if (d.sliding) radPx * 0.88f else radPx

            // Soft refractive edge ring so glass beads pop cleanly on both light and dark wallpapers
            val rimColor = if (isDarkSurface) Color(0xFF0A1624) else Color(0xFF3E678E)
            drawOval(
                color = rimColor.copy(alpha = 0.24f * fadeAlpha),
                topLeft = Offset(gx - sagW, gy - sagH + 0.8f),
                size = Size(sagW * 2f, sagH * 2f)
            )
            // Translucent water body + lower caustic crescent
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentWater.copy(alpha = 0.16f * fadeAlpha),
                        accentWater.copy(alpha = 0.42f * fadeAlpha),
                        Color.White.copy(alpha = 0.48f * fadeAlpha)
                    ),
                    startY = gy - sagH,
                    endY = gy + sagH
                ),
                topLeft = Offset(gx - sagW, gy - sagH),
                size = Size(sagW * 2f, sagH * 2f)
            )
            // Subtle outer meniscus outline
            drawOval(
                color = accentWater.copy(alpha = 0.36f * fadeAlpha),
                topLeft = Offset(gx - sagW, gy - sagH),
                size = Size(sagW * 2f, sagH * 2f),
                style = Stroke(width = 0.7f.dp.toPx())
            )
            // Crisp top-left specular gleam like glass beads in real light
            drawCircle(
                color = Color.White.copy(alpha = 0.82f * fadeAlpha),
                radius = (radPx * 0.24f).coerceAtLeast(1.1f),
                center = Offset(gx - sagW * 0.32f, gy - sagH * 0.34f)
            )
        }
    }
}

data class RainUiSurfaceSnapshot(
    val obstacles: List<Rect>,
    val bottomBarRect: Rect?
)

/**
 * Extracts normalized [0..1] UI bubble obstacle bounds and optional composer bottom-bar surface bounds
 * relative to the weather overlay region. Ignores near-full-width containers so rain always flows past
 * card edges to collect naturally along the bottom bar.
 */
fun extractNormalizedRainSurfaces(
    rawSurfaceBounds: List<Pair<String, Rect>>,
    overlayOriginInRoot: Offset,
    overlaySize: Size,
    bottomBarSurfaceId: String? = null
): RainUiSurfaceSnapshot {
    if (overlaySize.width <= 1f || overlaySize.height <= 1f) {
        return RainUiSurfaceSnapshot(emptyList(), null)
    }
    var barRect: Rect? = null
    val obstacles = ArrayList<Rect>(12)
    val w = overlaySize.width
    val h = overlaySize.height

    for ((id, rootRect) in rawSurfaceBounds) {
        val left = (rootRect.left - overlayOriginInRoot.x) / w
        val top = (rootRect.top - overlayOriginInRoot.y) / h
        val right = (rootRect.right - overlayOriginInRoot.x) / w
        val bottom = (rootRect.bottom - overlayOriginInRoot.y) / h
        if (bottomBarSurfaceId != null && id == bottomBarSurfaceId) {
            if (right > 0.1f && left < 0.9f && top in 0.55f..1.01f) {
                barRect = Rect(
                    left = left.coerceIn(0f, 0.4f),
                    top = top.coerceIn(0.55f, 0.996f),
                    right = right.coerceIn(0.6f, 1f),
                    bottom = bottom.coerceIn(top + 0.01f, 1.05f)
                )
            }
            continue
        }
        val isChatBubble = id.startsWith("dm_") || id.startsWith("room_text_bubble_")
        if (!isChatBubble) continue
        val normWidth = right - left
        val normHeight = bottom - top
        // Skip degenerate or full-width slabs so raindrops can still flow freely to the bottom bar
        if (normWidth in 0.06f..0.84f && normHeight >= 0.025f && top in 0.08f..0.88f && obstacles.size < 16) {
            obstacles.add(
                Rect(
                    left = left.coerceIn(0f, 1f),
                    top = top.coerceIn(0f, 1f),
                    right = right.coerceIn(0f, 1f),
                    bottom = bottom.coerceIn(0f, 1f)
                )
            )
        }
    }
    return RainUiSurfaceSnapshot(obstacles = obstacles, bottomBarRect = barRect)
}
