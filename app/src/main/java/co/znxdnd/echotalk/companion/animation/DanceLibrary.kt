package co.znxdnd.echotalk.companion.animation

import co.znxdnd.echotalk.companion.rig.HandRigPose
import co.znxdnd.echotalk.companion.rig.LimbRigPose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Rich procedural dance choreography catalog (>= 30 named moves) driven continuously by
 * musical beat phase and total beats, with 1-beat smooth blending between moves.
 */
object DanceLibrary {

    private const val TAU = (PI * 2.0).toFloat()

    val allMoves: List<DanceMove> = DanceMove.entries

    fun moveForBlock(blockIndex: Int, seed: Int = 0): DanceMove {
        val count = DanceMove.entries.size
        val idx = ((blockIndex * 5 + seed * 3) % count + count) % count
        return DanceMove.entries[idx]
    }

    fun evaluateChoreography(
        beatPhase: Float,
        totalBeats: Float,
        energy: Float = 0.75f,
        bassPulse: Float = 0f,
        seed: Int = 0,
        phraseBeats: Int = 4
    ): PrimaryMotionFrame {
        val safeBeats = totalBeats.coerceAtLeast(0f)
        val safePhase = beatPhase.coerceIn(0f, 1f)
        val safeEnergy = energy.coerceIn(0.2f, 1.3f)
        val beatsPerPhrase = phraseBeats.coerceIn(4, 8)

        val blockIdx = floor(safeBeats / beatsPerPhrase).toInt()
        val beatInPhrase = safeBeats - blockIdx * beatsPerPhrase
        val currentMove = moveForBlock(blockIdx, seed)
        val curFrame = evaluateMove(currentMove, safePhase, safeBeats, safeEnergy, bassPulse)

        val transitionStart = beatsPerPhrase - 1f
        if (beatInPhrase <= transitionStart) return curFrame
        val nextMove = moveForBlock(blockIdx + 1, seed)
        val rawBlend = (beatInPhrase - transitionStart).coerceIn(0f, 1f)
        val smoothBlend = rawBlend * rawBlend * (3f - 2f * rawBlend)
        return blendMotionFrames(
            curFrame,
            evaluateMove(nextMove, safePhase, safeBeats, safeEnergy, bassPulse),
            smoothBlend
        )
    }

