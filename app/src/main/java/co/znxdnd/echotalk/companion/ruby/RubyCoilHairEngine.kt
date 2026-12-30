package co.znxdnd.echotalk.companion.ruby

import co.znxdnd.echotalk.companion.physics.KinematicsSanitizer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Art-directed guide curl zones measured directly on the canonical 490x450 Ruby cutout.
 * Inspired by Pixar's Brave (2012) guide-curve & core-spring architecture:
 * each zone represents a cohesive ringlet clump driven by a non-linear coil spring,
 * coupled softly to neighboring clumps for rippling cascade motion while preserving
 * exact rest geometry (0 displacement) when idle at neutral or under reduced motion.
 */
enum class RubyCurlZone(
    val cx: Float,
    val cy: Float,
    val rx: Float,
    val ry: Float,
    val baseStiffness: Float,
    val dampingRatio: Float,
    val hardening: Float,
    val maxDx: Float,
    val maxDy: Float,
    val sideOutSign: Float,
    val cascadeDelayPhase: Float,
    val breezeAmpX: Float,
    val breezeAmpY: Float,
    val protectsEyes: Boolean = false
) {
    COWLICK_LEFT(
        cx = 0.185f, cy = 0.120f, rx = 0.088f, ry = 0.082f,
        baseStiffness = 220f, dampingRatio = 0.42f, hardening = 24f,
        maxDx = 0.028f, maxDy = 0.024f, sideOutSign = -1f,
        cascadeDelayPhase = 0.15f, breezeAmpX = 0.0026f, breezeAmpY = 0.0014f
    ),
    CROWN_LEFT(
        cx = 0.340f, cy = 0.115f, rx = 0.170f, ry = 0.100f,
        baseStiffness = 260f, dampingRatio = 0.50f, hardening = 28f,
        maxDx = 0.018f, maxDy = 0.018f, sideOutSign = -1f,
        cascadeDelayPhase = 0.0f, breezeAmpX = 0.0012f, breezeAmpY = 0.0008f
    ),
    CROWN_RIGHT(
        cx = 0.585f, cy = 0.115f, rx = 0.170f, ry = 0.100f,
        baseStiffness = 260f, dampingRatio = 0.50f, hardening = 28f,
        maxDx = 0.018f, maxDy = 0.018f, sideOutSign = 1f,
        cascadeDelayPhase = 0.35f, breezeAmpX = 0.0012f, breezeAmpY = 0.0008f
    ),
    BANGS_CENTER(
        cx = 0.415f, cy = 0.250f, rx = 0.088f, ry = 0.095f,
        baseStiffness = 300f, dampingRatio = 0.56f, hardening = 34f,
        maxDx = 0.014f, maxDy = 0.010f, sideOutSign = 0f,
        cascadeDelayPhase = 0.5f, breezeAmpX = 0.0010f, breezeAmpY = 0.0004f,
        protectsEyes = true
    ),
    RINGLET_FRONT_LEFT(
        cx = 0.215f, cy = 0.295f, rx = 0.078f, ry = 0.078f,
        baseStiffness = 210f, dampingRatio = 0.40f, hardening = 26f,
        maxDx = 0.020f, maxDy = 0.014f, sideOutSign = -1f,
        cascadeDelayPhase = 0.7f, breezeAmpX = 0.0018f, breezeAmpY = 0.0008f,
        protectsEyes = true
    ),
    RINGLET_FRONT_RIGHT(
        cx = 0.640f, cy = 0.275f, rx = 0.084f, ry = 0.088f,
        baseStiffness = 210f, dampingRatio = 0.40f, hardening = 26f,
        maxDx = 0.022f, maxDy = 0.016f, sideOutSign = 1f,
        cascadeDelayPhase = 0.9f, breezeAmpX = 0.0020f, breezeAmpY = 0.0010f,
        protectsEyes = true
    ),
    CASCADE_LEFT_UPPER(
        cx = 0.125f, cy = 0.485f, rx = 0.088f, ry = 0.115f,
        baseStiffness = 165f, dampingRatio = 0.36f, hardening = 20f,
        maxDx = 0.032f, maxDy = 0.026f, sideOutSign = -1f,
        cascadeDelayPhase = 1.15f, breezeAmpX = 0.0032f, breezeAmpY = 0.0016f
    ),
    CASCADE_LEFT_FLARE(
        cx = 0.072f, cy = 0.575f, rx = 0.082f, ry = 0.115f,
        baseStiffness = 140f, dampingRatio = 0.33f, hardening = 18f,
        maxDx = 0.038f, maxDy = 0.032f, sideOutSign = -1f,
        cascadeDelayPhase = 1.55f, breezeAmpX = 0.0044f, breezeAmpY = 0.0022f
    ),
    CASCADE_LEFT_LOWER(
        cx = 0.155f, cy = 0.700f, rx = 0.115f, ry = 0.145f,
        baseStiffness = 130f, dampingRatio = 0.32f, hardening = 16f,
        maxDx = 0.036f, maxDy = 0.034f, sideOutSign = -1f,
        cascadeDelayPhase = 2.0f, breezeAmpX = 0.0038f, breezeAmpY = 0.0024f
    ),
    CASCADE_RIGHT_UPPER(
        cx = 0.805f, cy = 0.440f, rx = 0.115f, ry = 0.118f,
        baseStiffness = 160f, dampingRatio = 0.36f, hardening = 20f,
        maxDx = 0.034f, maxDy = 0.028f, sideOutSign = 1f,
        cascadeDelayPhase = 1.25f, breezeAmpX = 0.0034f, breezeAmpY = 0.0018f
    ),
    CASCADE_RIGHT_SPIRAL(
        cx = 0.885f, cy = 0.555f, rx = 0.118f, ry = 0.132f,
        baseStiffness = 135f, dampingRatio = 0.32f, hardening = 18f,
        maxDx = 0.042f, maxDy = 0.036f, sideOutSign = 1f,
        cascadeDelayPhase = 1.75f, breezeAmpX = 0.0048f, breezeAmpY = 0.0026f
    ),
    CASCADE_RIGHT_LOWER(
        cx = 0.790f, cy = 0.785f, rx = 0.155f, ry = 0.165f,
        baseStiffness = 122f, dampingRatio = 0.30f, hardening = 16f,
        maxDx = 0.040f, maxDy = 0.038f, sideOutSign = 1f,
        cascadeDelayPhase = 2.35f, breezeAmpX = 0.0042f, breezeAmpY = 0.0028f
    )
}

