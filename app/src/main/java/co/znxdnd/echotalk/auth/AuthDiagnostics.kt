package co.znxdnd.echotalk.auth

import android.util.Log

/**
 * PII-safe structured diagnostics helper shared by AuthManager, EmailLinkAuthManager,
 * PhoneAuthManager, LinkedAccountsManager, and FirebaseProviderSync.
 *
 * Never logs raw emails, phone numbers, OTP codes, action links, verification IDs, or tokens.
 */
object AuthDiagnostics {
    private const val TAG = "EchoAuthDiag"

    fun maskEmail(email: String?): String {
        val clean = email?.trim().orEmpty()
        val atIdx = clean.indexOf('@')
        if (atIdx <= 0 || atIdx == clean.lastIndex) return "hidden"
        val domain = clean.substring(atIdx + 1)
        return "${clean.first()}***@$domain"
    }

    fun maskPhone(phone: String?): String = PhoneAuthManager.maskPhoneNumber(phone.orEmpty())

    fun logEvent(provider: String, event: String, code: String? = null) {
        val suffix = if (code.isNullOrBlank()) "" else " code=$code"
        Log.i(TAG, "provider=$provider event=$event$suffix")
    }

    fun logWarning(provider: String, event: String, code: String? = null) {
        val suffix = if (code.isNullOrBlank()) "" else " code=$code"
        Log.w(TAG, "provider=$provider event=$event$suffix")
    }
}
