package co.znxdnd.echotalk.companion.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import co.znxdnd.echotalk.weather.WeatherKind
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface CompanionCue {
    data object LookUp : CompanionCue
    data object FollowWithEyes : CompanionCue
    data object TiltHead : CompanionCue
    data object SlowTurnHead : CompanionCue
    data object ShiftWeight : CompanionCue
    data object HandsOpen : CompanionCue
    data object RiseOnToes : CompanionCue
    data object SmallJump : CompanionCue
    data object SoftLand : CompanionCue
    data class ReachFor(val target: Offset) : CompanionCue
    data object ReachUpInPlace : CompanionCue
    data object Frown : CompanionCue
    data object WidenEyes : CompanionCue
    data object InspectCatch : CompanionCue
    data object ProudBounce : CompanionCue
    data object Chase : CompanionCue
    data object Pause : CompanionCue
    data object BatAtLeaf : CompanionCue
    data object LookAtRain : CompanionCue
    data object Blink : CompanionCue
    data object LeanAway : CompanionCue
    data object ShelterHands : CompanionCue
    data object Peek : CompanionCue
    data object Shuffle : CompanionCue
    data object Steady : CompanionCue
    data object Shake : CompanionCue
    data object Swat : CompanionCue
    data object HoldFlower : CompanionCue
    data object BodyTurn : CompanionCue
    data object Admire : CompanionCue
    data object TurnToGlow : CompanionCue
    data object SquintGently : CompanionCue
    data object LiftHead : CompanionCue
    data object Stretch : CompanionCue
    data object Hop : CompanionCue
    data object StraightenUp : CompanionCue
    data object Glance : CompanionCue
    data object Settle : CompanionCue
}

data class CueStep(
    val cue: CompanionCue,
    val holdMs: Long,
    val anticipationMs: Long = 0L
)

interface CompanionCueSink {
    fun perform(cue: CompanionCue)
    fun holdStill()
    fun cancelReactions()
}

fun snowPlan(target: Offset?): List<CueStep> = buildList {
    add(CueStep(CompanionCue.LookUp, 400L))
    add(CueStep(CompanionCue.FollowWithEyes, 500L))
    add(CueStep(CompanionCue.TiltHead, 300L))
    add(CueStep(CompanionCue.HandsOpen, 300L))
    add(CueStep(CompanionCue.RiseOnToes, 250L, anticipationMs = 100L))
    add(CueStep(CompanionCue.SmallJump, 350L, anticipationMs = 150L))
    add(CueStep(CompanionCue.SoftLand, 250L))
    if (target != null) {
        add(CueStep(CompanionCue.ReachFor(target), 500L))
        add(CueStep(CompanionCue.Frown, 300L))
        add(CueStep(CompanionCue.ReachFor(target), 500L))
    } else {
        add(CueStep(CompanionCue.ReachUpInPlace, 600L))
    }
    add(CueStep(CompanionCue.WidenEyes, 300L))
    add(CueStep(CompanionCue.InspectCatch, 600L))
    add(CueStep(CompanionCue.ProudBounce, 300L))
    add(CueStep(CompanionCue.Settle, 400L))
}

fun autumnPlan(target: Offset?): List<CueStep> = buildList {
    add(CueStep(CompanionCue.SlowTurnHead, 300L))
    add(CueStep(CompanionCue.ShiftWeight, 300L))
    add(CueStep(CompanionCue.FollowWithEyes, 400L))
    add(CueStep(CompanionCue.Chase, 350L, anticipationMs = 120L))
    add(CueStep(CompanionCue.Pause, 300L))
    add(CueStep(CompanionCue.Chase, 350L, anticipationMs = 120L))
    add(CueStep(CompanionCue.BatAtLeaf, 400L))
    add(CueStep(CompanionCue.FollowWithEyes, 500L))
    add(CueStep(CompanionCue.Settle, 400L))
}

fun rainPlan(): List<CueStep> = listOf(
    CueStep(CompanionCue.LookAtRain, 350L),
    CueStep(CompanionCue.Blink, 150L),
    CueStep(CompanionCue.LeanAway, 400L, anticipationMs = 100L),
    CueStep(CompanionCue.ShelterHands, 500L),
    CueStep(CompanionCue.Peek, 400L),
    CueStep(CompanionCue.Shuffle, 350L, anticipationMs = 100L),
    CueStep(CompanionCue.Steady, 250L),
    CueStep(CompanionCue.LookUp, 350L),
    CueStep(CompanionCue.Shake, 350L),
    CueStep(CompanionCue.Settle, 400L)
)

