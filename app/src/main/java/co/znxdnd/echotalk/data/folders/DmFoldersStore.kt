package co.znxdnd.echotalk.data.folders

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumRepository
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

private val Context.dmFoldersDataStore: DataStore<Preferences> by preferencesDataStore(name = "echotalk_dm_folders")

@Serializable
data class DmFolder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val memberPartnerIds: Set<String> = emptySet()
)

sealed interface FolderMutationResult {
    data class Success(val folders: List<DmFolder>, val affectedId: String? = null) : FolderMutationResult
    data class LimitReached(val currentLimit: Int, val premiumLimit: Int) : FolderMutationResult
    data class ValidationError(val message: String) : FolderMutationResult
}

/**
 * Pure, side-effect-free folder rules so unit tests can verify every operation deterministically.
 */
object DmFoldersLogic {
    const val MAX_FOLDER_NAME_LENGTH = 24
    const val BUILT_IN_TAB_COUNT = 5 // all, personal, unread, requests, archive
    const val CUSTOM_TAB_PREFIX = "folder:"

    fun tabIdFor(folderId: String): String = "$CUSTOM_TAB_PREFIX$folderId"

    fun folderIdFromTab(tabId: String): String? =
        tabId.removePrefix(CUSTOM_TAB_PREFIX).takeIf { tabId.startsWith(CUSTOM_TAB_PREFIX) && it.isNotBlank() }

    fun normalizeName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

    fun createFolder(
        existing: List<DmFolder>,
        rawName: String,
        maxCustomFolders: Int,
        premiumMaxCustomFolders: Int,
        newId: String = UUID.randomUUID().toString(),
        initialMemberIds: Set<String> = emptySet()
    ): FolderMutationResult {
        val name = normalizeName(rawName)
        if (name.isEmpty()) {
            return FolderMutationResult.ValidationError("Enter a folder name.")
        }
        if (name.length > MAX_FOLDER_NAME_LENGTH) {
            return FolderMutationResult.ValidationError("Folder names can be up to $MAX_FOLDER_NAME_LENGTH characters.")
        }
        if (existing.any { it.name.equals(name, ignoreCase = true) }) {
            return FolderMutationResult.ValidationError("A folder named \"$name\" already exists.")
        }
        if (existing.size >= maxCustomFolders) {
            return FolderMutationResult.LimitReached(maxCustomFolders, premiumMaxCustomFolders)
        }
        val created = DmFolder(id = newId, name = name, memberPartnerIds = initialMemberIds)
        return FolderMutationResult.Success(existing + created, affectedId = created.id)
    }

    fun renameFolder(
        existing: List<DmFolder>,
        folderId: String,
        rawName: String
    ): FolderMutationResult {
        val name = normalizeName(rawName)
        if (name.isEmpty()) {
            return FolderMutationResult.ValidationError("Enter a folder name.")
        }
        if (name.length > MAX_FOLDER_NAME_LENGTH) {
            return FolderMutationResult.ValidationError("Folder names can be up to $MAX_FOLDER_NAME_LENGTH characters.")
        }
        if (existing.none { it.id == folderId }) {
            return FolderMutationResult.ValidationError("Folder not found.")
        }
        if (existing.any { it.id != folderId && it.name.equals(name, ignoreCase = true) }) {
            return FolderMutationResult.ValidationError("A folder named \"$name\" already exists.")
        }
        val updated = existing.map { if (it.id == folderId) it.copy(name = name) else it }
        return FolderMutationResult.Success(updated, affectedId = folderId)
    }

    fun deleteFolder(existing: List<DmFolder>, folderId: String): List<DmFolder> =
        existing.filterNot { it.id == folderId }

    fun togglePartner(existing: List<DmFolder>, folderId: String, partnerId: String): List<DmFolder> =
        existing.map { folder ->
            if (folder.id != folderId) folder
            else {
                val next = if (folder.memberPartnerIds.contains(partnerId)) {
                    folder.memberPartnerIds - partnerId
                } else {
                    folder.memberPartnerIds + partnerId
                }
                folder.copy(memberPartnerIds = next)
            }
        }

