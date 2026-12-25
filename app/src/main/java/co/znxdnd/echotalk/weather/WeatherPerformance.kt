package co.znxdnd.echotalk.weather

import android.app.ActivityManager
import android.content.Context
import kotlin.math.roundToInt

enum class EffectIntensity(val factor: Float, val label: String) {
    LOW(0.5f, "Low"),
    NORMAL(1f, "Normal"),
    HIGH(1.5f, "High")
}

enum class DeviceTier(val factor: Float) {
    LOW(0.5f),
    MID(1f),
    HIGH(1.4f)
}

object ParticleBudget {
    private const val BASE = 90
    const val REDUCE_MOTION_STATIC_COUNT = 12

    fun count(
        intensity: EffectIntensity,
        batterySaver: Boolean,
        reduceMotion: Boolean,
        tier: DeviceTier
    ): Int {
        if (reduceMotion) return 0
        val saver = if (batterySaver) 0.5f else 1f
        return (BASE * intensity.factor * tier.factor * saver).roundToInt().coerceIn(0, 200)
    }

    /** Count used for rendering the single static frame when reduced motion is enabled. */
    fun displayCount(
        intensity: EffectIntensity,
        batterySaver: Boolean,
        reduceMotion: Boolean,
        tier: DeviceTier
    ): Int = if (reduceMotion) REDUCE_MOTION_STATIC_COUNT else count(intensity, batterySaver, false, tier)
}

fun deviceTier(context: Context): DeviceTier {
    val manager = context.getSystemService(ActivityManager::class.java) ?: return DeviceTier.MID
    return when {
        manager.isLowRamDevice -> DeviceTier.LOW
        manager.memoryClass >= 256 -> DeviceTier.HIGH
        else -> DeviceTier.MID
    }
}

class FrameGovernor(private val onBudgetChanged: (Float) -> Unit) {
    private var sumMs = 0f
    private var frames = 0
    private var budget = 1f

    val currentBudget: Float get() = budget

    fun onFrame(dtMs: Float) {
        sumMs += dtMs
        frames++
        if (frames == 60) {
            val average = sumMs / frames
            budget = when {
                average > 24f -> (budget * 0.7f).coerceAtLeast(0.3f)
                average < 17f -> (budget * 1.1f).coerceAtMost(1f)
                else -> budget
            }
            onBudgetChanged(budget)
            sumMs = 0f
            frames = 0
        }
    }
}
