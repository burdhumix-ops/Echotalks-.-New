package co.znxdnd.echotalk.data.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class DraftStoreTest {

    @Test
    fun saveLoadDeleteAndRestoreDrafts() {
        val dir = Files.createTempDirectory("echotalk_draft_test").toFile()
        try {
            val store = EditDraftStore(dir)
            assertTrue(store.listDrafts().isEmpty())

            val d = EditDocument(
                id = "draft_1",
                sourceId = "src_1",
                sourceUri = "content://photo/1",
                mediaKind = EditorMediaKind.PHOTO,
                filterId = "vivid",
                updatedAtMs = 1000L
            )
            store.saveDraft(d)
            assertEquals(1, store.listDrafts().size)
            assertEquals("vivid", store.getDraft("draft_1")?.filterId)

            val removed = store.deleteDraft("draft_1")
            assertNotNull(removed)
            assertNull(store.getDraft("draft_1"))

            store.restoreDraft(removed!!)
            assertEquals(1, store.listDrafts().size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun keepsOnlyLastFiveExportVersionsAndSavesTipsOnce() {
        val dir = Files.createTempDirectory("echotalk_versions_test").toFile()
        try {
            val store = EditDraftStore(dir)
            for (i in 1..8) {
                store.recordExportVersion(
                    "draft_1",
                    ExportVersionRecord(
                        id = "v$i",
                        createdAtMs = i.toLong() * 100L,
                        presetId = "story_hd",
                        presetName = "HD",
                        outputPath = "/tmp/v$i.mp4",
                        sizeBytes = 1024L * i
                    )
                )
            }
            val versions = store.getExportVersions("draft_1")
            assertEquals(5, versions.size)
            assertEquals("v8", versions.first().id)

            assertFalse(store.isTipDismissed("tip_video"))
            store.markTipDismissed("tip_video")
            assertTrue(store.isTipDismissed("tip_video"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
