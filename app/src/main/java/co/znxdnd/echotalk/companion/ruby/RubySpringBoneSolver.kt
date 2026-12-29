package co.znxdnd.echotalk.companion.ruby

import co.znxdnd.echotalk.companion.physics.KinematicsSanitizer
import co.znxdnd.echotalk.companion.rig.Vec3
import kotlin.math.max

/**
 * Industry-standard VRM 1.0 (VRMC_springBone-1.0, MIT spec) Verlet spring-bone solver
 * with exact Sphere and Capsule collider push-out constraints, plus Thomas Lowe's
 * Game Programming Gems 4 critically-damped SmoothDamp analytic spring smoother.
 *
 * Zero external dependencies, zero steady-state allocations, 100% offline.
 */
sealed class RubyCollider {
    abstract val radius: Float

    data class Sphere(val center: Vec3, override val radius: Float) : RubyCollider()
    data class Capsule(val head: Vec3, val tail: Vec3, override val radius: Float) : RubyCollider()
}

data class SpringBoneJointState(
    val id: String,
    val parentPos: Vec3,
    val boneAxisDir: Vec3,
    val boneLength: Float,
    val hitRadius: Float,
    val stiffness: Float,
    val dragForce: Float,
    val gravityPower: Float,
    var currentTail: Vec3,
    var prevTail: Vec3
)

object RubySpringBoneSolver {
    val GRAVITY_DIR = Vec3(0f, -1f, 0f)

    /**
     * Exact VRMC_springBone-1.0 Verlet step for one joint segment:
     * nextTail = currentTail + inertia + spring + gravity, clamped to boneLength,
     * followed by exact sphere/capsule collider push-out and bone-length re-projection.
     */
    fun stepJoint(
        joint: SpringBoneJointState,
        dtSec: Float,
        colliders: List<RubyCollider>
    ): Vec3 {
        val dt = KinematicsSanitizer.sanitizeDt(dtSec, 0.001f, 0.04f)
        val safeLen = joint.boneLength.coerceAtLeast(0.01f)
        val safeDrag = joint.dragForce.coerceIn(0f, 1f)
        val safeStiff = joint.stiffness.coerceAtLeast(0f)

        // NaN / Infinity safety fallback before Verlet step
        if (!joint.currentTail.x.isFinite() || !joint.currentTail.y.isFinite() || !joint.currentTail.z.isFinite() ||
            !joint.prevTail.x.isFinite() || !joint.prevTail.y.isFinite() || !joint.prevTail.z.isFinite()
        ) {
            val rest = joint.parentPos + joint.boneAxisDir.normalized(GRAVITY_DIR) * safeLen
            joint.currentTail = rest
            joint.prevTail = rest
            return rest
        }

        val inertia = (joint.currentTail - joint.prevTail) * (1f - safeDrag)
        val spring = joint.boneAxisDir.normalized(GRAVITY_DIR) * (safeStiff * dt)
        val gravity = GRAVITY_DIR * (joint.gravityPower * dt)

        var nextTail = joint.currentTail + inertia + spring + gravity
        nextTail = enforceLength(joint.parentPos, nextTail, safeLen, joint.boneAxisDir)

        // Exact VRMC_springBone-1.0 sphere & capsule collider resolution
        for (i in colliders.indices) {
            val resolved = resolveCollider(colliders[i], nextTail, joint.hitRadius)
            if (resolved != null) {
                nextTail = enforceLength(joint.parentPos, resolved, safeLen, joint.boneAxisDir)
            }
        }

        joint.prevTail = joint.currentTail
        joint.currentTail = nextTail
        return nextTail
    }

