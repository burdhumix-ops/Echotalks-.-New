package co.znxdnd.echotalk.data.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class ExportPresetTest {

    @Test
    fun builtInPresetsIncludeStoryOriginalHdSd() {
        val ids = EditRules.BUILT_IN_EXPORT_PRESETS.map { it.id }
        assertTrue(ids.contains("story_original"))
        assertTrue(ids.contains("story_hd"))
        assertTrue(ids.contains("story_sd"))
    }

    @Test
    fun customPresetsCapAtFive() {
        val dir = Files.createTempDirectory("echotalk_presets_test").toFile()
        try {
            val store = EditDraftStore(dir)
            for (i in 1..5) {
                assertTrue(
                    store.saveCustomPreset(
                        ExportPreset("c_$i", "Custom $i", 1080, 6_000_000, 2048, 88, isBuiltIn = false)
                    )
                )
            }
            assertFalse(
                store.saveCustomPreset(
                    ExportPreset("c_6", "Sixth", 720, 3_000_000, 1280, 82, isBuiltIn = false)
                )
            )
            assertEquals(5, store.listCustomPresets().size)

            // Updating an existing preset ID still succeeds at the cap.
            assertTrue(
                store.saveCustomPreset(
                    ExportPreset("c_3", "Updated 3", 720, 4_000_000, 1280, 85, isBuiltIn = false)
                )
            )
            assertEquals("Updated 3", store.listCustomPresets().first { it.id == "c_3" }.name)
        } finally {
            dir.deleteRecursively()
        }
    }
}
