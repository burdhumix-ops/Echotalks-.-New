package co.znxdnd.echotalk

import co.znxdnd.echotalk.auth.AuthLogCodes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LoginLogRedactionTest {

    private fun resolveSourceFile(relativePath: String): File {
        val direct = File(relativePath)
        if (direct.exists()) return direct
        return File("..", relativePath)
    }

    @Test
    fun authLogCodesContainOnlyFixedSnakeCaseIdentifiers() {
        val codes = listOf(
            AuthLogCodes.FIREBASE_UNAVAILABLE,
            AuthLogCodes.CREDENTIAL_MANAGER_UNAVAILABLE,
            AuthLogCodes.GOOGLE_CONFIG_ERROR,
            AuthLogCodes.GOOGLE_RETRY_ID_OPTION,
            AuthLogCodes.GOOGLE_CANCELLED,
            AuthLogCodes.GOOGLE_CANCEL_ERROR,
            AuthLogCodes.GOOGLE_NO_CREDENTIAL,
            AuthLogCodes.GOOGLE_SIGNIN_FAILED,
            AuthLogCodes.GOOGLE_INIT_ERROR,
            AuthLogCodes.GOOGLE_TOKEN_PARSE_FAILED,
            AuthLogCodes.GOOGLE_SUPABASE_FAILED,
            AuthLogCodes.GOOGLE_FIREBASE_WARNING,
            AuthLogCodes.GOOGLE_UNEXPECTED_CREDENTIAL,
            AuthLogCodes.GOOGLE_POSTPROCESS_FAILED,
            AuthLogCodes.SIGNIN_FAILED,
            AuthLogCodes.SIGNUP_DISPLAY_NAME_WARNING,
            AuthLogCodes.SIGNUP_FAILED,
            AuthLogCodes.SIGNOUT_WARNING,
            AuthLogCodes.SESSION_RESTORE_WARNING,
            AuthLogCodes.SESSION_REFRESH_SKIPPED,
            AuthLogCodes.GOOGLE_EXCHANGE_FAILED
        )
        codes.forEach { code ->
            assertTrue("Expected snake_case code: $code", Regex("^[a-z0-9_]+$").matches(code))
            assertFalse(code.contains("@"))
            assertFalse(code.contains("/"))
            assertFalse(code.contains("token_value"))
        }
    }

    @Test
    fun authFilesDoNotLogRawExceptionMessagesOrPii() {
        val firebaseFile = resolveSourceFile("app/src/main/java/co/znxdnd/echotalk/auth/FirebaseAuthManager.kt")
        val supabaseFile = resolveSourceFile("app/src/main/java/co/znxdnd/echotalk/data/remote/SupabaseAuthService.kt")
        val forbidden = listOf(
            "Log.e(TAG, \"Sign-in error: \$msg\")",
            "Log.e(TAG, \"Sign-up error: \$msg\")",
            "Log.w(TAG, \"Supabase Google sign-in failed: \$msg\"",
            "Log.w(TAG, \"Google ID token exchange failed: \${mapped.message}\")",
            "Log.w(TAG, \"Supabase session restore warning: \${e.message}\")",
            "Log.w(TAG, \"Supabase session refresh skipped: \${e.message}\")",
            "Log.w(TAG, \"Supabase signOut warning: \${e.message}\")",
            "Log.w(TAG, \"Firebase sign out warning: \${e.message}\")"
        )
        val combined = firebaseFile.readText() + "\n" + supabaseFile.readText()
        forbidden.forEach { pattern ->
            assertFalse("Found unredacted log pattern: $pattern", combined.contains(pattern))
        }
    }
}
