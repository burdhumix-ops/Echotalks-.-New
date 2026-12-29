package co.znxdnd.echotalk.companion.ruby

import co.znxdnd.echotalk.companion.physics.KinematicsSanitizer
import kotlin.math.PI
import kotlin.math.sin

/**
 * Approved local companion events exposed safely to Ruby's blush and expression controllers.
 * Never reads private messages, contacts, or unrelated user data.
 */
enum class RubyCompanionEvent {
    IDLE,
    HAPPY_REACTION,
    SHY_REACTION,
    PLAYFUL_INTERACTION,
    POSITIVE_COMPANION_REACTION,
    TAP_WAVE,
    SURPRISED_MOMENT,
    SLEEPY_REST,
    TALKING_PULSE,
    CURIOUS_LOOK,
    CALM_RESET
}

enum class RubyMouthShape { CLOSED, NATURAL_SMILE, OPEN_SMILE, TALKING, SURPRISED_O, PLAYFUL }

data class RubyFacialState(
    val blinkClosure: Float = 0f,
    val eyeLookX: Float = 0f,
    val eyeLookY: Float = 0f,
    val eyeSquint: Float = 0f,
    val eyeWide: Float = 0f,
    val browLeft: Float = 0f,  // -1 lower .. +1 raise
    val browRight: Float = 0f,
    val smileOpen: Float = 0.25f,
    val mouthShape: RubyMouthShape = RubyMouthShape.NATURAL_SMILE,
    val mouthOpenAmount: Float = 0.2f,
    val cheekLift: Float = 0f,
    val blushIntensity: Float = 0f,
    val leftCheekBlush: Float = 0f,
    val rightCheekBlush: Float = 0f
) {
    /** Matches RubySkeletonRig.EXTENDED_SHAPE_KEYS order for Filament setMorphWeights(). */
    fun toMorphWeightArray(): FloatArray = floatArrayOf(
        blinkClosure.coerceIn(0f, 1f),
        smileOpen.coerceIn(0f, 1f),
        ((browLeft + browRight) * 0.5f).coerceIn(0f, 1f),
        (-((browLeft + browRight) * 0.5f)).coerceIn(0f, 1f),
        eyeSquint.coerceIn(0f, 1f),
        if (mouthShape == RubyMouthShape.SURPRISED_O) mouthOpenAmount.coerceIn(0f, 1f) else 0f,
        if (mouthShape == RubyMouthShape.TALKING) mouthOpenAmount.coerceIn(0f, 1f) else 0f,
        blushIntensity.coerceIn(0f, 1f)
    )
}

/**
 * Smooth facial cheek blush controller for Ruby (Part 7).
 * Never blushes randomly or constantly — only responds to approved local companion events.
 */
class RubyBlushController {
    var blushIntensity: Float = 0f
        private set
    var leftCheekBlush: Float = 0f
        private set
    var rightCheekBlush: Float = 0f
        private set

    private var targetIntensity = 0f
    private var fadeSpeedPerSec = 1.6f
    private var holdTimerSec = 0f

    fun blushFadeIn(target: Float, durationSec: Float = 0.45f, holdSec: Float = 3.2f) {
        val safeTarget = KinematicsSanitizer.sanitizeFloat(target, 0f, 0f, 0.85f)
        val safeDur = KinematicsSanitizer.sanitizeFloat(durationSec, 0.45f, 0.08f, 3.0f)
        targetIntensity = safeTarget
        fadeSpeedPerSec = (1f / safeDur).coerceIn(0.4f, 12f)
        holdTimerSec = holdSec.coerceIn(0f, 12f)
    }

    fun blushFadeOut(durationSec: Float = 1.4f) {
        val safeDur = KinematicsSanitizer.sanitizeFloat(durationSec, 1.4f, 0.1f, 5.0f)
        targetIntensity = 0f
        fadeSpeedPerSec = (1f / safeDur).coerceIn(0.25f, 8f)
        holdTimerSec = 0f
    }

