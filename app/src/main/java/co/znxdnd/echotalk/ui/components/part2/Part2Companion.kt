package co.znxdnd.echotalk.ui.components.part2

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class OnsetBeatDetector(
    private val windowSamples: Int = 1024,
    private val historySize: Int = 43,
    private val threshold: Float = 1.5f,
    private val refractoryMs: Long = 250L
) {
    private val history = ArrayDeque<Float>()
    private var accumulator = 0f
    private var count = 0
    private var lastBeatMs = Long.MIN_VALUE

    // Feed 16-bit PCM samples. Returns true when a beat lands in this block.
    fun feed(samples: ShortArray, nowMs: Long): Boolean {
        var beat = false
        for (sample in samples) {
            val v = sample / 32768f
            accumulator += v * v
            count++
            if (count == windowSamples) {
                val energy = accumulator / windowSamples
                accumulator = 0f
                count = 0
                val average = if (history.isEmpty()) energy else history.average().toFloat()
                if (history.size == historySize) history.removeFirst()
                history.addLast(energy)
                if (energy > average * threshold && average > 1e-6f && nowMs - lastBeatMs > refractoryMs) {
                    lastBeatMs = nowMs
                    beat = true
                }
            }
        }
        return beat
    }
}

// Tempo from the last beats. Returns null until there are enough beats.
fun bpmFromBeats(beatTimesMs: List<Long>): Int? {
    if (beatTimesMs.size < 4) return null
    val intervals = beatTimesMs.zipWithNext { a, b -> (b - a).toDouble() }.filter { it in 250.0..1000.0 }
    if (intervals.isEmpty()) return null
    val median = intervals.sorted()[intervals.size / 2]
    return (60_000.0 / median).roundToInt()
}

data class DanceStep(
    val id: String,
    val name: String,
    val beats: Int,
    val minBpm: Int,
    val maxBpm: Int,
    val poses: List<String>
)

fun pickDanceStep(bpm: Int, library: List<DanceStep>, lastId: String?): DanceStep =
    library.filter { bpm in it.minBpm..it.maxBpm && it.id != lastId }.randomOrNull() ?: library.first()

val PART2_DANCE_LIBRARY: List<DanceStep> = listOf(
    DanceStep("slow_sway", "Slow Sway", 4, 60, 95, listOf("left", "center", "right", "center")),
    DanceStep("body_roll", "Body Roll", 8, 65, 110, listOf("chest_out", "wave_mid", "hips_back", "reset")),
    DanceStep("arm_wave", "Arm Wave", 8, 70, 115, listOf("l_up", "l_mid", "r_mid", "r_up")),
    DanceStep("shoulder_bounce", "Shoulder Bounce", 4, 75, 125, listOf("l_drop", "r_drop")),
    DanceStep("hip_bounce", "Hip Bounce", 4, 80, 130, listOf("hip_l", "hip_r")),
    DanceStep("two_step", "Two Step", 4, 80, 130, listOf("step_l", "tap_r", "step_r", "tap_l")),
    DanceStep("side_shuffle", "Side Shuffle", 8, 95, 145, listOf("slide_l", "hop", "slide_r", "hop")),
    DanceStep("heel_toe", "Heel Toe", 8, 90, 135, listOf("heel_l", "toe_r", "heel_r", "toe_l")),
    DanceStep("spin_left", "Spin Left", 4, 95, 150, listOf("prep", "turn_90", "turn_180", "land")),
    DanceStep("spin_right", "Spin Right", 4, 95, 150, listOf("prep", "turn_270", "turn_360", "land")),
    DanceStep("freeze_star", "Freeze Star", 4, 80, 170, listOf("hit_star", "hold")),
    DanceStep("freeze_lean", "Freeze Lean", 4, 75, 160, listOf("hit_lean", "hold")),
    DanceStep("chest_pop", "Chest Pop", 4, 90, 140, listOf("pop_in", "pop_out")),
    DanceStep("jazz_square", "Jazz Square", 8, 85, 130, listOf("cross", "back", "side", "front")),
    DanceStep("grapevine", "Grapevine", 8, 90, 135, listOf("side", "behind", "side", "tap")),
    DanceStep("moon_slide", "Moon Slide", 8, 70, 115, listOf("glide_l", "glide_r")),
    DanceStep("windmill_arms", "Windmill Arms", 8, 100, 160, listOf("arc_up", "arc_out", "arc_down", "arc_in")),
    DanceStep("clap_groove", "Clap Groove", 4, 95, 150, listOf("open", "clap")),
    DanceStep("skate_glide", "Skate Glide", 8, 85, 125, listOf("push_l", "glide_l", "push_r", "glide_r")),
    DanceStep("knee_bounce", "Knee Bounce", 4, 90, 145, listOf("dip", "rise")),
    DanceStep("cross_step", "Cross Step", 8, 95, 145, listOf("cross_l", "open", "cross_r", "open")),
    DanceStep("head_nod", "Head Nod", 4, 60, 120, listOf("nod_down", "nod_up")),
    DanceStep("wrist_roll", "Wrist Roll", 4, 70, 130, listOf("roll_in", "roll_out")),
    DanceStep("point_up", "Point Up", 4, 100, 165, listOf("l_point", "r_point")),
    DanceStep("hop_turn", "Hop Turn", 8, 115, 175, listOf("crouch", "hop_spin", "land", "pose")),
    DanceStep("fast_shuffle", "Fast Shuffle", 8, 125, 180, listOf("kick_l", "back_r", "kick_r", "back_l")),
    DanceStep("sprint_pump", "Sprint Pump", 8, 130, 185, listOf("drive_l", "drive_r")),
    DanceStep("twist_low", "Twist Low", 8, 100, 155, listOf("twist_l", "twist_r")),
    DanceStep("wave_floor", "Wave Floor", 16, 65, 110, listOf("rise", "sweep_l", "sweep_r", "dip")),
    DanceStep("victory_pose", "Victory Pose", 4, 80, 180, listOf("hands_up", "freeze")),
    DanceStep("box_step", "Box Step", 8, 70, 120, listOf("fwd_l", "side_r", "back_r", "side_l")),
    DanceStep("double_bounce", "Double Bounce", 8, 95, 150, listOf("dip1", "dip2", "lift", "settle"))
)

