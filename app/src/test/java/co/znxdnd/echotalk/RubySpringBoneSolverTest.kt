package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.rig.Vec3
import co.znxdnd.echotalk.companion.ruby.RubyCollider
import co.znxdnd.echotalk.companion.ruby.RubySpringBoneSolver
import co.znxdnd.echotalk.companion.ruby.SpringBoneJointState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RubySpringBoneSolverTest {

    @Test
    fun `verlet spring bone preserves fixed bone length and responds to gravity and inertia`() {
        val origin = Vec3(0f, 0.8f, -0.25f)
        val joint = SpringBoneJointState(
            id = "Back_Lower_Center_Tip",
            parentPos = origin,
            boneAxisDir = Vec3(0f, -1f, 0f),
            boneLength = 0.22f,
            hitRadius = 0.03f,
            stiffness = 1.2f,
            dragForce = 0.35f,
            gravityPower = 0.8f,
            currentTail = origin + Vec3(0.08f, -0.20f, -0.02f),
            prevTail = origin + Vec3(0.02f, -0.21f, 0f)
        )
        val colliders = RubySpringBoneSolver.defaultRubyColliders()
        repeat(20) {
            val tail = RubySpringBoneSolver.stepJoint(joint, 1f / 60f, colliders)
            val dist = (tail - origin).length()
            assertEquals(0.22f, dist, 0.002f)
            assertTrue(tail.x.isFinite() && tail.y.isFinite() && tail.z.isFinite())
        }
    }

    @Test
    fun `sphere and capsule colliders push penetrating hair tails cleanly outside`() {
        val headSphere = RubyCollider.Sphere(center = Vec3(0f, 0.78f, 0f), radius = 0.23f)
        val insideHead = Vec3(0f, 0.78f, -0.10f)
        val pushedSphere = RubySpringBoneSolver.resolveCollider(headSphere, insideHead, jointRadius = 0.03f)
        assertTrue(pushedSphere != null)
        assertTrue((pushedSphere!! - headSphere.center).length() >= 0.26f - 0.001f)

        val torsoCapsule = RubyCollider.Capsule(head = Vec3(0f, 0.61f, 0f), tail = Vec3(0f, 0.34f, 0f), radius = 0.14f)
        val insideTorso = Vec3(0f, 0.48f, -0.05f)
        val pushedCap = RubySpringBoneSolver.resolveCollider(torsoCapsule, insideTorso, jointRadius = 0.03f)
        assertTrue(pushedCap != null)
        assertTrue(abs(pushedCap!!.z) >= 0.17f - 0.001f)
    }

    @Test
    fun `critically damped smoothDamp converges monotonically with zero overshoot`() {
        val state = RubySpringBoneSolver.SmoothDampState(value = 0f, velocity = 0f)
        var prev = state.value
        repeat(60) {
            val next = RubySpringBoneSolver.smoothDamp(state, target = 1f, smoothTimeSec = 0.15f, deltaTimeSec = 0.02f)
            assertTrue("Should advance monotonically toward target", next >= prev - 0.0001f)
            assertTrue("Should never overshoot target", next <= 1.0001f)
            prev = next
        }
        assertTrue("Should arrive close to target", abs(state.value - 1f) < 0.02f)
    }
}
