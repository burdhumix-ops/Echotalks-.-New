package co.znxdnd.echotalk.data.storage

import android.accounts.Account
import co.znxdnd.echotalk.data.stories.DriveError
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.common.api.Scope
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Shared Google Drive OAuth account-hint, HTTP error classification, and
 * 3-attempt exponential backoff utilities used by DriveManager, StoriesDriveClient,
 * and DriveService.
 */
object DriveAccountAndErrorHelper {

    const val MAX_TRANSIENT_RETRIES = 3
    private const val BASE_BACKOFF_MS = 600L

    fun resolveGoogleAccountHint(email: String?, isGoogleSession: Boolean): Account? {
        if (!isGoogleSession) return null
        val clean = email?.trim()?.takeIf { it.isNotEmpty() && it.contains("@") } ?: return null
        return Account(clean, "com.google")
    }

    fun buildAuthorizationRequest(
        scopes: List<Scope>,
        accountHintEmail: String?,
        isGoogleSession: Boolean = true
    ): AuthorizationRequest {
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(scopes)
        resolveGoogleAccountHint(accountHintEmail, isGoogleSession)?.let { account ->
            builder.setAccount(account)
        }
        return builder.build()
    }

    fun accountsMismatch(signedInEmail: String?, driveEmail: String?): Boolean {
        val a = signedInEmail?.trim()?.takeIf { it.contains("@") } ?: return false
        val b = driveEmail?.trim()?.takeIf { it.contains("@") } ?: return false
        return !a.equals(b, ignoreCase = true)
    }

    fun extractDriveReason(body: String): String {
        if (body.isBlank()) return ""
        return Regex("\"reason\"\\s*:\\s*\"([A-Za-z0-9_]+)\"")
            .find(body)
            ?.groupValues
            ?.getOrNull(1)
            .orEmpty()
    }

    fun classifyHttpToDriveError(code: Int, body: String): DriveError {
        val reason = extractDriveReason(body)
        return when {
            code == 401 -> DriveError.NO_CONSENT
            code == 404 -> DriveError.NOT_FOUND
            code == 429 ||
                reason.equals("rateLimitExceeded", ignoreCase = true) ||
                reason.equals("userRateLimitExceeded", ignoreCase = true) -> DriveError.RATE_LIMITED
            reason.equals("storageQuotaExceeded", ignoreCase = true) ||
                reason.equals("quotaExceeded", ignoreCase = true) -> DriveError.STORAGE_FULL
            reason.equals("downloadQuotaExceeded", ignoreCase = true) -> DriveError.DOWNLOAD_LIMIT
            reason.equals("appNotAuthorizedToFile", ignoreCase = true) ||
                reason.equals("insufficientFilePermissions", ignoreCase = true) ||
                code == 403 -> DriveError.NOT_AUTHORIZED_TO_FILE
            code >= 500 -> DriveError.SERVER_ERROR
            else -> DriveError.UNKNOWN
        }
    }

    fun isTransientStatusCode(code: Int): Boolean = code == 429 || code in 500..599

    fun isNetworkThrowable(t: Throwable?): Boolean {
        var cur = t
        while (cur != null) {
            if (cur is IOException || cur is UnknownHostException || cur is ConnectException || cur is SocketTimeoutException) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    fun computeBackoffDelayMs(attempt: Int, baseDelayMs: Long = BASE_BACKOFF_MS): Long {
        if (attempt <= 1) return baseDelayMs
        var delay = baseDelayMs
        for (i in 2..attempt) {
            delay = (delay * 2L).coerceAtMost(8_000L)
        }
        return delay
    }

    fun friendlyDriveErrorMessage(
        code: Int?,
        body: String = "",
        isNetwork: Boolean = false
    ): String {
        if (isNetwork) {
            return "No internet connection. Check your network and try again."
        }
        if (code == null) {
            return "Couldn't reach Google Drive right now. Please try again."
        }
        return friendlyMessageForDriveError(classifyHttpToDriveError(code, body))
    }

    fun friendlyMessageForDriveError(error: DriveError): String = when (error) {
        DriveError.NO_CONSENT -> "Your Google Drive session expired. Please reconnect Google Drive."
        DriveError.STORAGE_FULL -> "Your Google Drive is full. Free up space, then try again."
        DriveError.DOWNLOAD_LIMIT -> "This file reached its Google Drive download limit. Try again later."
        DriveError.NOT_AUTHORIZED_TO_FILE -> "Google Drive permission was denied. Reconnect Google Drive and try again."
        DriveError.NOT_FOUND -> "That file or folder could not be found in Google Drive."
        DriveError.RATE_LIMITED -> "Google Drive is busy right now. Please wait a moment and try again."
        DriveError.SERVER_ERROR -> "Google Drive is temporarily unavailable. Please try again shortly."
        DriveError.NETWORK -> "No internet connection. Check your network and try again."
        DriveError.UNKNOWN -> "Couldn't complete the Google Drive request. Please try again."
    }
}