    /** Exact VRMC_springBone-1.0 collision check & push-out response. Returns null if clear. */
    fun resolveCollider(collider: RubyCollider, nextTail: Vec3, jointRadius: Float): Vec3? {
        return when (collider) {
            is RubyCollider.Sphere -> {
                val delta = nextTail - collider.center
                val dist = delta.length()
                val minDist = (collider.radius + jointRadius).coerceAtLeast(0f)
                if (dist < minDist) {
                    val normal = if (dist > 1e-5f) delta / dist else Vec3(0f, 0f, -1f)
                    nextTail + normal * (minDist - dist)
                } else null
            }
            is RubyCollider.Capsule -> {
                val offsetToTail = collider.tail - collider.head
                var delta = nextTail - collider.head
                val dot = offsetToTail.dot(delta)
                if (dot < 0f) {
                    // Closest point is capsule start (head); delta already equals nextTail - head
                } else {
                    val sqLen = offsetToTail.lengthSquared()
                    if (dot > sqLen) {
                        delta = nextTail - collider.tail
                    } else if (sqLen > 1e-6f) {
                        delta -= offsetToTail * (dot / sqLen)
                    }
                }
                val mag = delta.length()
                val signedDistance = mag - collider.radius - jointRadius
                if (signedDistance < 0f) {
                    val dir = if (mag > 1e-5f) delta / mag else Vec3(0f, 0f, -1f)
                    nextTail - dir * signedDistance
                } else null
            }
        }
    }

    private fun enforceLength(origin: Vec3, candidate: Vec3, length: Float, fallbackDir: Vec3): Vec3 {
        val diff = candidate - origin
        val d = diff.length()
        val dir = if (d > 1e-5f && d.isFinite()) diff / d else fallbackDir.normalized(GRAVITY_DIR)
        return origin + dir * length
    }

    /** Default collision volume set for Ruby's compact chibi head, neck, torso, and shoulders. */
    fun defaultRubyColliders(headCenter: Vec3 = Vec3(0f, 0.78f, 0f)): List<RubyCollider> = listOf(
        RubyCollider.Sphere(center = headCenter, radius = 0.23f),                               // Head skull
        RubyCollider.Capsule(head = Vec3(0f, 0.61f, 0f), tail = Vec3(0f, 0.34f, 0f), radius = 0.14f), // Neck+Torso
        RubyCollider.Sphere(center = Vec3(-0.18f, 0.52f, 0f), radius = 0.08f),                  // Left shoulder
        RubyCollider.Sphere(center = Vec3(0.18f, 0.52f, 0f), radius = 0.08f)                    // Right shoulder
    )

    /**
     * Game Programming Gems 4 (Thomas Lowe) exact critically-damped analytic SmoothDamp.
     * Unconditionally stable across frame-rate spikes with zero oscillatory overshoot.
     */
    data class SmoothDampState(var value: Float = 0f, var velocity: Float = 0f)

    fun smoothDamp(
        state: SmoothDampState,
        target: Float,
        smoothTimeSec: Float,
        deltaTimeSec: Float,
        maxSpeed: Float = 100f
    ): Float {
        if (!target.isFinite() || !deltaTimeSec.isFinite() || deltaTimeSec <= 0f) return state.value
        val dt = deltaTimeSec.coerceIn(0.0001f, 0.1f)
        val safeSmooth = max(0.0001f, smoothTimeSec)
        val omega = 2f / safeSmooth
        val x = omega * dt
        val exp = 1f / (1f + x + 0.48f * x * x + 0.235f * x * x * x)

        var change = state.value - target
        val maxChange = maxSpeed * safeSmooth
        change = change.coerceIn(-maxChange, maxChange)
        val clampedTarget = state.value - change

        val temp = (state.velocity + omega * change) * dt
        state.velocity = (state.velocity - omega * temp) * exp
        var output = clampedTarget + (change + temp) * exp

        // Overshoot guard
        if ((target - state.value > 0f) == (output > target)) {
            output = target
            state.velocity = (output - target) / dt
        }
        state.value = if (output.isFinite()) output else target
        if (!state.velocity.isFinite()) state.velocity = 0f
        return state.value
    }
}
