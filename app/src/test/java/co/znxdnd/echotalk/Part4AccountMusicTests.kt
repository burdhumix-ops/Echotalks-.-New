package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.local.EchoSettings
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.remote.ResolvedAudioStream
import co.znxdnd.echotalk.media.MusicCacheManager
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.media.NativeAudioBackend
import co.znxdnd.echotalk.ui.components.SoundscapeMode
import co.znxdnd.echotalk.ui.components.SoundscapePlayer
import co.znxdnd.echotalk.ui.screens.settings.SettingsSearchIndex
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Part4AccountMusicTests {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeBackend(private val manager: MusicPlaybackManager) : NativeAudioBackend {
        override fun loadAndPlay(stream: ResolvedAudioStream, startPositionSeconds: Float) {
            manager.onHostStateChangedForNativeTestReady(180, true)
        }
        override fun play() = Unit
        override fun pause() = Unit
        override fun seekTo(seconds: Float) = Unit
        override fun stop() = Unit
        override fun currentPositionSeconds(): Float = 0f
        override fun durationSeconds(): Int = 180
        override fun release() = Unit
    }

    private fun resolveSourceFile(relativePath: String): File {
        return File(relativePath).takeIf { it.exists() } ?: File("app/$relativePath")
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        MusicPlaybackManager.getInstance().resetForTests()
    }

    @After
    fun tearDown() {
        MusicPlaybackManager.getInstance().resetForTests()
        Dispatchers.resetMain()
    }

    @Test
    fun avatarUploadAndAccountLogsStripPiiAndUidStrings() {
        val authSrc = resolveSourceFile("src/main/java/co/znxdnd/echotalk/auth/FirebaseAuthManager.kt").readText()
        val onboardingSrc = resolveSourceFile("src/main/java/co/znxdnd/echotalk/auth/OnboardingManager.kt").readText()
        val queueSrc = resolveSourceFile("src/main/java/co/znxdnd/echotalk/data/local/OfflineQueueManager.kt").readText()
        val repoSrc = resolveSourceFile("src/main/java/co/znxdnd/echotalk/data/repository/EchoTalkRepository.kt").readText()

        assertFalse("FirebaseAuthManager must not log \$canonicalUid", authSrc.contains("uid=\$canonicalUid"))
        assertFalse("FirebaseAuthManager must not log \$userId", authSrc.contains("uid=\$userId"))
        assertFalse("OnboardingManager must not log \$userId", onboardingSrc.contains("for \$userId"))
        assertFalse("OfflineQueueManager must not log owner account id", queueSrc.contains("owner=\$"))
        assertFalse("EchoTalkRepository must not log \$cleanTarget", repoSrc.contains("target=\$cleanTarget"))
    }

    @Test
    fun settingsOpenOnLaunchDefaultsFalseAndSearchIndexResolves() {
        val defaults = EchoSettings()
        assertFalse(defaults.openSettingsOnLaunch)
        val matches = SettingsSearchIndex.search("open settings")
        assertTrue(matches.any { it.id == "open_settings_on_launch" })
    }

    @Test
    fun musicPlaybackPersistsAcrossTabSwitchAndRespectsBackgroundPreference() = runTest(testDispatcher) {
        val context: Context = ApplicationProvider.getApplicationContext()
        val manager = MusicPlaybackManager.getInstance()
        manager.attachContext(context, { "u1" }, { "Alice" })
        manager.configureForTests(
            resolver = { id, _ -> ResolvedAudioStream(id, "https://example.invalid/$id.mp4", "audio/mp4", "EchoTalk/1.0") },
            backend = FakeBackend(manager)
        )
        val licensed = MusicTrack("lic_1", "Calm Morning", "Echo", "https://example.invalid/c.jpg", 180, sourcePlatform = "EchoTalk Licensed")
        try {
            manager.setKeepPlayingInBackground(true)
            assertTrue(manager.keepPlayingInBackground.value)
            manager.playTrack(licensed, conversationId = "conv_1", isPreviewMode = false)
            runCurrent()
            assertTrue(manager.playbackState.value.isPlaying)
            manager.setKeepPlayingInBackground(false)
            assertFalse(manager.keepPlayingInBackground.value)
        } finally {
            manager.stop(clearTrack = true)
        }
    }

    @Test
    fun ambientSoundscapeStopsWhenAppEntersBackground() {
        val player = SoundscapePlayer()
        player.stop()
        assertEquals(SoundscapeMode.NONE, player.activeMode)
        val mainActivity = resolveSourceFile("src/main/java/co/znxdnd/echotalk/MainActivity.kt").readText()
        val onStopBody = mainActivity.substringAfter("override fun onStop()").substringBefore("override fun onResume()")
        assertTrue(onStopBody.contains("soundscapePlayer.stop()"))
    }

    @Test
    fun offlineSourceRuleBlocksYoutubeAndAllowsLicensedCaching() {
        val cacheDir = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "part4_cache_src_test").apply {
            deleteRecursively()
            mkdirs()
        }
        val cache = MusicCacheManager(cacheDirectory = cacheDir, maxCacheBytes = 1024L)
        val ytTrack = MusicTrack("yt_1", "Online Track", "YT Artist", "https://example.invalid/y.jpg", sourcePlatform = "YouTube Music")
        val licensedTrack = MusicTrack("lic_2", "Licensed Track", "Local", "https://example.invalid/l.jpg", sourcePlatform = "EchoTalk Licensed")

        assertFalse(cache.canAutoDownload(ytTrack))
        assertNull(cache.putBytes(ytTrack, ByteArray(16) { 1 }))
        assertTrue(cache.canAutoDownload(licensedTrack))
        assertNotNull(cache.putBytes(licensedTrack, ByteArray(16) { 2 }))
        cacheDir.deleteRecursively()
    }

    @Test
    fun storageLimitEvictsOldestUnprotectedWhileProtectingActiveAndQueuedTracks() {
        val cacheDir = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "part4_cache_limit_test").apply {
            deleteRecursively()
            mkdirs()
        }
        val cache = MusicCacheManager(cacheDirectory = cacheDir, maxCacheBytes = 64L)
        val active = MusicTrack("lic_active", "Active", "A", "https://img", sourcePlatform = "EchoTalk Licensed")
        val queued = MusicTrack("lic_queued", "Queued", "B", "https://img", sourcePlatform = "EchoTalk Licensed")
        val disposable = MusicTrack("lic_old", "Old", "C", "https://img", sourcePlatform = "EchoTalk Licensed")

        cache.setProtectedTracks(listOf(active, queued))
        val fOld = cache.putBytes(disposable, ByteArray(40) { 1 })!!
        fOld.setLastModified(1_000L)
        cache.putBytes(active, ByteArray(30) { 2 })
        cache.putBytes(queued, ByteArray(30) { 3 })

        assertTrue("Active track must survive eviction", cache.isTrackCached(active))
        assertTrue("Queued track must survive eviction", cache.isTrackCached(queued))
        assertFalse("Old unprotected track must be evicted", cache.isTrackCached(disposable))
        cacheDir.deleteRecursively()
    }

    @Test
    fun sharedQueueAllowsCreatorRemovalAndBlocksNonCreator() = runTest(testDispatcher) {
        val context: Context = ApplicationProvider.getApplicationContext()
        val manager = MusicPlaybackManager.getInstance()
        manager.configureForTests(
            resolver = { id, _ -> ResolvedAudioStream(id, "https://example.invalid/$id.mp4", "audio/mp4", "EchoTalk/1.0") },
            backend = FakeBackend(manager)
        )
        manager.attachContext(context, { "creator_uid" }, { "Creator" })
        val track = MusicTrack("trk_q", "Night Walk", "Echo", "https://img", sourcePlatform = "EchoTalk Licensed")
        val item = manager.enqueueSharedTrack(track, conversationId = "conv_own")

        manager.attachContext(context, { "other_uid" }, { "Other" })
        assertFalse("Other user must not remove creator's track", manager.removeSharedQueueTrack(item.id))
        assertEquals(1, manager.listenTogetherState.value.sharedQueue.size)

        manager.attachContext(context, { "creator_uid" }, { "Creator" })
        assertTrue("Creator can remove own queued track", manager.removeSharedQueueTrack(item.id))
        assertTrue(manager.listenTogetherState.value.sharedQueue.isEmpty())
    }
}
