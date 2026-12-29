package co.znxdnd.echotalk.companion.ruby

import co.znxdnd.echotalk.companion.physics.KinematicsSanitizer
import co.znxdnd.echotalk.companion.rig.Euler3D
import co.znxdnd.echotalk.companion.rig.Vec3

/**
 * Recovery and safety guard for Ruby's skeleton, hair physics, ear physics, and animation states (Part 10).
 * Ensures no exploding bones, NaN/Infinity propagation, ear over-folding, stuck states, or reactivation pops.
 */
object RubyPhysicsRecovery {
    const val MAX_BODY_OFFSET = 1.5f
    const val MAX_VELOCITY = 220f
    const val MAX_EAR_ANGLE_DEG = 15f

    fun invalidTransformRecovery(euler: Euler3D): Euler3D = Euler3D(
        pitchDeg = KinematicsSanitizer.sanitizeFloat(euler.pitchDeg, 0f, -180f, 180f),
        yawDeg = KinematicsSanitizer.sanitizeFloat(euler.yawDeg, 0f, -180f, 180f),
        rollDeg = KinematicsSanitizer.sanitizeFloat(euler.rollDeg, 0f, -180f, 180f)
    )

    fun invalidTransformRecovery(vec: Vec3): Vec3 = Vec3(
        x = KinematicsSanitizer.sanitizeFloat(vec.x, 0f, -MAX_BODY_OFFSET, MAX_BODY_OFFSET),
        y = KinematicsSanitizer.sanitizeFloat(vec.y, 0f, -MAX_BODY_OFFSET, MAX_BODY_OFFSET),
        z = KinematicsSanitizer.sanitizeFloat(vec.z, 0f, -MAX_BODY_OFFSET, MAX_BODY_OFFSET)
    )

    fun velocityClamp(velocity: Float, maxAbs: Float = MAX_VELOCITY): Float =
        KinematicsSanitizer.sanitizeFloat(velocity, 0f, -maxAbs, maxAbs)

    fun jointLimitRecovery(pose: RubyBodyPose): RubyBodyPose = RubyBodyPose(
        rootOffset = invalidTransformRecovery(pose.rootOffset),
        pelvis = clampJoint(pose.pelvis, 35f, 45f, 25f),
        spine01 = clampJoint(pose.spine01, 30f, 35f, 25f),
        spine02 = clampJoint(pose.spine02, 28f, 35f, 25f),
        chest = clampJoint(pose.chest, 25f, 30f, 20f),
        neck = clampJoint(pose.neck, 35f, 45f, 30f),
        head = clampJoint(pose.head, 35f, 65f, 35f),
        leftShoulder = clampJoint(pose.leftShoulder, 35f, 35f, 35f),
        leftUpperArm = clampJoint(pose.leftUpperArm, 155f, 90f, 130f),
        leftElbow = clampJoint(pose.leftElbow, 145f, 30f, 30f),
        leftForearm = clampJoint(pose.leftForearm, 85f, 85f, 85f),
        leftHand = clampJoint(pose.leftHand, 45f, 30f, 35f),
        rightShoulder = clampJoint(pose.rightShoulder, 35f, 35f, 35f),
        rightUpperArm = clampJoint(pose.rightUpperArm, 155f, 90f, 130f),
        rightElbow = clampJoint(pose.rightElbow, 145f, 30f, 30f),
        rightForearm = clampJoint(pose.rightForearm, 85f, 85f, 85f),
        rightHand = clampJoint(pose.rightHand, 45f, 30f, 35f),
        leftLeg = clampJoint(pose.leftLeg, 95f, 35f, 45f),
        leftKnee = clampJoint(pose.leftKnee, 130f, 15f, 15f),
        leftFoot = clampJoint(pose.leftFoot, 40f, 25f, 25f),
        rightLeg = clampJoint(pose.rightLeg, 95f, 35f, 45f),
        rightKnee = clampJoint(pose.rightKnee, 130f, 15f, 15f),
        rightFoot = clampJoint(pose.rightFoot, 40f, 25f, 25f),
        squashX = KinematicsSanitizer.sanitizeFloat(pose.squashX, 1f, 0.80f, 1.25f),
        stretchY = KinematicsSanitizer.sanitizeFloat(pose.stretchY, 1f, 0.80f, 1.25f)
    )

