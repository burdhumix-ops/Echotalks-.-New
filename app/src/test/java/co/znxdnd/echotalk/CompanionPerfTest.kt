package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.animation.DanceLibrary
import co.znxdnd.echotalk.companion.animation.LayeredAnimationPipeline
import co.znxdnd.echotalk.companion.engine.CharacterRig
import co.znxdnd.echotalk.companion.model.CharacterState
import co.znxdnd.echotalk.companion.physics.PhysicalPostureMode
import co.znxdnd.echotalk.companion.rig.CharacterRigPose
import co.znxdnd.echotalk.companion.rig.EvaluatedBone3D
import co.znxdnd.echotalk.companion.rig.SkeletonBones3D
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionPerfTest {

    @Test
    fun `repeated 3D pose solving with PoseSolveScratch3D completes 600 frames quickly with finite transforms`() {
        val rig = CharacterRig.createDefaultCompanionRig()
        val scratch = LayeredAnimationPipeline.PoseSolveScratch3D()
        val boneOut = HashMap<String, EvaluatedBone3D>(32)

        val startNanos = System.nanoTime()
        for (frame in 0 until 600) {
            val beats = frame * 0.04f
            val motion = DanceLibrary.evaluateChoreography(
                beatPhase = beats % 1f,
                totalBeats = beats,
                energy = 0.85f,
                bassPulse = 0.25f
            )
            val rigPose = CharacterRigPose(
                rootX = motion.rootX,
                rootY = motion.rootY,
                rootTiltDeg = motion.rootTiltDeg,
                torsoLeanDeg = motion.torsoLeanDeg,
                leftArm = motion.leftArm,
                rightArm = motion.rightArm,
                leftLeg = motion.leftLeg,
                rightLeg = motion.rightLeg
            )
            val solved = LayeredAnimationPipeline.solvePose3D(
                rig = rig,
                pose = rigPose,
                characterState = CharacterState.DANCING,
                postureMode = PhysicalPostureMode.STANDING,
                scratch = scratch
            )
            val pelvis = solved.evaluatedBones[SkeletonBones3D.PELVIS]!!
            assertTrue(pelvis.endWorld.x.isFinite() && pelvis.endWorld.y.isFinite())
        }
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0
        assertTrue("600 3D solve frames took too long (${elapsedMs}ms)", elapsedMs < 2_500.0)

        rig.evaluateAllBones3D(localRotations = emptyMap(), localOffsets = emptyMap(), outEvaluated = boneOut)
        assertTrue(boneOut.containsKey(SkeletonBones3D.HEAD))
    }
}
