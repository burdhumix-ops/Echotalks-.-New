package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.folders.DmFolder
import co.znxdnd.echotalk.data.folders.DmFoldersLogic
import co.znxdnd.echotalk.data.folders.FolderMutationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DmFoldersStoreTest {

    @Test
    fun createRenameAssignAndDeleteWorkCleanly() {
        val created = DmFoldersLogic.createFolder(
            existing = emptyList(),
            rawName = "  Work  Squad ",
            maxCustomFolders = 5,
            premiumMaxCustomFolders = 10,
            newId = "f1",
            initialMemberIds = setOf("u1")
        )
        assertTrue(created is FolderMutationResult.Success)
        val list1 = (created as FolderMutationResult.Success).folders
        assertEquals("Work Squad", list1.single().name)
        assertEquals(setOf("u1"), list1.single().memberPartnerIds)

        val renamed = DmFoldersLogic.renameFolder(list1, "f1", "Core Team")
        assertTrue(renamed is FolderMutationResult.Success)
        val list2 = (renamed as FolderMutationResult.Success).folders
        assertEquals("Core Team", list2.single().name)

        val toggledOn = DmFoldersLogic.togglePartner(list2, "f1", "u2")
        assertEquals(setOf("u1", "u2"), toggledOn.single().memberPartnerIds)

        val toggledOff = DmFoldersLogic.togglePartner(toggledOn, "f1", "u1")
        assertEquals(setOf("u2"), toggledOff.single().memberPartnerIds)

        val deleted = DmFoldersLogic.deleteFolder(toggledOff, "f1")
        assertTrue(deleted.isEmpty())
    }

    @Test
    fun limitReachedPreservesExistingFolders() {
        val existing = listOf(
            DmFolder("f1", "Work"),
            DmFolder("f2", "Family")
        )
        val res = DmFoldersLogic.createFolder(
            existing = existing,
            rawName = "Gaming",
            maxCustomFolders = 2,
            premiumMaxCustomFolders = 10
        )
        assertTrue(res is FolderMutationResult.LimitReached)
        val limit = res as FolderMutationResult.LimitReached
        assertEquals(2, limit.currentLimit)
        assertEquals(10, limit.premiumLimit)
        assertEquals(2, existing.size)
    }

    @Test
    fun setFoldersForPartnerUpdatesMultipleFoldersAndRejectsDuplicates() {
        val existing = listOf(
            DmFolder("f1", "Work", setOf("u1")),
            DmFolder("f2", "Study", setOf("u2")),
            DmFolder("f3", "Friends", setOf("u1"))
        )
        val dup = DmFoldersLogic.createFolder(existing, "work", 5, 10)
        assertTrue(dup is FolderMutationResult.ValidationError)

        val updated = DmFoldersLogic.setFoldersForPartner(existing, "u1", setOf("f2", "f3"))
        assertEquals(setOf("f2", "f3"), DmFoldersLogic.folderIdsForPartner(updated, "u1"))
        assertEquals(setOf("u2", "u1"), updated.first { it.id == "f2" }.memberPartnerIds)
        assertTrue(updated.first { it.id == "f1" }.memberPartnerIds.isEmpty())
    }
}
