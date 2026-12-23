package co.znxdnd.echotalk

import androidx.compose.ui.geometry.Rect
import co.znxdnd.echotalk.companion.animation.LayeredAnimationPipeline
import co.znxdnd.echotalk.companion.model.CharacterState
import co.znxdnd.echotalk.companion.physics.ClimbingController
import co.znxdnd.echotalk.companion.physics.ClimbingIKCoordinator
import co.znxdnd.echotalk.companion.physics.ClimbingState
import co.znxdnd.echotalk.companion.physics.PhysicalPostureMode
import co.znxdnd.echotalk.companion.physics.SurfaceData
import co.znxdnd.echotalk.companion.physics.SurfaceMaterial
import co.znxdnd.echotalk.companion.physics.SurfaceRegistry
import co.znxdnd.echotalk.companion.rig.CharacterRigPose
import co.znxdnd.echotalk.companion.rig.CollisionBody
import co.znxdnd.echotalk.companion.rig.Euler3D
import co.znxdnd.echotalk.companion.rig.SkeletonBones3D
import co.znxdnd.echotalk.companion.rig.Vec3
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimbIKTest {

    @Test
    fun `planted foot holds stay world-anchored without sliding across adjacent wall frames`() {
        val climb = ClimbingController()
        val wall = SurfaceData("climb_wall", Rect(100f, 100f, 260f, 520f), SurfaceMaterial.CLIMBABLE_WALL)
        val registry = SurfaceRegistry().apply { registerSurface(wall) }
        var x = 180f
        var y = 380f
        climb.attachGrip(wall, x, y)

        assertEquals(ClimbingState.CLIMBING_VERTICAL, climb.state)
        assertNotNull(climb.leftFootAnchor)
        assertNotNull(climb.rightFootAnchor)

        var prevLeftFoot = climb.leftFootAnchor!!
        var prevRightFoot = climb.rightFootAnchor!!

        // Climb steadily upward through multiple hand transitions; whenever a foot is locked, it must not slide
        var sawLockedImmobileTick = false
        for (i in 0 until 12) {
            val res = climb.stepClimbing(
                dtSec = 0.016f,
                currentX = x,
                currentY = y,
                inputMoveX = 0f,
                inputMoveY = -1f,
                body = CollisionBody(),
                registry = registry
            )
            x = res.nextX
            y = res.nextY
            val lFoot = climb.leftFootAnchor!!
            val rFoot = climb.rightFootAnchor!!
            if (climb.contactState.leftFootLocked) {
                val driftL = hypot(lFoot.x - prevLeftFoot.x, lFoot.y - prevLeftFoot.y)
                assertTrue("Locked left foot drifted by $driftL px", driftL < 0.01f)
                sawLockedImmobileTick = true
            }
            if (climb.contactState.rightFootLocked) {
                val driftR = hypot(rFoot.x - prevRightFoot.x, rFoot.y - prevRightFoot.y)
                assertTrue("Locked right foot drifted by $driftR px", driftR < 0.01f)
                sawLockedImmobileTick = true
            }
            prevLeftFoot = lFoot
            prevRightFoot = rFoot
        }
        assertTrue(sawLockedImmobileTick)
    }

    @Test
    fun `anatomical joint limits clamp climbing arm and leg angles inside safe bounds`() {
        val (clampedShoulder, clampedElbow) = ClimbingIKCoordinator.clampClimbArmEuler(
            Euler3D(pitchDeg = 240f, yawDeg = 130f, rollDeg = -210f),
            elbowBendDeg = -18f
        )
        assertTrue(clampedShoulder.pitchDeg in ClimbingIKCoordinator.MIN_SHOULDER_DEG..ClimbingIKCoordinator.MAX_SHOULDER_DEG)
        assertTrue(clampedElbow in ClimbingIKCoordinator.MIN_ELBOW_BEND_DEG..ClimbingIKCoordinator.MAX_ELBOW_BEND_DEG)

        val (clampedHip, clampedKnee) = ClimbingIKCoordinator.clampClimbLegEuler(
            Euler3D(pitchDeg = 160f, yawDeg = -120f, rollDeg = 95f),
            kneeBendDeg = 190f
        )
        assertTrue(clampedHip.pitchDeg in ClimbingIKCoordinator.MIN_HIP_DEG..ClimbingIKCoordinator.MAX_HIP_DEG)
        assertTrue(clampedKnee in ClimbingIKCoordinator.MIN_KNEE_BEND_DEG..ClimbingIKCoordinator.MAX_KNEE_BEND_DEG)

        val solved = LayeredAnimationPipeline.solvePose3D(
            pose = CharacterRigPose(),
            characterState = CharacterState.CLIMBING,
            isGrounded = false,
            leftHandTargetLocal = Vec3(-12f, -54f, 10f),
            rightHandTargetLocal = Vec3(12f, -58f, 10f),
            handReachBlend = 1f,
            leftFootTargetLocal = Vec3(-7f, -12f, 8f),
            rightFootTargetLocal = Vec3(7f, -18f, 8f),
            footReachBlend = 1f,
            postureMode = PhysicalPostureMode.CLIMBING
        )
        val shinRotL = solved.boneRotations[SkeletonBones3D.LEFT_SHIN]!!
        assertTrue(
            "Left climb knee bend ${abs(shinRotL.pitchDeg)} out of range",
            abs(shinRotL.pitchDeg) in ClimbingIKCoordinator.MIN_KNEE_BEND_DEG..ClimbingIKCoordinator.MAX_KNEE_BEND_DEG
        )
    }
}
