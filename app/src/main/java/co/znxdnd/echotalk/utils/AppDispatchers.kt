package co.znxdnd.echotalk.utils

import androidx.annotation.VisibleForTesting
import kotlin.coroutines.CoroutineContext
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher

@OptIn(InternalCoroutinesApi::class)
internal class SwappableDispatcher(
    private val defaultProvider: () -> CoroutineDispatcher
) : CoroutineDispatcher(), Delay {

    @Volatile
    var overrideDispatcher: CoroutineDispatcher? = null

    private val current: CoroutineDispatcher
        get() = overrideDispatcher ?: defaultProvider()

    private val fallbackDelay: Delay by lazy {
        Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "AppDispatchers-Delay").apply { isDaemon = true }
        }.asCoroutineDispatcher() as Delay
    }

    override fun isDispatchNeeded(context: CoroutineContext): Boolean =
        current.isDispatchNeeded(context)

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        current.dispatch(context, block)
    }

    @InternalCoroutinesApi
    override fun dispatchYield(context: CoroutineContext, block: Runnable) {
        current.dispatchYield(context, block)
    }

    override fun scheduleResumeAfterDelay(
        timeMillis: Long,
        continuation: CancellableContinuation<Unit>
    ) {
        val delayImpl = (current as? Delay) ?: fallbackDelay
        delayImpl.scheduleResumeAfterDelay(timeMillis, continuation)
    }

    override fun invokeOnTimeout(
        timeMillis: Long,
        block: Runnable,
        context: CoroutineContext
    ): DisposableHandle {
        val delayImpl = (current as? Delay) ?: fallbackDelay
        return delayImpl.invokeOnTimeout(timeMillis, block, context)
    }
}

/**
 * Central dispatcher registry allowing Robolectric unit tests to swap IO/Default/Main
 * onto a single TestDispatcher deterministically without altering release behavior.
 */
object AppDispatchers {
    private val ioDelegate = SwappableDispatcher { Dispatchers.IO }
    private val defaultDelegate = SwappableDispatcher { Dispatchers.Default }
    private val mainDelegate = SwappableDispatcher { Dispatchers.Main }

    val io: CoroutineDispatcher get() = ioDelegate
    val default: CoroutineDispatcher get() = defaultDelegate
    val main: CoroutineDispatcher get() = mainDelegate

    @VisibleForTesting
    fun setForTesting(
        dispatcher: CoroutineDispatcher,
        mainDispatcher: CoroutineDispatcher? = null
    ) {
        ioDelegate.overrideDispatcher = dispatcher
        defaultDelegate.overrideDispatcher = dispatcher
        mainDelegate.overrideDispatcher = mainDispatcher
    }

    @VisibleForTesting
    fun resetForTesting() {
        ioDelegate.overrideDispatcher = null
        defaultDelegate.overrideDispatcher = null
        mainDelegate.overrideDispatcher = null
    }
}
