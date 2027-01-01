package co.znxdnd.echotalk.data.stories

import android.app.Activity
import android.content.Context
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

enum class DriveError { NO_CONSENT, STORAGE_FULL, DOWNLOAD_LIMIT, NOT_AUTHORIZED_TO_FILE, NOT_FOUND, RATE_LIMITED, SERVER_ERROR, NETWORK, UNKNOWN }

sealed interface DriveResult<out T> {
    data class Ok<T>(val value: T) : DriveResult<T>
    data class Err(val error: DriveError) : DriveResult<Nothing>
}

data class DriveFile(val id: String, val name: String, val sizeBytes: Long, val createdTime: String)

object DriveService {
    const val FOLDER_NAME = "EchoTalks Stories"
    const val SCOPE = "https://www.googleapis.com/auth/drive.file"
    /** Must be a multiple of 256 KiB, as Google requires for resumable uploads. */
    const val CHUNK_BYTES = 8 * 1024 * 1024

    private const val API = "https://www.googleapis.com/drive/v3"
    private const val UPLOAD_START = "https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id"
    private const val PREFS = "drive_settings"
    private val JSON_TYPE = "application/json; charset=UTF-8".toMediaType()

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    // Local flags on this device
    fun isConnected(context: Context): Boolean = prefs(context).getBoolean("connected", false)

    fun setConnected(context: Context, value: Boolean) {
        prefs(context).edit().apply {
            putBoolean("connected", value)
            if (!value) remove("connected_email")
        }.apply()
    }

    fun getConnectedEmail(context: Context): String? =
        prefs(context).getString("connected_email", null)?.takeIf { it.isNotBlank() }

    fun setConnectedEmail(context: Context, email: String?) {
        prefs(context).edit().apply {
            val clean = email?.trim()?.takeIf { it.isNotEmpty() }
            if (clean != null) putString("connected_email", clean) else remove("connected_email")
        }.apply()
    }

    fun hasSeenConsent(context: Context): Boolean = prefs(context).getBoolean("consent_seen", false)

    fun setConsentSeen(context: Context) {
        prefs(context).edit().putBoolean("consent_seen", true).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Address for viewing a file that is shared by link. */
    fun viewAddress(fileId: String, key: String): String = "$API/files/$fileId?alt=media&key=$key"

    // Consent. Call this only from a screen the user is looking at.
    sealed interface Auth {
        data class Token(val value: String) : Auth
        data class NeedsConsent(val intent: IntentSender) : Auth
        data object Failed : Auth
    }

    suspend fun authorize(activity: Activity, accountHintEmail: String? = null): Auth = suspendCancellableCoroutine { cont ->
        val authMgr = runCatching { co.znxdnd.echotalk.auth.FirebaseAuthManager.getInstance(activity) }.getOrNull()
        val resolvedHint = accountHintEmail
            ?: authMgr?.takeIf { it.isGoogleAccountSession() }?.userEmail?.value
        val request = co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper.buildAuthorizationRequest(
            scopes = listOf(Scope(SCOPE)),
            accountHintEmail = resolvedHint,
            isGoogleSession = !resolvedHint.isNullOrBlank()
        )
        Identity.getAuthorizationClient(activity).authorize(request)
            .addOnSuccessListener { result ->
                val intent = result.pendingIntent?.intentSender
                val token = result.accessToken
                when {
                    result.hasResolution() && intent != null -> cont.resume(Auth.NeedsConsent(intent))
                    token != null -> {
                        if (!resolvedHint.isNullOrBlank()) {
                            setConnectedEmail(activity, resolvedHint)
                        }
                        cont.resume(Auth.Token(token))
                    }
                    else -> cont.resume(Auth.Failed)
                }
            }
            .addOnFailureListener { cont.resume(Auth.Failed) }
    }

    // HTTP with retries
    private data class Reply(val code: Int, val body: String, val range: String?, val location: String?)

    /** One request. Retries network errors, 429 and 5xx responses with 3-attempt exponential backoff. */
    private fun send(build: () -> Request): DriveResult<Reply> {
        var lastTransientError: DriveError = DriveError.NETWORK
        val maxAttempts = co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper.MAX_TRANSIENT_RETRIES
        for (attempt in 1..maxAttempts) {
            try {
                http.newCall(build()).execute().use { r ->
                    val reply = Reply(r.code, r.body?.string().orEmpty(), r.header("Range"), r.header("Location"))
                    if (!co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper.isTransientStatusCode(reply.code)) {
                        return when {
                            reply.code in 200..299 || reply.code == 308 -> DriveResult.Ok(reply)
                            reply.code == 404 -> DriveResult.Err(DriveError.NOT_FOUND)
                            else -> DriveResult.Err(mapError(reply.code, reply.body))
                        }
                    }
                    lastTransientError = mapError(reply.code, reply.body)
                }
            } catch (_: IOException) {
                lastTransientError = DriveError.NETWORK
            }
            if (attempt == maxAttempts) return DriveResult.Err(lastTransientError)
            if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
                try {
                    Thread.sleep(co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper.computeBackoffDelayMs(attempt))
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return DriveResult.Err(DriveError.NETWORK)
                }
            }
        }
        return DriveResult.Err(lastTransientError)
    }

