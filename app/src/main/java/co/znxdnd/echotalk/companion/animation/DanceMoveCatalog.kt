package co.znxdnd.echotalk.companion.animation

import co.znxdnd.echotalk.companion.rig.HandRigPose
import co.znxdnd.echotalk.companion.rig.LimbRigPose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

enum class DanceMove(val label: String) {
    GROOVE_BOUNCE("Groove Bounce"),
    HIP_SWAY("Hip Sway"),
    ARM_WAVE_LEFT("Arm Wave Left"),
    ARM_WAVE_RIGHT("Arm Wave Right"),
    CHEST_POP("Chest Pop"),
    SHOULDER_SHIMMY("Shoulder Shimmy"),
    SPIN_TURN("Spin Turn"),
    MOONWALK_GLIDE("Moonwalk Glide"),
    V_STEP("V Step"),
    ROBOT_LOCK("Robot Lock"),
    SHUFFLE_CUT("Shuffle Cut"),
    SALSA_STEP("Salsa Step"),
    DAB_POSE("Dab Pose"),
    DISCO_POINT("Disco Point"),
    MOON_HOP("Moon Hop"),
    TWIRL_DIP("Twirl Dip"),
    JAZZ_SQUARE("Jazz Square"),
    WINDMILL_ARMS("Windmill Arms"),
    CROSS_STEP("Cross Step"),
    HEEL_TOE("Heel Toe"),
    BODY_ROLL("Body Roll"),
    CLAP_RHYTHM("Clap Rhythm"),
    SKATE_SLIDE("Skate Slide"),
    KRUMP_STOMP("Krump Stomp"),
    TUTTING_BOX("Tutting Box"),
    STAR_JUMP("Star Jump"),
    VICTORY_STRUT("Victory Strut"),
    CHILL_NOD("Chill Nod"),
    BREAK_FREEZE("Break Freeze"),
    HEAD_BOB_SYNC("Head Bob Sync"),
    SIDE_BOUNCE("Side Bounce"),
    RUNNING_MAN("Running Man")
}

internal object DanceMoveProfiles {
    private const val TAU = (PI * 2.0).toFloat()

    internal fun frame(
        rootX: Float = 0f,
        rootY: Float = 0f,
        rootTilt: Float = 0f,
        pelvisY: Float = 0f,
        torsoLean: Float = 0f,
        torsoTwist: Float = 0f,
        shoulderBounceY: Float = 0f,
        lArm: LimbRigPose = LimbRigPose(24f, 24f),
        rArm: LimbRigPose = LimbRigPose(-24f, -24f),
        lHand: HandRigPose = HandRigPose.open(0.72f, 0.65f),
        rHand: HandRigPose = HandRigPose.open(0.72f, 0.65f),
        lHip: Float = 0f,
        rHip: Float = 0f,
        lKnee: Float = 0f,
        rKnee: Float = 0f,
        lExt: Float = 0f,
        rExt: Float = 0f,
        headTilt: Float = 0f,
        headNod: Float = 0f,
        headTurn: Float = 0f
    ): PrimaryMotionFrame = PrimaryMotionFrame(
        rootX = rootX,
        rootY = rootY,
        rootTiltDeg = rootTilt,
        pelvisY = pelvisY,
        torsoLeanDeg = torsoLean,
        torsoTwistX = torsoTwist,
        shoulderBounceY = shoulderBounceY,
        leftArm = lArm,
        rightArm = rArm,
        leftHand = lHand,
        rightHand = rHand,
        leftLeg = LimbRigPose(upperDeg = lHip, lowerDeg = lKnee, extremityDeg = lExt),
        rightLeg = LimbRigPose(upperDeg = rHip, lowerDeg = rKnee, extremityDeg = rExt),
        headTiltDeg = headTilt,
        headNodDeg = headNod,
        headTurnRatio = headTurn
    )

