package co.znxdnd.echotalk.data.collections

import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.utils.ResilienceGuardian
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class CollectionSummary(
    val id: String = "",
    val name: String = "",
    @SerialName("is_private") val isPrivate: Boolean = true,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("item_count") val itemCount: Int = 0
)

@Serializable
data class CollectionItemEntry(
    val kind: String = "",
    @SerialName("ref_id") val refId: String = "",
    val note: String? = null,
    @SerialName("added_at") val addedAt: String? = null,
    val available: Boolean = true,
    val title: String = ""
)

class CollectionsRepository private constructor() {

    companion object {
        @Volatile
        private var instance: CollectionsRepository? = null

        fun getInstance(): CollectionsRepository =
            instance ?: synchronized(this) {
                instance ?: CollectionsRepository().also { instance = it }
            }
    }

    private fun currentUid(): String? =
        runCatching { SupabaseClientProvider.getClientOrNull()?.auth?.currentUserOrNull()?.id }.getOrNull()

    suspend fun collectionCreate(name: String, isPrivate: Boolean = true): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val clean = name.trim()
        if (!CollectionRules.isValidName(clean)) {
            return@withContext Result.failure(IllegalArgumentException("Collection name must be 1 to 60 characters."))
        }
        ResilienceGuardian.executeSupabaseCall("collectionCreate", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "collection_create",
                parameters = buildJsonObject {
                    put("p_name", clean)
                    put("p_private", isPrivate)
                }
            ).data.trim().trim('"')
        }
    }

    suspend fun collectionRename(id: String, name: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val clean = name.trim()
        if (!CollectionRules.isValidName(clean)) {
            return@withContext Result.failure(IllegalArgumentException("Collection name must be 1 to 60 characters."))
        }
        ResilienceGuardian.executeSupabaseCall("collectionRename", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "collection_rename",
                parameters = buildJsonObject {
                    put("p_id", id)
                    put("p_name", clean)
                }
            )
            Unit
        }
    }

    suspend fun collectionDelete(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("collectionDelete", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "collection_delete",
                parameters = buildJsonObject {
                    put("p_id", id)
                }
            )
            Unit
        }
    }

    suspend fun collectionFavourites(): Result<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("collectionFavourites", maxTransientRetries = 1) {
            client.postgrest.rpc(function = "collection_favourites").data.trim().trim('"')
        }
    }

    suspend fun collectionAddItem(
        collectionId: String,
        kind: String,
        ref: String,
        note: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        if (!CollectionRules.isValidNote(cleanNote)) {
            return@withContext Result.failure(IllegalArgumentException("Note must be 140 characters or fewer."))
        }
        ResilienceGuardian.executeSupabaseCall("collectionAddItem", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "collection_add_item",
                parameters = buildJsonObject {
                    put("p_collection", collectionId)
                    put("p_kind", kind)
                    put("p_ref", ref)
                    if (cleanNote != null) put("p_note", cleanNote) else put("p_note", JsonNull)
                }
            )
            Unit
        }
    }

    suspend fun collectionRemoveItem(
        collectionId: String,
        kind: String,
        ref: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("collectionRemoveItem", maxTransientRetries = 0) {
            client.postgrest.rpc(
                function = "collection_remove_item",
                parameters = buildJsonObject {
                    put("p_collection", collectionId)
                    put("p_kind", kind)
                    put("p_ref", ref)
                }
            )
            Unit
        }
    }

    suspend fun collectionsList(): Result<List<CollectionSummary>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
        currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        ResilienceGuardian.executeSupabaseCall("collectionsList", maxTransientRetries = 1) {
            val favId = runCatching {
                client.postgrest.rpc(function = "collection_favourites").data.trim().trim('"')
            }.getOrNull()
            val list = client.postgrest.rpc(function = "collections_list").decodeList<CollectionSummary>()
            list.sortedWith(compareByDescending<CollectionSummary> { it.id == favId || it.name.equals("Favourites", ignoreCase = true) }
                .thenByDescending { it.updatedAt ?: "" })
        }
    }

    suspend fun collectionItemsList(collectionId: String, limit: Int = 100): Result<List<CollectionItemEntry>> =
        withContext(Dispatchers.IO) {
            val client = SupabaseClientProvider.getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Service is unavailable."))
            currentUid() ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
            ResilienceGuardian.executeSupabaseCall("collectionItemsList", maxTransientRetries = 1) {
                client.postgrest.rpc(
                    function = "collection_items_list",
                    parameters = buildJsonObject {
                        put("p_collection", collectionId)
                        put("p_limit", limit)
                    }
                ).decodeList<CollectionItemEntry>()
            }
        }
}