    fun collisionRecovery(ears: RubyEarsPose): RubyEarsPose = RubyEarsPose(
        left = EarChainPose(
            rootPitchDeg = ears.left.rootPitchDeg.coerceIn(-10f, 10f),
            rootRollDeg = ears.left.rootRollDeg.coerceIn(-MAX_EAR_ANGLE_DEG, MAX_EAR_ANGLE_DEG),
            midPitchDeg = ears.left.midPitchDeg.coerceIn(-8f, 8f),
            midRollDeg = ears.left.midRollDeg.coerceIn(-12f, 12f),
            tipPitchDeg = ears.left.tipPitchDeg.coerceIn(-10f, 10f),
            tipRollDeg = ears.left.tipRollDeg.coerceIn(-14f, 14f)
        ),
        right = EarChainPose(
            rootPitchDeg = ears.right.rootPitchDeg.coerceIn(-10f, 10f),
            rootRollDeg = ears.right.rootRollDeg.coerceIn(-MAX_EAR_ANGLE_DEG, MAX_EAR_ANGLE_DEG),
            midPitchDeg = ears.right.midPitchDeg.coerceIn(-8f, 8f),
            midRollDeg = ears.right.midRollDeg.coerceIn(-12f, 12f),
            tipPitchDeg = ears.right.tipPitchDeg.coerceIn(-10f, 10f),
            tipRollDeg = ears.right.tipRollDeg.coerceIn(-14f, 14f)
        )
    )

    fun collisionRecovery(hairPoses: List<HairChainPose>): List<HairChainPose> =
        hairPoses.mapIndexed { idx, pose ->
            val def = RubySkeletonRig.HAIR_GROUPS.getOrNull(idx)
            val maxDeg = def?.section?.maxAngleDeg ?: 25f
            HairChainPose(
                groupName = pose.groupName,
                rootPitchDeg = KinematicsSanitizer.sanitizeFloat(pose.rootPitchDeg, 0f, -maxDeg * 0.4f, maxDeg * 0.4f),
                rootRollDeg = KinematicsSanitizer.sanitizeFloat(pose.rootRollDeg, 0f, -maxDeg * 0.4f, maxDeg * 0.4f),
                midPitchDeg = KinematicsSanitizer.sanitizeFloat(pose.midPitchDeg, 0f, -maxDeg * 0.75f, maxDeg * 0.75f),
                midRollDeg = KinematicsSanitizer.sanitizeFloat(pose.midRollDeg, 0f, -maxDeg * 0.75f, maxDeg * 0.75f),
                tipPitchDeg = KinematicsSanitizer.sanitizeFloat(pose.tipPitchDeg, 0f, -maxDeg, maxDeg),
                tipRollDeg = KinematicsSanitizer.sanitizeFloat(pose.tipRollDeg, 0f, -maxDeg, maxDeg)
            )
        }

    fun animationStateRecovery(
        state: RubyAnimState,
        stateElapsedSec: Float,
        maxTransientDurationSec: Float = 8.0f
    ): RubyAnimState {
        val isTransient = state == RubyAnimState.JUMPING ||
            state == RubyAnimState.FALLING ||
            state == RubyAnimState.LANDING ||
            state == RubyAnimState.WAKING ||
            state == RubyAnimState.SURPRISED ||
            state == RubyAnimState.INTERACTING ||
            state == RubyAnimState.LOOKING_AROUND ||
            state == RubyAnimState.BLINKING ||
            state == RubyAnimState.RECOVERY
        if (isTransient && (!stateElapsedSec.isFinite() || stateElapsedSec > maxTransientDurationSec)) {
            return RubyAnimState.IDLE
        }
        return state
    }

    fun physicsReset(
        hair: RubyHairPhysicsSystem,
        ears: RubyEarPhysicsSystem,
        face: RubyFacialRigController
    ) {
        hair.reset()
        ears.reset()
        face.reset()
    }

    fun characterReactivation(
        hair: RubyHairPhysicsSystem,
        ears: RubyEarPhysicsSystem,
        face: RubyFacialRigController
    ): RubyBodyPose {
        // Restore settled rest transforms without a visible jump or stale blush when Ruby returns on-screen.
        hair.reset()
        ears.reset()
        face.reset()
        return RubyBodyPose()
    }

    private fun clampJoint(e: Euler3D, maxPitch: Float, maxYaw: Float, maxRoll: Float): Euler3D = Euler3D(
        pitchDeg = KinematicsSanitizer.sanitizeFloat(e.pitchDeg, 0f, -maxPitch, maxPitch),
        yawDeg = KinematicsSanitizer.sanitizeFloat(e.yawDeg, 0f, -maxYaw, maxYaw),
        rollDeg = KinematicsSanitizer.sanitizeFloat(e.rollDeg, 0f, -maxRoll, maxRoll)
    )
}
