package co.znxdnd.echotalk.auth

/**
 * Pure authentication validation, identifier parsing, password strength evaluation,
 * and client cooldown logic for EchoTalks.
 */
object AuthConstants {
    const val GENERIC_INVALID_CREDENTIALS = "Wrong username/email or password"
    const val WRONG_EMAIL_OR_PASSWORD = "Wrong email or password"
    const val FORGOT_PASSWORD_GENERIC_MESSAGE = "If an account exists, we sent an email"
    const val OFFLINE_ERROR_MESSAGE = "You're offline. Check your connection and try again."
    const val PROVIDERS_UNREACHABLE_MESSAGE = "Couldn't reach sign-in servers. Check your connection and try again."
    const val CHECK_EMAIL_VERIFICATION_MESSAGE = "Check your email and verify your address to continue."
    const val ACCOUNT_UNAVAILABLE_MESSAGE = "This account is unavailable. Contact support."
    const val EMAIL_DELIVERY_ERROR_MESSAGE = "We couldn't send the email. Try again in a few minutes."
    const val GOOGLE_NOT_CONFIGURED_MESSAGE = "Google sign-in isn't set up in this build"
    const val PROVIDER_TIMEOUT_MS = 10_000L
    const val MIN_SIGNUP_PASSWORD_LENGTH = 8
    const val MAX_FAILED_SIGNIN_ATTEMPTS = 5
    const val CLIENT_COOLDOWN_MS = 30_000L
    const val EMAIL_RETRY_COOLDOWN_SECONDS = 60
    const val USERNAME_DEBOUNCE_MS = 400L
}

class RateLimitAuthException(
    val retryAfterSeconds: Long,
    message: String = "Too many sign-in attempts. Try again in ${retryAfterSeconds}s."
) : Exception(message)

sealed class ParsedIdentifier {
    data object Empty : ParsedIdentifier()
    data class Username(val normalized: String) : ParsedIdentifier()
    data class Email(val normalized: String) : ParsedIdentifier()
}

object AuthIdentifierParser {

    private val EMAIL_PATTERN = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    )

    /**
     * Exact rule:
     * A leading @ or no "@" in the text means username; otherwise email.
     * Strip a leading @, and trim and lowercase usernames.
     */
    fun parse(rawInput: String): ParsedIdentifier {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParsedIdentifier.Empty
        return if (trimmed.startsWith("@") || !trimmed.contains("@")) {
            val cleanUsername = trimmed.removePrefix("@").trim().lowercase()
            if (cleanUsername.isEmpty()) ParsedIdentifier.Empty
            else ParsedIdentifier.Username(cleanUsername)
        } else {
            ParsedIdentifier.Email(trimmed.lowercase())
        }
    }

    fun isValidEmailFormat(email: String): Boolean {
        val clean = email.trim()
        return clean.isNotEmpty() && EMAIL_PATTERN.matches(clean)
    }
}

object UsernameValidator {
    private val USERNAME_REGEX = Regex("^[a-z0-9._]{3,20}$")
    const val RESERVED_OWNER_HANDLE = "zavier"
    const val RESERVED_OWNER_ERROR = "Username @zavier is reserved for the official app owner"

    fun normalize(input: String): String {
        return input.trim().removePrefix("@").trim().lowercase()
    }

    fun isReserved(username: String): Boolean {
        return normalize(username) == RESERVED_OWNER_HANDLE
    }

    fun isAllowedForCurrentUser(username: String, isCurrentOfficialOwner: Boolean): Boolean {
        if (!isValid(username)) return false
        if (isReserved(username)) return isCurrentOfficialOwner
        return true
    }

    fun isValid(username: String): Boolean {
        return USERNAME_REGEX.matches(normalize(username))
    }

    fun validationErrorOrNull(rawInput: String, allowReservedOwner: Boolean = false): String? {
        val clean = normalize(rawInput)
        if (clean.isEmpty()) return "Choose a username (3-20 characters)"
        if (clean.length < 3) return "Username must be at least 3 characters"
        if (clean.length > 20) return "Username must be 20 characters or fewer"
        if (!USERNAME_REGEX.matches(clean)) {
            return "Use only letters, numbers, dots, and underscores"
        }
        if (!allowReservedOwner && isReserved(clean)) {
            return RESERVED_OWNER_ERROR
        }
        return null
    }

