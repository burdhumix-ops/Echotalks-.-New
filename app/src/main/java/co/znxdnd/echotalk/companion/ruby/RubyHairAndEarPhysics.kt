package co.znxdnd.echotalk.companion.ruby

import co.znxdnd.echotalk.companion.physics.DampedSpring1D
import co.znxdnd.echotalk.companion.physics.KinematicsSanitizer
import co.znxdnd.echotalk.companion.rig.Euler3D
import kotlin.math.abs
import kotlin.math.sin

/** 3-segment angular state for a single grouped curl chain (Root -> Mid -> Tip). */
data class HairChainPose(
    val groupName: String,
    val rootPitchDeg: Float = 0f,
    val rootRollDeg: Float = 0f,
    val midPitchDeg: Float = 0f,
    val midRollDeg: Float = 0f,
    val tipPitchDeg: Float = 0f,
    val tipRollDeg: Float = 0f
)

/** 3-segment angular state for one soft plush horizontal fawn/animal ear (Root -> Middle -> Tip). */
data class EarChainPose(
    val rootPitchDeg: Float = 0f,
    val rootRollDeg: Float = 0f,
    val midPitchDeg: Float = 0f,
    val midRollDeg: Float = 0f,
    val tipPitchDeg: Float = 0f,
    val tipRollDeg: Float = 0f
)

data class RubyEarsPose(
    val left: EarChainPose = EarChainPose(),
    val right: EarChainPose = EarChainPose()
)

private class HairChainSprings(val def: RubySkeletonRig.HairGroupDef) {
    private val maxDeg = def.section.maxAngleDeg
    val pitchMid = DampedSpring1D(maxDisplacement = maxDeg * 0.72f, maxVelocity = 220f)
    val pitchTip = DampedSpring1D(maxDisplacement = maxDeg, maxVelocity = 260f)
    val rollMid = DampedSpring1D(maxDisplacement = maxDeg * 0.72f, maxVelocity = 220f)
    val rollTip = DampedSpring1D(maxDisplacement = maxDeg, maxVelocity = 260f)

    fun impulse(pitchVel: Float, rollVel: Float) {
        pitchMid.impulse(pitchVel * 0.55f)
        pitchTip.impulse(pitchVel * 1.0f)
        rollMid.impulse(rollVel * 0.55f)
        rollTip.impulse(rollVel * 1.0f)
    }

    fun reset() {
        pitchMid.snap(0f)
        pitchTip.snap(0f)
        rollMid.snap(0f)
        rollTip.snap(0f)
    }
}

/**
 * Fixed-timestep spring-bone physics for Ruby's 21 grouped curly hair chains
 * (crown, front fringe, left/right sides, upper/middle/lower back).
 * Reuses existing DampedSpring1D and KinematicsSanitizer with zero steady-state allocations.
 */
class RubyHairPhysicsSystem {
    private val chains = RubySkeletonRig.HAIR_GROUPS.map { HairChainSprings(it) }
    private val colliders = RubySpringBoneSolver.defaultRubyColliders()
    private val verletJoints = RubySkeletonRig.HAIR_GROUPS.map { def ->
        val origin = def.restOffset + co.znxdnd.echotalk.companion.rig.Vec3(0f, 0.78f, 0f)
        val axis = co.znxdnd.echotalk.companion.rig.Vec3(0f, -1f, if (def.restOffset.z < -0.1f) -0.12f else 0f).normalized()
        val len = 0.20f
        val restTail = origin + axis * len
        SpringBoneJointState(
            id = def.tipBone,
            parentPos = origin,
            boneAxisDir = axis,
            boneLength = len,
            hitRadius = 0.03f,
            stiffness = def.section.stiffnessOmega * 0.08f,
            dragForce = (def.section.dampingRatio * 0.55f).coerceIn(0.15f, 0.8f),
            gravityPower = 0.45f,
            currentTail = restTail,
            prevTail = restTail
        )
    }
    private val verletTailBuffer = ArrayList<co.znxdnd.echotalk.companion.rig.Vec3>(verletJoints.size).apply {
        verletJoints.forEach { add(it.currentTail) }
    }
    private val outputPoses = ArrayList<HairChainPose>(chains.size).apply {
        chains.forEach { add(HairChainPose(it.def.groupName)) }
    }

