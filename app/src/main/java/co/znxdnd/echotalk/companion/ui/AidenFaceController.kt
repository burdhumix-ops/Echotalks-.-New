package co.znxdnd.echotalk.companion.ui

import kotlin.math.PI
import kotlin.math.sin

/**
 * Pure morph-weight controller for Aiden's 3D facial shape keys.
 * Order matches the GLB shape key array: Basis(implied), Blink, Smile, Open, BrowRaise, BrowFrown.
 */
data class AidenMorphWeights(
    val blink: Float = 0f,
    val smile: Float = 0.22f,
    val open: Float = 0f,
    val browRaise: Float = 0f,
    val browFrown: Float = 0f
) {
    fun toFloatArray(): FloatArray = floatArrayOf(
        blink.coerceIn(0f, 1f),
        smile.coerceIn(0f, 1f),
        open.coerceIn(0f, 1f),
        browRaise.coerceIn(0f, 1f),
        browFrown.coerceIn(0f, 1f)
    )
}

class AidenFaceController(
    private val blinkIntervalSec: Float = 3.6f,
    private val blinkDurationSec: Float = 0.18f
) {
    private var elapsedSec = 0f
    private var nextBlinkAtSec = blinkIntervalSec
    private var blinkStartSec = -1f
    private var targetSmile = 0.24f
    private var targetOpen = 0f
    private var targetBrowRaise = 0f
    private var targetBrowFrown = 0f

    var currentWeights: AidenMorphWeights = AidenMorphWeights()
        private set

    fun setMoodTargets(
        smile: Float = targetSmile,
        open: Float = targetOpen,
        browRaise: Float = targetBrowRaise,
        browFrown: Float = targetBrowFrown
    ) {
        targetSmile = smile.coerceIn(0f, 1f)
        targetOpen = open.coerceIn(0f, 1f)
        targetBrowRaise = browRaise.coerceIn(0f, 1f)
        targetBrowFrown = browFrown.coerceIn(0f, 1f)
    }

    fun step(dtSec: Float): AidenMorphWeights {
        val safeDt = dtSec.coerceIn(0f, 0.1f)
        elapsedSec += safeDt

        if (blinkStartSec < 0f && elapsedSec >= nextBlinkAtSec) {
            blinkStartSec = elapsedSec
            nextBlinkAtSec = elapsedSec + blinkIntervalSec
        }

        val blink = if (blinkStartSec >= 0f) {
            val phase = (elapsedSec - blinkStartSec) / blinkDurationSec
            if (phase >= 1f) {
                blinkStartSec = -1f
                0f
            } else {
                sin(phase * PI).toFloat().coerceIn(0f, 1f)
            }
        } else {
            0f
        }

        val gentleSmileBreath = (0.04f * sin(elapsedSec * 1.1f)).coerceIn(-0.04f, 0.04f)
        val lerp = (safeDt * 8f).coerceIn(0f, 1f)
        currentWeights = AidenMorphWeights(
            blink = blink,
            smile = lerpValue(currentWeights.smile, (targetSmile + gentleSmileBreath).coerceIn(0f, 1f), lerp),
            open = lerpValue(currentWeights.open, targetOpen, lerp),
            browRaise = lerpValue(currentWeights.browRaise, targetBrowRaise, lerp),
            browFrown = lerpValue(currentWeights.browFrown, targetBrowFrown, lerp)
        )
        return currentWeights
    }

    private fun lerpValue(from: Float, to: Float, alpha: Float): Float = from + (to - from) * alpha
}
