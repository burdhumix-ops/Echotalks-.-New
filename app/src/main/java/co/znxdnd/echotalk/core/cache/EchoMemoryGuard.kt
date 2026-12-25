package co.znxdnd.echotalk.core.cache

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import coil.Coil
import java.lang.ref.WeakReference
import java.util.Collections

/**
 * Tracks active transient audio resources (such as ambient soundscape players) so backgrounding
 * or UI-hidden trim events release audio hardware without manual screen-by-screen wiring.
 */
object BackgroundAudioReleaser {
    private val listeners = Collections.synchronizedSet(mutableSetOf<WeakReference<() -> Unit>>())
    @Volatile
    var onReleaseAllHook: (() -> Unit)? = null

    fun register(onRelease: () -> Unit): WeakReference<() -> Unit> {
        pruneDead()
        val ref = WeakReference(onRelease)
        listeners.add(ref)
        return ref
    }

    fun unregister(ref: WeakReference<() -> Unit>?) {
        if (ref != null) listeners.remove(ref)
    }

    fun releaseAll() {
        synchronized(listeners) {
            val iterator = listeners.iterator()
            while (iterator.hasNext()) {
                val cb = iterator.next().get()
                if (cb == null) {
                    iterator.remove()
                } else {
                    runCatching { cb.invoke() }
                }
            }
        }
        runCatching { onReleaseAllHook?.invoke() }
    }

    private fun pruneDead() {
        synchronized(listeners) {
            val iterator = listeners.iterator()
            while (iterator.hasNext()) {
                if (iterator.next().get() == null) iterator.remove()
            }
        }
    }
}

/**
 * Responds to Android system memory pressure levels cleanly:
 * - UI hidden -> stop transient ambient soundscape players
 * - Running critical -> halve all registered bounded caches
 * - Complete / low memory -> clear caches, Coil memory cache, and release heavy audio buffers
 */
class EchoMemoryGuard(
    private val context: Context,
    private val onReleaseHeavyMedia: () -> Unit = {}
) : ComponentCallbacks2 {

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                CacheRegistry.clearAll()
                BackgroundAudioReleaser.releaseAll()
                runCatching { Coil.imageLoader(context).memoryCache?.clear() }
                runCatching { onReleaseHeavyMedia() }
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                BackgroundAudioReleaser.releaseAll()
                CacheRegistry.trimAll(0.75f)
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                CacheRegistry.trimAll(0.5f)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) = Unit

    @Suppress("DEPRECATION")
    @Deprecated("Deprecated in Java")
    override fun onLowMemory() {
        onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
    }
}
