package co.znxdnd.echotalk.data.media.compat

/**
 * Pure retry policy for hardware-first + Media3 decoder-fallback playback.
 * Retries at most once on a decoder error, then shows a plain message
 * while keeping the user's draft intact.
 */
data class DecodePlaybackState(
    val attempt: Int = 0,
    val useFallbackDecoder: Boolean = true,
    val isFailed: Boolean = false,
    val errorMessage: String? = null
)

sealed interface DecodeAction {
    data class Retry(val enableDecoderFallback: Boolean) : DecodeAction
    data class Fail(val userMessage: String) : DecodeAction
}

object DecodeFallbackPolicy {
    const val MAX_RETRIES = 1
    const val PLAYBACK_ERROR_MESSAGE =
        "We can't play this file on this phone. Try again, or save it again as MP4."

    fun onDecoderError(state: DecodePlaybackState): Pair<DecodePlaybackState, DecodeAction> {
        return if (state.attempt < MAX_RETRIES) {
            val next = state.copy(
                attempt = state.attempt + 1,
                useFallbackDecoder = true,
                isFailed = false,
                errorMessage = null
            )
            next to DecodeAction.Retry(enableDecoderFallback = true)
        } else {
            val next = state.copy(
                isFailed = true,
                errorMessage = PLAYBACK_ERROR_MESSAGE
            )
            next to DecodeAction.Fail(PLAYBACK_ERROR_MESSAGE)
        }
    }

    fun reset(): DecodePlaybackState = DecodePlaybackState()
}