    fun blushReset() {
        blushIntensity = 0f
        leftCheekBlush = 0f
        rightCheekBlush = 0f
        targetIntensity = 0f
        holdTimerSec = 0f
    }

    fun blushExpressionBlend(event: RubyCompanionEvent) {
        when (event) {
            RubyCompanionEvent.SHY_REACTION -> blushFadeIn(target = 0.72f, durationSec = 0.35f, holdSec = 4.2f)
            RubyCompanionEvent.PLAYFUL_INTERACTION -> blushFadeIn(target = 0.48f, durationSec = 0.40f, holdSec = 3.0f)
            RubyCompanionEvent.POSITIVE_COMPANION_REACTION,
            RubyCompanionEvent.HAPPY_REACTION -> blushFadeIn(target = 0.42f, durationSec = 0.50f, holdSec = 2.8f)
            RubyCompanionEvent.TAP_WAVE -> blushFadeIn(target = 0.38f, durationSec = 0.35f, holdSec = 2.2f)
            RubyCompanionEvent.SLEEPY_REST,
            RubyCompanionEvent.CALM_RESET -> blushFadeOut(durationSec = 1.0f)
            else -> Unit
        }
    }

    fun step(dtSec: Float) {
        val dt = KinematicsSanitizer.sanitizeDt(dtSec, 0.001f, 0.05f)
        if (holdTimerSec > 0f) {
            holdTimerSec -= dt
            if (holdTimerSec <= 0f) {
                blushFadeOut(durationSec = 1.5f)
            }
        }
        val alpha = (dt * fadeSpeedPerSec).coerceIn(0f, 1f)
        blushIntensity = (blushIntensity + (targetIntensity - blushIntensity) * alpha).coerceIn(0f, 0.85f)
        if (blushIntensity < 0.005f && targetIntensity == 0f) blushIntensity = 0f
        // Slight organic asymmetry (left/right cheeks fade in unison with soft warmth).
        leftCheekBlush = blushIntensity
        rightCheekBlush = (blushIntensity * 0.98f).coerceIn(0f, 0.85f)
    }
}

/**
 * Coordinates Ruby's eyes (blink, gaze, squint, wide), independent brows, mouth shapes,
 * cheek lift, and RubyBlushController with smooth blending.
 */
