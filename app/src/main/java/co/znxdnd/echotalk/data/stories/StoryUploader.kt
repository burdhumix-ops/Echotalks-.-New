package co.znxdnd.echotalk.data.stories

import android.app.Activity
import android.content.Context
import android.content.IntentSender
import co.znxdnd.echotalk.EchoTalkApplication
import co.znxdnd.echotalk.data.remote.StoryInsertDto
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.utils.AppDispatchers
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.util.UUID

sealed interface UploadState {
    data object Idle : UploadState
    data object Preparing : UploadState
    data class Uploading(val percent: Float) : UploadState
    data class Posted(val storyId: String) : UploadState
    data class Failed(val message: String, val isStorageFull: Boolean = false) : UploadState
    data class NeedsConsent(val intent: IntentSender) : UploadState
}

object StoryUploader {
    private val scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
    private val mutex = Mutex()
    private const val PREFS_NAME = "story_upload_pending"
    private var appContext: Context? = null

    private val _state = MutableStateFlow<UploadState>(UploadState.Idle)
    val state: StateFlow<UploadState> = _state.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        checkPendingOnStartup()
    }

    fun onActivityResumed() {
        val current = _state.value
        if (current is UploadState.NeedsConsent || current is UploadState.Failed || current is UploadState.Idle) {
            checkPendingOnStartup()
        }
    }

    private fun checkPendingOnStartup() {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("pending", null) ?: return
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: run {
            prefs.edit().remove("pending").apply()
            return
        }
        val filePath = json.optString("cacheFilePath")
        val cacheFile = File(filePath)
        if (!cacheFile.exists()) {
            prefs.edit().remove("pending").apply()
            _state.value = UploadState.Failed("Your upload was cancelled. Post the story again.")
            return
        }

        val activity = EchoTalkApplication.currentActivity
        if (activity != null) {
            scope.launch {
                resumePendingUpload(activity, json, cacheFile)
            }
        }
    }

    fun resetState() {
        _state.value = UploadState.Idle
    }

    fun clearForSessionEnd(context: Context) {
        scope.coroutineContext[Job]?.cancelChildren()
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().clear().apply()
        }
        _state.value = UploadState.Idle
    }

    internal fun resetForTesting() {
        scope.coroutineContext[Job]?.cancelChildren()
        appContext = null
        _state.value = UploadState.Idle
    }

    fun uploadStory(
        activity: Activity,
        preparedMedia: PreparedMedia,
        caption: String?,
        quality: StoryQuality,
        visibility: StoryVisibility
    ) {
        scope.launch {
            mutex.withLock {
                _state.value = UploadState.Preparing
                val context = activity.applicationContext
                val auth = DriveService.authorize(activity)
                val token = when (auth) {
                    is DriveService.Auth.Token -> auth.value
                    is DriveService.Auth.NeedsConsent -> {
                        _state.value = UploadState.NeedsConsent(auth.intent)
                        return@withLock
                    }
                    is DriveService.Auth.Failed -> {
                        _state.value = UploadState.Failed("Connect Google Drive to post stories.")
                        return@withLock
                    }
                }

                val folderResult = DriveService.ensureFolder(token)
                val folderId = when (folderResult) {
                    is DriveResult.Ok -> folderResult.value
                    is DriveResult.Err -> {
                        _state.value = mapError(folderResult.error)
                        return@withLock
                    }
                }

                val ext = when {
                    preparedMedia.mimeType.contains("jpeg", true) || preparedMedia.mimeType.contains("jpg", true) -> "jpg"
                    preparedMedia.mimeType.contains("png", true) -> "png"
                    preparedMedia.mimeType.contains("webp", true) -> "webp"
                    else -> "mp4"
                }
                val fileName = "EchoTalks-${UUID.randomUUID()}.$ext"

                val sessionResult = DriveService.startSession(
                    token = token,
                    folderId = folderId,
                    fileName = fileName,
                    mimeType = preparedMedia.mimeType,
                    sizeBytes = preparedMedia.sizeBytes
                )
                val sessionUrl = when (sessionResult) {
                    is DriveResult.Ok -> sessionResult.value
                    is DriveResult.Err -> {
                        _state.value = mapError(sessionResult.error)
                        return@withLock
                    }
                }

                val pendingObj = JSONObject().apply {
                    put("sessionUrl", sessionUrl)
                    put("cacheFilePath", preparedMedia.file.absolutePath)
                    put("totalBytes", preparedMedia.sizeBytes)
                    put("mimeType", preparedMedia.mimeType)
                    put("mediaType", preparedMedia.mediaType)
                    put("width", preparedMedia.width)
                    put("height", preparedMedia.height)
                    put("durationMs", preparedMedia.durationMs)
                    put("caption", caption ?: "")
                    put("quality", quality.stored)
                    put("visibility", visibility.stored)
                    put("folderId", folderId)
                    put("fileName", fileName)
                }
                savePending(context, pendingObj)

                val uploadOut = executeUploadLoop(
                    activity = activity,
                    initialToken = token,
                    sessionUrl = sessionUrl,
                    file = preparedMedia.file,
                    startAt = 0L,
                    folderId = folderId,
                    fileName = fileName,
                    mimeType = preparedMedia.mimeType
                ) ?: return@withLock
                val (fileId, activeToken) = uploadOut

                val linkEnabled = StoryRules.needsLink(visibility)
                val linkRes = DriveService.setLinkSharing(activeToken, fileId, linkEnabled)
                if (linkRes is DriveResult.Err) {
                    DriveService.deleteFile(activeToken, fileId)
                    clearPending(context)
                    preparedMedia.file.delete()
                    _state.value = mapError(linkRes.error)
                    return@withLock
                }

                val storyId = insertStoryRow(
                    driveFileId = fileId,
                    mediaType = preparedMedia.mediaType,
                    mimeType = preparedMedia.mimeType,
                    width = preparedMedia.width,
                    height = preparedMedia.height,
                    durationMs = preparedMedia.durationMs,
                    caption = caption,
                    quality = quality.stored,
                    visibility = visibility.stored,
                    sizeBytes = preparedMedia.sizeBytes
                )
                if (storyId == null) {
                    DriveService.deleteFile(activeToken, fileId)
                    clearPending(context)
                    preparedMedia.file.delete()
                    _state.value = UploadState.Failed("Your story couldn't be posted. Try again.")
                    return@withLock
                }

                preparedMedia.file.delete()
                clearPending(context)
                _state.value = UploadState.Posted(storyId)
            }
        }
    }

    private suspend fun resumePendingUpload(activity: Activity, json: JSONObject, cacheFile: File) {
        mutex.withLock {
            val context = activity.applicationContext
            var sessionUrl = json.optString("sessionUrl")
            val totalBytes = json.optLong("totalBytes")
            val folderId = json.optString("folderId")
            val fileName = json.optString("fileName", "EchoTalks-${UUID.randomUUID()}.mp4")
            val mimeType = json.optString("mimeType", "video/mp4")
            val mediaType = json.optString("mediaType", "video")
            val width = json.optInt("width", 1080)
            val height = json.optInt("height", 1920)
            val durationMs = json.optInt("durationMs", 5000)
            val caption = json.optString("caption").takeIf { it.isNotBlank() }
            val quality = StoryRules.qualityFrom(json.optString("quality"))
            val visibility = StoryRules.visibilityFrom(json.optString("visibility"))

            val offsetResult = DriveService.sessionOffset(sessionUrl, totalBytes)
            var startAt = 0L
            when (offsetResult) {
                is DriveResult.Ok -> startAt = offsetResult.value
                is DriveResult.Err -> {
                    if (offsetResult.error == DriveError.NOT_FOUND) {
                        val auth = DriveService.authorize(activity)
                        val token = when (auth) {
                            is DriveService.Auth.Token -> auth.value
                            is DriveService.Auth.NeedsConsent -> {
                                _state.value = UploadState.NeedsConsent(auth.intent)
                                return@withLock
                            }
                            is DriveService.Auth.Failed -> {
                                _state.value = UploadState.Failed("Connect Google Drive to post stories.")
                                return@withLock
                            }
                        }
                        val newSession = DriveService.startSession(token, folderId, fileName, mimeType, totalBytes)
                        when (newSession) {
                            is DriveResult.Ok -> {
                                sessionUrl = newSession.value
                                json.put("sessionUrl", sessionUrl)
                                savePending(context, json)
                                startAt = 0L
                            }
                            is DriveResult.Err -> {
                                _state.value = mapError(newSession.error)
                                return@withLock
                            }
                        }
                    } else {
                        _state.value = mapError(offsetResult.error)
                        return@withLock
                    }
                }
            }

            val uploadOut = executeUploadLoop(
                activity = activity,
                initialToken = "",
                sessionUrl = sessionUrl,
                file = cacheFile,
                startAt = startAt,
                folderId = folderId,
                fileName = fileName,
                mimeType = mimeType
            ) ?: return@withLock
            val (fileId, loopToken) = uploadOut

            val token = loopToken.ifBlank {
                val auth = DriveService.authorize(activity)
                (auth as? DriveService.Auth.Token)?.value ?: run {
                    _state.value = UploadState.Failed("Connect Google Drive to post stories.")
                    return@withLock
                }
            }

            val linkEnabled = StoryRules.needsLink(visibility)
            val linkRes = DriveService.setLinkSharing(token, fileId, linkEnabled)
            if (linkRes is DriveResult.Err) {
                DriveService.deleteFile(token, fileId)
                clearPending(context)
                cacheFile.delete()
                _state.value = mapError(linkRes.error)
                return@withLock
            }

            val storyId = insertStoryRow(
                driveFileId = fileId,
                mediaType = mediaType,
                mimeType = mimeType,
                width = width,
                height = height,
                durationMs = durationMs,
                caption = caption,
                quality = quality.stored,
                visibility = visibility.stored,
                sizeBytes = totalBytes
            )
            if (storyId == null) {
                DriveService.deleteFile(token, fileId)
                clearPending(context)
                cacheFile.delete()
                _state.value = UploadState.Failed("Your story couldn't be posted. Try again.")
                return@withLock
            }

            cacheFile.delete()
            clearPending(context)
            _state.value = UploadState.Posted(storyId)
        }
    }

    private suspend fun executeUploadLoop(
        activity: Activity,
        initialToken: String,
        sessionUrl: String,
        file: File,
        startAt: Long,
        folderId: String,
        fileName: String,
        mimeType: String
    ): Pair<String, String>? {
        val total = file.length().coerceAtLeast(1L)
        var currentUrl = sessionUrl
        var currentOffset = startAt
        var activeToken = initialToken

        while (true) {
            // Wait briefly for an active foreground activity without wedging the upload mutex forever
            var waitedMs = 0L
            while (EchoTalkApplication.currentActivity == null) {
                if (waitedMs >= 60_000L) {
                    _state.value = UploadState.Failed("Upload paused while app was in background. Return to resume.")
                    return null
                }
                delay(1_000L)
                waitedMs += 1_000L
            }

            val result = DriveService.uploadFrom(
                sessionUrl = currentUrl,
                file = file,
                startAt = currentOffset
            ) { bytesStored ->
                val pct = (bytesStored.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                _state.value = UploadState.Uploading(pct)
            }

            when (result) {
                is DriveResult.Ok -> return result.value to activeToken
                is DriveResult.Err -> {
                    when (result.error) {
                        DriveError.NO_CONSENT -> {
                            val curAct = EchoTalkApplication.currentActivity ?: activity
                            val freshAuth = DriveService.authorize(curAct)
                            when (freshAuth) {
                                is DriveService.Auth.Token -> {
                                    activeToken = freshAuth.value
                                    val offsetRes = DriveService.sessionOffset(currentUrl, total)
                                    when (offsetRes) {
                                        is DriveResult.Ok -> currentOffset = offsetRes.value
                                        is DriveResult.Err -> {
                                            if (offsetRes.error == DriveError.NOT_FOUND) {
                                                val newSes = DriveService.startSession(freshAuth.value, folderId, fileName, mimeType, total)
                                                when (newSes) {
                                                    is DriveResult.Ok -> {
                                                        currentUrl = newSes.value
                                                        currentOffset = 0L
                                                    }
                                                    is DriveResult.Err -> {
                                                        _state.value = mapError(newSes.error)
                                                        return null
                                                    }
                                                }
                                            } else {
                                                _state.value = mapError(offsetRes.error)
                                                return null
                                            }
                                        }
                                    }
                                }
                                is DriveService.Auth.NeedsConsent -> {
                                    _state.value = UploadState.NeedsConsent(freshAuth.intent)
                                    return null
                                }
                                is DriveService.Auth.Failed -> {
                                    _state.value = UploadState.Failed("Connect Google Drive to post stories.")
                                    return null
                                }
                            }
                        }
                        else -> {
                            _state.value = mapError(result.error)
                            return null
                        }
                    }
                }
            }
        }
    }

    private suspend fun insertStoryRow(
        driveFileId: String,
        mediaType: String,
        mimeType: String,
        width: Int,
        height: Int,
        durationMs: Int,
        caption: String?,
        quality: String,
        visibility: String,
        sizeBytes: Long
    ): String? {
        val client = SupabaseClientProvider.getClientOrNull() ?: return null
        val uid = client.auth.currentUserOrNull()?.id ?: return null
        val now = System.currentTimeMillis()
        val expiresAtIso = SupabaseMappers.formatIsoTimestamp(now + 24 * 60 * 60 * 1000L)
        val storyId = UUID.randomUUID().toString()

        val dto = StoryInsertDto(
            id = storyId,
            ownerId = uid,
            driveFileId = driveFileId,
            mediaType = mediaType,
            mimeType = mimeType,
            width = width,
            height = height,
            durationMs = durationMs,
            caption = caption?.take(200),
            quality = quality,
            visibility = visibility,
            sizeBytes = sizeBytes,
            expiresAt = expiresAtIso
        )
        return try {
            client.postgrest.from("stories").insert(dto)
            storyId
        } catch (_: Exception) {
            null
        }
    }

    private fun mapError(err: DriveError): UploadState = when (err) {
        DriveError.STORAGE_FULL -> UploadState.Failed(
            message = co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper.friendlyMessageForDriveError(err),
            isStorageFull = true
        )
        else -> UploadState.Failed(
            co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper.friendlyMessageForDriveError(err)
        )
    }

    private fun savePending(context: Context, json: JSONObject) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("pending", json.toString())
            .apply()
    }

    private fun clearPending(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("pending")
            .apply()
    }
}
