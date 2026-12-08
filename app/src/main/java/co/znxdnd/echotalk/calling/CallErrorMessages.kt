package co.znxdnd.echotalk.calling

/**
 * Turns errors from starting a call into short, plain messages.
 * The server messages come from create_call_invitation (server migration 0018).
 */
object CallErrorMessages {

    const val GENERIC = "Couldn't start the call. Please try again."

    fun friendly(raw: String?): String {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return GENERIC
        val lower = text.lowercase()
        return when {
            lower.contains("accepts your message request") ->
                "You can call after they reply to your message request."
            lower.contains("calling is blocked") ->
                "You can't call this person."
            lower.contains("authentication required") ->
                "Sign in to place calls."
            lower.contains("already have an active call") ->
                "Finish your current call first."
            lower.contains("valid callee") ->
                "Choose someone to call."
            lower.contains("you cannot call yourself") ->
                "You can't call yourself."
            lower.contains("call_type") ->
                "This call type isn't supported."
            lower.contains("unable to resolve") || lower.contains("timeout") || lower.contains("network") ->
                "No connection. Check your internet and try again."
            else -> GENERIC
        }
    }
}