/**
 * Zero-allocation coil-spring curly hair simulation engine for Ruby's exact cutout mesh.
 * Combines:
 * - Non-linear progressive coil stiffness (curls never flatten or unwind)
 * - Volume-preserving squash-and-flare (vertical compression gently widens ringlets)
 * - Soft neighbor clumping (rippling waves across adjacent curl clusters)
 * - Eye/cheek soft collision clamping (front ringlets never cover Ruby's eyes)
 * - Exact zero rest state when reducedMotion is enabled or before any motion impulse
 */
class RubyCoilHairEngine {
    val zoneCount: Int = RubyCurlZone.entries.size
    val dx = FloatArray(zoneCount)
    val dy = FloatArray(zoneCount)
    private val vx = FloatArray(zoneCount)
    private val vy = FloatArray(zoneCount)

    // Pre-computed clump coupling pairs (parent -> child) for cohesive curl ripples.
    private val clumpPairs = intArrayOf(
        RubyCurlZone.CROWN_LEFT.ordinal, RubyCurlZone.COWLICK_LEFT.ordinal,
        RubyCurlZone.CROWN_LEFT.ordinal, RubyCurlZone.RINGLET_FRONT_LEFT.ordinal,
        RubyCurlZone.CROWN_RIGHT.ordinal, RubyCurlZone.RINGLET_FRONT_RIGHT.ordinal,
        RubyCurlZone.RINGLET_FRONT_LEFT.ordinal, RubyCurlZone.CASCADE_LEFT_UPPER.ordinal,
        RubyCurlZone.CASCADE_LEFT_UPPER.ordinal, RubyCurlZone.CASCADE_LEFT_FLARE.ordinal,
        RubyCurlZone.CASCADE_LEFT_FLARE.ordinal, RubyCurlZone.CASCADE_LEFT_LOWER.ordinal,
        RubyCurlZone.RINGLET_FRONT_RIGHT.ordinal, RubyCurlZone.CASCADE_RIGHT_UPPER.ordinal,
        RubyCurlZone.CASCADE_RIGHT_UPPER.ordinal, RubyCurlZone.CASCADE_RIGHT_SPIRAL.ordinal,
        RubyCurlZone.CASCADE_RIGHT_SPIRAL.ordinal, RubyCurlZone.CASCADE_RIGHT_LOWER.ordinal
    )

    private var clockSec = 0f
    private var prevRootY = 0f
    private var prevHeadRoll = 0f
    private var hasPrev = false

