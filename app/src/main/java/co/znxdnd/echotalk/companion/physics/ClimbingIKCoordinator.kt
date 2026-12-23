package co.znxdnd.echotalk.companion.physics

import androidx.compose.ui.geometry.Offset
import co.znxdnd.echotalk.companion.rig.CollisionBody
import co.znxdnd.echotalk.companion.rig.Euler3D
import kotlin.math.abs
import kotlin.math.hypot

enum class ClimbCyclePhase {
    REACH,
    PLANT,
    PULL,
    SHIFT
}

/**
 * Coordinates 4-phase climbing cadence (REACH -> PLANT -> PULL -> SHIFT), world-anchored foothold
 * persistence (preventing foot slide while planted), pelvis weight shifting, and strict
 * anatomical joint clamping for shoulder/elbow/hip/knee climb kinematics.
 */
class ClimbingIKCoordinator {

    companion object {
        const val MIN_SHOULDER_DEG = -165f
        const val MAX_SHOULDER_DEG = 165f
        const val MIN_ELBOW_BEND_DEG = 10f
        const val MAX_ELBOW_BEND_DEG = 145f
        const val MIN_HIP_DEG = -110f
        const val MAX_HIP_DEG = 95f
        const val MIN_KNEE_BEND_DEG = 12f
        const val MAX_KNEE_BEND_DEG = 135f
        const val MAX_FOOT_STRETCH_PX = 28f

        fun clampClimbArmEuler(shoulderEuler: Euler3D, elbowBendDeg: Float): Pair<Euler3D, Float> {
            val safeShoulder = Euler3D(
                pitchDeg = shoulderEuler.pitchDeg.coerceIn(MIN_SHOULDER_DEG, MAX_SHOULDER_DEG),
                yawDeg = shoulderEuler.yawDeg.coerceIn(-95f, 95f),
                rollDeg = shoulderEuler.rollDeg.coerceIn(MIN_SHOULDER_DEG, MAX_SHOULDER_DEG)
            )
            val safeElbow = elbowBendDeg.coerceIn(MIN_ELBOW_BEND_DEG, MAX_ELBOW_BEND_DEG)
            return safeShoulder to safeElbow
        }

        fun clampClimbLegEuler(hipEuler: Euler3D, kneeBendDeg: Float): Pair<Euler3D, Float> {
            val safeHip = Euler3D(
                pitchDeg = hipEuler.pitchDeg.coerceIn(MIN_HIP_DEG, MAX_HIP_DEG),
                yawDeg = hipEuler.yawDeg.coerceIn(-55f, 55f),
                rollDeg = hipEuler.rollDeg.coerceIn(-65f, 65f)
            )
            val safeKnee = kneeBendDeg.coerceIn(MIN_KNEE_BEND_DEG, MAX_KNEE_BEND_DEG)
            return safeHip to safeKnee
        }
    }

    var currentPhase: ClimbCyclePhase = ClimbCyclePhase.PLANT
        private set

    private var footStepProgress: Float = 1f
    private var activeFootStepSide: Int = 0 // -1 = left stepping, 1 = right stepping, 0 = both planted
    private var leftFootStepOrigin: Offset? = null
    private var rightFootStepOrigin: Offset? = null
    private var leftFootStepTarget: Offset? = null
    private var rightFootStepTarget: Offset? = null

    fun reset() {
        currentPhase = ClimbCyclePhase.PLANT
        footStepProgress = 1f
        activeFootStepSide = 0
        leftFootStepOrigin = null
        rightFootStepOrigin = null
        leftFootStepTarget = null
        rightFootStepTarget = null
    }

