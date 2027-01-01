package co.znxdnd.echotalk

import android.os.Looper
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import co.znxdnd.echotalk.auth.FirebaseAuthManager
import co.znxdnd.echotalk.companion.interaction.ElasticInteractionController
import co.znxdnd.echotalk.companion.interaction.InteractionPriorityManager
import co.znxdnd.echotalk.companion.interaction.InteractiveElementRegistry
import co.znxdnd.echotalk.companion.physics.ObjectRegistry
import co.znxdnd.echotalk.companion.physics.SurfaceRegistry
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.components.MotionTestHooks
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.utils.AppDispatchers
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.robolectric.Shadows

/**
 * Shared deterministic setup/teardown utilities for Robolectric + Compose UI tests.
 * Swaps AppDispatchers IO/Default onto a controllable TestDispatcher while keeping
 * Dispatchers.Main on Android's real Main Looper (preventing Lifecycle/Coil off-main crashes),
 * pausing infinite Compose animation loops, and repairing static Compose
 * AndroidUiDispatcher / GlobalSnapshotManager state across Robolectric test sandboxes.
 */
object RobolectricTestCleanup {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun createTestDispatcher(): TestDispatcher = UnconfinedTestDispatcher()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun setUpDeterministicTest(
        dispatcher: TestDispatcher,
        pauseMotion: Boolean = true,
        reduceMotion: Boolean = true
    ) {
        AppDispatchers.setForTesting(dispatcher)
        if (pauseMotion) {
            MotionTestHooks.pause()
        } else {
            MotionTestHooks.reset()
        }
        EchoAnimations.reduceMotionGlobal = reduceMotion
        EchoAnimations.liteModeGlobal = false
        EchoAnimations.animationLevelGlobal = if (reduceMotion) {
            co.znxdnd.echotalk.data.personalization.AnimationLevel.OFF
        } else {
            co.znxdnd.echotalk.data.personalization.AnimationLevel.NORMAL
        }
        ThemeManager.setTheme(AppTheme.IOS_GLASS)
        resetAllSingletons()
        repairComposeSnapshotPipeline()
        runCatching { Shadows.shadowOf(Looper.getMainLooper()).idle() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun tearDownDeterministicTest(dispatcher: TestDispatcher) {
        try {
            runCatching { dispatcher.scheduler.advanceUntilIdle() }
            runCatching { Shadows.shadowOf(Looper.getMainLooper()).idle() }
            resetAllSingletons()
        } finally {
            MotionTestHooks.reset()
            EchoAnimations.reduceMotionGlobal = false
            EchoAnimations.liteModeGlobal = false
            EchoAnimations.animationLevelGlobal = co.znxdnd.echotalk.data.personalization.AnimationLevel.NORMAL
            repairComposeSnapshotPipeline()
            runCatching { Shadows.shadowOf(Looper.getMainLooper()).idle() }
            AppDispatchers.resetForTesting()
        }
    }

    /**
     * In Robolectric (forkEvery = 0), resetting the Looper MessageQueue between tests can drop
     * AndroidUiDispatcher's queued dispatchCallback while leaving scheduledTrampolineDispatch=true
     * and GlobalSnapshotManager.sent=true. That stalls Snapshot.sendApplyNotifications() forever
     * and causes ComposeIdlingResource.isIdleNow() to spin for 60s (AppNotIdleException).
     */
    fun repairComposeSnapshotPipeline() {
        runCatching {
            val dispatcherCls = Class.forName("androidx.compose.ui.platform.AndroidUiDispatcher")
            val delegateField = dispatcherCls.getDeclaredField("Main\$delegate").apply { isAccessible = true }
            val lazyDelegate = delegateField.get(null) as? Lazy<*>
            if (lazyDelegate != null && lazyDelegate.isInitialized()) {
                val mainCtx = lazyDelegate.value as? CoroutineContext
                val uiDispatcher = mainCtx?.get(kotlin.coroutines.ContinuationInterceptor)
                if (uiDispatcher != null && dispatcherCls.isInstance(uiDispatcher)) {
                    val trampolineMethod = dispatcherCls.getDeclaredMethod(
                        "access\$performTrampolineDispatch",
                        dispatcherCls
                    ).apply { isAccessible = true }
                    trampolineMethod.invoke(null, uiDispatcher)

                    val lockField = dispatcherCls.getDeclaredField("lock").apply { isAccessible = true }
                    val lock = lockField.get(uiDispatcher)
                    val schedField = dispatcherCls.getDeclaredField("scheduledTrampolineDispatch").apply { isAccessible = true }
                    val schedFrameField = dispatcherCls.getDeclaredField("scheduledFrameDispatch").apply { isAccessible = true }
                    if (lock != null) {
                        synchronized(lock) {
                            schedField.setBoolean(uiDispatcher, false)
                            schedFrameField.setBoolean(uiDispatcher, false)
                        }
                    }
                }
            }
        }
        runCatching {
            val gsmCls = Class.forName("androidx.compose.ui.platform.GlobalSnapshotManager")
            val sentField = gsmCls.getDeclaredField("sent").apply { isAccessible = true }
            (sentField.get(null) as? AtomicBoolean)?.set(false)
        }
        runCatching { Snapshot.sendApplyNotifications() }
    }

    fun resetAllSingletons() {
        SurfaceRegistry.instance.clear()
        InteractiveElementRegistry.instance.clear()
        ElasticInteractionController.instance.clear()
        InteractionPriorityManager.instance.clear()
        ObjectRegistry.instance.clear()
        co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder.resetForTesting()
        co.znxdnd.echotalk.ui.components.part6.CustomizationStore.resetForTesting()
        co.znxdnd.echotalk.data.personalization.PersonalizationManager.resetForTesting()
        co.znxdnd.echotalk.data.stickers.TelegramStickerManager.resetForTesting()
        co.znxdnd.echotalk.utils.PerformanceManager.resetForTesting()
        co.znxdnd.echotalk.data.experience.ExperiencePart4Store.resetForTests()
        co.znxdnd.echotalk.premium.PremiumRepository.resetForTesting()
        co.znxdnd.echotalk.media.MusicPlaybackManager.getInstanceOrNull()?.resetForTests()
        co.znxdnd.echotalk.media.MusicPlaybackNotificationController.resetForTests()
        resetCoilSingleton()
        FirebaseAuthManager.resetForTesting()
        co.znxdnd.echotalk.auth.OnboardingManager.resetForTesting()
        co.znxdnd.echotalk.auth.AuthManager.resetForTesting()
        SupabaseAuthService.resetForTesting()
        EchoTalkRepository.getInstance().resetForTesting()
        SupabaseClientProvider.resetForTesting()
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    private fun resetCoilSingleton() {
        runCatching {
            val coilCls = Class.forName("coil.Coil")
            val field = coilCls.getDeclaredField("imageLoader").apply { isAccessible = true }
            val existingLoader = field.get(null) as? coil.ImageLoader
            if (existingLoader != null) {
                existingLoader.shutdown()
                val lazyDiskCache = runCatching {
                    existingLoader.javaClass.getMethod("getDiskCacheLazy").invoke(existingLoader) as? Lazy<*>
                }.getOrNull()
                if (lazyDiskCache == null || lazyDiskCache.isInitialized()) {
                    val dc = existingLoader.diskCache
                    if (dc != null) {
                        val diskDir = dc.directory.toFile()
                        runCatching {
                            val cacheField = dc.javaClass.getDeclaredField("cache").apply { isAccessible = true }
                            val diskLru = cacheField.get(dc)
                            (diskLru as? java.io.Flushable)?.flush()
                            (diskLru as? java.io.Closeable)?.close()
                        }
                        diskDir.deleteRecursively()
                    }
                }
            }
            coil.Coil.reset()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun settleComposeAndCoroutines(
        composeRule: ComposeContentTestRule,
        dispatcher: TestDispatcher
    ) {
        repeat(3) {
            dispatcher.scheduler.advanceUntilIdle()
            repairComposeSnapshotPipeline()
            composeRule.waitForIdle()
        }
        dispatcher.scheduler.advanceUntilIdle()
        repairComposeSnapshotPipeline()
        composeRule.waitForIdle()
    }
}