    /**
     * Generates clean candidate alternatives within 3-20 characters using [a-z0-9._].
     */
    fun suggestAlternatives(rawUsername: String, saltSeed: Int = 10): List<String> {
        val sanitized = normalize(rawUsername).replace(Regex("[^a-z0-9._]"), "")
        val base = sanitized.ifBlank { "echo" }
        val candidates = linkedSetOf<String>()
        val suffixes = listOf(
            "_${(saltSeed % 89) + 10}",
            ".${((saltSeed + 37) % 89) + 10}",
            "_echo",
            ".talks",
            "_${((saltSeed + 101) % 899) + 100}"
        )
        for (suffix in suffixes) {
            val maxBaseLen = (20 - suffix.length).coerceAtLeast(1)
            val truncatedBase = base.take(maxBaseLen).trimEnd('.', '_').ifBlank { "echo" }
            val candidate = (truncatedBase + suffix).take(20)
            if (isValid(candidate) && candidate != base && !isReserved(candidate)) {
                candidates.add(candidate)
            }
        }
        return candidates.toList()
    }
}

data class PasswordStrengthResult(
    val segments: Int, // 0..4
    val label: String,
    val hint: String,
    val meetsMinimum: Boolean
)

/**
 * Single shared password policy for Sign-In focus checks, Sign-Up, Change Password,
 * and Google Account Set Password.
 */
object PasswordPolicyValidator {
    const val MIN_LENGTH = AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH

    fun validate(password: String, fieldLabel: String = "Password"): String? {
        if (password.isEmpty()) return "Enter your ${fieldLabel.lowercase()}."
        if (password.length < MIN_LENGTH) {
            return "$fieldLabel must be at least $MIN_LENGTH characters."
        }
        return null
    }

    fun isValid(password: String): Boolean = password.length >= MIN_LENGTH
}

object EmailDeliveryErrorClassifier {
    fun isEmailDeliveryFailure(rawMessage: String?, statusCode: Int? = null): Boolean {
        val raw = rawMessage.orEmpty()
        if (raw == AuthConstants.EMAIL_DELIVERY_ERROR_MESSAGE) return true
        val matchesText =
            raw.contains("error sending", ignoreCase = true) ||
                raw.contains("confirmation email", ignoreCase = true) ||
                raw.contains("recovery email", ignoreCase = true) ||
                raw.contains("sending email", ignoreCase = true) ||
                raw.contains("smtp", ignoreCase = true) ||
                raw.contains("mail server", ignoreCase = true) ||
                raw.contains("mailbox", ignoreCase = true) ||
                raw.contains("535 ") ||
                raw.contains("email provider", ignoreCase = true) ||
                raw.contains("unable to send reset", ignoreCase = true) ||
                raw.contains("couldn't send the email", ignoreCase = true)
        if (matchesText) return true
        return statusCode != null && statusCode >= 500
    }
}

object PasswordStrengthEvaluator {

    fun evaluate(password: String): PasswordStrengthResult {
        if (password.isEmpty()) {
            return PasswordStrengthResult(
                segments = 0,
                label = "",
                hint = "Use at least $MIN_LENGTH_DISPLAY characters",
                meetsMinimum = false
            )
        }

        val lengthOk = password.length >= AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH
        val hasLower = password.any { it.isLowerCase() }
        val hasUpper = password.any { it.isUpperCase() }
        val hasDigit = password.any { it.isDigit() }
        val hasSymbol = password.any { !it.isLetterOrDigit() }

        val varietyCount = listOf(hasLower, hasUpper, hasDigit, hasSymbol).count { it }
        val rawScore = buildScore(password.length, varietyCount)

        if (!lengthOk) {
            return PasswordStrengthResult(
                segments = 1,
                label = "Too short",
                hint = "Use at least 8 characters (${AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH - password.length} more)",
                meetsMinimum = false
            )
        }

        return when (rawScore) {
            1 -> PasswordStrengthResult(
                segments = 1,
                label = "Weak",
                hint = "Add numbers, capitals, or a symbol to strengthen it",
                meetsMinimum = true
            )
            2 -> PasswordStrengthResult(
                segments = 2,
                label = "Fair",
                hint = "Try adding a symbol or mixing upper and lowercase",
                meetsMinimum = true
            )
            3 -> PasswordStrengthResult(
                segments = 3,
                label = "Good",
                hint = "Nice! Longer or with a symbol makes it even stronger",
                meetsMinimum = true
            )
            else -> PasswordStrengthResult(
                segments = 4,
                label = "Strong",
                hint = "Strong password",
                meetsMinimum = true
            )
        }
    }

