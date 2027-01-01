package co.znxdnd.echotalk.data.repository

import android.app.Activity
import co.znxdnd.echotalk.data.model.StoryItem
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.stories.DriveResult
import co.znxdnd.echotalk.data.stories.DriveService
import co.znxdnd.echotalk.data.stories.SavedStoryResult
import co.znxdnd.echotalk.data.stories.SavedStoryRow
import co.znxdnd.echotalk.data.stories.SavedStoryRules
import co.znxdnd.echotalk.data.stories.StoryRules
import co.znxdnd.echotalk.data.stories.StoryVisibility
import co.znxdnd.echotalk.data.stories.VisibilityPlan
import co.znxdnd.echotalk.data.stories.VisibilityStep
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

object SavedStoriesRepository {

    @Volatile
    private var activeUserColumn: String = "user_id"
    private val _changeVersion = MutableStateFlow(0)
    val changeVersion: StateFlow<Int> = _changeVersion.asStateFlow()

    suspend fun load(posterId: String): SavedStoryResult<List<SavedStoryRow>> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext SavedStoryResult.Failure("Backend not configured.")

        try {
            val list = client.postgrest.from("profile_saved_stories")
                .select {
                    filter { eq(activeUserColumn, posterId) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<SavedStoryRow>()
            SavedStoryResult.Success(list)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            if (msg.contains("column", ignoreCase = true) && msg.contains(activeUserColumn, ignoreCase = true)) {
                // Try alternative column
                activeUserColumn = if (activeUserColumn == "user_id") "owner_id" else "user_id"
                return@withContext try {
                    val list = client.postgrest.from("profile_saved_stories")
                        .select {
                            filter { eq(activeUserColumn, posterId) }
                            order("created_at", Order.DESCENDING)
                        }
                        .decodeList<SavedStoryRow>()
                    SavedStoryResult.Success(list)
                } catch (ce2: CancellationException) {
                    throw ce2
                } catch (e2: Exception) {
                    SavedStoryResult.Failure(e2.message ?: "Failed to load saved stories.")
                }
            }
            SavedStoryResult.Failure(e.message ?: "Failed to load saved stories.")
        }
    }

    suspend fun save(
        activity: Activity,
        story: StoryItem,
        visibility: StoryVisibility
    ): SavedStoryResult<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext SavedStoryResult.Failure("Backend not configured.")
        val uid = client.auth.currentUserOrNull()?.id
            ?: return@withContext SavedStoryResult.Failure("Please sign in to save stories.")

        // 1. Check count
        val currentRows = when (val res = load(uid)) {
            is SavedStoryResult.Success -> res.data
            is SavedStoryResult.Failure -> emptyList()
        }
        if (!SavedStoryRules.canSave(currentRows.size)) {
            return@withContext SavedStoryResult.Failure("You can save up to 30 stories. Remove one to add another.")
        }

        // Check if duplicate locally first
        if (currentRows.any { it.driveFileId == story.driveFileId }) {
            return@withContext SavedStoryResult.Failure("This story is already on your profile.")
        }

        // 2. Link sharing check
        var token: String? = null
        var toggledLink = false
        val storyIsOnlyMe = story.visibility.equals("only_me", ignoreCase = true)
        if (StoryRules.needsLink(visibility) && storyIsOnlyMe) {
            val auth = DriveService.authorize(activity)
            token = (auth as? DriveService.Auth.Token)?.value
            if (token == null) {
                return@withContext SavedStoryResult.Failure("Could not connect to Google Drive to update sharing.")
            }
            val linkRes = DriveService.setLinkSharing(token, story.driveFileId, true)
            if (linkRes is DriveResult.Err) {
                return@withContext SavedStoryResult.Failure("Could not enable link sharing for this story.")
            }
            toggledLink = true
        }

        // 3. Insert row
        val insertId = UUID.randomUUID().toString()
        val insertPayload = buildJsonObject {
            put("id", insertId)
            put(activeUserColumn, uid)
            put("source_story_id", story.id)
            put("drive_file_id", story.driveFileId)
            put("media_type", story.mediaType.wireValue)
            put("quality", story.quality)
            put("width", story.width)
            put("height", story.height)
            put("duration_ms", story.durationMs)
            if (!story.caption.isNullOrBlank()) put("caption", story.caption.take(200))
            put("visibility", visibility.stored)
            if (story.sizeBytes != null) put("size_bytes", story.sizeBytes)
        }

        val insertResult = runCatching {
            client.postgrest.from("profile_saved_stories").insert(insertPayload)
        }

        if (insertResult.isFailure) {
            val ex = insertResult.exceptionOrNull()
            val err = ex?.message.orEmpty()

            // Check if column error and retry
            if (err.contains("column", ignoreCase = true) && err.contains(activeUserColumn, ignoreCase = true)) {
                activeUserColumn = if (activeUserColumn == "user_id") "owner_id" else "user_id"
                val retryPayload = buildJsonObject {
                    put("id", insertId)
                    put(activeUserColumn, uid)
                    put("source_story_id", story.id)
                    put("drive_file_id", story.driveFileId)
                    put("media_type", story.mediaType.wireValue)
                    put("quality", story.quality)
                    put("width", story.width)
                    put("height", story.height)
                    put("duration_ms", story.durationMs)
                    if (!story.caption.isNullOrBlank()) put("caption", story.caption.take(200))
                    put("visibility", visibility.stored)
                    if (story.sizeBytes != null) put("size_bytes", story.sizeBytes)
                }
                val retry = runCatching {
                    client.postgrest.from("profile_saved_stories").insert(retryPayload)
                }
                if (retry.isSuccess) {
                    _changeVersion.value++
                    return@withContext SavedStoryResult.Success(Unit, "Saved to your profile.")
                }
            }

            // 5. If insert fails after step 2, undo link
            if (toggledLink && token != null) {
                DriveService.setLinkSharing(token, story.driveFileId, false)
            }

            // 4. Check duplicate
            if (err.contains("duplicate", true) || err.contains("23505", true) || err.contains("unique", true)) {
                return@withContext SavedStoryResult.Failure("This story is already on your profile.")
            }

            return@withContext SavedStoryResult.Failure("Could not save story to profile. Please try again.")
        }

        _changeVersion.value++
        SavedStoryResult.Success(Unit, "Saved to your profile.")
    }