    fun evaluateMove(
        move: DanceMove,
        beatPhase: Float,
        totalBeats: Float,
        energy: Float = 0.75f,
        bassPulse: Float = 0f
    ): PrimaryMotionFrame {
        val p = beatPhase.coerceIn(0f, 1f)
        val theta = p * TAU
        val halfTheta = (totalBeats * 0.5f) * TAU
        val quarterTheta = (totalBeats * 0.25f) * TAU
        val e = energy.coerceIn(0.25f, 1.25f)
        val kick = bassPulse.coerceIn(0f, 1f)
        val bounce = -abs(sin(theta)) * (3.6f * e + kick * 1.4f)
        val altSide = if (floor(totalBeats).toInt() % 2 == 0) 1f else -1f
        val f = { rootX: Float, rootY: Float, tilt: Float, pelvis: Float, lean: Float, twist: Float,
                  lA: LimbRigPose, rA: LimbRigPose, lH: HandRigPose, rH: HandRigPose,
                  lHip: Float, rHip: Float, lKnee: Float, rKnee: Float, lExt: Float, rExt: Float,
                  hTilt: Float, hNod: Float ->
            DanceMoveProfiles.frame(
                rootX = rootX, rootY = rootY, rootTilt = tilt, pelvisY = pelvis,
                torsoLean = lean, torsoTwist = twist, lArm = lA, rArm = rA, lHand = lH, rHand = rH,
                lHip = lHip, rHip = rHip, lKnee = lKnee, rKnee = rKnee, lExt = lExt, rExt = rExt,
                headTilt = hTilt, headNod = hNod
            )
        }
        val dH = HandRigPose.open(0.72f, 0.65f)
        val dLA = LimbRigPose(24f, 24f)
        val dRA = LimbRigPose(-24f, -24f)

        val base = if (move.ordinal <= DanceMove.TWIRL_DIP.ordinal) {
            DanceMoveProfiles.evaluateFirstHalf(move, p, theta, halfTheta, quarterTheta, e, kick, bounce, altSide)
        } else {
            when (move) {
                DanceMove.JAZZ_SQUARE -> f(cos(quarterTheta) * 7f * e, bounce, 0f, 0f, 0f, sin(quarterTheta) * 0.4f,
                    LimbRigPose(34f + sin(theta) * 24f, 46f), LimbRigPose(-34f - sin(theta) * 24f, -46f),
                    dH, dH, cos(halfTheta) * 16f, -cos(halfTheta) * 16f, 0f, 0f, 0f, 0f, 0f, 0f)
                DanceMove.WINDMILL_ARMS -> f(0f, bounce, 0f, 0f, sin(halfTheta) * 5f, 0f,
                    LimbRigPose(90f + sin(theta) * 65f, 16f), LimbRigPose(-90f + sin(theta) * 65f, -16f),
                    HandRigPose.open(0.85f, 0.8f), HandRigPose.open(0.85f, 0.8f), 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
                DanceMove.CROSS_STEP -> f(sin(halfTheta) * 8.2f * e, bounce, 0f, 0f, 0f, -sin(halfTheta) * 0.58f,
                    LimbRigPose(48f, 36f), LimbRigPose(-48f, -36f), dH, dH, sin(halfTheta) * 26f, -sin(halfTheta) * 26f, 0f, 0f, 0f, 0f, 0f, 0f)
                DanceMove.HEEL_TOE -> f(0f, bounce * 0.6f, 0f, 0f, 0f, 0f,
                    LimbRigPose(22f, 30f), LimbRigPose(-22f, -30f), dH, dH, -8f + sin(theta) * 12f, 8f - sin(theta) * 12f,
                    0f, 0f, cos(theta) * 18f, -cos(theta) * 18f, 0f, 0f)
                DanceMove.BODY_ROLL -> f(0f, -abs(sin(theta)) * 2.5f, 0f, sin(theta) * 2.5f, sin(theta - 0.7f) * 11f, 0f,
                    LimbRigPose(32f, 44f + sin(theta) * 14f), LimbRigPose(-32f, -44f - sin(theta) * 14f),
                    dH, dH, 0f, 0f, 0f, 0f, 0f, 0f, 0f, sin(theta - 1.4f) * 8f)
                DanceMove.CLAP_RHYTHM -> {
                    val clap = abs(sin(theta))
                    f(0f, bounce, 0f, 0f, 0f, 0f, LimbRigPose(48f + clap * 22f, 76f + clap * 18f),
                        LimbRigPose(-48f - clap * 22f, -76f - clap * 18f), HandRigPose.open(0.95f, 0.9f), HandRigPose.open(0.95f, 0.9f),
                        0f, 0f, 0f, 0f, 0f, 0f, 0f, clap * 5f)
                }
                DanceMove.SKATE_SLIDE -> f(sin(quarterTheta) * 11f * e, -abs(cos(theta)) * 2.2f, 0f, 0f, 9f, 0f,
                    LimbRigPose(54f * sin(halfTheta), 24f), LimbRigPose(-54f * sin(halfTheta), -24f),
                    dH, dH, sin(halfTheta) * 22f, -sin(halfTheta) * 22f, 0f, 0f, 0f, 0f, 0f, 0f)
                DanceMove.KRUMP_STOMP -> f(0f, bounce * 1.15f, 0f, 2.4f, 11f, 0f,
                    LimbRigPose(78f + kick * 28f, 68f), LimbRigPose(-78f - kick * 28f, -68f),
                    HandRigPose.closed(), HandRigPose.closed(), 0f, 0f, 26f + kick * 18f, 14f + (1f - kick) * 18f, 0f, 0f, 0f, 0f)
                DanceMove.TUTTING_BOX -> f(0f, bounce * 0.5f, 0f, 0f, 0f, 0f,
                    LimbRigPose(90f, if (altSide > 0f) 90f else 22f), LimbRigPose(-90f, if (altSide < 0f) -90f else -22f),
                    HandRigPose.open(0.9f, 0.9f), HandRigPose.open(0.9f, 0.9f), 0f, 0f, 0f, 0f, 0f, 0f, altSide * 6f, 0f)
                DanceMove.STAR_JUMP -> f(0f, -abs(sin(theta)) * 7.5f * e, 0f, 0f, 0f, 0f,
                    LimbRigPose(135f * abs(sin(theta)) + 20f, 12f), LimbRigPose(-135f * abs(sin(theta)) - 20f, -12f),
                    dH, dH, -26f * abs(sin(theta)), 26f * abs(sin(theta)), 0f, 0f, 0f, 0f, 0f, 0f)
                DanceMove.VICTORY_STRUT -> f(sin(halfTheta) * 6.5f, bounce, 0f, 0f, -5f, 0f,
                    LimbRigPose(128f + sin(theta) * 16f, 24f), LimbRigPose(-128f - cos(theta) * 16f, -24f),
                    HandRigPose.peace(), HandRigPose.peace(), sin(halfTheta) * 20f, -sin(halfTheta) * 20f, 0f, 0f, 0f, 0f, 0f, 0f)
                DanceMove.CHILL_NOD -> f(0f, -abs(sin(theta)) * 2.0f, 0f, 0f, sin(halfTheta) * 3.5f, 0f,
                    LimbRigPose(18f, 34f), LimbRigPose(-18f, -34f), dH, dH, 0f, 0f, 0f, 0f, 0f, 0f, sin(halfTheta) * 4.5f, sin(theta) * 8.5f)
                DanceMove.BREAK_FREEZE -> f(altSide * 4f, 3.2f, altSide * 10f, 0f, 14f, altSide * 0.65f,
                    LimbRigPose(118f, 36f), LimbRigPose(-44f, -72f), HandRigPose.open(0.9f, 0.85f), HandRigPose.peace(),
                    0f, 0f, 36f, 16f, 0f, 0f, 0f, 0f)
                DanceMove.HEAD_BOB_SYNC -> f(0f, -abs(sin(theta)) * 2.8f, 0f, 0f, 0f, 0f,
                    LimbRigPose(34f + sin(theta) * 16f, 44f), LimbRigPose(-34f - sin(theta) * 16f, -44f),
                    dH, dH, 0f, 0f, 0f, 0f, 0f, 0f, cos(halfTheta) * 6f, sin(theta) * 11f * e)
                DanceMove.SIDE_BOUNCE -> f(sin(halfTheta) * 9.0f * e, bounce * 1.1f, sin(halfTheta) * 5.5f, 0f, 0f, 0f,
                    LimbRigPose(64f + sin(theta) * 22f, 28f), LimbRigPose(-64f + sin(theta) * 22f, -28f),
                    dH, dH, 0f, 0f, abs(sin(theta)) * 26f, abs(sin(theta)) * 26f, 0f, 0f, 0f, 0f)
                DanceMove.RUNNING_MAN -> f(0f, -abs(sin(theta * 2f)) * 4.2f, 0f, 0f, 6.5f, 0f,
                    LimbRigPose(52f * sin(theta), 62f), LimbRigPose(-52f * sin(theta), -62f),
                    dH, dH, sin(theta) * 28f, -sin(theta) * 28f, maxOf(0f, -sin(theta)) * 46f, maxOf(0f, sin(theta)) * 46f, 0f, 0f, 0f, 0f)
                else -> f(0f, bounce, 0f, 0f, 0f, 0f, dLA, dRA, dH, dH, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
            }
        }
        return base.copy(
            squashX = (1f - abs(sin(theta)) * (0.04f * e + kick * 0.02f)).coerceIn(0.84f, 1.18f),
            stretchY = (1f + abs(sin(theta)) * (0.045f * e + kick * 0.025f)).coerceIn(0.84f, 1.18f),
            groundShadowScale = (1f + bounce * 0.026f).coerceIn(0.75f, 1.05f),
            excitementSparkleIntensity = (0.55f + 0.35f * kick).coerceIn(0.4f, 1f)
        )
    }

    fun blendMotionFrames(a: PrimaryMotionFrame, b: PrimaryMotionFrame, t: Float): PrimaryMotionFrame {
        val alpha = t.coerceIn(0f, 1f)
        fun lerp(x: Float, y: Float) = x + (y - x) * alpha
        fun lerpLimb(x: LimbRigPose, y: LimbRigPose) = LimbRigPose(
            lerp(x.upperDeg, y.upperDeg), lerp(x.lowerDeg, y.lowerDeg),
            lerp(x.extremityDeg, y.extremityDeg), lerp(x.liftY, y.liftY)
        )
        fun lerpHand(x: HandRigPose, y: HandRigPose) = HandRigPose(
            poseType = if (alpha >= 0.5f) y.poseType else x.poseType,
            openness = lerp(x.openness, y.openness), grabAmount = lerp(x.grabAmount, y.grabAmount),
            thumbCurl = lerp(x.thumbCurl, y.thumbCurl), indexCurl = lerp(x.indexCurl, y.indexCurl),
            middleCurl = lerp(x.middleCurl, y.middleCurl), ringCurl = lerp(x.ringCurl, y.ringCurl),
            pinkyCurl = lerp(x.pinkyCurl, y.pinkyCurl), fingerSpread = lerp(x.fingerSpread, y.fingerSpread),
            palmFacing = lerp(x.palmFacing, y.palmFacing)
        )
        return PrimaryMotionFrame(
            rootX = lerp(a.rootX, b.rootX), rootY = lerp(a.rootY, b.rootY), rootTiltDeg = lerp(a.rootTiltDeg, b.rootTiltDeg),
            squashX = lerp(a.squashX, b.squashX), stretchY = lerp(a.stretchY, b.stretchY),
            groundShadowScale = lerp(a.groundShadowScale, b.groundShadowScale), groundShadowAlpha = lerp(a.groundShadowAlpha, b.groundShadowAlpha),
            pelvisY = lerp(a.pelvisY, b.pelvisY), torsoLeanDeg = lerp(a.torsoLeanDeg, b.torsoLeanDeg), torsoTwistX = lerp(a.torsoTwistX, b.torsoTwistX),
            breathChestScaleY = lerp(a.breathChestScaleY, b.breathChestScaleY), shoulderBounceY = lerp(a.shoulderBounceY, b.shoulderBounceY),
            leftArm = lerpLimb(a.leftArm, b.leftArm), rightArm = lerpLimb(a.rightArm, b.rightArm),
            leftHand = lerpHand(a.leftHand, b.leftHand), rightHand = lerpHand(a.rightHand, b.rightHand),
            leftLeg = lerpLimb(a.leftLeg, b.leftLeg), rightLeg = lerpLimb(a.rightLeg, b.rightLeg),
            headOffsetX = lerp(a.headOffsetX, b.headOffsetX), headOffsetY = lerp(a.headOffsetY, b.headOffsetY),
            headTiltDeg = lerp(a.headTiltDeg, b.headTiltDeg), headNodDeg = lerp(a.headNodDeg, b.headNodDeg),
            headTurnRatio = lerp(a.headTurnRatio, b.headTurnRatio), eyeLookX = lerp(a.eyeLookX, b.eyeLookX), eyeLookY = lerp(a.eyeLookY, b.eyeLookY),
            sleepCueIntensity = lerp(a.sleepCueIntensity, b.sleepCueIntensity),
            excitementSparkleIntensity = lerp(a.excitementSparkleIntensity, b.excitementSparkleIntensity),
            footstepPulseParity = b.footstepPulseParity
        )
    }
}
