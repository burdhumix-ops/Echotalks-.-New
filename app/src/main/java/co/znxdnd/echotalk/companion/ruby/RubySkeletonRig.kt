package co.znxdnd.echotalk.companion.ruby

import co.znxdnd.echotalk.companion.rig.Euler3D
import co.znxdnd.echotalk.companion.rig.Vec3

/**
 * Canonical simplified body skeleton + facial, soft plush fawn/animal ear, and grouped curly hair rig for Ruby.
 * Strictly omits individual finger bones, toe bones, UpperChest, and Wrist bones to match
 * Ruby's compact chibi proportions and lightweight mobile runtime budget.
 */
object RubySkeletonRig {
    const val ROOT_BONE = "RUBY_ROOT"
    const val CHARACTER_ROOT = "CHARACTER_ROOT"

    // Simplified body hierarchy: exact required parent -> child links.
    val BODY_PARENT_MAP: LinkedHashMap<String, String?> = linkedMapOf(
        "RUBY_ROOT" to null,
        "CHARACTER_ROOT" to "RUBY_ROOT",
        "PELVIS" to "CHARACTER_ROOT",
        "SPINE_01" to "PELVIS",
        "SPINE_02" to "SPINE_01",
        "CHEST" to "SPINE_02",
        "NECK" to "CHEST",
        "HEAD" to "NECK",
        "LEFT_LEG" to "PELVIS",
        "LEFT_KNEE" to "LEFT_LEG",
        "LEFT_FOOT" to "LEFT_KNEE",
        "RIGHT_LEG" to "PELVIS",
        "RIGHT_KNEE" to "RIGHT_LEG",
        "RIGHT_FOOT" to "RIGHT_KNEE",
        "LEFT_SHOULDER" to "CHARACTER_ROOT",
        "LEFT_UPPER_ARM" to "LEFT_SHOULDER",
        "LEFT_ELBOW" to "LEFT_UPPER_ARM",
        "LEFT_FOREARM" to "LEFT_ELBOW",
        "LEFT_HAND" to "LEFT_FOREARM",
        "RIGHT_SHOULDER" to "CHARACTER_ROOT",
        "RIGHT_UPPER_ARM" to "RIGHT_SHOULDER",
        "RIGHT_ELBOW" to "RIGHT_UPPER_ARM",
        "RIGHT_FOREARM" to "RIGHT_ELBOW",
        "RIGHT_HAND" to "RIGHT_FOREARM"
    )

    // Facial rig bones attached directly under HEAD.
    val FACE_PARENT_MAP: LinkedHashMap<String, String> = linkedMapOf(
        "Jaw" to "HEAD",
        "EyeLeft" to "HEAD",
        "EyelidLeft" to "EyeLeft",
        "EyeRight" to "HEAD",
        "EyelidRight" to "EyeRight",
        "EyebrowLeft" to "HEAD",
        "EyebrowRight" to "HEAD"
    )

    // Independent 3-segment soft plush horizontal fawn/animal ear chains under HEAD
    // (rounded outer tip, golden-tan inner fur hollow, soft lower tuft — NOT elf ears).
    val LEFT_EAR_CHAIN = listOf("LeftEarRoot", "LeftEarMiddle", "LeftEarTip")
    val RIGHT_EAR_CHAIN = listOf("RightEarRoot", "RightEarMiddle", "RightEarTip")
    val EAR_PARENT_MAP: LinkedHashMap<String, String> = linkedMapOf(
        "LeftEarRoot" to "HEAD",
        "LeftEarMiddle" to "LeftEarRoot",
        "LeftEarTip" to "LeftEarMiddle",
        "RightEarRoot" to "HEAD",
        "RightEarMiddle" to "RightEarRoot",
        "RightEarTip" to "RightEarMiddle"
    )

    // Complete 360-degree curly hair hierarchy under HEAD -> Ruby_Hair_Root.
    val HAIR_ROOT = "Ruby_Hair_Root"
    val SCALP_BASE = "Scalp_Base"

    enum class HairSection(val stiffnessOmega: Float, val dampingRatio: Float, val maxAngleDeg: Float) {
        CROWN(stiffnessOmega = 16.0f, dampingRatio = 0.72f, maxAngleDeg = 14f),
        FRONT_FRINGE(stiffnessOmega = 21.0f, dampingRatio = 0.80f, maxAngleDeg = 10f), // Keeps bangs off eyes
        SIDE(stiffnessOmega = 13.5f, dampingRatio = 0.65f, maxAngleDeg = 22f),
        BACK_UPPER(stiffnessOmega = 13.0f, dampingRatio = 0.66f, maxAngleDeg = 18f),
        BACK_MIDDLE(stiffnessOmega = 10.5f, dampingRatio = 0.60f, maxAngleDeg = 24f),
        BACK_LOWER(stiffnessOmega = 8.8f, dampingRatio = 0.56f, maxAngleDeg = 30f)
    }

    data class HairGroupDef(
        val groupName: String,
        val section: HairSection,
        val rootBone: String = "${groupName}_Root",
        val midBone: String = "${groupName}_Mid",
        val tipBone: String = "${groupName}_Tip",
        val restOffset: Vec3
    )