    private fun mapError(code: Int, body: String): DriveError =
        co.znxdnd.echotalk.data.storage.DriveAccountAndErrorHelper.classifyHttpToDriveError(code, body)

    private fun idFrom(body: String): DriveResult<String> {
        val id = runCatching { JSONObject(body).getString("id") }.getOrNull()
        return if (id != null) DriveResult.Ok(id) else DriveResult.Err(DriveError.UNKNOWN)
    }

    /** The last byte Drive has stored, plus one. Zero when Drive has stored nothing. */
    private fun committedEnd(range: String?): Long =
        range?.substringAfter("-")?.toLongOrNull()?.plus(1) ?: 0L

    /** Finds the EchoTalks Stories folder, or creates it. */
    fun ensureFolder(token: String): DriveResult<String> {
        val q = URLEncoder.encode(
            "name = '$FOLDER_NAME' and mimeType = 'application/vnd.google-apps.folder' and trashed = false",
            "UTF-8"
        )
        val found = send {
            Request.Builder().url("$API/files?q=$q&fields=files(id)")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
        }
        if (found is DriveResult.Err) return DriveResult.Err(found.error)
        val files = JSONObject((found as DriveResult.Ok).value.body).optJSONArray("files")
        if (files != null && files.length() > 0) {
            return DriveResult.Ok(files.getJSONObject(0).getString("id"))
        }
        val created = send {
            Request.Builder().url("$API/files?fields=id")
                .header("Authorization", "Bearer $token")
                .post("""{"name":"$FOLDER_NAME","mimeType":"application/vnd.google-apps.folder"}""".toRequestBody(JSON_TYPE))
                .build()
        }
        return when (created) {
            is DriveResult.Err -> DriveResult.Err(created.error)
            is DriveResult.Ok -> idFrom(created.value.body)
        }
    }

    /** Starts a resumable upload. The file name must not contain quotes. Returns the session address. */
    fun startSession(token: String, folderId: String, fileName: String, mimeType: String, sizeBytes: Long): DriveResult<String> {
        val metadata = """{"name":"$fileName","mimeType":"$mimeType","parents":["$folderId"]}"""
        val reply = send {
            Request.Builder().url(UPLOAD_START)
                .header("Authorization", "Bearer $token")
                .header("X-Upload-Content-Type", mimeType)
                .header("X-Upload-Content-Length", sizeBytes.toString())
                .post(metadata.toRequestBody(JSON_TYPE))
                .build()
        }
        return when (reply) {
            is DriveResult.Err -> DriveResult.Err(reply.error)
            is DriveResult.Ok -> {
                val location = reply.value.location
                if (location != null) DriveResult.Ok(location) else DriveResult.Err(DriveError.UNKNOWN)
            }
        }
    }

    /**
     * Sends the file from [startAt] to the end, in chunks. Calls [onProgress] with the stored byte count.
     * Returns the Drive file id once Drive has stored every byte. Gives up after five chunks in a row with no progress.
     */
    fun uploadFrom(sessionUrl: String, file: File, startAt: Long, onProgress: (Long) -> Unit): DriveResult<String> {
        val total = file.length()
        var offset = startAt
        var stalls = 0
        RandomAccessFile(file, "r").use { raf ->
            while (offset < total) {
                val size = minOf(CHUNK_BYTES.toLong(), total - offset).toInt()
                val bytes = ByteArray(size)
                raf.seek(offset)
                raf.readFully(bytes)
                val end = offset + size - 1
                val reply = send {
                    Request.Builder().url(sessionUrl)
                        .header("Content-Range", "bytes $offset-$end/$total")
                        .put(bytes.toRequestBody(null))
                        .build()
                }
                if (reply is DriveResult.Err) return DriveResult.Err(reply.error)
                val r = (reply as DriveResult.Ok).value
                if (r.code != 308) return idFrom(r.body)
                val stored = committedEnd(r.range)
                stalls = if (stored <= offset) stalls + 1 else 0
                if (stalls >= 5) return DriveResult.Err(DriveError.NETWORK)
                offset = stored
                onProgress(offset)
            }
        }
        val status = send {
            Request.Builder().url(sessionUrl)
                .header("Content-Range", "bytes */$total")
                .put(ByteArray(0).toRequestBody(null))
                .build()
        }
        return when (status) {
            is DriveResult.Err -> DriveResult.Err(status.error)
            is DriveResult.Ok -> idFrom(status.value.body)
        }
    }