    internal fun evaluateFirstHalf(
        move: DanceMove,
        p: Float,
        theta: Float,
        halfTheta: Float,
        quarterTheta: Float,
        e: Float,
        kick: Float,
        bounce: Float,
        altSide: Float
    ): PrimaryMotionFrame = when (move) {
        DanceMove.GROOVE_BOUNCE -> frame(
            rootX = sin(halfTheta) * 5.2f * e, rootY = bounce, torsoLean = sin(halfTheta) * 6.5f,
            torsoTwist = cos(halfTheta) * 0.36f,
            lArm = LimbRigPose(42f + sin(theta) * 26f, 34f + cos(theta) * 14f),
            rArm = LimbRigPose(-42f + sin(theta) * 26f, -34f - cos(theta) * 14f),
            lHip = sin(halfTheta) * 14f, rHip = -sin(halfTheta) * 14f,
            lKnee = abs(sin(theta)) * 22f, rKnee = abs(cos(theta)) * 22f,
            headTilt = -sin(halfTheta) * 7f, headNod = sin(theta * 2f) * 3.5f
        )
        DanceMove.HIP_SWAY -> frame(
            rootX = sin(halfTheta) * 8.5f * e, rootY = bounce * 0.7f,
            torsoLean = -sin(halfTheta) * 9.5f, torsoTwist = sin(halfTheta) * 0.45f,
            lArm = LimbRigPose(26f + cos(halfTheta) * 18f, 44f), rArm = LimbRigPose(-26f - cos(halfTheta) * 18f, -44f),
            lHip = sin(halfTheta) * 18f, rHip = -sin(halfTheta) * 18f, headTilt = sin(halfTheta) * 8.5f
        )
        DanceMove.ARM_WAVE_LEFT -> frame(
            rootX = -2.5f * e, rootY = bounce * 0.75f, torsoLean = 6f * sin(theta),
            lArm = LimbRigPose(96f + sin(theta) * 32f, 22f + sin(theta - 0.9f) * 38f, sin(theta - 1.6f) * 24f),
            rArm = LimbRigPose(-24f, -32f), lHand = HandRigPose.open(0.92f, 0.85f), headTilt = 7f * sin(theta)
        )
        DanceMove.ARM_WAVE_RIGHT -> frame(
            rootX = 2.5f * e, rootY = bounce * 0.75f, torsoLean = -6f * sin(theta),
            lArm = LimbRigPose(24f, 32f),
            rArm = LimbRigPose(-96f - sin(theta) * 32f, -22f - sin(theta - 0.9f) * 38f, -sin(theta - 1.6f) * 24f),
            rHand = HandRigPose.open(0.92f, 0.85f), headTilt = -7f * sin(theta)
        )
        DanceMove.CHEST_POP -> frame(
            rootY = bounce * 0.55f, pelvisY = -kick * 2.2f, torsoLean = -(kick * 8f + sin(theta) * 4.5f),
            shoulderBounceY = -kick * 3.2f,
            lArm = LimbRigPose(34f, 64f + kick * 14f), rArm = LimbRigPose(-34f, -64f - kick * 14f),
            lKnee = 12f + kick * 16f, rKnee = 12f + kick * 16f, headNod = kick * 7f
        )
        DanceMove.SHOULDER_SHIMMY -> frame(
            rootY = -abs(sin(theta * 2f)) * 2.2f, shoulderBounceY = sin(theta * 4f) * 2.8f * e,
            torsoTwist = sin(theta * 2f) * 0.55f,
            lArm = LimbRigPose(28f + sin(theta * 2f) * 18f, 48f), rArm = LimbRigPose(-28f + sin(theta * 2f) * 18f, -48f),
            headTilt = cos(theta * 2f) * 5.5f
        )
        DanceMove.SPIN_TURN -> frame(
            rootY = bounce * 0.8f, torsoTwist = sin(quarterTheta) * 0.92f,
            lArm = LimbRigPose(74f, 28f), rArm = LimbRigPose(-74f, -28f),
            lHand = HandRigPose.open(0.8f, 0.7f), rHand = HandRigPose.open(0.8f, 0.7f), headTurn = sin(quarterTheta) * 0.78f
        )
        DanceMove.MOONWALK_GLIDE -> frame(
            rootX = -sin(quarterTheta) * 10f * e, rootY = -1.2f, torsoLean = 7f,
            lArm = LimbRigPose(36f * sin(halfTheta), 42f), rArm = LimbRigPose(-36f * sin(halfTheta), -42f),
            lHip = sin(halfTheta) * 22f, rHip = -sin(halfTheta) * 22f,
            lKnee = maxOf(0f, cos(halfTheta)) * 32f, rKnee = maxOf(0f, -cos(halfTheta)) * 32f, headNod = 4f * sin(theta)
        )
        DanceMove.V_STEP -> frame(
            rootX = altSide * 6.5f * sin(theta * 0.5f), rootY = bounce,
            lArm = LimbRigPose(118f + sin(theta) * 18f, 16f), rArm = LimbRigPose(-118f - sin(theta) * 18f, -16f),
            lHand = HandRigPose.peace(), rHand = HandRigPose.peace(),
            lHip = -18f * abs(sin(halfTheta)), rHip = 18f * abs(cos(halfTheta))
        )
        DanceMove.ROBOT_LOCK -> frame(
            rootY = -(if (p < 0.25f) 2.2f else 0f), torsoTwist = altSide * 0.52f,
            lArm = LimbRigPose(88f, 88f * altSide, 0f), rArm = LimbRigPose(-88f, -88f * altSide, 0f),
            lHand = HandRigPose.open(0.95f, 0.9f), rHand = HandRigPose.open(0.95f, 0.9f),
            headTurn = altSide * 0.58f, headTilt = altSide * 9f
        )
        DanceMove.SHUFFLE_CUT -> frame(
            rootX = sin(halfTheta) * 9.5f * e, rootY = -abs(sin(theta * 2f)) * 4.5f, torsoLean = sin(halfTheta) * 5f,
            lArm = LimbRigPose(28f + cos(theta) * 22f, 52f), rArm = LimbRigPose(-28f - cos(theta) * 22f, -52f),
            lHip = sin(theta) * 24f, rHip = -sin(theta) * 24f,
            lKnee = maxOf(0f, sin(theta)) * 42f, rKnee = maxOf(0f, -sin(theta)) * 42f
        )
        DanceMove.SALSA_STEP -> frame(
            rootX = sin(halfTheta) * 6f, rootY = bounce * 0.65f, torsoTwist = cos(halfTheta) * 0.62f,
            lArm = LimbRigPose(56f, 64f + sin(theta) * 18f), rArm = LimbRigPose(-56f, -64f - cos(theta) * 18f),
            lHip = sin(halfTheta) * 20f, rHip = -sin(halfTheta) * 20f, headTilt = -sin(halfTheta) * 7.5f
        )
        DanceMove.DAB_POSE -> frame(
            rootX = altSide * 3f, rootY = bounce * 0.6f, torsoLean = altSide * 9f,
            lArm = LimbRigPose(altSide * 124f, 44f), rArm = LimbRigPose(-altSide * 138f, -12f),
            headNod = 11f, headTilt = -altSide * 14f, headTurn = altSide * 0.4f
        )
        DanceMove.DISCO_POINT -> frame(
            rootX = sin(halfTheta) * 4.5f, rootY = bounce, torsoLean = -altSide * 6f,
            lArm = if (altSide > 0f) LimbRigPose(142f, 12f) else LimbRigPose(24f, 38f),
            rArm = if (altSide < 0f) LimbRigPose(-142f, -12f) else LimbRigPose(-24f, -38f),
            lHand = if (altSide > 0f) HandRigPose.point() else HandRigPose.relaxed(),
            rHand = if (altSide < 0f) HandRigPose.point() else HandRigPose.relaxed(),
            lHip = -10f, rHip = 10f
        )
        DanceMove.MOON_HOP -> frame(
            rootY = -abs(sin(theta)) * 8.2f * e, torsoLean = sin(halfTheta) * 5f,
            lArm = LimbRigPose(62f + sin(theta) * 28f, 32f), rArm = LimbRigPose(-62f - sin(theta) * 28f, -32f),
            lKnee = abs(sin(theta)) * 34f, rKnee = abs(sin(theta)) * 34f
        )
        else -> frame(
            rootY = 2.5f * abs(sin(theta)), rootTilt = sin(halfTheta) * 7f, torsoTwist = sin(halfTheta) * 0.85f,
            lArm = LimbRigPose(92f, 24f), rArm = LimbRigPose(-92f, -24f),
            lKnee = 26f * abs(sin(theta)), rKnee = 26f * abs(sin(theta))
        )
    }
}
