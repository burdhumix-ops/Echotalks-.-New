package co.znxdnd.echotalk.data.repository

import android.content.Context
import co.znxdnd.echotalk.data.remote.StoryDto
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.data.stories.DriveFile
import co.znxdnd.echotalk.data.stories.DriveResult
import co.znxdnd.echotalk.data.stories.DriveService
import co.znxdnd.echotalk.data.stories.SavedStoryResult
import co.znxdnd.echotalk.data.stories.SavedStoryRow
import co.znxdnd.echotalk.data.stories.StorageReport
import co.znxdnd.echotalk.data.stories.StorageRules
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object StorageRepository {

    suspend fun liveFileIds(posterId: String): Set<String> = withContext(Dispatchers.IO) {
        val client = SupabaseClientProvider.getClientOrNull() ?: return@withContext emptySet()
        val nowIso = SupabaseMappers.formatIsoTimestamp()
        try {
            client.postgrest.from("stories")
                .select {
                    filter {
                        eq("owner_id", posterId)
                        gt("expires_at", nowIso)
                    }
                }
                .decodeList<StoryDto>()
                .map { it.driveFileId }
                .toSet()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            emptySet()
        }
    }

    suspend fun savedRows(posterId: String): List<SavedStoryRow> = withContext(Dispatchers.IO) {
        when (val res = SavedStoriesRepository.load(posterId)) {
            is SavedStoryResult.Success -> res.data
            is SavedStoryResult.Failure -> emptyList()
        }
    }

    suspend fun files(token: String): DriveResult<List<DriveFile>> = withContext(Dispatchers.IO) {
        val folderRes = DriveService.ensureFolder(token)
        val folderId = when (folderRes) {
            is DriveResult.Ok -> folderRes.value
            is DriveResult.Err -> return@withContext DriveResult.Err(folderRes.error)
        }
        DriveService.listFiles(token, folderId)
    }

    suspend fun buildStorageReport(posterId: String, token: String): DriveResult<StorageReport> = withContext(Dispatchers.IO) {
        val filesRes = files(token)
        val driveFiles = when (filesRes) {
            is DriveResult.Ok -> filesRes.value
            is DriveResult.Err -> return@withContext DriveResult.Err(filesRes.error)
        }

        val liveIds = liveFileIds(posterId)
        val saved = savedRows(posterId)
        val savedIds = saved.map { it.driveFileId }.toSet()

        val report = StorageRules.categorize(
            driveFiles = driveFiles,
            liveFileIds = liveIds,
            savedFileIds = savedIds
        )
        DriveResult.Ok(report)
    }

    suspend fun deleteDriveFiles(token: String, fileIds: List<String>): Int = withContext(Dispatchers.IO) {
        var count = 0
        for (id in fileIds) {
            val res = DriveService.deleteFile(token, id)
            if (res is DriveResult.Ok) count++
        }
        count
    }

    suspend fun disconnectDrive(context: Context, token: String): Boolean = withContext(Dispatchers.IO) {
        DriveService.revokeAccess(token)
        DriveService.setConnected(context, false)
        true
    }
}
