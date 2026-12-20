package co.znxdnd.echotalk.data.editor

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class DraftStoreSnapshot(
    val drafts: List<EditDocument> = emptyList(),
    val customPresets: List<ExportPreset> = emptyList(),
    val filterRecipes: List<FilterRecipe> = emptyList(),
    val exportVersions: Map<String, List<ExportVersionRecord>> = emptyMap(),
    val dismissedTipKeys: Set<String> = emptySet()
)

/**
 * Local JSON store for editor drafts, custom export presets (max 5),
 * named filter recipes, recent export versions (last 5 per draft),
 * and once-per-type tip flags. Accepts a plain [File] directory so
 * pure JVM unit tests can exercise it directly with a temp folder.
 */
class EditDraftStore(private val storageDir: File) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val storeFile: File
        get() = File(storageDir, "editor_draft_store.json")

    @Synchronized
    fun loadSnapshot(): DraftStoreSnapshot {
        if (!storeFile.exists()) return DraftStoreSnapshot()
        return try {
            json.decodeFromString<DraftStoreSnapshot>(storeFile.readText())
        } catch (_: Exception) {
            DraftStoreSnapshot()
        }
    }

    @Synchronized
    private fun writeSnapshot(snapshot: DraftStoreSnapshot) {
        if (!storageDir.exists()) {
            storageDir.mkdirs()
        }
        val tmp = File(storageDir, "editor_draft_store.json.tmp")
        tmp.writeText(json.encodeToString(snapshot))
        if (!tmp.renameTo(storeFile)) {
            storeFile.writeText(tmp.readText())
            tmp.delete()
        }
    }

    @Synchronized
    fun saveDraft(doc: EditDocument): List<EditDocument> {
        val snap = loadSnapshot()
        val stamped = doc.copy(updatedAtMs = if (doc.updatedAtMs > 0L) doc.updatedAtMs else System.currentTimeMillis())
        val updated = (listOf(stamped) + snap.drafts.filterNot { it.id == stamped.id })
            .sortedByDescending { it.updatedAtMs }
        writeSnapshot(snap.copy(drafts = updated))
        return updated
    }

    @Synchronized
    fun listDrafts(): List<EditDocument> =
        loadSnapshot().drafts.sortedByDescending { it.updatedAtMs }

    @Synchronized
    fun getDraft(id: String): EditDocument? =
        loadSnapshot().drafts.firstOrNull { it.id == id }

    @Synchronized
    fun deleteDraft(id: String): EditDocument? {
        val snap = loadSnapshot()
        val removed = snap.drafts.firstOrNull { it.id == id } ?: return null
        val remaining = snap.drafts.filterNot { it.id == id }
        val nextVersions = snap.exportVersions - id
        writeSnapshot(snap.copy(drafts = remaining, exportVersions = nextVersions))
        return removed
    }

    @Synchronized
    fun restoreDraft(doc: EditDocument, versions: List<ExportVersionRecord> = emptyList()) {
        val snap = loadSnapshot()
        val updated = (listOf(doc) + snap.drafts.filterNot { it.id == doc.id })
            .sortedByDescending { it.updatedAtMs }
        val nextVersions = if (versions.isNotEmpty()) {
            snap.exportVersions + (doc.id to versions.take(EditRules.MAX_VERSIONS_PER_DRAFT))
        } else {
            snap.exportVersions
        }
        writeSnapshot(snap.copy(drafts = updated, exportVersions = nextVersions))
    }

    @Synchronized
    fun listCustomPresets(): List<ExportPreset> = loadSnapshot().customPresets

    @Synchronized
    fun allExportPresets(): List<ExportPreset> =
        EditRules.BUILT_IN_EXPORT_PRESETS + loadSnapshot().customPresets

    /** Returns false when the 5-preset cap has been reached for a new preset ID. */
    @Synchronized
    fun saveCustomPreset(preset: ExportPreset): Boolean {
        val snap = loadSnapshot()
        val clean = preset.copy(isBuiltIn = false)
        val existingIdx = snap.customPresets.indexOfFirst { it.id == clean.id }
        val updated = if (existingIdx >= 0) {
            snap.customPresets.toMutableList().apply { set(existingIdx, clean) }
        } else {
            if (!EditRules.canAddCustomPreset(snap.customPresets)) return false
            snap.customPresets + clean
        }
        writeSnapshot(snap.copy(customPresets = updated))
        return true
    }

    @Synchronized
    fun deleteCustomPreset(id: String) {
        val snap = loadSnapshot()
        writeSnapshot(snap.copy(customPresets = snap.customPresets.filterNot { it.id == id }))
    }

    @Synchronized
    fun listFilterRecipes(): List<FilterRecipe> = loadSnapshot().filterRecipes

    @Synchronized
    fun saveFilterRecipe(recipe: FilterRecipe): List<FilterRecipe> {
        val snap = loadSnapshot()
        val updated = listOf(recipe) + snap.filterRecipes.filterNot { it.id == recipe.id }
        writeSnapshot(snap.copy(filterRecipes = updated))
        return updated
    }

    @Synchronized
    fun deleteFilterRecipe(id: String): List<FilterRecipe> {
        val snap = loadSnapshot()
        val updated = snap.filterRecipes.filterNot { it.id == id }
        writeSnapshot(snap.copy(filterRecipes = updated))
        return updated
    }

    @Synchronized
    fun recordExportVersion(draftId: String, record: ExportVersionRecord): List<ExportVersionRecord> {
        val snap = loadSnapshot()
        val current = snap.exportVersions[draftId].orEmpty()
        val updated = (listOf(record) + current.filterNot { it.id == record.id })
            .sortedByDescending { it.createdAtMs }
            .take(EditRules.MAX_VERSIONS_PER_DRAFT)
        writeSnapshot(snap.copy(exportVersions = snap.exportVersions + (draftId to updated)))
        return updated
    }

    @Synchronized
    fun getExportVersions(draftId: String): List<ExportVersionRecord> =
        loadSnapshot().exportVersions[draftId].orEmpty().sortedByDescending { it.createdAtMs }

    @Synchronized
    fun isTipDismissed(tipKey: String): Boolean = tipKey in loadSnapshot().dismissedTipKeys

    @Synchronized
    fun markTipDismissed(tipKey: String) {
        val snap = loadSnapshot()
        if (tipKey in snap.dismissedTipKeys) return
        writeSnapshot(snap.copy(dismissedTipKeys = snap.dismissedTipKeys + tipKey))
    }
}