    private var prevHeadYaw = 0f
    private var prevHeadPitch = 0f
    private var prevHeadRoll = 0f
    private var prevRootY = 0f
    private var prevRootX = 0f
    private var hasPrev = false

    val currentPoses: List<HairChainPose> get() = outputPoses
    val verletTailPositions: List<co.znxdnd.echotalk.companion.rig.Vec3> get() = verletTailBuffer

    fun applyImpulse(verticalVel: Float, horizontalVel: Float) {
        val v = KinematicsSanitizer.sanitizeFloat(verticalVel, 0f, -200f, 200f)
        val h = KinematicsSanitizer.sanitizeFloat(horizontalVel, 0f, -200f, 200f)
        for (i in chains.indices) {
            val c = chains[i]
            val backFactor = when (c.def.section) {
                RubySkeletonRig.HairSection.BACK_LOWER -> 1.15f
                RubySkeletonRig.HairSection.BACK_MIDDLE -> 0.95f
                RubySkeletonRig.HairSection.BACK_UPPER -> 0.72f
                RubySkeletonRig.HairSection.SIDE -> 0.85f
                RubySkeletonRig.HairSection.CROWN -> 0.45f
                RubySkeletonRig.HairSection.FRONT_FRINGE -> 0.30f
            }
            c.impulse(pitchVel = -v * 1.4f * backFactor, rollVel = -h * 1.1f * backFactor)
            val vj = verletJoints[i]
            vj.prevTail = vj.currentTail - co.znxdnd.echotalk.companion.rig.Vec3(h * 0.0005f, v * 0.0006f, 0f)
        }
    }

    fun reset() {
        for (i in chains.indices) {
            chains[i].reset()
            outputPoses[i] = HairChainPose(chains[i].def.groupName)
            val vj = verletJoints[i]
            val rest = vj.parentPos + vj.boneAxisDir * vj.boneLength
            vj.currentTail = rest
            vj.prevTail = rest
            verletTailBuffer[i] = rest
        }
        hasPrev = false
    }