    val HAIR_GROUPS: List<HairGroupDef> = listOf(
        // Crown
        HairGroupDef("Crown_Left_Curls", HairSection.CROWN, restOffset = Vec3(-0.22f, 0.34f, 0.02f)),
        HairGroupDef("Crown_Center_Curls", HairSection.CROWN, restOffset = Vec3(0.0f, 0.38f, 0.03f)),
        HairGroupDef("Crown_Right_Curls", HairSection.CROWN, restOffset = Vec3(0.22f, 0.34f, 0.02f)),
        // Front fringe
        HairGroupDef("Fringe_Left", HairSection.FRONT_FRINGE, restOffset = Vec3(-0.14f, 0.24f, 0.26f)),
        HairGroupDef("Fringe_Center", HairSection.FRONT_FRINGE, restOffset = Vec3(0.0f, 0.25f, 0.28f)),
        HairGroupDef("Fringe_Right", HairSection.FRONT_FRINGE, restOffset = Vec3(0.14f, 0.24f, 0.26f)),
        // Side Left
        HairGroupDef("Left_Front_Curls", HairSection.SIDE, restOffset = Vec3(-0.28f, 0.14f, 0.12f)),
        HairGroupDef("Left_Middle_Curls", HairSection.SIDE, restOffset = Vec3(-0.31f, 0.04f, -0.02f)),
        HairGroupDef("Left_Lower_Curls", HairSection.SIDE, restOffset = Vec3(-0.29f, -0.14f, -0.04f)),
        // Side Right
        HairGroupDef("Right_Front_Curls", HairSection.SIDE, restOffset = Vec3(0.28f, 0.14f, 0.12f)),
        HairGroupDef("Right_Middle_Curls", HairSection.SIDE, restOffset = Vec3(0.31f, 0.04f, -0.02f)),
        HairGroupDef("Right_Lower_Curls", HairSection.SIDE, restOffset = Vec3(0.29f, -0.14f, -0.04f)),
        // Back Upper
        HairGroupDef("Back_Upper_Left_Curls", HairSection.BACK_UPPER, restOffset = Vec3(-0.22f, 0.20f, -0.24f)),
        HairGroupDef("Back_Upper_Center_Curls", HairSection.BACK_UPPER, restOffset = Vec3(0.0f, 0.22f, -0.28f)),
        HairGroupDef("Back_Upper_Right_Curls", HairSection.BACK_UPPER, restOffset = Vec3(0.22f, 0.20f, -0.24f)),
        // Back Middle
        HairGroupDef("Back_Middle_Left_Curls", HairSection.BACK_MIDDLE, restOffset = Vec3(-0.25f, 0.00f, -0.26f)),
        HairGroupDef("Back_Middle_Center_Curls", HairSection.BACK_MIDDLE, restOffset = Vec3(0.0f, -0.02f, -0.30f)),
        HairGroupDef("Back_Middle_Right_Curls", HairSection.BACK_MIDDLE, restOffset = Vec3(0.25f, 0.00f, -0.26f)),
        // Back Lower
        HairGroupDef("Back_Lower_Left_Curls", HairSection.BACK_LOWER, restOffset = Vec3(-0.24f, -0.24f, -0.25f)),
        HairGroupDef("Back_Lower_Center_Curls", HairSection.BACK_LOWER, restOffset = Vec3(0.0f, -0.26f, -0.28f)),
        HairGroupDef("Back_Lower_Right_Curls", HairSection.BACK_LOWER, restOffset = Vec3(0.24f, -0.24f, -0.25f))
    )

    // Disallowed detailed anatomy tokens (must never exist on Ruby's simplified body rig).
    val FORBIDDEN_ANATOMY_TOKENS = listOf(
        "finger", "thumb", "index", "middle_0", "ring_0", "pinky", "toe", "metatarsal", "wrist", "upperchest"
    )

    val EXTENDED_SHAPE_KEYS: List<String> = listOf(
        "Blink", "SmileOpen", "BrowRaise", "BrowFrown", "Squint", "MouthO", "MouthTalk", "Blush"
    )

    fun allBoneNames(): List<String> = buildList {
        addAll(BODY_PARENT_MAP.keys)
        addAll(FACE_PARENT_MAP.keys)
        addAll(EAR_PARENT_MAP.keys)
        add(HAIR_ROOT)
        add(SCALP_BASE)
        HAIR_GROUPS.forEach { g ->
            add(g.rootBone)
            add(g.midBone)
            add(g.tipBone)
        }
    }

    fun hasForbiddenAnatomyBones(boneNames: Collection<String>): Boolean =
        boneNames.any { name ->
            val low = name.lowercase()
            FORBIDDEN_ANATOMY_TOKENS.any { token -> low.contains(token) }
        }

    fun backHairGroups(): List<HairGroupDef> =
        HAIR_GROUPS.filter {
            it.section == HairSection.BACK_UPPER ||
                it.section == HairSection.BACK_MIDDLE ||
                it.section == HairSection.BACK_LOWER
        }
}

