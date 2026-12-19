package co.znxdnd.echotalk.data.stories

import android.content.Context
import co.znxdnd.echotalk.EchoTalkApplication
import co.znxdnd.echotalk.data.remote.StoryDto
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.data.repository.SavedStoriesRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object StoryCleanup {
    private const val PREFS_NAME = "story_cleanup_prefs"
    private const val KEY_LAST_RUN = "last_run_timestamp"
    private const val SIX_HOURS_MS = 6 * 60 * 60 * 1000L

    suspend fun runCleanupIfNeeded(context: Context) = withContext(Dispatchers.IO) {
        if (!DriveService.isConnected(context)) return@withContext
        if (StoryUploader.state.value is UploadState.Uploading || StoryUploader.state.value is UploadState.Preparing) {
            return@withContext
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastRun = prefs.getLong(KEY_LAST_RUN, 0L)
        val now = System.currentTimeMillis()
        if (now - lastRun < SIX_HOURS_MS) return@withContext

        val activity = EchoTalkApplication.currentActivity ?: return@withContext
        val auth = DriveService.authorize(activity)
        val token = (auth as? DriveService.Auth.Token)?.value ?: return@withContext

        val folderRes = DriveService.ensureFolder(token)
        val folderId = (folderRes as? DriveResult.Ok)?.value ?: return@withContext

        val filesRes = DriveService.listFiles(token, folderId)
        val files = (filesRes as? DriveResult.Ok)?.value ?: return@withContext

        val client = SupabaseClientProvider.getClientOrNull() ?: return@withContext
        val uid = client.auth.currentUserOrNull()?.id ?: return@withContext

        val nowIso = SupabaseMappers.formatIsoTimestamp(now)
        val liveFileIds = try {
            client.postgrest.from("stories")
                .select {
                    filter {
                        eq("owner_id", uid)
                        gt("expires_at", nowIso)
                    }
                }
                .decodeList<StoryDto>()
                .map { it.driveFileId }
                .toSet()
        } catch (_: Exception) {
            return@withContext
        }

        val savedFileIds = when (val savedRes = SavedStoriesRepository.load(uid)) {
            is SavedStoryResult.Success -> savedRes.data.map { it.driveFileId }.toSet()
            is SavedStoryResult.Failure -> return@withContext
        }

        val cutoff = now - SIX_HOURS_MS
        for (file in files) {
            if (!liveFileIds.contains(file.id) && !savedFileIds.contains(file.id)) {
                val createdMs = SupabaseMappers.parseIsoMillis(file.createdTime) ?: 0L
                if (createdMs < cutoff && createdMs > 0L) {
                    DriveService.deleteFile(token, file.id)
                }
            }
        }

        prefs.edit().putLong(KEY_LAST_RUN, now).apply()
    }
}