    fun stepFixed(
        fixedDtSec: Float,
        headEuler: Euler3D,
        rootX: Float,
        rootY: Float,
        reducedMotion: Boolean
    ): List<HairChainPose> {
        if (reducedMotion) {
            reset()
            return outputPoses
        }
        val dt = KinematicsSanitizer.sanitizeDt(fixedDtSec, 0.001f, 0.035f)
        val hYaw = KinematicsSanitizer.sanitizeFloat(headEuler.yawDeg, 0f, -90f, 90f)
        val hPitch = KinematicsSanitizer.sanitizeFloat(headEuler.pitchDeg, 0f, -60f, 60f)
        val hRoll = KinematicsSanitizer.sanitizeFloat(headEuler.rollDeg, 0f, -60f, 60f)
        val rx = KinematicsSanitizer.sanitizeFloat(rootX, 0f, -10f, 10f)
        val ry = KinematicsSanitizer.sanitizeFloat(rootY, 0f, -10f, 10f)

        if (hasPrev) {
            val dYaw = (hYaw - prevHeadYaw) / dt
            val dPitch = (hPitch - prevHeadPitch) / dt
            val dRoll = (hRoll - prevHeadRoll) / dt
            val vx = (rx - prevRootX) / dt
            val vy = (ry - prevRootY) / dt
            for (i in chains.indices) {
                val c = chains[i]
                val sideSign = if (c.def.restOffset.x < 0f) -1f else if (c.def.restOffset.x > 0f) 1f else 0f
                val isBack = c.def.restOffset.z < -0.1f
                val lagScale = if (isBack) 0.14f else 0.09f
                val pitchImpulse = (-dPitch * lagScale - vy * 22f)
                val rollImpulse = (-dRoll * lagScale - dYaw * 0.06f * (if (isBack) 1.3f else 0.7f) - vx * 20f + sideSign * abs(vy) * 4f)
                c.impulse(pitchImpulse.coerceIn(-120f, 120f), rollImpulse.coerceIn(-120f, 120f))
            }
        }
        prevHeadYaw = hYaw
        prevHeadPitch = hPitch
        prevHeadRoll = hRoll
        prevRootX = rx
        prevRootY = ry
        hasPrev = true

        for (i in chains.indices) {
            val c = chains[i]
            val sec = c.def.section
            // Gravity pulls curls outward gently when head tilts so they don't cut into skull/shoulders.
            var targetPitch = -hPitch * 0.25f
            var targetRoll = -hRoll * 0.28f
            // Collision protection: keep front fringe out of eyes & back hair behind torso/shoulders.
            if (sec == RubySkeletonRig.HairSection.FRONT_FRINGE) {
                targetPitch = targetPitch.coerceAtLeast(-2f)
            }
            if (c.def.restOffset.z < -0.1f) {
                // Keep back curls pushed gently away from spine/torso (+pitch tilts away posteriorly).
                targetPitch = targetPitch.coerceAtLeast(1.5f)
            }
            if (sec == RubySkeletonRig.HairSection.SIDE) {
                val outSign = if (c.def.restOffset.x < 0f) -1f else 1f
                // Prevent side curls clipping inward toward shoulders/neck.
                if (outSign < 0f) targetRoll = targetRoll.coerceAtMost(-1f)
                else targetRoll = targetRoll.coerceAtLeast(1f)
            }

            val midP = c.pitchMid.step(targetPitch * 0.65f, dt, sec.stiffnessOmega, sec.dampingRatio)
            val tipP = c.pitchTip.step(targetPitch, dt, sec.stiffnessOmega * 0.86f, sec.dampingRatio * 0.94f)
            val midR = c.rollMid.step(targetRoll * 0.65f, dt, sec.stiffnessOmega, sec.dampingRatio)
            val tipR = c.rollTip.step(targetRoll, dt, sec.stiffnessOmega * 0.86f, sec.dampingRatio * 0.94f)

            outputPoses[i] = applyHairCollisionClamp(
                def = c.def,
                rootP = midP * 0.28f,
                rootR = midR * 0.28f,
                midP = midP,
                midR = midR,
                tipP = tipP,
                tipR = tipR
            )
            verletTailBuffer[i] = RubySpringBoneSolver.stepJoint(verletJoints[i], dt, colliders)
        }
        return outputPoses
    }

    private fun applyHairCollisionClamp(
        def: RubySkeletonRig.HairGroupDef,
        rootP: Float,
        rootR: Float,
        midP: Float,
        midR: Float,
        tipP: Float,
        tipR: Float
    ): HairChainPose {
        val lim = def.section.maxAngleDeg
        val safeMidP = midP.coerceIn(-lim * 0.72f, lim * 0.72f)
        val safeTipP = when {
            def.section == RubySkeletonRig.HairSection.FRONT_FRINGE -> tipP.coerceIn(-4f, lim)
            def.restOffset.z < -0.1f -> tipP.coerceIn(-6f, lim) // Prevent clipping forward through head/back
            else -> tipP.coerceIn(-lim, lim)
        }
        val safeMidR = midR.coerceIn(-lim * 0.72f, lim * 0.72f)
        val safeTipR = when (def.section) {
            RubySkeletonRig.HairSection.SIDE -> {
                if (def.restOffset.x < 0f) tipR.coerceIn(-lim, 5f) else tipR.coerceIn(-5f, lim)
            }
            else -> tipR.coerceIn(-lim, lim)
        }
        return HairChainPose(
            groupName = def.groupName,
            rootPitchDeg = rootP.coerceIn(-lim * 0.35f, lim * 0.35f),
            rootRollDeg = rootR.coerceIn(-lim * 0.35f, lim * 0.35f),
            midPitchDeg = safeMidP,
            midRollDeg = safeMidR,
            tipPitchDeg = safeTipP,
            tipRollDeg = safeTipR
        )
    }
}

/**
 * Independent 3-bone spring physics for Ruby's soft plush horizontal fawn/animal ears
 * (LeftEarRoot -> LeftEarMiddle -> LeftEarTip, RightEarRoot -> RightEarMiddle -> RightEarTip).
 * Soft, responsive, strictly clamped to avoid unnatural folding or hair/head collision.
 */