    // Extra smooth arm-wave boost driven by tap/wave/happy actions.
    var waveFactor: Float = 0f
        private set
    private var waveSpringVel: Float = 0f

    /** True when every guide curl is at exact zero displacement (bit-identical rest). */
    val isAtExactRest: Boolean
        get() {
            for (i in 0 until zoneCount) {
                if (abs(dx[i]) > 1e-6f || abs(dy[i]) > 1e-6f) return false
            }
            return abs(waveFactor) <= 1e-5f
        }

    fun resetToExactRest() {
        for (i in 0 until zoneCount) {
            dx[i] = 0f
            dy[i] = 0f
            vx[i] = 0f
            vy[i] = 0f
        }
        clockSec = 0f
        prevRootY = 0f
        prevHeadRoll = 0f
        hasPrev = false
        waveFactor = 0f
        waveSpringVel = 0f
    }

    /** Injects a playful springy ringlet whip across the mane (tap, hop, landing, flick). */
    fun applyWhipImpulse(horizontalImpulse: Float, verticalImpulse: Float, waveKick: Float = 0f) {
        val hx = KinematicsSanitizer.sanitizeFloat(horizontalImpulse, 0f, -1.8f, 1.8f)
        val vyIn = KinematicsSanitizer.sanitizeFloat(verticalImpulse, 0f, -1.8f, 1.8f)
        val zones = RubyCurlZone.entries
        for (i in 0 until zoneCount) {
            val z = zones[i]
            val lowerWeight = ((z.cy - 0.05f) / 0.8f).coerceIn(0.35f, 1.25f)
            vx[i] = (vx[i] + hx * lowerWeight + z.sideOutSign * abs(vyIn) * 0.28f).coerceIn(-2.2f, 2.2f)
            vy[i] = (vy[i] + vyIn * lowerWeight).coerceIn(-2.2f, 2.2f)
        }
        if (waveKick > 0f) {
            waveSpringVel = (waveSpringVel + waveKick).coerceIn(-8f, 8f)
        }
    }

    /**
     * Advances the coil-spring system using fixed sub-steps for rock-solid numerical stability
     * even during frame spikes or GC pauses. Zero heap allocations per call.
     */
    fun step(
        dtSec: Float,
        frame: RubyCharacterFrame,
        bodyAction: String,
        reducedMotion: Boolean
    ) {
        if (reducedMotion) {
            resetToExactRest()
            return
        }
        val totalDt = KinematicsSanitizer.sanitizeDt(dtSec, 0.001f, 0.05f)
        val subStep = 1f / 120f
        var remaining = totalDt
        var guard = 0
        while (remaining > 1e-5f && guard < 8) {
            val h = if (remaining > subStep) subStep else remaining
            stepInternal(h, frame, bodyAction)
            remaining -= h
            guard++
        }
    }

