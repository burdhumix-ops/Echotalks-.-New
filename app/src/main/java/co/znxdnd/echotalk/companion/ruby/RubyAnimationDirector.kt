package co.znxdnd.echotalk.companion.ruby

import co.znxdnd.echotalk.companion.physics.KinematicsSanitizer
import co.znxdnd.echotalk.companion.rig.Euler3D
import co.znxdnd.echotalk.companion.rig.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** All 21 coordinated animation states for Ruby (Part 7 / Part 8). */
enum class RubyAnimState(val priority: Int, val autoDurationSec: Float? = null) {
    IDLE(priority = 1),
    WALKING(priority = 2),
    RUNNING(priority = 2),
    SITTING(priority = 2),
    SLEEPING(priority = 2),
    CRAWLING(priority = 2),
    CLIMBING(priority = 2),
    LOOKING_AROUND(priority = 2, autoDurationSec = 2.1f),
    LISTENING(priority = 3),
    CURIOUS(priority = 3),
    BLINKING(priority = 3, autoDurationSec = 0.24f),
    TALKING(priority = 4),
    HAPPY(priority = 4, autoDurationSec = 2.6f),
    SHY(priority = 4, autoDurationSec = 2.8f),
    WAKING(priority = 5, autoDurationSec = 1.6f),
    SURPRISED(priority = 5, autoDurationSec = 1.4f),
    INTERACTING(priority = 5, autoDurationSec = 1.8f),
    JUMPING(priority = 6, autoDurationSec = 0.50f),
    FALLING(priority = 6, autoDurationSec = 0.35f),
    LANDING(priority = 6, autoDurationSec = 0.42f),
    RECOVERY(priority = 10, autoDurationSec = 0.35f)
}

data class RubyCharacterFrame(
    val state: RubyAnimState = RubyAnimState.IDLE,
    val body: RubyBodyPose = RubyBodyPose(),
    val face: RubyFacialState = RubyFacialState(),
    val ears: RubyEarsPose = RubyEarsPose(),
    val hair: List<HairChainPose> = emptyList()
)

/**
 * Single coordinated animation director for Ruby (Part 8).
 * Drives body skeleton, facial rig, blush controller, 21 curly hair chains, 3-bone soft plush fawn/animal ears,
 * smooth pose crossfading, fixed-timestep (1/60s) physics with interpolation, and recovery.
 */
class RubyAnimationDirector {
    val hairPhysics = RubyHairPhysicsSystem()
    val earPhysics = RubyEarPhysicsSystem()
    val facialRig = RubyFacialRigController()

    private val fixedStepSec = 1f / 60f
    private val maxSubsteps = 4
    private var physicsAccumulatorSec = 0f

    var currentState: RubyAnimState = RubyAnimState.IDLE
        private set
    private var stateElapsedSec = 0f
    private var totalClockSec = 0f

    private var blendFromPose = RubyBodyPose()
    private var blendProgress = 1f
    private var blendDurationSec = 0.22f
    private var lastBodyPose = RubyBodyPose()
    private var prevStepRootY = 0f
    private var isPaused = false

    var latestFrame: RubyCharacterFrame = RubyCharacterFrame(hair = hairPhysics.currentPoses)
        private set

    fun requestState(next: RubyAnimState, force: Boolean = false, blendSec: Float = 0.22f) {
        if (!force && next != currentState && next.priority < currentState.priority) {
            val dur = currentState.autoDurationSec
            if (dur == null || stateElapsedSec < dur) return
        }
        if (next == currentState && !force) return
        blendFromPose = lastBodyPose
        blendProgress = 0f
        blendDurationSec = blendSec.coerceIn(0.06f, 0.8f)
        currentState = next
        stateElapsedSec = 0f
        applyStateEntrySideEffects(next)
    }