class RubyFacialRigController(
    private val blinkIntervalSec: Float = 3.6f,
    private val blinkDurationSec: Float = 0.16f
) {
    val blushController = RubyBlushController()

    private var elapsedSec = 0f
    private var nextBlinkAtSec = blinkIntervalSec
    private var blinkStartSec = -1f
    private var targetLookX = 0f
    private var targetLookY = 0f
    private var targetSquint = 0f
    private var targetWide = 0f
    private var targetBrowL = 0f
    private var targetBrowR = 0f
    private val lookXDamp = RubySpringBoneSolver.SmoothDampState()
    private val lookYDamp = RubySpringBoneSolver.SmoothDampState()
    private val browLDamp = RubySpringBoneSolver.SmoothDampState()
    private val browRDamp = RubySpringBoneSolver.SmoothDampState()
    private var targetSmileOpen = 0.25f
    private var targetMouthShape = RubyMouthShape.NATURAL_SMILE
    private var targetCheekLift = 0f
    private var isTalking = false

    var currentState: RubyFacialState = RubyFacialState()
        private set

    fun setLookTarget(x: Float, y: Float) {
        targetLookX = KinematicsSanitizer.sanitizeFloat(x, 0f, -1f, 1f)
        targetLookY = KinematicsSanitizer.sanitizeFloat(y, 0f, -1f, 1f)
    }

    fun triggerBlink() {
        blinkStartSec = elapsedSec
        nextBlinkAtSec = elapsedSec + blinkIntervalSec
    }

    fun applyExpressionTargets(
        smileOpen: Float,
        mouthShape: RubyMouthShape,
        browLeft: Float,
        browRight: Float,
        eyeSquint: Float = 0f,
        eyeWide: Float = 0f,
        cheekLift: Float = 0f,
        talking: Boolean = false
    ) {
        targetSmileOpen = smileOpen.coerceIn(0f, 1f)
        targetMouthShape = mouthShape
        targetBrowL = browLeft.coerceIn(-1f, 1f)
        targetBrowR = browRight.coerceIn(-1f, 1f)
        targetSquint = eyeSquint.coerceIn(0f, 1f)
        targetWide = eyeWide.coerceIn(0f, 1f)
        targetCheekLift = cheekLift.coerceIn(0f, 1f)
        isTalking = talking
    }

    fun onCompanionEvent(event: RubyCompanionEvent) {
        blushController.blushExpressionBlend(event)
    }

    fun reset() {
        elapsedSec = 0f
        blinkStartSec = -1f
        nextBlinkAtSec = blinkIntervalSec
        blushController.blushReset()
        targetLookX = 0f
        targetLookY = 0f
        targetSquint = 0f
        targetWide = 0f
        targetBrowL = 0f
        targetBrowR = 0f
        lookXDamp.value = 0f; lookXDamp.velocity = 0f
        lookYDamp.value = 0f; lookYDamp.velocity = 0f
        browLDamp.value = 0f; browLDamp.velocity = 0f
        browRDamp.value = 0f; browRDamp.velocity = 0f
        targetSmileOpen = 0.25f
        targetMouthShape = RubyMouthShape.NATURAL_SMILE
        targetCheekLift = 0f
        isTalking = false
        currentState = RubyFacialState()
    }

    fun step(dtSec: Float, reducedMotion: Boolean): RubyFacialState {
        val dt = KinematicsSanitizer.sanitizeDt(dtSec, 0.001f, 0.05f)
        elapsedSec += dt
        blushController.step(dt)

        val interval = if (reducedMotion) 4.0f else blinkIntervalSec
        if (blinkStartSec < 0f && elapsedSec >= nextBlinkAtSec) {
            blinkStartSec = elapsedSec
            nextBlinkAtSec = elapsedSec + interval
        }
        val blink = if (blinkStartSec >= 0f) {
            val phase = (elapsedSec - blinkStartSec) / blinkDurationSec
            if (phase >= 1f) {
                blinkStartSec = -1f
                0f
            } else {
                sin(phase * PI).toFloat().coerceIn(0f, 1f)
            }
        } else 0f

        val alpha = (dt * 9f).coerceIn(0f, 1f)
        val mouthOpen = if (isTalking && !reducedMotion) {
            (0.28f + 0.55f * ((sin(elapsedSec * 14f) + 1f) * 0.5f)).coerceIn(0f, 1f)
        } else if (targetMouthShape == RubyMouthShape.OPEN_SMILE) {
            0.85f
        } else if (targetMouthShape == RubyMouthShape.SURPRISED_O) {
            0.9f
        } else {
            targetSmileOpen * 0.5f
        }

        currentState = RubyFacialState(
            blinkClosure = blink,
            eyeLookX = RubySpringBoneSolver.smoothDamp(lookXDamp, targetLookX, 0.12f, dt),
            eyeLookY = RubySpringBoneSolver.smoothDamp(lookYDamp, targetLookY, 0.12f, dt),
            eyeSquint = lerp(currentState.eyeSquint, targetSquint, alpha),
            eyeWide = lerp(currentState.eyeWide, targetWide, alpha),
            browLeft = RubySpringBoneSolver.smoothDamp(browLDamp, targetBrowL, 0.16f, dt),
            browRight = RubySpringBoneSolver.smoothDamp(browRDamp, targetBrowR, 0.16f, dt),
            smileOpen = lerp(currentState.smileOpen, targetSmileOpen, alpha),
            mouthShape = targetMouthShape,
            mouthOpenAmount = mouthOpen,
            cheekLift = lerp(currentState.cheekLift, targetCheekLift, alpha),
            blushIntensity = blushController.blushIntensity,
            leftCheekBlush = blushController.leftCheekBlush,
            rightCheekBlush = blushController.rightCheekBlush
        )
        return currentState
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
