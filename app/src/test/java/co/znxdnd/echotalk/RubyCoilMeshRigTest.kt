package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.companion.ruby.EarChainPose
import co.znxdnd.echotalk.companion.ruby.RubyAnimationDirector
import co.znxdnd.echotalk.companion.ruby.RubyBodyPose
import co.znxdnd.echotalk.companion.ruby.RubyCharacterFrame
import co.znxdnd.echotalk.companion.ruby.RubyCoilHairEngine
import co.znxdnd.echotalk.companion.ruby.RubyCompanionEvent
import co.znxdnd.echotalk.companion.ruby.RubyCurlZone
import co.znxdnd.echotalk.companion.ruby.RubyEarsPose
import co.znxdnd.echotalk.companion.ruby.RubyFacialState
import co.znxdnd.echotalk.companion.ruby.RubyMeshDeformer
import co.znxdnd.echotalk.companion.ruby.RubySpec
import co.znxdnd.echotalk.companion.ruby.RubySpriteView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class RubyCoilMeshRigTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun restAndReducedMotionProduceBitIdenticalVertices() {
        val deformer = RubyMeshDeformer()
        val coil = RubyCoilHairEngine()
        val restVerts = deformer.allocateVertexBuffer()
        val outVerts = deformer.allocateVertexBuffer()

        val w = 490f
        val h = 450f
        deformer.writeRestVerts(restVerts, w, h)

        // Neutral initial state = bit-identical to rest grid
        deformer.deformInto(
            outVerts = outVerts,
            widthPx = w,
            heightPx = h,
            coilEngine = coil,
            ears = RubyEarsPose(),
            body = RubyBodyPose(),
            elapsedTimeSec = 0f,
            reducedMotion = false
        )
        for (i in restVerts.indices) {
            assertEquals("Rest vertex mismatch at index $i", restVerts[i], outVerts[i], 0f)
        }

        // Whip hard, then force reducedMotion = true -> must stay bit-identical to rest
        coil.applyWhipImpulse(1.5f, -1.5f, waveKick = 5f)
        coil.step(1f / 60f, RubyCharacterFrame(), "Dance", reducedMotion = false)
        deformer.deformInto(
            outVerts = outVerts,
            widthPx = w,
            heightPx = h,
            coilEngine = coil,
            ears = RubyEarsPose(
                left = EarChainPose(rootRollDeg = 14f, midRollDeg = 10f, tipRollDeg = 12f),
                right = EarChainPose(rootRollDeg = -14f, midRollDeg = -10f, tipRollDeg = -12f)
            ),
            body = RubyBodyPose(squashX = 1.06f, stretchY = 0.94f),
            elapsedTimeSec = 2.5f,
            reducedMotion = true
        )
        for (i in restVerts.indices) {
            assertEquals("Reduced motion vertex mismatch at index $i", restVerts[i], outVerts[i], 0f)
        }
    }

    @Test
    fun faceShieldProtectsEyesNoseAndMouthFromHairAndEarWarp() {
        val deformer = RubyMeshDeformer()
        val zoneCount = RubyCurlZone.entries.size

        fun nearestIdx(nx: Float, ny: Float): Int {
            var best = 0
            var bestD2 = Float.MAX_VALUE
            for (i in 0 until deformer.vertexCount) {
                val dx = deformer.restNormX[i] - nx
                val dy = deformer.restNormY[i] - ny
                val d2 = dx * dx + dy * dy
                if (d2 < bestD2) {
                    bestD2 = d2
                    best = i
                }
            }
            return best
        }

        val protectedPoints = listOf(
            "left_eye" to (RubySpec.LEFT_EYE_X to RubySpec.EYE_Y),
            "right_eye" to (RubySpec.RIGHT_EYE_X to RubySpec.EYE_Y),
            "nose" to (RubySpec.NOSE_X to RubySpec.NOSE_Y),
            "mouth" to (RubySpec.MOUTH_X to RubySpec.MOUTH_Y)
        )
        for ((name, pt) in protectedPoints) {
            val idx = nearestIdx(pt.first, pt.second)
            assertEquals("Face shield must be 0 at $name", 0f, deformer.faceShieldMask[idx], 0.001f)
            assertEquals("Left ear weight must be 0 at $name", 0f, deformer.leftEarWeights[idx], 0.001f)
            assertEquals("Right ear weight must be 0 at $name", 0f, deformer.rightEarWeights[idx], 0.001f)
            val base = idx * zoneCount
            for (z in 0 until zoneCount) {
                assertEquals("Curl weight $z must be 0 at $name", 0f, deformer.curlWeights[base + z], 0.001f)
            }
        }
    }

    @Test
    fun plantedBootsNeverSlipDuringWildMotion() {
        val deformer = RubyMeshDeformer()
        val coil = RubyCoilHairEngine()
        val director = RubyAnimationDirector()
        val restVerts = deformer.allocateVertexBuffer()
        val outVerts = deformer.allocateVertexBuffer()
        deformer.writeRestVerts(restVerts, 490f, 450f)

        coil.applyWhipImpulse(1.8f, 1.8f, waveKick = 6f)
        repeat(20) {
            val f = director.step(1f / 60f, reducedMotion = false)
            coil.step(1f / 60f, f, "Hop", reducedMotion = false)
            deformer.deformInto(outVerts, 490f, 450f, coil, f.ears, f.body, it / 60f, reducedMotion = false)
        }

        // Bottom two rows sit on/below boots contact plane (y >= 0.95)
        for (col in 0..deformer.meshWidth) {
            val bottomIdx = deformer.meshHeight * deformer.cols + col
            assertEquals("Boot bottom pin mask must be 0 at col $col", 0f, deformer.bootPinMask[bottomIdx], 0.0001f)
            val vi = bottomIdx * 2
            assertEquals("Boot X slipped at col $col", restVerts[vi], outVerts[vi], 0.0001f)
            assertEquals("Boot Y drifted at col $col", restVerts[vi + 1], outVerts[vi + 1], 0.0001f)
        }
    }

    @Test
    fun frontBangsAndRingletsProtectEyesFromDrooping() {
        val coil = RubyCoilHairEngine()
        val director = RubyAnimationDirector()
        coil.applyWhipImpulse(0f, 1.8f) // Strong downward slam

        val eyeProtectedZones = listOf(
            RubyCurlZone.BANGS_CENTER,
            RubyCurlZone.RINGLET_FRONT_LEFT,
            RubyCurlZone.RINGLET_FRONT_RIGHT
        )
        repeat(120) {
            val f = director.step(1f / 60f, reducedMotion = false)
            coil.step(1f / 60f, f, "Hop", reducedMotion = false)
            for (z in eyeProtectedZones) {
                assertTrue(
                    "Zone ${z.name} drooped over eyes: dy=${coil.dy[z.ordinal]}",
                    coil.dy[z.ordinal] <= 0.0061f
                )
            }
        }
    }

    @Test
    fun independentEarAndCurlMotionPlusZeroTriangleFoldOverSoak() {
        val deformer = RubyMeshDeformer()
        val coil = RubyCoilHairEngine()
        val director = RubyAnimationDirector()
        val verts = deformer.allocateVertexBuffer()

        director.onCompanionEvent(RubyCompanionEvent.PLAYFUL_INTERACTION)
        var maxCurlDelta = 0f
        var maxEarDelta = 0f

        for (step in 0 until 600) {
            if (step == 30 || step == 180 || step == 360) {
                coil.applyWhipImpulse(if (step == 180) -1.4f else 1.4f, -1.2f, waveKick = 4.5f)
                director.triggerJumpSequence()
            }
            val dt = if (step == 250) Float.NaN else 1f / 60f
            val f = director.step(dt, reducedMotion = false)
            coil.step(dt, f, if (step in 300..450) "Dance" else "Wave", reducedMotion = false)

            for (z in 0 until coil.zoneCount) {
                val dx = coil.dx[z]
                val dy = coil.dy[z]
                assertTrue("NaN/Inf in curl $z at step $step", dx.isFinite() && dy.isFinite())
                val limitX = RubyCurlZone.entries[z].maxDx + 1e-4f
                val limitY = RubyCurlZone.entries[z].maxDy + 1e-4f
                assertTrue("Curl $z X overflow: $dx", abs(dx) <= limitX)
                assertTrue("Curl $z Y overflow: $dy", abs(dy) <= limitY)
                if (abs(dx) > maxCurlDelta) maxCurlDelta = abs(dx)
            }

            deformer.deformInto(verts, 490f, 450f, coil, f.ears, f.body, step / 60f, reducedMotion = false)

            // Verify zero triangle inversion (every quad diagonal pair has strictly positive signed area)
            val cols = deformer.cols
            for (r in 0 until deformer.meshHeight) {
                for (c in 0 until deformer.meshWidth) {
                    val i00 = (r * cols + c) * 2
                    val i10 = (r * cols + c + 1) * 2
                    val i01 = ((r + 1) * cols + c) * 2
                    val i11 = ((r + 1) * cols + c + 1) * 2

                    val area1 = signedArea2(
                        verts[i00], verts[i00 + 1],
                        verts[i10], verts[i10 + 1],
                        verts[i11], verts[i11 + 1]
                    )
                    val area2 = signedArea2(
                        verts[i00], verts[i00 + 1],
                        verts[i11], verts[i11 + 1],
                        verts[i01], verts[i01 + 1]
                    )
                    assertTrue("Mesh fold-over tri1 at ($c,$r) step $step: $area1", area1 > 0f)
                    assertTrue("Mesh fold-over tri2 at ($c,$r) step $step: $area2", area2 > 0f)
                }
            }

            val earSpread = abs(f.ears.left.tipRollDeg) + abs(f.ears.right.tipRollDeg)
            if (earSpread > maxEarDelta) maxEarDelta = earSpread
        }

        assertTrue("Expected lively curl sway during whip/dance, got $maxCurlDelta", maxCurlDelta > 0.01f)
        assertTrue("Expected lively ear bounce, got $maxEarDelta", maxEarDelta > 2.0f)
    }

    @Test
    fun spriteViewShowsZeroOverlaysAtRestAndOverlaysOnBlinkAndBlush() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val resId = ctx.resources.getIdentifier(RubySpec.CUTOUT_DRAWABLE_NAME, "drawable", ctx.packageName)
        assertTrue("Expected ruby_companion_cutout drawable to exist", resId != 0)

        rule.setContent {
            MaterialTheme {
                RubySpriteView(
                    cutoutResId = resId,
                    frame = RubyCharacterFrame(face = RubyFacialState(blinkClosure = 0f, blushIntensity = 0f)),
                    reducedMotion = true,
                    modifier = Modifier.size(180.dp)
                )
            }
        }
        rule.onNodeWithTag("ruby_sprite_image").assertIsDisplayed()
        rule.onNodeWithTag("ruby_sprite_blink_overlay").assertDoesNotExist()
        rule.onNodeWithTag("ruby_sprite_blush_overlay").assertDoesNotExist()
    }

    @Test
    fun spriteViewShowsBlinkAndBlushOverlaysWhenActive() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val resId = ctx.resources.getIdentifier(RubySpec.CUTOUT_DRAWABLE_NAME, "drawable", ctx.packageName)
        assertTrue("Expected ruby_companion_cutout drawable to exist", resId != 0)

        rule.setContent {
            MaterialTheme {
                RubySpriteView(
                    cutoutResId = resId,
                    frame = RubyCharacterFrame(face = RubyFacialState(blinkClosure = 1f, blushIntensity = 0.65f)),
                    reducedMotion = false,
                    modifier = Modifier.size(180.dp)
                )
            }
        }
        rule.onNodeWithTag("ruby_sprite_image").assertIsDisplayed()
        rule.onNodeWithTag("ruby_sprite_blink_overlay").assertIsDisplayed()
        rule.onNodeWithTag("ruby_sprite_blush_overlay").assertIsDisplayed()
    }

    private fun signedArea2(
        x0: Float, y0: Float,
        x1: Float, y1: Float,
        x2: Float, y2: Float
    ): Float = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
}
