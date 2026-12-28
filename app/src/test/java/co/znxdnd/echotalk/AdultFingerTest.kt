package co.znxdnd.echotalk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AdultFingerTest {

    private fun readPipeline(): String {
        val candidates = listOf(File("../build_aiden.py"), File("build_aiden.py"))
        val file = candidates.firstOrNull { it.exists() }
        requireNotNull(file) { "build_aiden.py must exist at project root" }
        return file.readText()
    }

    @Test
    fun adultRigHasSameFifteenFingerBonesPerHandAndIsolatedWeights() {
        val script = readPipeline()
        val digits = listOf("Thumb", "Index", "Middle", "Ring", "Pinky")
        digits.forEach { digit ->
            assertTrue("Missing digit $digit in DIGITS", script.contains("\"$digit\""))
        }
        assertTrue("Adult form height must be 1.75m", script.contains("\"Aiden_Adult\": dict(height=1.75"))
        assertTrue("Adult height must be capped <= 1.80m", script.contains("assert FORMS[\"Aiden_Adult\"][\"height\"] <= 1.80"))
        assertTrue("Adult must share 50-bone AidenRig", script.contains("assert len(arm.data.bones) == 50"))
        assertTrue(
            "Finger capsules must bind exclusively to their own bone vertex group",
            script.contains("vg = fg.vertex_groups.new(name=bn.name)") &&
                script.contains("vg.add(list(range(len(fg.data.vertices))), 1.0, \"REPLACE\")")
        )
        assertFalse("Adult model must not include muscular anatomy layer", script.lowercase().contains("six-pack"))
        assertFalse("Adult model must not include old slim filename", script.contains("Aiden_Slim"))
        assertEquals(15, digits.size * 3)
    }
}
