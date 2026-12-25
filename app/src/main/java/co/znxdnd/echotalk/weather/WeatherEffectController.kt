package co.znxdnd.echotalk.weather

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class WeatherEffectController(
    private val scope: CoroutineScope,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val onPlay: (WeatherKind) -> Unit,
    private val onStop: () -> Unit
) {
    private val lastByKind = mutableMapOf<WeatherKind, Long>()
    private val playedMessages = LinkedHashSet<String>()
    private var lastAnyStart = Long.MIN_VALUE / 2
    private var queued: WeatherKind? = null
    private var runner: Job? = null

    val isActive: Boolean get() = runner != null
    val pendingKind: WeatherKind? get() = queued

    // Call only for messages that arrived or were sent while the chat is open. Never for history.
    fun onNewMessage(
        messageId: String,
        text: String,
        enabled: Set<WeatherKind>,
        arrivedNow: Boolean
    ) {
        if (!arrivedNow || !playedMessages.add(messageId)) return
        if (playedMessages.size > 300) {
            val iterator = playedMessages.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
        val kind = WeatherTriggers.primaryKind(text) ?: return
        if (kind !in enabled) return
        val now = clock()
        if (runner == null && now - lastAnyStart < GLOBAL_COOLDOWN_MS) return
        if (now - (lastByKind[kind] ?: (Long.MIN_VALUE / 2)) < TYPE_COOLDOWN_MS) return
        queued = kind
        if (runner == null) startQueued()
    }

    private fun startQueued() {
        val kind = queued ?: return
        queued = null
        val now = clock()
        lastAnyStart = now
        lastByKind[kind] = now
        runner = scope.launch {
            onPlay(kind)
            delay(EFFECT_MS)
            onStop()
            delay(FADE_MS)
            runner = null
            if (queued != null) {
                val waitMs = (GLOBAL_COOLDOWN_MS - (clock() - lastAnyStart)).coerceAtLeast(0L)
                if (waitMs > 0L) delay(waitMs)
                startQueued()
            }
        }
    }

    // Call when the chat leaves the screen or the app goes to the background.
    fun cancel() {
        runner?.cancel()
        runner = null
        queued = null
        onStop()
    }

    companion object {
        const val GLOBAL_COOLDOWN_MS = 1_500L
        const val TYPE_COOLDOWN_MS = 8_000L
        const val EFFECT_MS = 7_000L
        const val FADE_MS = 400L
    }
}
