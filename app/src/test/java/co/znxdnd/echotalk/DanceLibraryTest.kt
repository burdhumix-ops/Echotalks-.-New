package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.animation.DanceLibrary
import co.znxdnd.echotalk.companion.animation.DanceMove
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DanceLibraryTest {

    @Test
    fun `provides at least 30 distinct dance moves with distinct articulated poses`() {
        val moves = DanceLibrary.allMoves
        assertTrue("Expected >= 30 dance moves, got ${moves.size}", moves.size >= 30)

        val signatures = moves.map { move ->
            val p1 = DanceLibrary.evaluateMove(move, beatPhase = 0.25f, totalBeats = 1.25f, energy = 0.9f, bassPulse = 0.6f)
            val p2 = DanceLibrary.evaluateMove(move, beatPhase = 0.75f, totalBeats = 1.75f, energy = 0.9f, bassPulse = 0.1f)
            listOf(
                (p1.leftArm.upperDeg - p2.leftArm.upperDeg).toInt(),
                p1.leftArm.upperDeg.toInt(),
                p1.rightArm.upperDeg.toInt(),
                p1.torsoLeanDeg.toInt(),
                p1.rootX.toInt(),
                p1.leftLeg.upperDeg.toInt(),
                p1.headNodDeg.toInt()
            )
        }.toSet()

        assertTrue("Expected high pose diversity across moves (unique=${signatures.size})", signatures.size >= 26)
        assertEquals(DanceMove.entries.size, moves.size)
    }

    @Test
    fun `smoothly blends choreography across 1-beat transition window without popping`() {
        val samples = 24
        var prevFrame = DanceLibrary.evaluateChoreography(
            beatPhase = 0.0f,
            totalBeats = 2.90f,
            energy = 0.85f,
            bassPulse = 0.3f,
            seed = 0,
            phraseBeats = 4
        )
        var maxArmStepDeg = 0f
        var maxRootStepPx = 0f

        for (i in 1..samples) {
            val beat = 2.90f + i * 0.05f // crosses 3.0..4.0 transition window smoothly into block 1
            val next = DanceLibrary.evaluateChoreography(
                beatPhase = beat % 1f,
                totalBeats = beat,
                energy = 0.85f,
                bassPulse = 0.3f,
                seed = 0,
                phraseBeats = 4
            )
            maxArmStepDeg = maxOf(maxArmStepDeg, abs(next.leftArm.upperDeg - prevFrame.leftArm.upperDeg))
            maxRootStepPx = maxOf(maxRootStepPx, abs(next.rootX - prevFrame.rootX))
            prevFrame = next
        }

        assertTrue("Transition window should not snap arm angle (maxStep=$maxArmStepDeg)", maxArmStepDeg < 28f)
        assertTrue("Transition window should not snap rootX (maxStep=$maxRootStepPx)", maxRootStepPx < 4.5f)
    }
}
