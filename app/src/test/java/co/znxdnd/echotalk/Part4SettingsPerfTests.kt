package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.screens.settings.SettingsSearchIndex
import co.znxdnd.echotalk.utils.PerformanceManager
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Part4SettingsPerfTests {

    private fun resolveSourceFile(relativePath: String): File {
        return File(relativePath).takeIf { it.exists() } ?: File("app/$relativePath")
    }

    @Before
    fun setUp() {
        PerformanceManager.resetForTesting()
    }

    @After
    fun tearDown() {
        EchoAnimations.systemAnimatorDisabledGlobal = false
        EchoAnimations.testHookSetReduceMotion(false)
        PerformanceManager.resetForTesting()
        RobolectricTestCleanup.repairComposeSnapshotPipeline()
        runCatching { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle() }
    }

    @Test
    fun settingsSearchAndAccessibilityRedirectionWorkCleanly() {
        assertTrue(SettingsSearchIndex.search("high contrast").any { it.id == "high_contrast_accessibility" })
        assertTrue(SettingsSearchIndex.search("offline translation").any { it.id == "languages" })
        assertTrue(SettingsSearchIndex.search("music background").any { it.id == "music_background" })
        val settingsFile = resolveSourceFile("src/main/java/co/znxdnd/echotalk/ui/screens/SettingsScreen.kt")
        val settingsDir = File(settingsFile.parentFile, "settings")
        val settingsSrc = buildString {
            append(settingsFile.readText())
            settingsDir.listFiles { f -> f.extension == "kt" }?.sortedBy { it.name }?.forEach {
                append('\n').append(it.readText())
            }
        }
        assertFalse("Owner preview button must not clamp below 48dp", settingsSrc.contains("minHeight = 36.dp"))
    }

    @Test
    fun motionTokensRespectReduceMotionAndSystemAnimatorScale() {
        EchoAnimations.systemAnimatorDisabledGlobal = true
        assertTrue(EchoAnimations.isMotionReduced())
        assertEquals(0f, EchoAnimations.durationScale(), 0.0f)
        assertEquals(0, EchoAnimations.scaledDuration(260))

        EchoAnimations.systemAnimatorDisabledGlobal = false
        EchoAnimations.testHookSetReduceMotion(true)
        assertTrue(EchoAnimations.isMotionReduced())
        assertEquals(0, EchoAnimations.scaledDuration(200))
    }

    @Test
    fun graphicsLayerIsUsedForTransformsInsteadOfLayoutScale() {
        val animSrc = resolveSourceFile("src/main/java/co/znxdnd/echotalk/ui/components/EchoAnimations.kt").readText()
        assertTrue("Expected graphicsLayer transform in EchoAnimations", animSrc.contains("graphicsLayer"))
        assertTrue("Expected systemAnimatorDisabledGlobal sync", animSrc.contains("systemAnimatorDisabledGlobal"))

        val mainActivitySrc = resolveSourceFile("src/main/java/co/znxdnd/echotalk/MainActivity.kt").readText()
        assertTrue("MainActivity must sync ANIMATOR_DURATION_SCALE", mainActivitySrc.contains("ANIMATOR_DURATION_SCALE"))
    }

    @Test
    fun jankInstrumentationTracksFramesAndComputesP95AndResets() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val perf = PerformanceManager.getInstance(context)
        perf.resetJankStats()

        perf.recordFrameDurationMs(8.0f)
        perf.recordFrameDurationMs(12.0f)
        perf.recordFrameDurationMs(24.0f)
        val summary = perf.jankSummary.value
        assertEquals(3, summary.totalFrames)
        assertEquals(1, summary.jankyFrames)
        assertTrue(summary.p95FrameTimeMs >= 24.0f)
        assertTrue(summary.jankPercent > 30f)

        perf.resetJankStats()
        assertEquals(0, perf.jankSummary.value.totalFrames)
    }

    @Test
    fun trimMemoryCallbackAndBitmapRecycleHooksPresent() {
        val appSrc = resolveSourceFile("src/main/java/co/znxdnd/echotalk/EchoTalkApplication.kt").readText()
        assertTrue("EchoTalkApplication must implement onTrimMemory", appSrc.contains("override fun onTrimMemory(level: Int)"))
        assertTrue("onTrimMemory must clear Coil memoryCache", appSrc.contains("memoryCache?.clear()"))

        val exporterSrc = resolveSourceFile("src/main/java/co/znxdnd/echotalk/utils/MoodBoardBitmapExporter.kt").readText()
        assertTrue("Exporter must recycle temporary Bitmap in finally", exporterSrc.contains("bitmap.recycle()"))
    }
}