    private const val MIN_LENGTH_DISPLAY = AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH

    private fun buildScore(length: Int, varietyCount: Int): Int {
        var score = 1
        if (length >= 10 || varietyCount >= 2) score++
        if ((length >= 10 && varietyCount >= 3) || (length >= 8 && varietyCount == 4)) score++
        if (length >= 12 && varietyCount >= 3 || (length >= 10 && varietyCount == 4)) score++
        return score.coerceIn(1, 4)
    }
}

object AuthCooldownCalculator {
    fun remainingSeconds(cooldownUntilMs: Long, nowMs: Long): Int {
        if (cooldownUntilMs <= nowMs) return 0
        val diff = cooldownUntilMs - nowMs
        return ((diff + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    fun nextCooldownDeadline(
        consecutiveFailures: Int,
        nowMs: Long,
        explicitRetryAfterSeconds: Long? = null
    ): Long {
        if (explicitRetryAfterSeconds != null && explicitRetryAfterSeconds > 0L) {
            return nowMs + explicitRetryAfterSeconds * 1000L
        }
        return if (consecutiveFailures >= AuthConstants.MAX_FAILED_SIGNIN_ATTEMPTS) {
            nowMs + AuthConstants.CLIENT_COOLDOWN_MS
        } else {
            0L
        }
    }
}

object PasswordRuleErrorMapper {
    private val MIN_LEN_REGEX = Regex("""(?:at\s+least|minimum(?:\s+of)?)\s+(\d+)\s+character""", RegexOption.IGNORE_CASE)

    fun mapServerWeakPasswordError(
        rawMessage: String,
        fallbackMinLength: Int = AuthConstants.MIN_SIGNUP_PASSWORD_LENGTH
    ): String {
        val raw = rawMessage.trim()
        val parsedMinLen = MIN_LEN_REGEX.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val missingKinds = buildList {
            if (raw.contains("abcdefghijklmnopqrstuvwxyz", ignoreCase = true) ||
                raw.contains("lowercase", ignoreCase = true)
            ) add("a lowercase letter")
            if (raw.contains("ABCDEFGHIJKLMNOPQRSTUVWXYZ", ignoreCase = false) ||
                raw.contains("uppercase", ignoreCase = true)
            ) add("an uppercase letter")
            if (raw.contains("0123456789") ||
                raw.contains("digit", ignoreCase = true) ||
                raw.contains("number", ignoreCase = true)
            ) add("a number")
            if (raw.contains("!@#$") ||
                raw.contains("special", ignoreCase = true) ||
                raw.contains("symbol", ignoreCase = true) ||
                raw.contains("punctuation", ignoreCase = true)
            ) add("a symbol")
        }

        if (missingKinds.isNotEmpty()) {
            val reqs = buildList {
                if (parsedMinLen != null && parsedMinLen > 0) {
                    add("at least $parsedMinLen characters")
                }
                addAll(missingKinds)
            }
            return "Password must include ${reqs.joinToString(", ")}."
        }
        if (parsedMinLen != null && parsedMinLen > 0) {
            return "Password must be at least $parsedMinLen characters."
        }
        if (raw.isNotBlank() &&
            !raw.contains("weak_password", ignoreCase = true) &&
            !raw.contains("{") &&
            raw.length <= 160
        ) {
            return raw.substringBefore("\nURL:").substringBefore("\nHeaders:").trim()
        }
        return "Password must be at least $fallbackMinLength characters."
    }
}
