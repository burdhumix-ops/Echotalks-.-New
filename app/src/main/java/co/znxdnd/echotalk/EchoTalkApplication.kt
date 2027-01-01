package co.znxdnd.echotalk

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import co.znxdnd.echotalk.core.cache.EchoMemoryGuard
import co.znxdnd.echotalk.core.network.ConnectivityWatcher
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.PerformanceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * EchoTalkApplication:
 * Configures global bounded Coil image caching (memory + disk) and RGB_565 decoding
 * so mid-tier and budget Android devices scroll rich avatars, banners, and stickers
 * without OutOfMemoryErrors or frame drops.
 */
class EchoTalkApplication : Application(), ImageLoaderFactory {

    companion object {
        private var resumedActivityRef: java.lang.ref.WeakReference<android.app.Activity>? = null
        val currentActivity: android.app.Activity? get() = resumedActivityRef?.get()
    }

    private lateinit var memoryGuard: EchoMemoryGuard

    override fun onCreate() {
        super.onCreate()
        co.znxdnd.echotalk.utils.ResilienceGuardian.installCrashShield(this)
        PerformanceManager.getInstance(this)
        memoryGuard = EchoMemoryGuard(this) {
            MusicPlaybackManager.getInstanceOrNull()?.releaseHeavyResources()
        }
        registerComponentCallbacks(memoryGuard)
        ConnectivityWatcher.getInstance(this).start()

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: android.app.Activity) {
                resumedActivityRef = java.lang.ref.WeakReference(activity)
                co.znxdnd.echotalk.data.stories.StoryUploader.onActivityResumed()
            }
            override fun onActivityPaused(activity: android.app.Activity) {
                if (resumedActivityRef?.get() === activity) {
                    resumedActivityRef = null
                }
            }
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
            override fun onActivityStarted(activity: android.app.Activity) {}
            override fun onActivityStopped(activity: android.app.Activity) {}
            override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
            override fun onActivityDestroyed(activity: android.app.Activity) {
                if (resumedActivityRef?.get() === activity) {
                    resumedActivityRef = null
                }
            }
        })

        co.znxdnd.echotalk.data.stories.StoryUploader.init(this)
        CoroutineScope(SupervisorJob() + AppDispatchers.io).launch {
            runCatching { co.znxdnd.echotalk.data.verification.SelfieFiles.cleanupExpiredFiles(this@EchoTalkApplication) }
        }
    }

    override fun newImageLoader(): ImageLoader {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true
        val memoryFraction = if (isLowRam) 0.12 else 0.20
        val diskCacheBytes = if (isLowRam) 50L * 1024L * 1024L else 100L * 1024L * 1024L

        return ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(memoryFraction)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("echotalk_image_cache"))
                    .maxSizeBytes(diskCacheBytes)
                    .build()
            }
            .okHttpClient { co.znxdnd.echotalk.network.NetHttp.client }
            .allowRgb565(true)
            .crossfade(true)
            .build()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::memoryGuard.isInitialized) {
            memoryGuard.onTrimMemory(level)
        }
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            runCatching {
                coil.Coil.imageLoader(this).memoryCache?.clear()
                PerformanceManager.getInstance(this).refreshMetrics()
            }
        }
    }

    override fun onTerminate() {
        runCatching { ConnectivityWatcher.getInstance(this).stop() }
        if (::memoryGuard.isInitialized) {
            runCatching { unregisterComponentCallbacks(memoryGuard) }
        }
        super.onTerminate()
    }
}