    /** How many bytes a session already has. Returns NOT_FOUND when the session has expired. */
    fun sessionOffset(sessionUrl: String, total: Long): DriveResult<Long> {
        val reply = send {
            Request.Builder().url(sessionUrl)
                .header("Content-Range", "bytes */$total")
                .put(ByteArray(0).toRequestBody(null))
                .build()
        }
        return when (reply) {
            is DriveResult.Err -> DriveResult.Err(reply.error)
            is DriveResult.Ok -> {
                if (reply.value.code == 308) DriveResult.Ok(committedEnd(reply.value.range))
                else DriveResult.Err(DriveError.UNKNOWN)
            }
        }
    }

    /** Anyone-with-the-link access on (true) or off (false). Only-me files must be off. */
    fun setLinkSharing(token: String, fileId: String, enabled: Boolean): DriveResult<Unit> {
        val list = send {
            Request.Builder().url("$API/files/$fileId/permissions?fields=permissions(id,type,role)")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
        }
        if (list is DriveResult.Err) return DriveResult.Err(list.error)
        val permissions = JSONObject((list as DriveResult.Ok).value.body).optJSONArray("permissions")
        var found: String? = null
        if (permissions != null) {
            for (i in 0 until permissions.length()) {
                val p = permissions.getJSONObject(i)
                if (p.optString("type") == "anyone") found = p.getString("id")
            }
        }
        val existing = found
        return when {
            enabled && existing == null -> {
                val created = send {
                    Request.Builder().url("$API/files/$fileId/permissions")
                        .header("Authorization", "Bearer $token")
                        .post("""{"type":"anyone","role":"reader"}""".toRequestBody(JSON_TYPE))
                        .build()
                }
                if (created is DriveResult.Err) DriveResult.Err(created.error) else DriveResult.Ok(Unit)
            }
            !enabled && existing != null -> {
                val removed = send {
                    Request.Builder().url("$API/files/$fileId/permissions/$existing")
                        .header("Authorization", "Bearer $token")
                        .delete()
                        .build()
                }
                if (removed is DriveResult.Err && removed.error != DriveError.NOT_FOUND) {
                    DriveResult.Err(removed.error)
                } else {
                    DriveResult.Ok(Unit)
                }
            }
            else -> DriveResult.Ok(Unit)
        }
    }

    /** Deletes a file. A file that is already gone counts as deleted. */
    fun deleteFile(token: String, fileId: String): DriveResult<Unit> {
        val r = send {
            Request.Builder().url("$API/files/$fileId")
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
        }
        return when (r) {
            is DriveResult.Err ->
                if (r.error == DriveError.NOT_FOUND) DriveResult.Ok(Unit) else DriveResult.Err(r.error)
            is DriveResult.Ok -> DriveResult.Ok(Unit)
        }
    }

    /** Lists every file in the EchoTalks Stories folder, following pages. */
    fun listFiles(token: String, folderId: String): DriveResult<List<DriveFile>> {
        val out = mutableListOf<DriveFile>()
        var pageToken: String? = null
        do {
            val query = URLEncoder.encode("'$folderId' in parents and trashed = false", "UTF-8")
            val page = pageToken?.let { "&pageToken=" + URLEncoder.encode(it, "UTF-8") }.orEmpty()
            val r = send {
                Request.Builder()
                    .url("$API/files?q=$query&fields=nextPageToken,files(id,name,size,createdTime)&pageSize=200$page")
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
            }
            if (r is DriveResult.Err) return DriveResult.Err(r.error)
            val json = JSONObject((r as DriveResult.Ok).value.body)
            val files = json.optJSONArray("files")
            if (files != null) {
                for (i in 0 until files.length()) {
                    val f = files.getJSONObject(i)
                    out += DriveFile(
                        id = f.getString("id"),
                        name = f.optString("name"),
                        sizeBytes = f.optString("size").toLongOrNull() ?: 0L,
                        createdTime = f.optString("createdTime")
                    )
                }
            }
            pageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
        } while (pageToken != null)
        return DriveResult.Ok(out)
    }

    /** Downloads a file the signed-in user owns. Used for only-me videos, which have no link. */
    fun downloadToFile(token: String, fileId: String, target: File): DriveResult<Unit> {
        val request = Request.Builder().url("$API/files/$fileId?alt=media")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        return try {
            http.newCall(request).execute().use { r ->
                if (!r.isSuccessful) {
                    return DriveResult.Err(mapError(r.code, r.body?.string().orEmpty()))
                }
                target.outputStream().use { out -> r.body?.byteStream()?.copyTo(out) }
                DriveResult.Ok(Unit)
            }
        } catch (e: IOException) {
            DriveResult.Err(DriveError.NETWORK)
        }
    }

    /** Revokes the app's access to the user's Drive. Call this when the user disconnects. */
    fun revokeAccess(token: String): DriveResult<Unit> {
        val r = send {
            Request.Builder().url("https://oauth2.googleapis.com/revoke")
                .post(FormBody.Builder().add("token", token).build())
                .build()
        }
        return when (r) {
            is DriveResult.Err -> DriveResult.Err(r.error)
            is DriveResult.Ok -> DriveResult.Ok(Unit)
        }
    }
}
