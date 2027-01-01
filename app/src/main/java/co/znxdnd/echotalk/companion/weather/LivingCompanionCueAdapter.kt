package co.znxdnd.echotalk.companion.weather

import androidx.compose.ui.geometry.Offset
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.model.CharacterState
import co.znxdnd.echotalk.companion.model.FacialExpression
import co.znxdnd.echotalk.companion.model.LookTarget
import co.znxdnd.echotalk.companion.rig.HandPoseType

/**
 * Bridges weather [CompanionCue] steps onto [LivingCompanionController]'s existing
 * state machine, facial expressions, hand poses, and recovery routines.
 * Preserves physics, collision rules, and anti-stuck behavior without adding a second rig.
 */
class LivingCompanionCueAdapter(
    private val controller: LivingCompanionController,
    @Volatile var batterySaver: Boolean = false,
    private val onCatchSparkle: ((Offset) -> Unit)? = null,
    private val onPuddleSplash: ((Float) -> Unit)? = null
) : CompanionCueSink {

    @Volatile var lastTargetNormalized: Offset = Offset(0.5f, 0.62f)
    private var chaseAlternator: Boolean = false

    override fun perform(cue: CompanionCue) {
        when (cue) {
            CompanionCue.LookUp ->
                controller.requestState(CharacterState.LOOKING_AROUND, FacialExpression.CURIOUS, lookTarget = LookTarget.UP, force = false)
            CompanionCue.FollowWithEyes ->
                controller.requestState(CharacterState.OBSERVING, FacialExpression.CURIOUS, force = false)
            CompanionCue.TiltHead ->
                controller.requestState(CharacterState.OBSERVING, FacialExpression.CURIOUS, lookTarget = LookTarget.LEFT, force = false)
            CompanionCue.SlowTurnHead ->
                controller.requestState(CharacterState.TURNING, FacialExpression.CURIOUS, lookTarget = LookTarget.RIGHT, force = false)
            CompanionCue.ShiftWeight ->
                controller.requestState(CharacterState.BALANCING, FacialExpression.CURIOUS, force = false)
            CompanionCue.HandsOpen -> {
                controller.setHandPoseMode(HandPoseType.OPEN)
                controller.requestState(CharacterState.EXCITED, FacialExpression.EXCITED, force = false)
            }
            CompanionCue.RiseOnToes ->
                controller.requestState(CharacterState.TIPTOEING, FacialExpression.EXCITED, force = false)
            CompanionCue.SmallJump ->
                controller.requestState(
                    if (batterySaver) CharacterState.STANDING_UP else CharacterState.JUMPING,
                    FacialExpression.EXCITED,
                    force = true
                )
            CompanionCue.SoftLand ->
                controller.requestState(
                    if (batterySaver) CharacterState.STANDING_UP else CharacterState.LANDING,
                    FacialExpression.HAPPY,
                    force = true
                )
            is CompanionCue.ReachFor -> {
                val facing = controller.faceTowardNormalizedX(lastTargetNormalized.x)
                val look = if (facing >= 0f) LookTarget.RIGHT else LookTarget.LEFT
                controller.setHandPoseMode(HandPoseType.OPEN)
                controller.requestState(CharacterState.REACHING, FacialExpression.CURIOUS, lookTarget = look, force = true)
            }
            CompanionCue.ReachUpInPlace -> {
                controller.setHandPoseMode(HandPoseType.OPEN)
                controller.requestState(CharacterState.REACHING, FacialExpression.CURIOUS, lookTarget = LookTarget.UP, force = true)
            }
            CompanionCue.Frown ->
                controller.requestState(CharacterState.CONFUSED, FacialExpression.FOCUSED, force = false)
            CompanionCue.WidenEyes ->
                controller.requestState(CharacterState.SURPRISED, FacialExpression.SURPRISED, force = true)
            CompanionCue.InspectCatch -> {
                controller.setHandPoseMode(HandPoseType.GRAB)
                controller.requestState(CharacterState.OBSERVING, FacialExpression.EXCITED, force = false)
            }
            CompanionCue.ProudBounce ->
                controller.requestState(
                    if (batterySaver) CharacterState.STANDING_UP else CharacterState.HOPPING,
                    FacialExpression.PROUD,
                    force = true
                )
            CompanionCue.Chase -> {
                // Alternate playful zig-zag dashes when chasing successive flakes/leaves like a kid
                chaseAlternator = !chaseAlternator
                val chaseX = if (chaseAlternator) {
                    lastTargetNormalized.x
                } else {
                    (1f - lastTargetNormalized.x).coerceIn(0.18f, 0.82f)
                }
                val facing = controller.faceTowardNormalizedX(chaseX)
                val look = if (facing >= 0f) LookTarget.RIGHT else LookTarget.LEFT
                controller.requestState(CharacterState.RUNNING, FacialExpression.EXCITED, lookTarget = look, force = true)
            }
            CompanionCue.Pause ->
                controller.requestState(CharacterState.SURPRISED, FacialExpression.SURPRISED, force = true)
            CompanionCue.BatAtLeaf -> {
                controller.setHandPoseMode(HandPoseType.OPEN)
                controller.requestState(CharacterState.PLAYING, FacialExpression.SMUG, force = true)
            }
            CompanionCue.LookAtRain ->
                controller.requestState(CharacterState.LOOKING_AROUND, FacialExpression.SURPRISED, lookTarget = LookTarget.UP, force = false)
            CompanionCue.Blink -> {
                controller.triggerBlink()
                controller.requestState(CharacterState.OBSERVING, FacialExpression.NEUTRAL, force = false)
            }
            CompanionCue.LeanAway ->
                controller.requestState(CharacterState.RETREATING, FacialExpression.SURPRISED, force = true)
            CompanionCue.ShelterHands -> {
                controller.setHandPoseMode(HandPoseType.OPEN)
                controller.requestState(CharacterState.SHY, FacialExpression.FOCUSED, force = true)
            }
            CompanionCue.Peek ->
                controller.requestState(CharacterState.PEEKING, FacialExpression.CURIOUS, force = true)
            CompanionCue.Shuffle ->
                controller.requestState(CharacterState.WALKING, FacialExpression.NEUTRAL, force = false)
            CompanionCue.Steady ->
                controller.requestState(CharacterState.BALANCING, FacialExpression.FOCUSED, force = false)
            CompanionCue.Shake ->
                controller.requestState(CharacterState.TWIRLING, FacialExpression.HAPPY, force = true)
            CompanionCue.Swat -> {
                controller.setHandPoseMode(HandPoseType.OPEN)
                controller.requestState(CharacterState.PLAYING, FacialExpression.HAPPY, force = true)
            }
            CompanionCue.HoldFlower -> {
                controller.setHandPoseMode(HandPoseType.GRAB)
                controller.requestState(CharacterState.HOLDING, FacialExpression.HAPPY, force = false)
            }
            CompanionCue.BodyTurn ->
                controller.requestState(CharacterState.TURNING, FacialExpression.CURIOUS, force = false)
            CompanionCue.Admire ->
                controller.requestState(CharacterState.OBSERVING, FacialExpression.HAPPY, force = false)
            CompanionCue.TurnToGlow ->
                controller.requestState(CharacterState.TURNING, FacialExpression.HAPPY, force = false)
            CompanionCue.SquintGently ->
                controller.requestState(CharacterState.OBSERVING, FacialExpression.HAPPY, force = false)
            CompanionCue.LiftHead ->
                controller.requestState(CharacterState.STANDING_UP, FacialExpression.PROUD, lookTarget = LookTarget.UP, force = false)
            CompanionCue.Stretch ->
                controller.requestState(
                    if (batterySaver) CharacterState.STANDING_UP else CharacterState.STRETCHING,
                    FacialExpression.HAPPY,
                    force = true
                )
            CompanionCue.Hop ->
                controller.requestState(
                    if (batterySaver) CharacterState.STANDING_UP else CharacterState.HOPPING,
                    FacialExpression.EXCITED,
                    force = true
                )
            CompanionCue.StraightenUp ->
                controller.requestState(CharacterState.STANDING_UP, FacialExpression.HAPPY, force = false)
            CompanionCue.Glance ->
                controller.requestState(CharacterState.OBSERVING, FacialExpression.PROUD, lookTarget = LookTarget.USER, force = false)
            is CompanionCue.CatchPop -> {
                controller.setHandPoseMode(HandPoseType.GRAB)
                controller.requestState(CharacterState.EXCITED, FacialExpression.EXCITED, lookTarget = LookTarget.UP, force = true)
                onCatchSparkle?.invoke(cue.targetNormalized)
            }
            is CompanionCue.PuddleSplash -> {
                controller.requestState(
                    if (batterySaver) CharacterState.STANDING_UP else CharacterState.HOPPING,
                    FacialExpression.EXCITED,
                    lookTarget = LookTarget.CENTER,
                    force = true
                )
                val liveX = controller.uiState.value.anchorNormalizedX.coerceIn(0.10f, 0.90f)
                onPuddleSplash?.invoke(liveX)
            }
            CompanionCue.Settle -> {
                controller.setHandPoseMode(null)
                controller.requestState(CharacterState.IDLE, FacialExpression.NEUTRAL, lookTarget = LookTarget.CENTER, force = true)
            }
        }
    }

    override fun holdStill() {
        controller.setHandPoseMode(null)
        controller.requestState(CharacterState.OBSERVING, FacialExpression.CURIOUS, force = false)
    }

    override fun cancelReactions() {
        controller.setHandPoseMode(null)
        controller.requestState(CharacterState.IDLE, FacialExpression.NEUTRAL, lookTarget = LookTarget.CENTER, force = true)
    }
}
