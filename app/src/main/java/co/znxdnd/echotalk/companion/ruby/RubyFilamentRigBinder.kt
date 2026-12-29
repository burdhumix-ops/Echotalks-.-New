package co.znxdnd.echotalk.companion.ruby

import co.znxdnd.echotalk.companion.physics.KinematicsSanitizer
import co.znxdnd.echotalk.companion.rig.Euler3D
import com.google.android.filament.Engine
import com.google.android.filament.TransformManager
import com.google.android.filament.gltfio.FilamentInstance
import io.github.sceneview.node.ModelNode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Binds RubyAnimationDirector's live 102-bone procedural poses, facial gaze/jaw/brows/eyelids,
 * 3-bone soft plush fawn ears, and 21-chain curly hair physics directly to Filament's
 * TransformManager + gltfio morph weights on every frame with zero steady-state allocations.
 */
class RubyFilamentRigBinder private constructor(
    private val transformManager: TransformManager,
    private val boundJoints: Map<String, BoundJoint>
) {
    private class BoundJoint(
        val instance: Int,
        val restLocalMat4: FloatArray
    )

    val boundBoneCount: Int get() = boundJoints.size

    // Scratch buffers reused every frame (zero heap allocations inside Scene.onFrame)
    private val scratchRot = FloatArray(16)
    private val scratchOut = FloatArray(16)
    private val morphScratch = FloatArray(RubySkeletonRig.EXTENDED_SHAPE_KEYS.size)

    fun hasBone(name: String): Boolean = boundJoints.containsKey(name)

    fun applyFrame(node: ModelNode, frame: RubyCharacterFrame, yawAngleDeg: Float) {
        val body = frame.body
        val face = frame.face
        val ears = frame.ears
        val cleanYaw = KinematicsSanitizer.sanitizeFloat(yawAngleDeg, 0f, -360f, 360f)

        transformManager.openLocalTransformTransaction()
        try {
            // Root transform: user yaw rotation + vertical jump/squash translation & squash/stretch
            applyJoint(
                name = RubySkeletonRig.ROOT_BONE,
                pitchDeg = 0f,
                yawDeg = cleanYaw,
                rollDeg = 0f,
                txOffset = body.rootOffset.x,
                tyOffset = body.rootOffset.y,
                tzOffset = body.rootOffset.z,
                scaleX = body.squashX,
                scaleY = body.stretchY,
                scaleZ = body.squashX
            )

            // Simplified body hierarchy (no finger, toe, wrist, or UpperChest bones)
            applyEuler("PELVIS", body.pelvis)
            applyEuler("SPINE_01", body.spine01)
            applyEuler("SPINE_02", body.spine02)
            applyEuler("CHEST", body.chest)
            applyEuler("NECK", body.neck)
            applyEuler("HEAD", body.head)
            applyEuler("LEFT_SHOULDER", body.leftShoulder)
            applyEuler("LEFT_UPPER_ARM", body.leftUpperArm)
            applyEuler("LEFT_ELBOW", body.leftElbow)
            applyEuler("LEFT_FOREARM", body.leftForearm)
            applyEuler("LEFT_HAND", body.leftHand)
            applyEuler("RIGHT_SHOULDER", body.rightShoulder)
            applyEuler("RIGHT_UPPER_ARM", body.rightUpperArm)
            applyEuler("RIGHT_ELBOW", body.rightElbow)
            applyEuler("RIGHT_FOREARM", body.rightForearm)
            applyEuler("RIGHT_HAND", body.rightHand)
            applyEuler("LEFT_LEG", body.leftLeg)
            applyEuler("LEFT_KNEE", body.leftKnee)
            applyEuler("LEFT_FOOT", body.leftFoot)
            applyEuler("RIGHT_LEG", body.rightLeg)
            applyEuler("RIGHT_KNEE", body.rightKnee)
            applyEuler("RIGHT_FOOT", body.rightFoot)

            // Facial rig bones (gaze, eyelids, brows, jaw)
            val eyePitch = -face.eyeLookY * 14f
            val eyeYaw = face.eyeLookX * 16f
            val lidPitch = (face.blinkClosure * 24f + face.eyeSquint * 10f - face.eyeWide * 8f).coerceIn(-12f, 28f)
            val browLPitch = -face.browLeft * 10f
            val browRPitch = -face.browRight * 10f
            val jawPitch = (face.mouthOpenAmount * 14f).coerceIn(0f, 18f)

            applyJoint("EyeLeft", eyePitch, eyeYaw, 0f)
            applyJoint("EyeRight", eyePitch, eyeYaw, 0f)
            applyJoint("EyelidLeft", lidPitch, 0f, 0f)
            applyJoint("EyelidRight", lidPitch, 0f, 0f)
            applyJoint("EyebrowLeft", browLPitch, 0f, face.browLeft * 4f)
            applyJoint("EyebrowRight", browRPitch, 0f, -face.browRight * 4f)
            applyJoint("Jaw", jawPitch, 0f, 0f)

            // Soft plush horizontal fawn/animal ear 3-bone chains
            applyJoint("LeftEarRoot", ears.left.rootPitchDeg, 0f, ears.left.rootRollDeg)
            applyJoint("LeftEarMiddle", ears.left.midPitchDeg, 0f, ears.left.midRollDeg)
            applyJoint("LeftEarTip", ears.left.tipPitchDeg, 0f, ears.left.tipRollDeg)
            applyJoint("RightEarRoot", ears.right.rootPitchDeg, 0f, ears.right.rootRollDeg)
            applyJoint("RightEarMiddle", ears.right.midPitchDeg, 0f, ears.right.midRollDeg)
            applyJoint("RightEarTip", ears.right.tipPitchDeg, 0f, ears.right.tipRollDeg)

            // Complete 360-degree curly hair chains (21 groups x Root/Mid/Tip)
            for (i in frame.hair.indices) {
                val h = frame.hair[i]
                val def = RubySkeletonRig.HAIR_GROUPS.getOrNull(i) ?: continue
                applyJoint(def.rootBone, h.rootPitchDeg, 0f, h.rootRollDeg)
                applyJoint(def.midBone, h.midPitchDeg, 0f, h.midRollDeg)
                applyJoint(def.tipBone, h.tipPitchDeg, 0f, h.tipRollDeg)
            }
        } finally {
            transformManager.commitLocalTransformTransaction()
        }

        fillMorphWeights(face, morphScratch)
        node.setMorphWeights(morphScratch)
        node.modelInstance.animator.updateBoneMatrices()
    }

    private fun applyEuler(name: String, euler: Euler3D) {
        applyJoint(name, euler.pitchDeg, euler.yawDeg, euler.rollDeg)
    }

    private fun applyJoint(
        name: String,
        pitchDeg: Float,
        yawDeg: Float,
        rollDeg: Float,
        txOffset: Float = 0f,
        tyOffset: Float = 0f,
        tzOffset: Float = 0f,
        scaleX: Float = 1f,
        scaleY: Float = 1f,
        scaleZ: Float = 1f
    ) {
        val joint = boundJoints[name] ?: return
        composeLocalTransform(
            restMat4 = joint.restLocalMat4,
            pitchDeg = pitchDeg,
            yawDeg = yawDeg,
            rollDeg = rollDeg,
            txOffset = txOffset,
            tyOffset = tyOffset,
            tzOffset = tzOffset,
            scaleX = scaleX,
            scaleY = scaleY,
            scaleZ = scaleZ,
            tmpRot = scratchRot,
            outMat4 = scratchOut
        )
        transformManager.setTransform(joint.instance, scratchOut)
    }

    companion object {
        fun bind(engine: Engine, modelInstance: FilamentInstance): RubyFilamentRigBinder {
            val tm = engine.transformManager
            val asset = modelInstance.asset
            val joints = LinkedHashMap<String, BoundJoint>(RubySkeletonRig.allBoneNames().size)
            for (boneName in RubySkeletonRig.allBoneNames()) {
                val entity = asset.getFirstEntityByName(boneName)
                if (entity != 0 && tm.hasComponent(entity)) {
                    val inst = tm.getInstance(entity)
                    val rest = FloatArray(16)
                    tm.getTransform(inst, rest)
                    joints[boneName] = BoundJoint(inst, rest)
                }
            }
            return RubyFilamentRigBinder(tm, joints)
        }

        fun fillMorphWeights(face: RubyFacialState, outWeights: FloatArray) {
            if (outWeights.size < 8) return
            val browAvg = ((face.browLeft + face.browRight) * 0.5f)
            outWeights[0] = face.blinkClosure.coerceIn(0f, 1f)
            outWeights[1] = face.smileOpen.coerceIn(0f, 1f)
            outWeights[2] = browAvg.coerceIn(0f, 1f)
            outWeights[3] = (-browAvg).coerceIn(0f, 1f)
            outWeights[4] = face.eyeSquint.coerceIn(0f, 1f)
            outWeights[5] = if (face.mouthShape == RubyMouthShape.SURPRISED_O) face.mouthOpenAmount.coerceIn(0f, 1f) else 0f
            outWeights[6] = if (face.mouthShape == RubyMouthShape.TALKING) face.mouthOpenAmount.coerceIn(0f, 1f) else 0f
            outWeights[7] = face.blushIntensity.coerceIn(0f, 1f)
        }

        /**
         * Builds a column-major 4x4 rotation matrix matching glTF 2.0 right-handed Y * X * Z intrinsic order
         * (same quaternion convention used by export_ruby_glb.py).
         */
        fun eulerDegToColumnMajorMat4(
            pitchDeg: Float,
            yawDeg: Float,
            rollDeg: Float,
            outMat4: FloatArray
        ) {
            val degToRadHalf = (PI / 360.0).toFloat()
            val px = KinematicsSanitizer.sanitizeFloat(pitchDeg, 0f, -180f, 180f) * degToRadHalf
            val py = KinematicsSanitizer.sanitizeFloat(yawDeg, 0f, -360f, 360f) * degToRadHalf
            val pz = KinematicsSanitizer.sanitizeFloat(rollDeg, 0f, -180f, 180f) * degToRadHalf

            val cx = cos(px); val sx = sin(px)
            val cy = cos(py); val sy = sin(py)
            val cz = cos(pz); val sz = sin(pz)

            var qw = cy * cx * cz + sy * sx * sz
            var qx = cy * sx * cz + sy * cx * sz
            var qy = sy * cx * cz - cy * sx * sz
            var qz = cy * cx * sz - sy * sx * cz
            val norm = sqrt(qx * qx + qy * qy + qz * qz + qw * qw).takeIf { it > 1e-6f } ?: 1f
            qx /= norm; qy /= norm; qz /= norm; qw /= norm

            val xx = qx * qx; val yy = qy * qy; val zz = qz * qz
            val xy = qx * qy; val xz = qx * qz; val yz = qy * qz
            val wx = qw * qx; val wy = qw * qy; val wz = qw * qz

            outMat4[0] = 1f - 2f * (yy + zz)
            outMat4[1] = 2f * (xy + wz)
            outMat4[2] = 2f * (xz - wy)
            outMat4[3] = 0f

            outMat4[4] = 2f * (xy - wz)
            outMat4[5] = 1f - 2f * (xx + zz)
            outMat4[6] = 2f * (yz + wx)
            outMat4[7] = 0f

            outMat4[8] = 2f * (xz + wy)
            outMat4[9] = 2f * (yz - wx)
            outMat4[10] = 1f - 2f * (xx + yy)
            outMat4[11] = 0f

            outMat4[12] = 0f
            outMat4[13] = 0f
            outMat4[14] = 0f
            outMat4[15] = 1f
        }

        fun composeLocalTransform(
            restMat4: FloatArray,
            pitchDeg: Float,
            yawDeg: Float,
            rollDeg: Float,
            txOffset: Float,
            tyOffset: Float,
            tzOffset: Float,
            scaleX: Float,
            scaleY: Float,
            scaleZ: Float,
            tmpRot: FloatArray,
            outMat4: FloatArray
        ) {
            eulerDegToColumnMajorMat4(pitchDeg, yawDeg, rollDeg, tmpRot)
            val sx = KinematicsSanitizer.sanitizeFloat(scaleX, 1f, 0.7f, 1.4f)
            val sy = KinematicsSanitizer.sanitizeFloat(scaleY, 1f, 0.7f, 1.4f)
            val sz = KinematicsSanitizer.sanitizeFloat(scaleZ, 1f, 0.7f, 1.4f)

            // Apply scale to rotation basis
            tmpRot[0] *= sx; tmpRot[1] *= sx; tmpRot[2] *= sx
            tmpRot[4] *= sy; tmpRot[5] *= sy; tmpRot[6] *= sy
            tmpRot[8] *= sz; tmpRot[9] *= sz; tmpRot[10] *= sz

            multiplyMat4Into(restMat4, tmpRot, outMat4)
            outMat4[12] = restMat4[12] + KinematicsSanitizer.sanitizeFloat(txOffset, 0f, -2f, 2f)
            outMat4[13] = restMat4[13] + KinematicsSanitizer.sanitizeFloat(tyOffset, 0f, -2f, 2f)
            outMat4[14] = restMat4[14] + KinematicsSanitizer.sanitizeFloat(tzOffset, 0f, -2f, 2f)
            outMat4[15] = 1f
        }

        fun multiplyMat4Into(a: FloatArray, b: FloatArray, out: FloatArray) {
            for (col in 0..3) {
                val c4 = col * 4
                val b0 = b[c4]
                val b1 = b[c4 + 1]
                val b2 = b[c4 + 2]
                val b3 = b[c4 + 3]
                out[c4] = a[0] * b0 + a[4] * b1 + a[8] * b2 + a[12] * b3
                out[c4 + 1] = a[1] * b0 + a[5] * b1 + a[9] * b2 + a[13] * b3
                out[c4 + 2] = a[2] * b0 + a[6] * b1 + a[10] * b2 + a[14] * b3
                out[c4 + 3] = a[3] * b0 + a[7] * b1 + a[11] * b2 + a[15] * b3
            }
        }
    }
}