    /**
     * Updates the 4-phase climb cycle and advances world-anchored foot holds without sliding
     * planted feet across the surface. A planted foot remains locked at its world coordinate
     * (only moving with the surface itself if carried) until the pelvis climbs too far away
     * or an alternating step sequence enters the REACH phase for that foot.
     */
    fun stepAnchoredFeetAndPhase(
        current: ClimbContactState,
        dtSec: Float,
        characterX: Float,
        characterY: Float,
        surface: SurfaceData,
        body: CollisionBody,
        preferLeftFootStep: Boolean
    ): ClimbContactState {
        val bounds = surface.bounds
        val safeDt = dtSec.coerceIn(0.001f, 0.05f)
        val hasWallFootHold = surface.isClimbable && characterY - 6f <= bounds.bottom + 14f
        if (!hasWallFootHold) {
            reset()
            return current.copy(
                leftFootContact = null,
                rightFootContact = null,
                leftFootLocked = false,
                rightFootLocked = false
            )
        }

        // Determine explicit 4-phase cycle state from hand + foot transitions
        currentPhase = when {
            current.activeLimbTransition == "LEFT_HAND" || current.activeLimbTransition == "RIGHT_HAND" -> {
                if (current.limbTransitionProgress < 0.72f) ClimbCyclePhase.REACH else ClimbCyclePhase.PLANT
            }
            activeFootStepSide != 0 -> ClimbCyclePhase.SHIFT
            abs(current.limbTransitionProgress - 1f) < 0.01f && (!current.leftHandLocked || !current.rightHandLocked) -> ClimbCyclePhase.PLANT
            else -> ClimbCyclePhase.PULL
        }

        val footZoneY = (characterY - 2f).coerceIn(bounds.top + 8f, bounds.bottom)
        val defaultLeft = Offset((characterX - body.width * 0.28f).coerceIn(bounds.left, bounds.right), footZoneY)
        val defaultRight = Offset((characterX + body.width * 0.28f).coerceIn(bounds.left, bounds.right), footZoneY)

        // Seed world-space footholds once upon attach
        var lFoot = current.leftFootContact
        var rFoot = current.rightFootContact
        var lLocked = current.leftFootLocked
        var rLocked = current.rightFootLocked

        if (lFoot == null || rFoot == null) {
            lFoot = lFoot ?: defaultLeft
            rFoot = rFoot ?: defaultRight
            return current.copy(
                leftFootContact = lFoot,
                rightFootContact = rFoot,
                leftFootLocked = true,
                rightFootLocked = true
            )
        }

        // Clamp existing world footholds inside surface bounds cleanly (preserves fixed world Y!)
        lFoot = Offset(lFoot.x.coerceIn(bounds.left, bounds.right), lFoot.y.coerceIn(bounds.top + 4f, bounds.bottom))
        rFoot = Offset(rFoot.x.coerceIn(bounds.left, bounds.right), rFoot.y.coerceIn(bounds.top + 4f, bounds.bottom))

        // If a foot is actively stepping toward a new foothold, interpolate smoothly until planted
        if (activeFootStepSide != 0) {
            footStepProgress = (footStepProgress + safeDt * 5.2f).coerceAtMost(1f)
            val smooth = footStepProgress * footStepProgress * (3f - 2f * footStepProgress)
            if (activeFootStepSide == -1) {
                val orig = leftFootStepOrigin ?: lFoot
                val dest = leftFootStepTarget ?: defaultLeft
                lFoot = Offset(orig.x + (dest.x - orig.x) * smooth, orig.y + (dest.y - orig.y) * smooth)
                lLocked = footStepProgress >= 0.96f
                rLocked = true // Supporting foot stays strictly planted & immobile
                if (lLocked) {
                    lFoot = dest
                    activeFootStepSide = 0
                    currentPhase = ClimbCyclePhase.PLANT
                }
            } else {
                val orig = rightFootStepOrigin ?: rFoot
                val dest = rightFootStepTarget ?: defaultRight
                rFoot = Offset(orig.x + (dest.x - orig.x) * smooth, orig.y + (dest.y - orig.y) * smooth)
                rLocked = footStepProgress >= 0.96f
                lLocked = true
                if (rLocked) {
                    rFoot = dest
                    activeFootStepSide = 0
                    currentPhase = ClimbCyclePhase.PLANT
                }
            }
            return current.copy(
                leftFootContact = lFoot,
                rightFootContact = rFoot,
                leftFootLocked = lLocked,
                rightFootLocked = rLocked
            )
        }

        // Trigger step ONLY when planted foot exceeds comfortable leg reach from pelvis/characterY
        val leftDistY = lFoot.y - footZoneY
        val rightDistY = rFoot.y - footZoneY
        val leftDistH = hypot(lFoot.x - defaultLeft.x, leftDistY)
        val rightDistH = hypot(rFoot.x - defaultRight.x, rightDistY)

        val needLeftStep = abs(leftDistY) > MAX_FOOT_STRETCH_PX * 0.55f || leftDistH > MAX_FOOT_STRETCH_PX
        val needRightStep = abs(rightDistY) > MAX_FOOT_STRETCH_PX * 0.55f || rightDistH > MAX_FOOT_STRETCH_PX

        when {
            needLeftStep && rLocked && (!needRightStep || preferLeftFootStep) -> {
                activeFootStepSide = -1
                footStepProgress = 0.05f
                leftFootStepOrigin = lFoot
                leftFootStepTarget = Offset(defaultLeft.x, (footZoneY - 6f).coerceIn(bounds.top + 4f, bounds.bottom))
                lLocked = false
                currentPhase = ClimbCyclePhase.SHIFT
            }
            needRightStep && lLocked -> {
                activeFootStepSide = 1
                footStepProgress = 0.05f
                rightFootStepOrigin = rFoot
                rightFootStepTarget = Offset(defaultRight.x, (footZoneY - 6f).coerceIn(bounds.top + 4f, bounds.bottom))
                rLocked = false
                currentPhase = ClimbCyclePhase.SHIFT
            }
        }

        return current.copy(
            leftFootContact = lFoot,
            rightFootContact = rFoot,
            leftFootLocked = lLocked,
            rightFootLocked = rLocked
        )
    }
}
