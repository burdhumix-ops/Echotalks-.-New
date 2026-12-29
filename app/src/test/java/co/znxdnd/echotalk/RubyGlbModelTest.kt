package co.znxdnd.echotalk

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.companion.ruby.Ruby3DView
import co.znxdnd.echotalk.companion.ruby.RubyCompanionEvent
import co.znxdnd.echotalk.companion.ruby.RubyFacialState
import co.znxdnd.echotalk.companion.ruby.RubyFilamentRigBinder
import co.znxdnd.echotalk.companion.ruby.RubyMouthShape
import co.znxdnd.echotalk.companion.ruby.RubySkeletonRig
import co.znxdnd.echotalk.companion.ruby.RubySpec
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class RubyGlbModelTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun `production GLB asset exists in assets and matches Khronos glTF 2_0 schema and RubySpec`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val glbBytes = ctx.assets.open(RubySpec.GLB_ASSET_PATH).use { it.readBytes() }
        assertTrue("GLB file should be non-trivial 3D model", glbBytes.size > 1_000_000)

        val buf = ByteBuffer.wrap(glbBytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        val version = buf.int
        val totalLen = buf.int
        assertEquals(0x46546C67, magic) // "glTF"
        assertEquals(2, version)
        assertEquals(glbBytes.size, totalLen)

        val jsonChunkLen = buf.int
        val jsonChunkType = buf.int
        assertEquals(0x4E4F534A, jsonChunkType) // "JSON"
        val jsonBytes = ByteArray(jsonChunkLen)
        buf.get(jsonBytes)
        val root = JSONObject(String(jsonBytes, Charsets.UTF_8))

        // Verify skeleton & simplified body hierarchy (102 bones, zero forbidden tokens)
        val nodes = root.getJSONArray("nodes")
        val glbNodeNames = (0 until nodes.length()).map { nodes.getJSONObject(it).getString("name") }.toSet()
        val expectedBones = RubySkeletonRig.allBoneNames()
        assertEquals(102, expectedBones.size)
        expectedBones.forEach { bone ->
            assertTrue("Missing bone $bone in Ruby_Companion.glb", glbNodeNames.contains(bone))
        }
        assertFalse(RubySkeletonRig.hasForbiddenAnatomyBones(glbNodeNames))

        val skins = root.getJSONArray("skins")
        assertEquals(1, skins.length())
        val skin = skins.getJSONObject(0)
        assertEquals("Ruby_Rig", skin.getString("name"))
        assertEquals(102, skin.getJSONArray("joints").length())
        val accessors = root.getJSONArray("accessors")
        val ibmAccessor = accessors.getJSONObject(skin.getInt("inverseBindMatrices"))
        assertEquals("MAT4", ibmAccessor.getString("type"))
        assertEquals(102, ibmAccessor.getInt("count"))

        // Verify mesh triangles strictly within [MIN_TRIANGLES, MAX_TRIANGLES] & skin/morph attributes
        val mesh = root.getJSONArray("meshes").getJSONObject(0)
        val primitives = mesh.getJSONArray("primitives")
        assertEquals(6, primitives.length())
        var totalTriangles = 0
        for (i in 0 until primitives.length()) {
            val prim = primitives.getJSONObject(i)
            val attrs = prim.getJSONObject("attributes")
            assertTrue(attrs.has("POSITION"))
            assertTrue(attrs.has("NORMAL"))
            assertTrue(attrs.has("TEXCOORD_0"))
            assertTrue(attrs.has("JOINTS_0"))
            assertTrue(attrs.has("WEIGHTS_0"))
            assertEquals(8, prim.getJSONArray("targets").length())
            val idxAccessor = accessors.getJSONObject(prim.getInt("indices"))
            totalTriangles += idxAccessor.getInt("count") / 3
        }
        assertTrue(
            "Triangle count $totalTriangles must be in [${RubySpec.MIN_TRIANGLES}, ${RubySpec.MAX_TRIANGLES}]",
            totalTriangles in RubySpec.MIN_TRIANGLES..RubySpec.MAX_TRIANGLES
        )

        // Verify materials, textures & animations
        assertEquals(6, root.getJSONArray("materials").length())
        assertEquals(6, root.getJSONArray("textures").length())
        val anims = root.getJSONArray("animations")
        val animNames = (0 until anims.length()).map { anims.getJSONObject(it).getString("name") }.toSet()
        listOf(
            "Idle", "Walking", "Running", "Jumping", "Falling", "Landing", "Sitting", "Sleeping",
            "Waking", "Talking", "Listening", "Happy", "Curious", "Surprised", "Shy", "Interacting",
            "LookingAround", "Blinking", "Crawling", "Climbing",
            "Wave", "Hop", "Dance", "Stretch", "Read", "EarTwitch", "EarPerk", "EarDroop", "EarFlutter"
        ).forEach { clip ->
            assertTrue("Missing animation clip $clip in Ruby_Companion.glb", animNames.contains(clip))
        }
    }

    @Test
    fun `khronos gltf validator report passes with zero errors and warnings`() {
        val candidates = listOf(
            File("tools/ruby/ruby_gltf_validation_report.json"),
            File("app/tools/ruby/ruby_gltf_validation_report.json")
        )
        val reportFile = candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("Validation report missing")
        val report = JSONObject(reportFile.readText())
        val issues = report.getJSONObject("issues")
        assertEquals(0, issues.getInt("numErrors"))
        assertEquals(0, issues.getInt("numWarnings"))
        assertEquals(0, issues.getInt("numInfos"))
        assertEquals(0, issues.getInt("numHints"))
        assertEquals(62488, report.getJSONObject("info").getInt("totalTriangleCount"))
        assertEquals(29, report.getJSONObject("info").getInt("animationCount"))
    }

    @Test
    fun `rig binder matrix math composes orthogonal rotation and preserves translation`() {
        val rest = floatArrayOf(
            1f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, 1f, 0f,
            0.25f, -0.10f, 0.40f, 1f
        )
        val tmp = FloatArray(16)
        val out = FloatArray(16)
        RubyFilamentRigBinder.composeLocalTransform(
            restMat4 = rest,
            pitchDeg = 18f,
            yawDeg = -32f,
            rollDeg = 12f,
            txOffset = 0.05f,
            tyOffset = 0.30f,
            tzOffset = 0f,
            scaleX = 1f,
            scaleY = 1f,
            scaleZ = 1f,
            tmpRot = tmp,
            outMat4 = out
        )
        assertTrue(out.all { it.isFinite() })
        assertEquals(0.30f, out[12], 0.0001f)
        assertEquals(0.20f, out[13], 0.0001f)
        assertEquals(0.40f, out[14], 0.0001f)
        // Column 0 unit length
        val c0LenSq = out[0] * out[0] + out[1] * out[1] + out[2] * out[2]
        assertTrue(abs(c0LenSq - 1f) < 0.001f)

        val morphs = FloatArray(8)
        RubyFilamentRigBinder.fillMorphWeights(
            RubyFacialState(
                blinkClosure = 0.8f,
                smileOpen = 0.6f,
                browLeft = 0.5f,
                browRight = 0.5f,
                eyeSquint = 0.25f,
                mouthShape = RubyMouthShape.TALKING,
                mouthOpenAmount = 0.7f,
                blushIntensity = 0.42f
            ),
            morphs
        )
        assertEquals(0.8f, morphs[0], 0.001f)
        assertEquals(0.6f, morphs[1], 0.001f)
        assertEquals(0.5f, morphs[2], 0.001f)
        assertEquals(0.7f, morphs[6], 0.001f)
        assertEquals(0.42f, morphs[7], 0.001f)
    }

    @Test
    fun `ruby 3d view composes safely on robolectric without filament native crash`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        rule.setContent {
            MaterialTheme {
                Ruby3DView(
                    bodyAction = "Wave",
                    earAction = "EarPerk",
                    companionEvent = RubyCompanionEvent.HAPPY_REACTION,
                    eventToken = 1L,
                    modifier = Modifier.size(160.dp)
                )
            }
        }
        rule.onNodeWithTag("ruby_3d_fallback").assertIsDisplayed()
    }
}