    suspend fun changeVisibility(
        activity: Activity,
        row: SavedStoryRow,
        to: StoryVisibility
    ): SavedStoryResult<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext SavedStoryResult.Failure("Backend not configured.")
        val currentVis = row.storyVisibility
        if (currentVis == to) return@withContext SavedStoryResult.Success(Unit)

        val steps = VisibilityPlan.steps(currentVis, to)
        var token: String? = null

        val needsToken = steps.any { it is VisibilityStep.EnableLink || it is VisibilityStep.DisableLink }
        if (needsToken) {
            val auth = DriveService.authorize(activity)
            token = (auth as? DriveService.Auth.Token)?.value
            if (token == null) {
                return@withContext SavedStoryResult.Failure("Connect Google Drive to update story visibility.")
            }
        }

        for (step in steps) {
            when (step) {
                is VisibilityStep.EnableLink -> {
                    val accessToken = token
                        ?: return@withContext SavedStoryResult.Failure("Connect Google Drive to update story visibility.")
                    val res = DriveService.setLinkSharing(accessToken, row.driveFileId, true)
                    if (res is DriveResult.Err) {
                        return@withContext SavedStoryResult.Failure("Could not update Google Drive link sharing.")
                    }
                }
                is VisibilityStep.WriteVisibility -> {
                    val updateRes = runCatching {
                        client.postgrest.from("profile_saved_stories")
                            .update(buildJsonObject { put("visibility", to.stored) }) {
                                filter { eq("id", row.id) }
                            }
                    }
                    if (updateRes.isFailure) {
                        return@withContext SavedStoryResult.Failure("Could not update visibility in database.")
                    }
                }
                is VisibilityStep.DisableLink -> {
                    val accessToken = token
                        ?: return@withContext SavedStoryResult.Failure("Connect Google Drive to update story visibility.")
                    val res = DriveService.setLinkSharing(accessToken, row.driveFileId, false)
                    if (res is DriveResult.Err) {
                        return@withContext SavedStoryResult.Failure("Could not remove Google Drive link sharing.")
                    }
                }
            }
        }

        _changeVersion.value++
        SavedStoryResult.Success(Unit, "Visibility updated.")
    }

    suspend fun remove(row: SavedStoryRow): SavedStoryResult<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext SavedStoryResult.Failure("Backend not configured.")

        val res = runCatching {
            client.postgrest.from("profile_saved_stories")
                .delete {
                    filter { eq("id", row.id) }
                }
        }

        if (res.isFailure) {
            return@withContext SavedStoryResult.Failure("Could not remove story from profile.")
        }

        _changeVersion.value++
        SavedStoryResult.Success(
            Unit,
            "Removed from your profile. The file stays in your Google Drive until it is removed in Storage settings."
        )
    }

    suspend fun submitStoryReport(
        subjectUserId: String,
        reasonCode: String,
        mediaType: String,
        driveFileId: String,
        caption: String?
    ): SavedStoryResult<Unit> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull()
            ?: return@withContext SavedStoryResult.Failure("Backend not configured.")
        val uid = client.auth.currentUserOrNull()?.id
            ?: return@withContext SavedStoryResult.Failure("Please sign in to submit a report.")

        val itemKind = if (mediaType.equals("video", ignoreCase = true)) "video" else "image"

        val res = runCatching {
            client.postgrest.rpc(
                function = "vault_submit_report",
                parameters = buildJsonObject {
                    put("p_subject_user_id", subjectUserId)
                    put("p_reason_code", reasonCode)
                    put("p_item_kind", itemKind)
                    put("p_item_ref", driveFileId)
                    put("p_item_text", caption?.take(200) ?: "")
                    put("p_context_kind", "profile")
                    put("p_message_id", JsonNull)
                    put("p_conversation_id", JsonNull)
                    put("p_room_id", JsonNull)
                }
            )
        }

        if (res.isFailure) {
            return@withContext SavedStoryResult.Failure("Could not submit report. Please try again.")
        }

        SavedStoryResult.Success(Unit, "Thank you. Our team will review it.")
    }
}
