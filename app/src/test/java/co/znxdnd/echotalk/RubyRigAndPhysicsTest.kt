package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.rig.Euler3D
import co.znxdnd.echotalk.companion.rig.Vec3
import co.znxdnd.echotalk.companion.ruby.RubyAnimState
import co.znxdnd.echotalk.companion.ruby.RubyAnimationDirector
import co.znxdnd.echotalk.companion.ruby.RubyBlushController
import co.znxdnd.echotalk.companion.ruby.RubyBodyPose
import co.znxdnd.echotalk.companion.ruby.RubyCompanionEvent
import co.znxdnd.echotalk.companion.ruby.RubyEarPhysicsSystem
import co.znxdnd.echotalk.companion.ruby.RubyFacialRigController
import co.znxdnd.echotalk.companion.ruby.RubyHairPhysicsSystem
import co.znxdnd.echotalk.companion.ruby.RubyPhysicsRecovery
import co.znxdnd.echotalk.companion.ruby.RubySkeletonRig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RubyRigAndPhysicsTest {

    @Test
    fun `simplified body skeleton matches required hierarchy and has no finger or toe bones`() {
        val body = RubySkeletonRig.BODY_PARENT_MAP
        assertEquals(null, body["RUBY_ROOT"])
        assertEquals("RUBY_ROOT", body["CHARACTER_ROOT"])
        assertEquals("CHARACTER_ROOT", body["PELVIS"])
        assertEquals("PELVIS", body["SPINE_01"])
        assertEquals("SPINE_01", body["SPINE_02"])
        assertEquals("SPINE_02", body["CHEST"])
        assertEquals("CHEST", body["NECK"])
        assertEquals("NECK", body["HEAD"])
        assertEquals("PELVIS", body["LEFT_LEG"])
        assertEquals("LEFT_LEG", body["LEFT_KNEE"])
        assertEquals("LEFT_KNEE", body["LEFT_FOOT"])
        assertEquals("CHARACTER_ROOT", body["LEFT_SHOULDER"])
        assertEquals("LEFT_SHOULDER", body["LEFT_UPPER_ARM"])
        assertEquals("LEFT_UPPER_ARM", body["LEFT_ELBOW"])
        assertEquals("LEFT_ELBOW", body["LEFT_FOREARM"])
        assertEquals("LEFT_FOREARM", body["LEFT_HAND"])
        assertFalse(RubySkeletonRig.hasForbiddenAnatomyBones(RubySkeletonRig.allBoneNames()))
    }

    @Test
    fun `complete 360 curly hair rig includes crown front sides and 9 back hair groups`() {
        assertEquals(21, RubySkeletonRig.HAIR_GROUPS.size)
        assertEquals(9, RubySkeletonRig.backHairGroups().size)
        assertEquals(listOf("LeftEarRoot", "LeftEarMiddle", "LeftEarTip"), RubySkeletonRig.LEFT_EAR_CHAIN)
        assertEquals(listOf("RightEarRoot", "RightEarMiddle", "RightEarTip"), RubySkeletonRig.RIGHT_EAR_CHAIN)
    }

    @Test
    fun `hair physics reacts to jump and head turns and settles within collision limits`() {
        val hair = RubyHairPhysicsSystem()
        hair.applyImpulse(verticalVel = -90f, horizontalVel = 40f)
        repeat(6) {
            hair.stepFixed(1f / 60f, Euler3D(pitchDeg = 10f, yawDeg = 35f, rollDeg = 8f), 0f, 0.2f, reducedMotion = false)
        }
        val movedBack = hair.currentPoses.first { it.groupName == "Back_Lower_Center_Curls" }
        assertTrue("Back curls should react to jump/head turn", abs(movedBack.tipPitchDeg) > 0.5f || abs(movedBack.tipRollDeg) > 0.5f)
        hair.currentPoses.forEach { pose ->
            assertTrue(pose.tipPitchDeg.isFinite() && pose.tipRollDeg.isFinite())
            assertTrue(abs(pose.tipPitchDeg) <= 30.01f)
            assertTrue(abs(pose.tipRollDeg) <= 30.01f)
        }
        // Settle cleanly over time
        repeat(180) {
            hair.stepFixed(1f / 60f, Euler3D.ZERO, 0f, 0f, reducedMotion = false)
        }
        val settled = hair.currentPoses.first { it.groupName == "Fringe_Center" }
        assertTrue(abs(settled.tipRollDeg) < 1.5f)
    }

    @Test
    fun `ear physics obeys 15 degree limit and responds to twitch and reduced motion`() {
        val ears = RubyEarPhysicsSystem()
        ears.twitchLeft()
        ears.impulseBoth(verticalVel = -120f, excitePerk = 90f)
        repeat(20) {
            val pose = ears.stepFixed(1f / 60f, targetLeftDeg = 14f, targetRightDeg = -14f, headRollDeg = 15f, reducedMotion = false)
            assertTrue(abs(pose.left.rootRollDeg) <= 15f)
            assertTrue(abs(pose.right.rootRollDeg) <= 15f)
            assertTrue(abs(pose.left.tipRollDeg) <= 14f)
            assertTrue(abs(pose.right.tipRollDeg) <= 14f)
        }
        val rmPose = ears.stepFixed(1f / 60f, targetLeftDeg = 10f, targetRightDeg = -10f, headRollDeg = 20f, reducedMotion = true)
        assertTrue(abs(rmPose.left.rootRollDeg) <= 10f)
    }

    @Test
    fun `blush controller responds only to approved events and fades out cleanly`() {
        val blush = RubyBlushController()
        // Never blushes randomly on idle
        repeat(30) { blush.step(0.05f) }
        assertEquals(0f, blush.blushIntensity, 0.001f)

        blush.blushExpressionBlend(RubyCompanionEvent.SHY_REACTION)
        repeat(20) { blush.step(0.05f) }
        assertTrue("Shy event should raise blush", blush.blushIntensity > 0.3f)
        assertEquals(blush.blushIntensity, blush.leftCheekBlush, 0.001f)

        blush.blushFadeOut(durationSec = 0.5f)
        repeat(80) { blush.step(0.05f) }
        assertTrue("Blush should fade back to near zero", blush.blushIntensity < 0.05f)

        blush.blushExpressionBlend(RubyCompanionEvent.PLAYFUL_INTERACTION)
        blush.step(0.1f)
        blush.blushReset()
        assertEquals(0f, blush.blushIntensity, 0.0001f)
    }

    @Test
    fun `facial rig exports 8 morph weights including blink and blush`() {
        val face = RubyFacialRigController(blinkIntervalSec = 0.2f, blinkDurationSec = 0.16f)
        face.setLookTarget(0.8f, -0.4f)
        face.onCompanionEvent(RubyCompanionEvent.HAPPY_REACTION)
        repeat(15) { face.step(0.02f, reducedMotion = false) }
        val weights = face.currentState.toMorphWeightArray()
        assertEquals(RubySkeletonRig.EXTENDED_SHAPE_KEYS.size, weights.size)
        assertTrue(weights.all { it.isFinite() && it in 0f..1f })
        assertTrue(face.currentState.eyeLookX > 0.2f)
    }

    @Test
    fun `animation director coordinates all 21 states jump fall landing sequence and reactivation`() {
        assertEquals(21, RubyAnimState.entries.size)
        val director = RubyAnimationDirector()
        director.triggerJumpSequence()
        assertEquals(RubyAnimState.JUMPING, director.currentState)
        repeat(30) { director.step(0.02f, reducedMotion = false) } // 0.60s -> FALLING
        assertEquals(RubyAnimState.FALLING, director.currentState)
        repeat(15) { director.step(0.02f, reducedMotion = false) } // 0.90s -> LANDING
        assertEquals(RubyAnimState.LANDING, director.currentState)
        repeat(35) { director.step(0.02f, reducedMotion = false) } // +0.70s -> IDLE
        assertEquals(RubyAnimState.IDLE, director.currentState)

        // LookingAround sweeps eye gaze and yaw safely; Blinking triggers blink closure
        director.requestActionClip("LookAround")
        assertEquals(RubyAnimState.LOOKING_AROUND, director.currentState)
        repeat(12) { director.step(0.02f, reducedMotion = false) }
        assertTrue(abs(director.latestFrame.body.head.yawDeg) > 1f)

        director.requestActionClip("Blink")
        assertEquals(RubyAnimState.BLINKING, director.currentState)
        repeat(4) { director.step(0.02f, reducedMotion = false) }
        assertTrue(director.latestFrame.face.blinkClosure > 0.2f)

        // Crawling and Climbing obey joint recovery limits
        director.requestActionClip("Crawl")
        assertEquals(RubyAnimState.CRAWLING, director.currentState)
        repeat(15) { director.step(0.02f, reducedMotion = false) }
        assertTrue(director.latestFrame.body.spine01.pitchDeg <= 30f)

        director.requestActionClip("Climb")
        assertEquals(RubyAnimState.CLIMBING, director.currentState)
        repeat(15) { director.step(0.02f, reducedMotion = false) }
        assertTrue(abs(director.latestFrame.body.leftUpperArm.pitchDeg) <= 155f)

        // Pause & reactivate resets cleanly without jump
        director.onCompanionEvent(RubyCompanionEvent.SHY_REACTION)
        director.step(0.1f, reducedMotion = false)
        director.setPaused(true)
        director.setPaused(false)
        assertEquals(RubyAnimState.IDLE, director.currentState)
        assertEquals(0f, director.latestFrame.face.blushIntensity, 0.001f)
    }

    @Test
    fun `physics recovery heals NaN infinities extreme joints and stuck transient states`() {
        val badPose = RubyBodyPose(
            rootOffset = Vec3(Float.NaN, Float.POSITIVE_INFINITY, -99f),
            head = Euler3D(Float.NaN, 999f, -999f),
            squashX = 5f,
            stretchY = Float.NaN
        )
        val healed = RubyPhysicsRecovery.jointLimitRecovery(badPose)
        assertEquals(0f, healed.rootOffset.x, 0.001f)
        assertTrue(abs(healed.rootOffset.y) <= RubyPhysicsRecovery.MAX_BODY_OFFSET)
        assertEquals(0f, healed.head.pitchDeg, 0.001f)
        assertTrue(abs(healed.head.yawDeg) <= 65f)
        assertTrue(healed.squashX in 0.80f..1.25f)
        assertTrue(healed.stretchY in 0.80f..1.25f)

        assertEquals(RubyAnimState.IDLE, RubyPhysicsRecovery.animationStateRecovery(RubyAnimState.JUMPING, 12f))
        assertEquals(RubyAnimState.JUMPING, RubyPhysicsRecovery.animationStateRecovery(RubyAnimState.JUMPING, 0.3f))
    }
}
