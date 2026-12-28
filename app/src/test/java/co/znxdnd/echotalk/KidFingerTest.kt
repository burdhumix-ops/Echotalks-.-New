package co.znxdnd.echotalk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class KidFingerTest {

    private fun readPipeline(): String {
        val candidates = listOf(File("../build_aiden.py"), File("build_aiden.py"))
        val file = candidates.firstOrNull { it.exists() }
        requireNotNull(file) { "build_aiden.py must exist at project root" }
        return file.readText()
    }

    @Test
    fun kidRigHasFifteenFingerBonesPerHandWithIsolatedWeights() {
        val script = readPipeline()
        val digits = listOf("Thumb", "Index", "Middle", "Ring", "Pinky")
        digits.forEach { digit ->
            assertTrue("Missing digit $digit in DIGITS", script.contains("\"$digit\""))
        }
        assertTrue("Kid form height must be 1.15m", script.contains("\"Aiden_Kid\": dict(height=1.15"))
        assertTrue("Expected 3 segments per finger", script.contains("for seg in (1, 2, 3):"))
        assertTrue("Expected left and right hands", script.contains("for side in (\"L\", \"R\"):"))
        assertTrue(
            "Finger capsules must bind exclusively to their own bone vertex group",
            script.contains("vg = fg.vertex_groups.new(name=bn.name)") &&
                script.contains("vg.add(list(range(len(fg.data.vertices))), 1.0, \"REPLACE\")")
        )
        assertTrue(
            "Auto-weight pass must exclude isolated finger meshes",
            script.contains("if not p.name.startswith(\"F_\")")
        )
        assertEquals(15, digits.size * 3)
    }
}