/** Local pose rotations for Ruby's simplified body skeleton (zero finger/toe joints). */
data class RubyBodyPose(
    val rootOffset: Vec3 = Vec3.ZERO,
    val pelvis: Euler3D = Euler3D.ZERO,
    val spine01: Euler3D = Euler3D.ZERO,
    val spine02: Euler3D = Euler3D.ZERO,
    val chest: Euler3D = Euler3D.ZERO,
    val neck: Euler3D = Euler3D.ZERO,
    val head: Euler3D = Euler3D.ZERO,
    val leftShoulder: Euler3D = Euler3D.ZERO,
    val leftUpperArm: Euler3D = Euler3D.ZERO,
    val leftElbow: Euler3D = Euler3D.ZERO,
    val leftForearm: Euler3D = Euler3D.ZERO,
    val leftHand: Euler3D = Euler3D.ZERO,
    val rightShoulder: Euler3D = Euler3D.ZERO,
    val rightUpperArm: Euler3D = Euler3D.ZERO,
    val rightElbow: Euler3D = Euler3D.ZERO,
    val rightForearm: Euler3D = Euler3D.ZERO,
    val rightHand: Euler3D = Euler3D.ZERO,
    val leftLeg: Euler3D = Euler3D.ZERO,
    val leftKnee: Euler3D = Euler3D.ZERO,
    val leftFoot: Euler3D = Euler3D.ZERO,
    val rightLeg: Euler3D = Euler3D.ZERO,
    val rightKnee: Euler3D = Euler3D.ZERO,
    val rightFoot: Euler3D = Euler3D.ZERO,
    val squashX: Float = 1f,
    val stretchY: Float = 1f
) {
    fun lerpTo(target: RubyBodyPose, t: Float): RubyBodyPose {
        val c = t.coerceIn(0f, 1f)
        return RubyBodyPose(
            rootOffset = Vec3.lerp(rootOffset, target.rootOffset, c),
            pelvis = Euler3D.lerp(pelvis, target.pelvis, c),
            spine01 = Euler3D.lerp(spine01, target.spine01, c),
            spine02 = Euler3D.lerp(spine02, target.spine02, c),
            chest = Euler3D.lerp(chest, target.chest, c),
            neck = Euler3D.lerp(neck, target.neck, c),
            head = Euler3D.lerp(head, target.head, c),
            leftShoulder = Euler3D.lerp(leftShoulder, target.leftShoulder, c),
            leftUpperArm = Euler3D.lerp(leftUpperArm, target.leftUpperArm, c),
            leftElbow = Euler3D.lerp(leftElbow, target.leftElbow, c),
            leftForearm = Euler3D.lerp(leftForearm, target.leftForearm, c),
            leftHand = Euler3D.lerp(leftHand, target.leftHand, c),
            rightShoulder = Euler3D.lerp(rightShoulder, target.rightShoulder, c),
            rightUpperArm = Euler3D.lerp(rightUpperArm, target.rightUpperArm, c),
            rightElbow = Euler3D.lerp(rightElbow, target.rightElbow, c),
            rightForearm = Euler3D.lerp(rightForearm, target.rightForearm, c),
            rightHand = Euler3D.lerp(rightHand, target.rightHand, c),
            leftLeg = Euler3D.lerp(leftLeg, target.leftLeg, c),
            leftKnee = Euler3D.lerp(leftKnee, target.leftKnee, c),
            leftFoot = Euler3D.lerp(leftFoot, target.leftFoot, c),
            rightLeg = Euler3D.lerp(rightLeg, target.rightLeg, c),
            rightKnee = Euler3D.lerp(rightKnee, target.rightKnee, c),
            rightFoot = Euler3D.lerp(rightFoot, target.rightFoot, c),
            squashX = squashX + (target.squashX - squashX) * c,
            stretchY = stretchY + (target.stretchY - stretchY) * c
        )
    }

    fun toBoneEulerMap(): Map<String, Euler3D> = mapOf(
        "PELVIS" to pelvis,
        "SPINE_01" to spine01,
        "SPINE_02" to spine02,
        "CHEST" to chest,
        "NECK" to neck,
        "HEAD" to head,
        "LEFT_SHOULDER" to leftShoulder,
        "LEFT_UPPER_ARM" to leftUpperArm,
        "LEFT_ELBOW" to leftElbow,
        "LEFT_FOREARM" to leftForearm,
        "LEFT_HAND" to leftHand,
        "RIGHT_SHOULDER" to rightShoulder,
        "RIGHT_UPPER_ARM" to rightUpperArm,
        "RIGHT_ELBOW" to rightElbow,
        "RIGHT_FOREARM" to rightForearm,
        "RIGHT_HAND" to rightHand,
        "LEFT_LEG" to leftLeg,
        "LEFT_KNEE" to leftKnee,
        "LEFT_FOOT" to leftFoot,
        "RIGHT_LEG" to rightLeg,
        "RIGHT_KNEE" to rightKnee,
        "RIGHT_FOOT" to rightFoot
    )
}