    fun setFoldersForPartner(
        existing: List<DmFolder>,
        partnerId: String,
        targetFolderIds: Set<String>
    ): List<DmFolder> = existing.map { folder ->
        val shouldContain = targetFolderIds.contains(folder.id)
        val next = when {
            shouldContain && !folder.memberPartnerIds.contains(partnerId) -> folder.memberPartnerIds + partnerId
            !shouldContain && folder.memberPartnerIds.contains(partnerId) -> folder.memberPartnerIds - partnerId
            else -> folder.memberPartnerIds
        }
        if (next === folder.memberPartnerIds) folder else folder.copy(memberPartnerIds = next)
    }

    fun folderIdsForPartner(existing: List<DmFolder>, partnerId: String): Set<String> =
        existing.filter { it.memberPartnerIds.contains(partnerId) }.map { it.id }.toSet()
}

class DmFoldersStore private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _folders = MutableStateFlow<List<DmFolder>>(emptyList())
    val folders: StateFlow<List<DmFolder>> = _folders.asStateFlow()

    init {
        scope.launch {
            val prefs = runCatching { appContext.dmFoldersDataStore.data.first() }.getOrNull()
            _folders.value = decode(prefs?.get(KEY_FOLDERS))
        }
    }

    fun currentLimit(): Int =
        PremiumRepository.peek()?.state?.value?.limits?.folders ?: Entitlements.FREE.limits.folders

    fun premiumLimit(): Int = Entitlements.PREMIUM_DEFAULT_LIMITS.folders

    fun createFolder(
        name: String,
        initialMemberIds: Set<String> = emptySet(),
        maxAllowed: Int = currentLimit(),
        premiumTarget: Int = premiumLimit()
    ): FolderMutationResult {
        val result = DmFoldersLogic.createFolder(
            existing = _folders.value,
            rawName = name,
            maxCustomFolders = maxAllowed,
            premiumMaxCustomFolders = premiumTarget,
            initialMemberIds = initialMemberIds
        )
        if (result is FolderMutationResult.Success) {
            _folders.value = result.folders
            persist(result.folders)
        }
        return result
    }

    fun renameFolder(folderId: String, newName: String): FolderMutationResult {
        val result = DmFoldersLogic.renameFolder(_folders.value, folderId, newName)
        if (result is FolderMutationResult.Success) {
            _folders.value = result.folders
            persist(result.folders)
        }
        return result
    }

    fun deleteFolder(folderId: String) {
        val updated = DmFoldersLogic.deleteFolder(_folders.value, folderId)
        _folders.value = updated
        persist(updated)
    }

    fun togglePartnerInFolder(folderId: String, partnerId: String) {
        val updated = DmFoldersLogic.togglePartner(_folders.value, folderId, partnerId)
        _folders.value = updated
        persist(updated)
    }

    fun setFoldersForPartner(partnerId: String, folderIds: Set<String>) {
        val updated = DmFoldersLogic.setFoldersForPartner(_folders.value, partnerId, folderIds)
        _folders.value = updated
        persist(updated)
    }

    private fun persist(list: List<DmFolder>) {
        scope.launch {
            runCatching {
                appContext.dmFoldersDataStore.edit { prefs ->
                    prefs[KEY_FOLDERS] = SupabaseClientProvider.json.encodeToString(list)
                }
            }
        }
    }

    private fun decode(raw: String?): List<DmFolder> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            SupabaseClientProvider.json.decodeFromString<List<DmFolder>>(raw)
        }.getOrDefault(emptyList())
    }

    companion object {
        private val KEY_FOLDERS = stringPreferencesKey("custom_dm_folders_json")

        @Volatile
        private var instance: DmFoldersStore? = null

        fun getInstance(context: Context): DmFoldersStore =
            instance ?: synchronized(this) {
                instance ?: DmFoldersStore(context).also { instance = it }
            }
    }
}