    /** Convenience mapper from body action clip names into coordinated states. */
    fun requestActionClip(clipName: String) {
        when (clipName) {
            "Wave" -> {
                onCompanionEvent(RubyCompanionEvent.TAP_WAVE)
                requestState(RubyAnimState.INTERACTING, force = true)
            }
            "Hop", "Jumping" -> requestState(RubyAnimState.JUMPING, force = true)
            "Fall", "Falling" -> requestState(RubyAnimState.FALLING, force = true)
            "Dance", "Happy" -> {
                onCompanionEvent(RubyCompanionEvent.HAPPY_REACTION)
                requestState(RubyAnimState.HAPPY, force = true)
            }
            "Stretch", "Waking" -> requestState(RubyAnimState.WAKING, force = true)
            "Read", "Curious" -> requestState(RubyAnimState.CURIOUS, force = true)
            "LookAround", "LookingAround" -> requestState(RubyAnimState.LOOKING_AROUND, force = true)
            "Blink", "Blinking" -> requestState(RubyAnimState.BLINKING, force = true)
            "Crawl", "Crawling" -> requestState(RubyAnimState.CRAWLING, force = true)
            "Climb", "Climbing" -> requestState(RubyAnimState.CLIMBING, force = true)
            "Walk", "Walking" -> requestState(RubyAnimState.WALKING, force = true)
            "Run", "Running" -> requestState(RubyAnimState.RUNNING, force = true)
            "Sit", "Sitting" -> requestState(RubyAnimState.SITTING, force = true)
            "Sleep", "Sleeping" -> requestState(RubyAnimState.SLEEPING, force = true)
            "Talk", "Talking" -> requestState(RubyAnimState.TALKING, force = true)
            "Listen", "Listening" -> requestState(RubyAnimState.LISTENING, force = true)
            else -> requestState(RubyAnimState.IDLE)
        }
    }

    fun onCompanionEvent(event: RubyCompanionEvent) {
        facialRig.onCompanionEvent(event)
        when (event) {
            RubyCompanionEvent.HAPPY_REACTION,
            RubyCompanionEvent.POSITIVE_COMPANION_REACTION -> requestState(RubyAnimState.HAPPY)
            RubyCompanionEvent.SHY_REACTION -> requestState(RubyAnimState.SHY)
            RubyCompanionEvent.PLAYFUL_INTERACTION -> {
                earPhysics.impulseBoth(verticalVel = -45f, excitePerk = 55f)
                hairPhysics.applyImpulse(verticalVel = -35f, horizontalVel = 24f)
                requestState(RubyAnimState.HAPPY)
            }
            RubyCompanionEvent.TAP_WAVE -> {
                earPhysics.twitchLeft()
                hairPhysics.applyImpulse(verticalVel = -22f, horizontalVel = 18f)
                requestState(RubyAnimState.INTERACTING, force = true)
            }
            RubyCompanionEvent.SURPRISED_MOMENT -> {
                earPhysics.impulseBoth(verticalVel = -65f, excitePerk = 70f)
                hairPhysics.applyImpulse(verticalVel = -55f, horizontalVel = 0f)
                requestState(RubyAnimState.SURPRISED, force = true)
            }
            RubyCompanionEvent.SLEEPY_REST -> requestState(RubyAnimState.SLEEPING)
            RubyCompanionEvent.TALKING_PULSE -> requestState(RubyAnimState.TALKING)
            RubyCompanionEvent.CURIOUS_LOOK -> {
                earPhysics.twitchLeft()
                requestState(RubyAnimState.CURIOUS)
            }
            RubyCompanionEvent.CALM_RESET -> requestState(RubyAnimState.IDLE, force = true)
            RubyCompanionEvent.IDLE -> Unit
        }
    }

    fun setLookTarget(x: Float, y: Float) {
        facialRig.setLookTarget(x, y)
    }

    fun setPaused(paused: Boolean) {
        if (isPaused && !paused) {
            reactivate()
        }
        isPaused = paused
    }

    fun reactivate() {
        physicsAccumulatorSec = 0f
        blendFromPose = RubyPhysicsRecovery.characterReactivation(hairPhysics, earPhysics, facialRig)
        lastBodyPose = blendFromPose
        blendProgress = 1f
        prevStepRootY = 0f
        currentState = RubyAnimState.IDLE
        stateElapsedSec = 0f
        latestFrame = RubyCharacterFrame(
            state = currentState,
            body = lastBodyPose,
            face = facialRig.currentState,
            ears = earPhysics.currentPose,
            hair = hairPhysics.currentPoses
        )
    }

    fun triggerJumpSequence() {
        requestState(RubyAnimState.JUMPING, force = true, blendSec = 0.12f)
    }

