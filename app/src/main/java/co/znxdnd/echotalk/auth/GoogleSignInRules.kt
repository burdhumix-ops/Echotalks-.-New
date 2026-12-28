package co.znxdnd.echotalk.auth

import android.content.Context
import androidx.core.content.edit

/**
 * Pure rules and redacted log codes for passwordless Google Sign-In.
 * Never logs email addresses, user ids, tokens, messages, or file paths.
 */
object GoogleSignInRules {
    const val GOOGLE_LINK_FAILED_MESSAGE =
        "We couldn't link your Google account yet. Try again in a moment."

    fun isEmailAlreadyLinkedToPasswordError(raw: String): Boolean {
        if (raw.isBlank()) return false
        val lower = raw.lowercase()
        return lower.contains("already registered") ||
            lower.contains("already exists") ||
            lower.contains("identity_already_exists") ||
            lower.contains("manual_linking") ||
            lower.contains("email_exists") ||
            (lower.contains("link") && lower.contains("google")) ||
            lower.contains("different credential") ||
            lower.contains("account-exists-with-different-credential")
    }

    fun isGoogleOnlyIdentifier(
        identifier: String,
        knownGoogleOnlyEmails: Set<String>
    ): Boolean {
        val parsed = AuthIdentifierParser.parse(identifier)
        if (parsed !is ParsedIdentifier.Email) return false
        val normalized = parsed.normalized.trim().lowercase()
        return normalized.isNotEmpty() && knownGoogleOnlyEmails.any {
            it.trim().lowercase() == normalized
        }
    }

    fun mapGoogleSignInFailureMessage(raw: String?): String {
        val text = raw.orEmpty()
        return if (isEmailAlreadyLinkedToPasswordError(text)) {
            GOOGLE_LINK_FAILED_MESSAGE
        } else if (text.isNotBlank()) {
            text
        } else {
            "Google sign-in with your EchoTalks account failed. Please try again."
        }
    }
}

/**
 * Fixed, PII-free log codes for authentication events.
 */
object AuthLogCodes {
    const val FIREBASE_UNAVAILABLE = "auth_firebase_unavailable"
    const val CREDENTIAL_MANAGER_UNAVAILABLE = "auth_credential_manager_unavailable"
    const val GOOGLE_CONFIG_ERROR = "auth_google_config_error"
    const val GOOGLE_RETRY_ID_OPTION = "auth_google_retry_id_option"
    const val GOOGLE_CANCELLED = "auth_google_cancelled"
    const val GOOGLE_CANCEL_ERROR = "auth_google_cancel_error"
    const val GOOGLE_NO_CREDENTIAL = "auth_google_no_credential"
    const val GOOGLE_SIGNIN_FAILED = "auth_google_signin_failed"
    const val GOOGLE_INIT_ERROR = "auth_google_init_error"
    const val GOOGLE_TOKEN_PARSE_FAILED = "auth_google_token_parse_failed"
    const val GOOGLE_SUPABASE_FAILED = "auth_google_supabase_failed"
    const val GOOGLE_FIREBASE_WARNING = "auth_google_firebase_warning"
    const val GOOGLE_UNEXPECTED_CREDENTIAL = "auth_google_unexpected_credential"
    const val GOOGLE_POSTPROCESS_FAILED = "auth_google_postprocess_failed"
    const val SIGNIN_FAILED = "auth_signin_failed"
    const val SIGNUP_DISPLAY_NAME_WARNING = "auth_signup_display_name_warning"
    const val SIGNUP_FAILED = "auth_signup_failed"
    const val SIGNOUT_WARNING = "auth_signout_warning"
    const val SESSION_RESTORE_WARNING = "auth_session_restore_warning"
    const val SESSION_REFRESH_SKIPPED = "auth_session_refresh_skipped"
    const val GOOGLE_EXCHANGE_FAILED = "auth_google_exchange_failed"
    const val FIREBASE_PROVIDER_FAILED = "auth_firebase_provider_failed"
    const val SUPABASE_PROVIDER_FAILED = "auth_supabase_provider_failed"
    const val FIREBASE_SIGNUP_FALLBACK = "auth_firebase_signup_fallback"
    const val SYNC_ACCOUNT_FAILED = "auth_sync_account_failed"
    const val DEGRADED_RECONNECT_QUEUED = "auth_degraded_reconnect_queued"
    const val DEGRADED_RECONNECT_SUCCEEDED = "auth_degraded_reconnect_succeeded"
    const val QUIET_FIREBASE_SYNC_FAILED = "auth_quiet_firebase_sync_failed"
    const val PASSWORD_RESET_FAILED = "auth_password_reset_failed"
    const val PASSWORD_UPDATE_WARNING = "auth_password_update_warning"
    const val ACCOUNT_DELETE_WARNING = "auth_account_delete_warning"
}

/**
 * Stores device-local SHA-256 hashes of emails that previously signed in with Google only.
 * Hashing ensures raw email addresses are never written to preferences or memory sets beyond lookup.
 */
object GoogleOnlyAccountStore {
    private const val PREFS_NAME = "echotalk_google_only_accounts"
    private const val KEY_HASHES = "google_only_email_hashes"

    private fun hashEmail(email: String): String {
        val normalized = email.trim().lowercase()
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun recordGoogleEmail(context: Context, email: String?) {
        val normalized = email?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty() || !AuthIdentifierParser.isValidEmailFormat(normalized)) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_HASHES, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(hashEmail(normalized))
        prefs.edit { putStringSet(KEY_HASHES, current) }
    }

    fun isKnownGoogleOnly(context: Context, identifier: String): Boolean {
        val parsed = AuthIdentifierParser.parse(identifier)
        if (parsed !is ParsedIdentifier.Email) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_HASHES, emptySet()) ?: return false
        return hashEmail(parsed.normalized) in current
    }

    fun clearForTesting(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { clear() }
    }
}

/**
 * Stores only the last signed-in non-sensitive email address so the Sign-In screen
 * can pre-fill it when no active session exists. Cleared on account deletion and tests.
 */
object LastSignedInEmailStore {
    private const val PREFS_NAME = "echotalk_auth_last_email_prefs"
    private const val KEY_LAST_EMAIL = "last_signed_in_email"

    fun save(context: Context, email: String?) {
        val clean = email?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty() || !AuthIdentifierParser.isValidEmailFormat(clean)) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_LAST_EMAIL, clean) }
    }

    fun get(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_EMAIL, "")?.trim()?.lowercase().orEmpty()
    }

    fun clear(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { clear() }
    }
}