class RubyEarPhysicsSystem {
    private val leftRoot = DampedSpring1D(maxDisplacement = 15f, maxVelocity = 190f)
    private val leftMid = DampedSpring1D(maxDisplacement = 12f, maxVelocity = 210f)
    private val leftTip = DampedSpring1D(maxDisplacement = 14f, maxVelocity = 230f)
    private val rightRoot = DampedSpring1D(maxDisplacement = 15f, maxVelocity = 190f)
    private val rightMid = DampedSpring1D(maxDisplacement = 12f, maxVelocity = 210f)
    private val rightTip = DampedSpring1D(maxDisplacement = 14f, maxVelocity = 230f)
    private var idleClockSec = 0f

    var currentPose: RubyEarsPose = RubyEarsPose()
        private set

    fun impulseBoth(verticalVel: Float, excitePerk: Float = 0f) {
        val v = KinematicsSanitizer.sanitizeFloat(verticalVel, 0f, -180f, 180f)
        val p = KinematicsSanitizer.sanitizeFloat(excitePerk, 0f, -120f, 120f)
        leftRoot.impulse(-v * 0.8f + p * 0.6f)
        leftMid.impulse(-v * 1.1f + p * 0.9f)
        leftTip.impulse(-v * 1.4f + p * 1.1f)
        rightRoot.impulse(-v * 0.8f + p * 0.6f)
        rightMid.impulse(-v * 1.1f + p * 0.9f)
        rightTip.impulse(-v * 1.4f + p * 1.1f)
    }

    fun twitchLeft() {
        leftMid.impulse(85f)
        leftTip.impulse(125f)
    }

    fun reset() {
        listOf(leftRoot, leftMid, leftTip, rightRoot, rightMid, rightTip).forEach { it.snap(0f) }
        idleClockSec = 0f
        currentPose = RubyEarsPose()
    }

    fun stepFixed(
        fixedDtSec: Float,
        targetLeftDeg: Float,
        targetRightDeg: Float,
        headRollDeg: Float,
        reducedMotion: Boolean
    ): RubyEarsPose {
        val safeL = targetLeftDeg.coerceIn(-15f, 15f)
        val safeR = targetRightDeg.coerceIn(-15f, 15f)
        if (reducedMotion) {
            currentPose = RubyEarsPose(
                left = EarChainPose(rootRollDeg = safeL * 0.6f, midRollDeg = safeL * 0.25f, tipRollDeg = safeL * 0.15f),
                right = EarChainPose(rootRollDeg = safeR * 0.6f, midRollDeg = safeR * 0.25f, tipRollDeg = safeR * 0.15f)
            )
            return currentPose
        }
        val dt = KinematicsSanitizer.sanitizeDt(fixedDtSec, 0.001f, 0.035f)
        idleClockSec += dt
        val subtleLeft = sin(idleClockSec * 1.4f) * 1.4f
        val subtleRight = sin(idleClockSec * 1.4f + 0.6f) * 1.4f
        val gravityTilt = (-headRollDeg * 0.14f).coerceIn(-6f, 6f)

        val lr = leftRoot.step(safeL + subtleLeft + gravityTilt, dt, 15f, 0.68f)
        val lm = leftMid.step(safeL * 0.55f + gravityTilt * 0.5f, dt, 12.5f, 0.60f)
        val lt = leftTip.step(safeL * 0.35f, dt, 10.5f, 0.56f)

        val rr = rightRoot.step(safeR + subtleRight - gravityTilt, dt, 15f, 0.68f)
        val rm = rightMid.step(safeR * 0.55f - gravityTilt * 0.5f, dt, 12.5f, 0.60f)
        val rt = rightTip.step(safeR * 0.35f, dt, 10.5f, 0.56f)

        currentPose = RubyEarsPose(
            left = EarChainPose(rootRollDeg = lr.coerceIn(-15f, 15f), midRollDeg = lm.coerceIn(-12f, 12f), tipRollDeg = lt.coerceIn(-14f, 14f)),
            right = EarChainPose(rootRollDeg = rr.coerceIn(-15f, 15f), midRollDeg = rm.coerceIn(-12f, 12f), tipRollDeg = rt.coerceIn(-14f, 14f))
        )
        return currentPose
    }
}