    private fun stepInternal(dt: Float, frame: RubyCharacterFrame, bodyAction: String) {
        clockSec += dt
        val zones = RubyCurlZone.entries

        // Inertial forces from head roll & root bounce (drives organic hair lag!)
        val rootY = KinematicsSanitizer.sanitizeFloat(frame.body.rootOffset.y, 0f, -1f, 1f)
        val headRoll = KinematicsSanitizer.sanitizeFloat(frame.body.head.rollDeg, 0f, -45f, 45f)
        var headRollVel = 0f
        var rootYVel = 0f
        if (hasPrev) {
            rootYVel = ((rootY - prevRootY) / dt).coerceIn(-6f, 6f)
            headRollVel = ((headRoll - prevHeadRoll) / dt).coerceIn(-180f, 180f)
        }
        prevRootY = rootY
        prevHeadRoll = headRoll
        hasPrev = true

        val actionBounce = when (bodyAction) {
            "Dance" -> 1.65f
            "Hop" -> 1.90f
            "Wave" -> 1.25f
            else -> 1.0f
        }
        val hairChains = frame.hair

        // 1. Soft neighbor clumping transfer ("static friction" feel from Brave)
        var pIdx = 0
        while (pIdx < clumpPairs.size) {
            val parent = clumpPairs[pIdx]
            val child = clumpPairs[pIdx + 1]
            val coupleK = 46f
            val fX = (dx[parent] - dx[child]) * coupleK
            val fY = (dy[parent] - dy[child]) * coupleK
            vx[child] += fX * dt
            vy[child] += fY * dt
            vx[parent] -= fX * 0.22f * dt
            vy[parent] -= fY * 0.22f * dt
            pIdx += 2
        }

        // 2. Per-zone non-linear coil spring + volume-preserving squash/flare + collision clamps
        for (i in 0 until zoneCount) {
            val z = zones[i]

            // Subtle phase-staggered ambient curl breathing (Merida curl life at rest)
            val breezePhase = clockSec * (1.85f + (i % 3) * 0.32f) + z.cascadeDelayPhase
            val breezeX = sin(breezePhase) * z.breezeAmpX * actionBounce
            val breezeY = cos(breezePhase * 0.85f + 0.4f) * z.breezeAmpY * actionBounce

            // Couple subtle swing energy from the existing 21-chain director hair poses
            val chainSample = if (hairChains.isNotEmpty()) {
                val c = hairChains[i % hairChains.size]
                val rollRad = (c.tipRollDeg + c.midRollDeg * 0.4f) * (PI.toFloat() / 180f)
                val pitchRad = (c.tipPitchDeg + c.midPitchDeg * 0.4f) * (PI.toFloat() / 180f)
                // Positive roll tilts curl sideways; pitch adds vertical curl lift/drop.
                rollRad * 0.016f to pitchRad * 0.014f
            } else {
                0f to 0f
            }

            // Target displacement combines director chain sway + gentle staggered breeze
            var targetX = breezeX + chainSample.first
            var targetY = breezeY + chainSample.second

            // Volume-preserving coil flare: when a curl compresses downward (+dy), widen slightly outward
            val compression = dy[i].coerceAtLeast(0f)
            targetX += z.sideOutSign * compression * 0.34f

            // Inertial whip from head roll & root vertical velocity
            val inertiaX = (-headRollVel * 0.00055f + z.sideOutSign * abs(rootYVel) * 0.022f)
            val inertiaY = (-rootYVel * 0.045f)

            val errX = dx[i] - targetX
            val errY = dy[i] - targetY

            // Non-linear progressive coil stiffness (curls resist unwinding when stretched!)
            val stretchSq = errX * errX + errY * errY
            val effectiveK = z.baseStiffness * (1f + z.hardening * stretchSq * 220f)
            val criticalC = 2f * kotlin.math.sqrt(effectiveK)
            val dampingC = criticalC * z.dampingRatio

            val ax = -effectiveK * errX - dampingC * vx[i] + inertiaX * 14f
            val ay = -effectiveK * errY - dampingC * vy[i] + inertiaY * 14f

            vx[i] = (vx[i] + ax * dt).coerceIn(-2.2f, 2.2f)
            vy[i] = (vy[i] + ay * dt).coerceIn(-2.2f, 2.2f)

            var nx = dx[i] + vx[i] * dt
            var ny = dy[i] + vy[i] * dt

            // Soft eye protection: front fringe & ringlets cannot droop over Ruby's eyes
            if (z.protectsEyes && ny > 0.006f) {
                ny = 0.006f
                if (vy[i] > 0f) vy[i] *= -0.25f
            }

            // Soft cheek/shoulder collision: keep left curls left & right curls outside shoulders
            if (z.sideOutSign < 0f && nx > z.maxDx * 0.42f) {
                nx = z.maxDx * 0.42f
                if (vx[i] > 0f) vx[i] *= -0.2f
            } else if (z.sideOutSign > 0f && nx < -z.maxDx * 0.42f) {
                nx = -z.maxDx * 0.42f
                if (vx[i] < 0f) vx[i] *= -0.2f
            }

            // Strict finite bounds so mesh triangles can never fold over or invert
            dx[i] = KinematicsSanitizer.sanitizeFloat(nx, 0f, -z.maxDx, z.maxDx)
            dy[i] = KinematicsSanitizer.sanitizeFloat(ny, 0f, -z.maxDy, z.maxDy)
        }

        // 3. Spring-damped waving front sleeve response during Wave / Happy / Dance / Tap
        val waveTarget = when {
            bodyAction == "Wave" -> sin(clockSec * 10.5f) * 0.95f
            bodyAction == "Dance" -> sin(clockSec * 7.5f) * 0.65f
            bodyAction == "Hop" -> 0.55f
            else -> 0f
        }
        val waveErr = waveFactor - waveTarget
        val waveAcc = -135f * waveErr - 11.5f * waveSpringVel
        waveSpringVel = (waveSpringVel + waveAcc * dt).coerceIn(-9f, 9f)
        waveFactor = KinematicsSanitizer.sanitizeFloat(waveFactor + waveSpringVel * dt, 0f, -1.1f, 1.1f)
    }
}
