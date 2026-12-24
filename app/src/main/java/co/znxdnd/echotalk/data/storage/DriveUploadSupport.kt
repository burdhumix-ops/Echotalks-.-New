package co.znxdnd.echotalk.data.storage

import android.accounts.Account
import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import co.znxdnd.echotalk.utils.AppDispatchers
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
const val DRIVE_MULTIPART_MAX_BYTES = 5 * 1024 * 1024
const val DRIVE_RESUMABLE_CHUNK_GRANULARITY = 256 * 1024

object DriveHttp {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}

class DriveException(
    val code: Int,
    val reason: String,
    override val message: String,
    val shouldReauthOnce: Boolean = false,
    val isTransient: Boolean = false
) : IOException(message) {
    companion object {
        fun from(code: Int, body: String): DriveException {
            val reason = DriveAccountAndErrorHelper.extractDriveReason(body)
            return when {
                reason.equals("storageQuotaExceeded", ignoreCase = true) -> DriveException(
                    code = code,
                    reason = reason,
                    message = "Your Google Drive is full. Free some space and try again."
                )
                reason.equals("downloadQuotaExceeded", ignoreCase = true) -> DriveException(
                    code = code,
                    reason = reason,
                    message = "Google Drive limit reached for today. Try again tomorrow."
                )
                reason.equals("appNotAuthorizedToFile", ignoreCase = true) -> DriveException(
                    code = code,
                    reason = reason,
                    message = "Connect Google Drive again to continue."
                )
                code == 401 -> DriveException(
                    code = code,
                    reason = reason,
                    message = "Connect Google Drive again to continue.",
                    shouldReauthOnce = true
                )
                code == 429 || code in 500..599 -> DriveException(
                    code = code,
                    reason = reason,
                    message = "Google Drive is busy. Try again later.",
                    isTransient = true
                )
                else -> DriveException(
                    code = code,
                    reason = reason,
                    message = DriveAccountAndErrorHelper.friendlyDriveErrorMessage(code, body)
                )
            }
        }
    }
}

class DriveAuthorizer(
    private val activity: ComponentActivity,
    private val onToken: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val consentLauncher = activity.registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        runCatching {
            Identity.getAuthorizationClient(activity)
                .getAuthorizationResultFromIntent(result.data)
                .accessToken
        }.onSuccess { token ->
            if (token != null) onToken(token) else onError("Google Drive didn't allow access.")
        }.onFailure {
            onError("Google Drive connection was cancelled.")
        }
    }

    fun connect(signInEmail: String?) {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
            .apply {
                signInEmail?.trim()?.takeIf { it.contains("@") }?.let {
                    setAccount(Account(it, "com.google"))
                }
            }
            .build()
        Identity.getAuthorizationClient(activity).authorize(request)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    val intent = result.pendingIntent
                    if (intent != null) {
                        consentLauncher.launch(IntentSenderRequest.Builder(intent.intentSender).build())
                    } else {
                        onError("Google Drive connection failed.")
                    }
                } else {
                    result.accessToken?.let(onToken) ?: onError("Google Drive connection failed.")
                }
            }
            .addOnFailureListener {
                onError("Google Drive connection failed. Try again.")
            }
    }
}

fun shouldUseDriveMultipartUpload(byteCount: Int): Boolean =
    byteCount in 0..DRIVE_MULTIPART_MAX_BYTES

fun alignDriveResumableChunkSize(requestedBytes: Int): Int {
    if (requestedBytes <= DRIVE_RESUMABLE_CHUNK_GRANULARITY) {
        return DRIVE_RESUMABLE_CHUNK_GRANULARITY
    }
    val remainder = requestedBytes % DRIVE_RESUMABLE_CHUNK_GRANULARITY
    return if (remainder == 0) requestedBytes else requestedBytes - remainder
}

suspend fun driveUploadSmall(
    token: String,
    name: String,
    mime: String,
    bytes: ByteArray
): Result<String> = withContext(AppDispatchers.io) {
    runCatching {
        require(shouldUseDriveMultipartUpload(bytes.size)) {
            "File exceeds 5 MB multipart limit; use resumable upload."
        }
        val safeName = name.replace("\"", "")
        val metadata = """{"name":"$safeName","mimeType":"$mime"}"""
        val body = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadata.toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .addPart(bytes.toRequestBody(mime.toMediaType()))
            .build()
        val request = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id")
            .header("Authorization", "Bearer $token")
            .post(body)
            .build()
        DriveHttp.client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw DriveException.from(response.code, text)
            JSONObject(text).getString("id")
        }
    }
}
