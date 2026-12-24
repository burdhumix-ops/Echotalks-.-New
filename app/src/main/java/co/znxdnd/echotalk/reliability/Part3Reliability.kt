package co.znxdnd.echotalk.reliability

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import co.znxdnd.echotalk.ui.design.EPrimaryButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

suspend fun <T> withRetry(
    times: Int = 3,
    initialDelayMs: Long = 500L,
    block: suspend () -> T
): T {
    val attempts = times.coerceAtLeast(1)
    var waitMs = initialDelayMs.coerceAtLeast(0L)
    repeat(attempts - 1) {
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (waitMs > 0L) delay(waitMs)
            waitMs *= 2
        }
    }
    return block()
}

object RealtimeHub {
    private val lock = Mutex()
    private val users = mutableMapOf<String, Int>()
    private val jobs = mutableMapOf<String, Job>()

    suspend fun acquire(topic: String, start: suspend (String) -> Job) = lock.withLock {
        val count = users[topic] ?: 0
        if (count == 0) jobs[topic] = start(topic)
        users[topic] = count + 1
    }

    suspend fun release(topic: String) = lock.withLock {
        val count = (users[topic] ?: 1) - 1
        if (count <= 0) {
            users.remove(topic)
            jobs.remove(topic)?.cancel()
        } else {
            users[topic] = count
        }
    }

    suspend fun activeTopicsCount(): Int = lock.withLock { jobs.size }

    suspend fun resetForTests() = lock.withLock {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        users.clear()
    }
}

@OptIn(FlowPreview::class)
fun <T> Flow<T>.throttlePresence(periodMs: Long = 1_000L): Flow<T> =
    this.distinctUntilChanged().sample(periodMs)

sealed interface WriteState {
    data object Idle : WriteState
    data object Saving : WriteState
    data object Saved : WriteState
    data class Failed(val message: String) : WriteState
}

@Composable
fun SaveButton(state: WriteState, onSave: () -> Unit) {
    Column {
        EPrimaryButton(
            text = when (state) {
                WriteState.Saving -> "Saving…"
                WriteState.Saved -> "Saved"
                else -> "Save"
            },
            onClick = onSave,
            enabled = state !is WriteState.Saving
        )
        if (state is WriteState.Failed) {
            Text(state.message, color = MaterialTheme.colorScheme.error)
        }
    }
}