fun springPlan(target: Offset?): List<CueStep> = buildList {
    add(CueStep(CompanionCue.FollowWithEyes, 500L))
    add(CueStep(CompanionCue.SlowTurnHead, 350L))
    if (target != null) {
        add(CueStep(CompanionCue.ReachFor(target), 500L))
        add(CueStep(CompanionCue.Swat, 350L, anticipationMs = 120L))
    }
    add(CueStep(CompanionCue.FollowWithEyes, 400L))
    add(CueStep(CompanionCue.BodyTurn, 350L))
    add(CueStep(CompanionCue.HoldFlower, 400L))
    add(CueStep(CompanionCue.Admire, 500L))
    add(CueStep(CompanionCue.Settle, 400L))
}

fun summerPlan(): List<CueStep> = listOf(
    CueStep(CompanionCue.TurnToGlow, 350L),
    CueStep(CompanionCue.SquintGently, 300L),
    CueStep(CompanionCue.LiftHead, 250L),
    CueStep(CompanionCue.Stretch, 450L, anticipationMs = 120L),
    CueStep(CompanionCue.Shuffle, 300L),
    CueStep(CompanionCue.Hop, 350L, anticipationMs = 150L),
    CueStep(CompanionCue.SoftLand, 250L),
    CueStep(CompanionCue.StraightenUp, 250L),
    CueStep(CompanionCue.Glance, 400L),
    CueStep(CompanionCue.Settle, 400L)
)

fun reactionPlan(kind: WeatherKind, target: Offset?): List<CueStep> = when (kind) {
    WeatherKind.SNOW -> snowPlan(target)
    WeatherKind.AUTUMN -> autumnPlan(target)
    WeatherKind.RAIN -> rainPlan()
    WeatherKind.SPRING -> springPlan(target)
    WeatherKind.SUMMER -> summerPlan()
}

class ReactionPlayer(
    private val scope: CoroutineScope,
    private val sink: CompanionCueSink
) {
    private var job: Job? = null

    val isPlaying: Boolean get() = job?.isActive == true

    fun play(
        plan: List<CueStep>,
        reduceMotion: Boolean,
        batterySaver: Boolean
    ) {
        job?.cancel()
        job = scope.launch {
            if (reduceMotion) {
                sink.holdStill()
                delay(plan.sumOf { it.holdMs } / 2)
                return@launch
            }
            for (step in plan) {
                val hold = if (batterySaver) step.holdMs / 2 else step.holdMs
                if (step.anticipationMs > 0L) {
                    val anticipation = if (batterySaver) step.anticipationMs / 2 else step.anticipationMs
                    delay(anticipation)
                }
                sink.perform(step.cue)
                delay(hold)
            }
        }
    }

    fun interrupt() {
        job?.cancel()
        job = null
        sink.perform(CompanionCue.Settle)
    }

    fun cancel() {
        job?.cancel()
        job = null
        sink.cancelReactions()
    }
}

fun pickReachTarget(screen: Size, blocked: List<Rect>, rnd: Random = Random(7)): Offset? {
    repeat(12) {
        val candidate = Offset(
            x = rnd.nextFloat() * screen.width,
            y = rnd.nextFloat() * screen.height * 0.55f
        )
        if (blocked.none { it.contains(candidate) }) return candidate
    }
    return null
}

/**
 * Applies deterministic +/-15% hold variation derived from [messageId] while ensuring the
 * combined duration of holds and anticipation stays within the 7-second weather window.
 */
fun varyPlan(plan: List<CueStep>, messageId: String, maxTotalMs: Long = 7_000L): List<CueStep> {
    val rnd = Random(messageId.hashCode().toLong())
    val varied = plan.map { step ->
        val factor = 0.85f + rnd.nextFloat() * 0.30f
        step.copy(holdMs = (step.holdMs * factor).toLong().coerceAtLeast(80L))
    }
    val total = varied.sumOf { it.holdMs + it.anticipationMs }
    if (total <= maxTotalMs) return varied
    val scale = maxTotalMs.toFloat() / total.toFloat()
    return varied.map { step ->
        step.copy(
            holdMs = (step.holdMs * scale).toLong().coerceAtLeast(60L),
            anticipationMs = (step.anticipationMs * scale).toLong()
        )
    }
}