data class Vec2(val x: Float, val y: Float)

// Returns the elbow (or knee) and the end point for a two-bone limb.
// The target is clamped to the limb's reach, so no joint ever breaks.
fun twoBoneIK(root: Vec2, target: Vec2, upper: Float, lower: Float, bendSign: Float): Pair<Vec2, Vec2> {
    val dx = target.x - root.x
    val dy = target.y - root.y
    val rawDistance = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-6f)
    val distance = rawDistance.coerceIn(abs(upper - lower) + 1e-4f, upper + lower - 1e-4f)
    val ux = dx / rawDistance
    val uy = dy / rawDistance
    val cosAtRoot = ((upper * upper) + (distance * distance) - (lower * lower)) / (2f * upper * distance)
    val angleAtRoot = acos(cosAtRoot.coerceIn(-1f, 1f))
    val baseAngle = atan2(uy, ux)
    val jointAngle = baseAngle + bendSign * angleAtRoot
    val joint = Vec2(root.x + upper * cos(jointAngle), root.y + upper * sin(jointAngle))
    val end = Vec2(root.x + ux * distance, root.y + uy * distance)
    return joint to end
}

fun clampJointAngle(angleRad: Float, minRad: Float, maxRad: Float): Float = angleRad.coerceIn(minRad, maxRad)

enum class ClimbPhase { REACH, PULL, STEP, REST }

fun nextClimbPhase(phase: ClimbPhase): ClimbPhase =
    ClimbPhase.entries[(phase.ordinal + 1) % ClimbPhase.entries.size]

enum class RestSurface { EMPTY_SPACE, BOTTOM_BAR_EDGE, TEXT, INPUT, BUTTON, CARD }

fun isAllowedRestSurface(surface: RestSurface): Boolean =
    surface == RestSurface.EMPTY_SPACE || surface == RestSurface.BOTTOM_BAR_EDGE

enum class CompanionAction {
    MOVE, LOOK, DANCE, CLIMB, SEND_REQUEST, ACCEPT_REQUEST, SEND_MESSAGE, CHANGE_ACCOUNT
}

fun isAllowedForCompanion(action: CompanionAction): Boolean =
    action in setOf(CompanionAction.MOVE, CompanionAction.LOOK, CompanionAction.DANCE, CompanionAction.CLIMB)