    fun step(dtSec: Float, reducedMotion: Boolean): RubyCharacterFrame {
        if (isPaused) return latestFrame
        val dt = KinematicsSanitizer.sanitizeDt(dtSec, 0.001f, 0.05f)
        totalClockSec += dt
        stateElapsedSec += dt

        // Stuck transient state guard
        val recovered = RubyPhysicsRecovery.animationStateRecovery(currentState, stateElapsedSec)
        if (recovered != currentState) {
            requestState(recovered, force = true)
        }

        // Coordinated automatic state transitions (e.g. Jump -> Land -> Idle)
        advanceStateMachine()

        // Blend target pose smoothly
        val targetPose = sampleBodyPose(currentState, stateElapsedSec, totalClockSec, reducedMotion)
        if (blendProgress < 1f) {
            blendProgress = (blendProgress + dt / blendDurationSec).coerceIn(0f, 1f)
        }
        val smoothT = blendProgress * blendProgress * (3f - 2f * blendProgress) // smoothstep
        val rawBody = blendFromPose.lerpTo(targetPose, smoothT)
        val safeBody = RubyPhysicsRecovery.jointLimitRecovery(rawBody)
        lastBodyPose = safeBody

        // Apply facial targets for active state
        applyExpressionForState(currentState)
        val faceState = facialRig.step(dt, reducedMotion)

        // Fixed-timestep physics update for hair & ears (with bounded catch-up substeps)
        val earTargets = earTargetsForState(currentState)
        if (reducedMotion) {
            hairPhysics.stepFixed(fixedStepSec, safeBody.head, 0f, 0f, reducedMotion = true)
            earPhysics.stepFixed(fixedStepSec, earTargets.first, earTargets.second, 0f, reducedMotion = true)
        } else {
            physicsAccumulatorSec = (physicsAccumulatorSec + dt).coerceAtMost(fixedStepSec * maxSubsteps)
            var substeps = 0
            while (physicsAccumulatorSec >= fixedStepSec && substeps < maxSubsteps) {
                hairPhysics.stepFixed(
                    fixedDtSec = fixedStepSec,
                    headEuler = safeBody.head,
                    rootX = safeBody.rootOffset.x,
                    rootY = safeBody.rootOffset.y,
                    reducedMotion = false
                )
                earPhysics.stepFixed(
                    fixedDtSec = fixedStepSec,
                    targetLeftDeg = earTargets.first,
                    targetRightDeg = earTargets.second,
                    headRollDeg = safeBody.head.rollDeg,
                    reducedMotion = false
                )
                physicsAccumulatorSec -= fixedStepSec
                substeps++
            }
        }

        prevStepRootY = safeBody.rootOffset.y
        val safeHair = RubyPhysicsRecovery.collisionRecovery(hairPhysics.currentPoses)
        val safeEars = RubyPhysicsRecovery.collisionRecovery(earPhysics.currentPose)
        latestFrame = RubyCharacterFrame(
            state = currentState,
            body = safeBody,
            face = faceState,
            ears = safeEars,
            hair = safeHair
        )
        return latestFrame
    }

    private fun advanceStateMachine() {
        val dur = currentState.autoDurationSec ?: return
        if (stateElapsedSec >= dur) {
            when (currentState) {
                RubyAnimState.JUMPING -> requestState(RubyAnimState.FALLING, force = true, blendSec = 0.08f)
                RubyAnimState.FALLING -> requestState(RubyAnimState.LANDING, force = true, blendSec = 0.08f)
                else -> requestState(RubyAnimState.IDLE, force = true, blendSec = 0.28f)
            }
        }
    }

