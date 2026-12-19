package co.znxdnd.echotalk.data.identity

/** Mirrors the server rule in migration 0019. The server still decides; this only drives the screen. */
object IdentityChangeRules {
    const val MAX_CHANGES = 1

    /** The field can be edited when it has never been set, or when the one allowed change is still unused. */
    fun canEdit(hasBeenSet: Boolean, changesUsed: Int): Boolean =
        !hasBeenSet || changesUsed < MAX_CHANGES

    fun helperText(hasBeenSet: Boolean, changesUsed: Int): String = when {
        !hasBeenSet -> "You can set this once. After that you can change it one time from Settings."
        changesUsed < MAX_CHANGES -> "You can change this one more time. After that it is locked."
        else -> "This is locked. Contact support if you need a change."
    }

    /** Maps the server's error text to a plain message. */
    fun errorMessage(serverError: String?): String? = when {
        serverError == null -> null
        serverError.contains("AGE_CHANGE_LIMIT_REACHED") -> "You have already used your one change to age."
        serverError.contains("COUNTRY_CHANGE_LIMIT_REACHED") -> "You have already used your one change to country."
        serverError.contains("Age must be between 18 and 120") -> "Age must be between 18 and 120."
        serverError.contains("Country code must be two letters") -> "Please choose a country from the list."
        else -> null
    }
}
