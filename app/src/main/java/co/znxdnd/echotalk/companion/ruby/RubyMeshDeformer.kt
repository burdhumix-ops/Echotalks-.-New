package co.znxdnd.echotalk.companion.ruby

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-allocation 2D bilinear mesh deformer for Ruby's exact 490x450 cutout PNG.
 * Uses precomputed Gaussian anatomical weight fields so:
 * - At rest (or reducedMotion), EVERY vertex matches rest coordinates bit-for-bit
 *   (100.0% unmodified reference pixels).
 * - Ruby's eyes, nose, mouth, and blush core are rigidly shielded from curl/ear warp.
 * - Ruby's boots are pinned to the floor so her feet never drift or float.
 * - Her plush fawn ears rotate/bounce independently around their measured skull roots.
 * - Her 12 curly hair zones warp smoothly like coiled ringlets with zero seam tears.
 */
class RubyMeshDeformer(
    val meshWidth: Int = DEFAULT_MESH_W,
    val meshHeight: Int = DEFAULT_MESH_H
) {
    companion object {
        const val DEFAULT_MESH_W: Int = 20
        const val DEFAULT_MESH_H: Int = 20

        // Measured exact landmarks on ruby_companion_cutout.png (490 x 450)
        const val LEFT_EAR_ROOT_X = 0.145f
        const val LEFT_EAR_ROOT_Y = 0.285f
        const val RIGHT_EAR_ROOT_X = 0.740f
        const val RIGHT_EAR_ROOT_Y = 0.265f

        const val FACE_CORE_CX = 0.398f
        const val FACE_CORE_CY = 0.445f
        const val FACE_CORE_RX = 0.195f
        const val FACE_CORE_RY = 0.145f

        const val WAVE_ARM_CX = 0.525f
        const val WAVE_ARM_CY = 0.640f
        const val WAVE_ARM_RX = 0.105f
        const val WAVE_ARM_RY = 0.105f

        const val BOOT_PIN_START_Y = 0.875f
        const val BOOT_PIN_FULL_Y = 0.945f
        const val PIVOT_X = 0.470f
        const val PIVOT_Y = 0.960f
    }

    val cols: Int = meshWidth + 1
    val rows: Int = meshHeight + 1
    val vertexCount: Int = cols * rows
    val floatCount: Int = vertexCount * 2

    private val zoneCount = RubyCurlZone.entries.size

    // Normalized rest vertex coordinates [0..1]
    val restNormX = FloatArray(vertexCount)
    val restNormY = FloatArray(vertexCount)

    // Precomputed anatomical weight tables (strictly constant after construction)
    val leftEarWeights = FloatArray(vertexCount)
    val rightEarWeights = FloatArray(vertexCount)
    val faceShieldMask = FloatArray(vertexCount) // 0 = rigid face core, 1 = free to warp
    val bootPinMask = FloatArray(vertexCount)    // 0 = pinned at boots, 1 = free above boots
    val waveArmWeights = FloatArray(vertexCount)
    val breathTorsoWeights = FloatArray(vertexCount)
    val curlWeights = FloatArray(vertexCount * zoneCount)

    init {
        val zones = RubyCurlZone.entries
        for (row in 0..meshHeight) {
            val ny = row.toFloat() / meshHeight.toFloat()
            for (col in 0..meshWidth) {
                val nx = col.toFloat() / meshWidth.toFloat()
                val idx = row * cols + col
                restNormX[idx] = nx
                restNormY[idx] = ny

                // 1. Floor pin smoothly holds boots planted with zero slide
                val floorFree = smoothstep(BOOT_PIN_FULL_Y, BOOT_PIN_START_Y, ny)
                bootPinMask[idx] = floorFree

                // 2. Rigid face shield protects eyes, nose, mouth, and blush from curl/ear smear
                val fdx = (nx - FACE_CORE_CX) / FACE_CORE_RX
                val fdy = (ny - FACE_CORE_CY) / FACE_CORE_RY
                val fDist = kotlin.math.sqrt(fdx * fdx + fdy * fdy)
                // Strictly 0 inside r <= 0.72, smoothly rising to 1 at r >= 1.08
                faceShieldMask[idx] = smoothstep(0.72f, 1.08f, fDist)

                // 3. Soft plush horizontal fawn ears (independent root -> tip weighting)
                val lex = (nx - 0.085f) / 0.072f
                val ley = (ny - 0.305f) / 0.072f
                val leftTipRamp = smoothstep(LEFT_EAR_ROOT_X + 0.01f, 0.055f, nx)
                leftEarWeights[idx] = exp(-(lex * lex + ley * ley) * 1.45f) * leftTipRamp * faceShieldMask[idx]

                val rex = (nx - 0.865f) / 0.145f
                val rey = (ny - 0.278f) / 0.092f
                val rightTipRamp = smoothstep(RIGHT_EAR_ROOT_X - 0.01f, 0.945f, nx)
                rightEarWeights[idx] = exp(-(rex * rex + rey * rey) * 1.35f) * rightTipRamp * faceShieldMask[idx]

                // 4. Front white-cuffed waving arm
                val wax = (nx - WAVE_ARM_CX) / WAVE_ARM_RX
                val way = (ny - WAVE_ARM_CY) / WAVE_ARM_RY
                waveArmWeights[idx] = exp(-(wax * wax + way * way) * 2.1f) * floorFree * faceShieldMask[idx]

                // 5. Gentle breathing expansion concentrated on upper torso/head, zero at feet
                breathTorsoWeights[idx] = smoothstep(0.92f, 0.42f, ny) * floorFree

                // 6. Smooth normalized Gaussian influence per curly hair guide zone
                val mask = floorFree * faceShieldMask[idx] * (1f - leftEarWeights[idx] * 0.85f) * (1f - rightEarWeights[idx] * 0.85f)
                var wSum = 0f
                val rowBase = idx * zoneCount
                for (zIdx in 0 until zoneCount) {
                    val z = zones[zIdx]
                    val gx = (nx - z.cx) / z.rx
                    val gy = (ny - z.cy) / z.ry
                    val d2 = gx * gx + gy * gy
                    val raw = if (d2 < 3.6f) exp(-d2 * 1.55f) else 0f
                    val w = raw * mask
                    curlWeights[rowBase + zIdx] = w
                    wSum += w
                }
                // Cap total overlapping curl weight at 1.0 so curls never double-stretch
                if (wSum > 1f) {
                    val inv = 1f / wSum
                    for (zIdx in 0 until zoneCount) {
                        curlWeights[rowBase + zIdx] *= inv
                    }
                }
            }
        }
    }

    /** Creates a reusable vertex buffer sized exactly for drawBitmapMesh. */
    fun allocateVertexBuffer(): FloatArray = FloatArray(floatCount)

    /**
     * Populates [outVerts] in-place for exact canvas dimensions ([widthPx] x [heightPx]).
     * Zero allocations per call. Guaranteed bit-identical to rest grid when [reducedMotion] is true.
     */
    fun deformInto(
        outVerts: FloatArray,
        widthPx: Float,
        heightPx: Float,
        coilEngine: RubyCoilHairEngine,
        ears: RubyEarsPose,
        body: RubyBodyPose,
        elapsedTimeSec: Float,
        reducedMotion: Boolean
    ) {
        require(outVerts.size >= floatCount) { "outVerts must hold at least $floatCount floats" }
        if (reducedMotion || (coilEngine.isAtExactRest && isPoseNeutral(ears, body) && abs(elapsedTimeSec) < 1e-6f)) {
            writeRestVerts(outVerts, widthPx, heightPx)
            return
        }

        val breathe = sin(elapsedTimeSec * 2.1f)
        val clampedSquashX = body.squashX.coerceIn(0.94f, 1.06f)
        val clampedStretchY = body.stretchY.coerceIn(0.94f, 1.06f)
        val torsoScaleX = clampedSquashX * (1f - breathe * 0.0045f) - 1f
        val torsoScaleY = clampedStretchY * (1f + breathe * 0.0115f) - 1f

        // Compute ear tip rotation angles from the existing 3-bone plush fawn ear physics
        val leftEarRad = ((ears.left.rootRollDeg * 0.5f + ears.left.midRollDeg * 0.35f + ears.left.tipRollDeg * 0.25f)
            .coerceIn(-16f, 16f)) * (PI.toFloat() / 180f)
        val rightEarRad = ((ears.right.rootRollDeg * 0.5f + ears.right.midRollDeg * 0.35f + ears.right.tipRollDeg * 0.25f)
            .coerceIn(-16f, 16f)) * (PI.toFloat() / 180f)
        val lCos = cos(leftEarRad)
        val lSin = sin(leftEarRad)
        val rCos = cos(rightEarRad)
        val rSin = sin(rightEarRad)

        val waveBoost = coilEngine.waveFactor
        val waveDx = sin(waveBoost * 1.4f) * 0.018f
        val waveDy = -abs(waveBoost) * 0.022f

        val aspect = if (heightPx > 0f) widthPx / heightPx else (RubySpec.REF_WIDTH.toFloat() / RubySpec.REF_HEIGHT.toFloat())
        val invAspect = 1f / aspect

        val dxArr = coilEngine.dx
        val dyArr = coilEngine.dy

        for (i in 0 until vertexCount) {
            val rx = restNormX[i]
            val ry = restNormY[i]

            var offX = 0f
            var offY = 0f

            // 1. Subtle grounded breathing & squash/stretch around boots pivot
            val bW = breathTorsoWeights[i]
            if (bW > 0.0001f) {
                offX += (rx - PIVOT_X) * torsoScaleX * bW
                offY += (ry - PIVOT_Y) * torsoScaleY * bW
            }

            // 2. Plush horizontal fawn ears rotate independently around their exact skull root
            val leW = leftEarWeights[i]
            if (leW > 0.0001f) {
                val lx = (rx - LEFT_EAR_ROOT_X) * aspect
                val ly = (ry - LEFT_EAR_ROOT_Y)
                val rotX = (lx * lCos - ly * lSin) * invAspect - (rx - LEFT_EAR_ROOT_X)
                val rotY = (lx * lSin + ly * lCos) - (ry - LEFT_EAR_ROOT_Y)
                offX += rotX * leW
                offY += rotY * leW
            }
            val reW = rightEarWeights[i]
            if (reW > 0.0001f) {
                val ex = (rx - RIGHT_EAR_ROOT_X) * aspect
                val ey = (ry - RIGHT_EAR_ROOT_Y)
                val rotX = (ex * rCos - ey * rSin) * invAspect - (rx - RIGHT_EAR_ROOT_X)
                val rotY = (ex * rSin + ey * rCos) - (ry - RIGHT_EAR_ROOT_Y)
                offX += rotX * reW
                offY += rotY * reW
            }

            // 3. Independent Merida-inspired coil-spring hair curl zones
            val rowBase = i * zoneCount
            for (zIdx in 0 until zoneCount) {
                val cw = curlWeights[rowBase + zIdx]
                if (cw > 0.0005f) {
                    offX += dxArr[zIdx] * cw
                    offY += dyArr[zIdx] * cw
                }
            }

            // 4. Playful waving front white-cuffed arm lift
            val wW = waveArmWeights[i]
            if (wW > 0.0005f) {
                offX += waveDx * wW
                offY += waveDy * wW
            }

            // 5. Hard floor pin guarantees zero boot drift
            val floorScale = bootPinMask[i]
            val finalX = (rx + offX * floorScale).coerceIn(-0.08f, 1.08f)
            val finalY = (ry + offY * floorScale).coerceIn(-0.08f, 1.06f)

            val vi = i * 2
            outVerts[vi] = finalX * widthPx
            outVerts[vi + 1] = finalY * heightPx
        }
    }

    /** Writes exact unmodified rest coordinates into [outVerts]. */
    fun writeRestVerts(outVerts: FloatArray, widthPx: Float, heightPx: Float) {
        for (i in 0 until vertexCount) {
            val vi = i * 2
            outVerts[vi] = restNormX[i] * widthPx
            outVerts[vi + 1] = restNormY[i] * heightPx
        }
    }

    /** Computes the warped Y offset for a face anchor so eyelids/blush ride smoothly with breathing. */
    fun faceAnchorOffsetY(
        normY: Float,
        body: RubyBodyPose,
        elapsedTimeSec: Float,
        reducedMotion: Boolean
    ): Float {
        if (reducedMotion) return 0f
        val breathe = sin(elapsedTimeSec * 2.1f)
        val torsoScaleY = body.stretchY.coerceIn(0.94f, 1.06f) * (1f + breathe * 0.0115f) - 1f
        val bW = smoothstep(0.92f, 0.42f, normY) * smoothstep(BOOT_PIN_FULL_Y, BOOT_PIN_START_Y, normY)
        return (normY - PIVOT_Y) * torsoScaleY * bW
    }

    private fun isPoseNeutral(ears: RubyEarsPose, body: RubyBodyPose): Boolean =
        abs(ears.left.rootRollDeg) < 1e-4f &&
            abs(ears.left.midRollDeg) < 1e-4f &&
            abs(ears.left.tipRollDeg) < 1e-4f &&
            abs(ears.right.rootRollDeg) < 1e-4f &&
            abs(ears.right.midRollDeg) < 1e-4f &&
            abs(ears.right.tipRollDeg) < 1e-4f &&
            abs(body.squashX - 1f) < 1e-4f &&
            abs(body.stretchY - 1f) < 1e-4f

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val denom = edge1 - edge0
        if (abs(denom) < 1e-6f) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / denom).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