    private fun applyStateEntrySideEffects(state: RubyAnimState) {
        when (state) {
            RubyAnimState.JUMPING -> {
                hairPhysics.applyImpulse(verticalVel = -85f, horizontalVel = 0f)
                earPhysics.impulseBoth(verticalVel = -75f, excitePerk = 40f)
            }
            RubyAnimState.FALLING -> {
                hairPhysics.applyImpulse(verticalVel = -65f, horizontalVel = 0f)
                earPhysics.impulseBoth(verticalVel = -45f, excitePerk = 28f)
            }
            RubyAnimState.LANDING -> {
                hairPhysics.applyImpulse(verticalVel = 95f, horizontalVel = 0f)
                earPhysics.impulseBoth(verticalVel = 85f, excitePerk = -25f)
            }
            RubyAnimState.BLINKING -> {
                facialRig.triggerBlink()
            }
            RubyAnimState.HAPPY -> {
                hairPhysics.applyImpulse(verticalVel = -25f, horizontalVel = 22f)
                earPhysics.impulseBoth(verticalVel = -15f, excitePerk = 45f)
            }
            RubyAnimState.SHY -> {
                facialRig.blushController.blushExpressionBlend(RubyCompanionEvent.SHY_REACTION)
            }
            RubyAnimState.SURPRISED -> {
                earPhysics.impulseBoth(verticalVel = -50f, excitePerk = 65f)
            }
            RubyAnimState.RECOVERY -> {
                RubyPhysicsRecovery.physicsReset(hairPhysics, earPhysics, facialRig)
            }
            else -> Unit
        }
    }

    private fun applyExpressionForState(state: RubyAnimState) {
        when (state) {
            RubyAnimState.IDLE -> facialRig.applyExpressionTargets(0.28f, RubyMouthShape.NATURAL_SMILE, 0.05f, 0.05f)
            RubyAnimState.WALKING, RubyAnimState.RUNNING -> facialRig.applyExpressionTargets(0.45f, RubyMouthShape.NATURAL_SMILE, 0.15f, 0.15f)
            RubyAnimState.CRAWLING, RubyAnimState.CLIMBING -> facialRig.applyExpressionTargets(0.32f, RubyMouthShape.PLAYFUL, 0.25f, 0.25f)
            RubyAnimState.LOOKING_AROUND -> {
                facialRig.setLookTarget(sin(stateElapsedSec * 3.0f) * 0.85f, 0.08f)
                facialRig.applyExpressionTargets(0.35f, RubyMouthShape.PLAYFUL, 0.3f, 0.15f)
            }
            RubyAnimState.BLINKING -> facialRig.applyExpressionTargets(0.28f, RubyMouthShape.NATURAL_SMILE, 0.05f, 0.05f)
            RubyAnimState.JUMPING -> facialRig.applyExpressionTargets(0.8f, RubyMouthShape.OPEN_SMILE, 0.45f, 0.45f, eyeWide = 0.4f)
            RubyAnimState.FALLING -> facialRig.applyExpressionTargets(0.45f, RubyMouthShape.SURPRISED_O, 0.55f, 0.55f, eyeWide = 0.55f)
            RubyAnimState.LANDING -> facialRig.applyExpressionTargets(0.55f, RubyMouthShape.PLAYFUL, 0.1f, 0.1f, eyeSquint = 0.3f)
            RubyAnimState.SITTING -> facialRig.applyExpressionTargets(0.25f, RubyMouthShape.NATURAL_SMILE, 0f, 0f)
            RubyAnimState.SLEEPING -> facialRig.applyExpressionTargets(0.05f, RubyMouthShape.CLOSED, -0.25f, -0.25f, eyeSquint = 0.9f)
            RubyAnimState.WAKING -> facialRig.applyExpressionTargets(0.4f, RubyMouthShape.SURPRISED_O, 0.35f, 0.35f)
            RubyAnimState.TALKING -> facialRig.applyExpressionTargets(0.5f, RubyMouthShape.TALKING, 0.2f, 0.2f, talking = true)
            RubyAnimState.LISTENING -> facialRig.applyExpressionTargets(0.32f, RubyMouthShape.NATURAL_SMILE, 0.25f, 0.15f)
            RubyAnimState.HAPPY -> facialRig.applyExpressionTargets(0.9f, RubyMouthShape.OPEN_SMILE, 0.35f, 0.35f, eyeSquint = 0.35f, cheekLift = 0.6f)
            RubyAnimState.CURIOUS -> facialRig.applyExpressionTargets(0.35f, RubyMouthShape.PLAYFUL, 0.45f, -0.05f)
            RubyAnimState.SURPRISED -> facialRig.applyExpressionTargets(0.7f, RubyMouthShape.SURPRISED_O, 0.85f, 0.85f, eyeWide = 0.85f)
            RubyAnimState.SHY -> facialRig.applyExpressionTargets(0.38f, RubyMouthShape.NATURAL_SMILE, -0.1f, 0.15f, eyeSquint = 0.2f, cheekLift = 0.5f)
            RubyAnimState.INTERACTING -> facialRig.applyExpressionTargets(0.82f, RubyMouthShape.OPEN_SMILE, 0.3f, 0.3f, cheekLift = 0.4f)
            RubyAnimState.RECOVERY -> facialRig.applyExpressionTargets(0.2f, RubyMouthShape.CLOSED, 0f, 0f)
        }
    }

    private fun earTargetsForState(state: RubyAnimState): Pair<Float, Float> = when (state) {
        RubyAnimState.HAPPY, RubyAnimState.INTERACTING -> 9f to -9f
        RubyAnimState.SURPRISED, RubyAnimState.JUMPING, RubyAnimState.FALLING -> 13f to -13f
        RubyAnimState.CURIOUS, RubyAnimState.LISTENING, RubyAnimState.LOOKING_AROUND -> 8f to -2f
        RubyAnimState.SHY, RubyAnimState.SLEEPING, RubyAnimState.LANDING -> -8f to 8f
        else -> 2f to -2f
    }

    private fun sampleBodyPose(state: RubyAnimState, t: Float, globalT: Float, reducedMotion: Boolean): RubyBodyPose {
        if (reducedMotion) return RubyBodyPose()
        val breath = sin(globalT * 2.0f)
        return when (state) {
            RubyAnimState.IDLE -> RubyBodyPose(
                spine01 = Euler3D(pitchDeg = breath * 1.2f),
                chest = Euler3D(pitchDeg = breath * 1.5f),
                head = Euler3D(pitchDeg = breath * 1.1f, rollDeg = sin(globalT * 0.7f) * 2.0f),
                leftUpperArm = Euler3D(rollDeg = 8f + breath * 1.5f),
                rightUpperArm = Euler3D(rollDeg = -8f - breath * 1.5f)
            )
            RubyAnimState.WALKING -> {
                val stride = sin(globalT * 6.5f)
                RubyBodyPose(
                    rootOffset = Vec3(0f, abs(stride) * 0.04f, 0f),
                    pelvis = Euler3D(yawDeg = stride * 6f),
                    spine01 = Euler3D(pitchDeg = 4f),
                    leftLeg = Euler3D(pitchDeg = stride * 24f),
                    leftKnee = Euler3D(pitchDeg = (-stride * 18f).coerceAtLeast(0f)),
                    rightLeg = Euler3D(pitchDeg = -stride * 24f),
                    rightKnee = Euler3D(pitchDeg = (stride * 18f).coerceAtLeast(0f)),
                    leftUpperArm = Euler3D(pitchDeg = -stride * 22f, rollDeg = 10f),
                    leftElbow = Euler3D(pitchDeg = 18f),
                    rightUpperArm = Euler3D(pitchDeg = stride * 22f, rollDeg = -10f),
                    rightElbow = Euler3D(pitchDeg = 18f)
                )
            }
            RubyAnimState.RUNNING -> {
                val stride = sin(globalT * 11.0f)
                RubyBodyPose(
                    rootOffset = Vec3(0f, abs(stride) * 0.09f, 0f),
                    spine01 = Euler3D(pitchDeg = 11f),
                    spine02 = Euler3D(pitchDeg = 5f),
                    leftLeg = Euler3D(pitchDeg = stride * 42f),
                    leftKnee = Euler3D(pitchDeg = (-stride * 38f).coerceAtLeast(5f)),
                    rightLeg = Euler3D(pitchDeg = -stride * 42f),
                    rightKnee = Euler3D(pitchDeg = (stride * 38f).coerceAtLeast(5f)),
                    leftUpperArm = Euler3D(pitchDeg = -stride * 36f, rollDeg = 12f),
                    leftElbow = Euler3D(pitchDeg = 42f),
                    rightUpperArm = Euler3D(pitchDeg = stride * 36f, rollDeg = -12f),
                    rightElbow = Euler3D(pitchDeg = 42f)
                )
            }
            RubyAnimState.JUMPING -> {
                val p = (t / (state.autoDurationSec ?: 0.50f)).coerceIn(0f, 1f)
                val arc = sin(p * PI * 0.5).toFloat()
                RubyBodyPose(
                    rootOffset = Vec3(0f, arc * 0.42f, 0f),
                    spine01 = Euler3D(pitchDeg = -6f * arc),
                    leftUpperArm = Euler3D(rollDeg = 48f * arc),
                    rightUpperArm = Euler3D(rollDeg = -48f * arc),
                    leftLeg = Euler3D(pitchDeg = -18f * arc),
                    leftKnee = Euler3D(pitchDeg = 28f * arc),
                    rightLeg = Euler3D(pitchDeg = -18f * arc),
                    rightKnee = Euler3D(pitchDeg = 28f * arc),
                    squashX = (1f - arc * 0.08f).coerceIn(0.88f, 1.12f),
                    stretchY = (1f + arc * 0.12f).coerceIn(0.88f, 1.14f)
                )
            }
            RubyAnimState.FALLING -> {
                val p = (t / (state.autoDurationSec ?: 0.35f)).coerceIn(0f, 1f)
                val drop = cos(p * PI * 0.5).toFloat()
                RubyBodyPose(
                    rootOffset = Vec3(0f, 0.42f * drop, 0f),
                    spine01 = Euler3D(pitchDeg = 5f),
                    leftUpperArm = Euler3D(pitchDeg = -20f, rollDeg = 62f),
                    rightUpperArm = Euler3D(pitchDeg = -20f, rollDeg = -62f),
                    leftLeg = Euler3D(pitchDeg = -10f),
                    leftKnee = Euler3D(pitchDeg = 18f),
                    rightLeg = Euler3D(pitchDeg = -10f),
                    rightKnee = Euler3D(pitchDeg = 18f),
                    squashX = 0.94f,
                    stretchY = 1.07f
                )
            }
            RubyAnimState.CRAWLING -> {
                val crawl = sin(globalT * 5.2f)
                RubyBodyPose(
                    rootOffset = Vec3(0f, -0.18f, 0f),
                    spine01 = Euler3D(pitchDeg = 28f),
                    neck = Euler3D(pitchDeg = -18f),
                    head = Euler3D(pitchDeg = -10f),
                    leftUpperArm = Euler3D(pitchDeg = -52f + crawl * 24f, rollDeg = 14f),
                    leftElbow = Euler3D(pitchDeg = 18f),
                    rightUpperArm = Euler3D(pitchDeg = -52f - crawl * 24f, rollDeg = -14f),
                    rightElbow = Euler3D(pitchDeg = 18f),
                    leftLeg = Euler3D(pitchDeg = -36f - crawl * 18f),
                    leftKnee = Euler3D(pitchDeg = 72f),
                    rightLeg = Euler3D(pitchDeg = -36f + crawl * 18f),
                    rightKnee = Euler3D(pitchDeg = 72f)
                )
            }
            RubyAnimState.CLIMBING -> {
                val climb = sin(globalT * 5.5f)
                RubyBodyPose(
                    rootOffset = Vec3(0f, 0.04f + abs(climb) * 0.05f, 0f),
                    spine01 = Euler3D(pitchDeg = 12f),
                    leftUpperArm = Euler3D(pitchDeg = -75f + climb * 32f, rollDeg = 16f),
                    leftElbow = Euler3D(pitchDeg = 42f - climb * 16f),
                    rightUpperArm = Euler3D(pitchDeg = -75f - climb * 32f, rollDeg = -16f),
                    rightElbow = Euler3D(pitchDeg = 42f + climb * 16f),
                    leftLeg = Euler3D(pitchDeg = -28f - climb * 20f),
                    leftKnee = Euler3D(pitchDeg = 46f + climb * 18f),
                    rightLeg = Euler3D(pitchDeg = -28f + climb * 20f),
                    rightKnee = Euler3D(pitchDeg = 46f - climb * 18f)
                )
            }
            RubyAnimState.LOOKING_AROUND -> {
                val scan = sin(t * 3.0f)
                RubyBodyPose(
                    head = Euler3D(pitchDeg = -3f, yawDeg = scan * 22f, rollDeg = scan * 4f),
                    chest = Euler3D(yawDeg = scan * 6f)
                )
            }
            RubyAnimState.BLINKING -> RubyBodyPose(
                spine01 = Euler3D(pitchDeg = breath * 1.1f),
                head = Euler3D(pitchDeg = 1.5f)
            )
            RubyAnimState.LANDING -> {
                val p = (t / (state.autoDurationSec ?: 0.42f)).coerceIn(0f, 1f)
                val sq = (1f - p) * cos(p * PI * 0.5).toFloat()
                RubyBodyPose(
                    rootOffset = Vec3(0f, -sq * 0.06f, 0f),
                    spine01 = Euler3D(pitchDeg = sq * 8f),
                    leftKnee = Euler3D(pitchDeg = sq * 26f),
                    rightKnee = Euler3D(pitchDeg = sq * 26f),
                    squashX = 1f + sq * 0.12f,
                    stretchY = 1f - sq * 0.12f
                )
            }
            RubyAnimState.SITTING -> RubyBodyPose(
                rootOffset = Vec3(0f, -0.14f, 0f),
                leftLeg = Euler3D(pitchDeg = -75f),
                leftKnee = Euler3D(pitchDeg = 75f),
                rightLeg = Euler3D(pitchDeg = -75f),
                rightKnee = Euler3D(pitchDeg = 75f)
            )
            RubyAnimState.SLEEPING -> RubyBodyPose(
                spine01 = Euler3D(pitchDeg = 8f),
                head = Euler3D(pitchDeg = 14f, rollDeg = 8f)
            )
            RubyAnimState.WAKING -> RubyBodyPose(
                spine01 = Euler3D(pitchDeg = -6f * sin(t * 2.2f)),
                leftUpperArm = Euler3D(rollDeg = 42f),
                rightUpperArm = Euler3D(rollDeg = -42f)
            )
            RubyAnimState.TALKING -> RubyBodyPose(
                head = Euler3D(pitchDeg = sin(globalT * 5.0f) * 3f, yawDeg = sin(globalT * 2.2f) * 5f),
                rightUpperArm = Euler3D(pitchDeg = -18f, rollDeg = -16f),
                rightElbow = Euler3D(pitchDeg = 28f + sin(globalT * 6f) * 10f)
            )
            RubyAnimState.LISTENING -> RubyBodyPose(
                head = Euler3D(pitchDeg = 4f, rollDeg = 8f)
            )
            RubyAnimState.HAPPY -> RubyBodyPose(
                rootOffset = Vec3(0f, abs(sin(globalT * 6.0f)) * 0.08f, 0f),
                pelvis = Euler3D(rollDeg = sin(globalT * 4.5f) * 6f),
                leftUpperArm = Euler3D(rollDeg = 28f + sin(globalT * 6f) * 14f),
                rightUpperArm = Euler3D(rollDeg = -28f - sin(globalT * 6f) * 14f)
            )
            RubyAnimState.CURIOUS -> RubyBodyPose(
                head = Euler3D(pitchDeg = -4f, rollDeg = 12f),
                spine02 = Euler3D(rollDeg = 4f)
            )
            RubyAnimState.SURPRISED -> RubyBodyPose(
                rootOffset = Vec3(0f, 0.06f, 0f),
                spine01 = Euler3D(pitchDeg = -8f),
                leftUpperArm = Euler3D(rollDeg = 35f),
                rightUpperArm = Euler3D(rollDeg = -35f)
            )
            RubyAnimState.SHY -> RubyBodyPose(
                spine01 = Euler3D(pitchDeg = 6f),
                head = Euler3D(pitchDeg = 8f, yawDeg = -10f, rollDeg = -6f),
                leftUpperArm = Euler3D(pitchDeg = -16f, rollDeg = -8f),
                rightUpperArm = Euler3D(pitchDeg = -16f, rollDeg = 8f)
            )
            RubyAnimState.INTERACTING -> RubyBodyPose(
                rightUpperArm = Euler3D(pitchDeg = -18f, rollDeg = -95f),
                rightElbow = Euler3D(pitchDeg = 32f + sin(globalT * 10f) * 20f),
                head = Euler3D(rollDeg = -6f)
            )
            RubyAnimState.RECOVERY -> RubyBodyPose()
        }
    }
}
