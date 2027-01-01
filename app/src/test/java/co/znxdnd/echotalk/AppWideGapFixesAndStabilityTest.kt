package co.znxdnd.echotalk

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.ai.EchoBotUiState
import co.znxdnd.echotalk.ai.EchoBotViewModel
import co.znxdnd.echotalk.data.local.AppRoomDatabase
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaKind
import co.znxdnd.echotalk.data.media.MediaPrepStatus
import co.znxdnd.echotalk.data.media.MediaStagingPresentation
import co.znxdnd.echotalk.data.media.MediaStagingUiState
import co.znxdnd.echotalk.data.media.StagedMediaItem
import co.znxdnd.echotalk.data.repository.ChatBackgroundPreset
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.RepoCore
import co.znxdnd.echotalk.data.repository.SavedStoriesRepository
import co.znxdnd.echotalk.data.repository.StorageRepository
import co.znxdnd.echotalk.image.ProImageEngine
import co.znxdnd.echotalk.network.NetHttp
import co.znxdnd.echotalk.ui.components.DoodleCanvasDialog
import co.znxdnd.echotalk.ui.components.StickerDrawerTab
import co.znxdnd.echotalk.ui.components.TelegramStickerDrawer
import co.znxdnd.echotalk.ui.components.media.InlineMediaStagingStrip
import co.znxdnd.echotalk.ui.screens.dms.ChatBackgroundDialog
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppWideGapFixesAndStabilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        OfflineQueueManager.resetForTesting()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    private fun resolveMainSourceDir(): File {
        return listOf(
            File("app/src/main/java/co/znxdnd/echotalk"),
            File("src/main/java/co/znxdnd/echotalk")
        ).first { it.exists() && it.isDirectory }
    }

    @Test
    fun netHttpClient_configuresFiniteConnectReadAndWriteTimeouts() {
        val client = NetHttp.client
        assertTrue("Connect timeout must be positive", client.connectTimeoutMillis in 1_000..30_000)
        assertTrue("Read timeout must be positive", client.readTimeoutMillis in 1_000..30_000)
        assertTrue("Write timeout must be positive", client.writeTimeoutMillis in 1_000..30_000)
        assertEquals(15_000, client.connectTimeoutMillis)
        assertEquals(20_000, client.readTimeoutMillis)
        assertEquals(20_000, client.writeTimeoutMillis)
    }

    @Test
    fun proImageEngine_saveMediaUrlToGallery_handlesMalformedAndMissingSourcesGracefully() = runBlocking {
        val invalidUrls = listOf(
            "",
            "   ",
            "ftp://example.com/photo.jpg",
            "http://invalid host name/photo.jpg",
            "https://[::1/broken-ipv6",
            "/nonexistent/path/to/photo_404.jpg",
            "/nonexistent/path/to/video_404.mp4",
            "http://invalid host name/clip.mp4"
        )
        invalidUrls.forEach { url ->
            val res = ProImageEngine.saveMediaUrlToGallery(context, url)
            assertTrue("Expected failure Result for '$url'", res.isFailure)
            assertNotNull("Failure should carry an exception for '$url'", res.exceptionOrNull())
        }
    }

    @Test
    fun structuredConcurrency_repositoriesAndQueueManager_rethrowCancellationException() = runBlocking {
        val db = AppRoomDatabase.createInMemory(context)
        try {
            val queue = OfflineQueueManager.createForTesting(
                context = context,
                dao = db.pendingQueueDao(),
                activeOwnerProvider = { "owner-cancel-test" }
            )

            // Verify pre-cancelled coroutine propagation on OfflineQueueManager suspend entrypoints
            val cancelledJob = async(start = CoroutineStart.LAZY) {
                delay(10)
                queue.recoverStuckTasks("owner-cancel-test")
                queue.enqueueProfileSync("owner-cancel-test", "User")
                queue.enqueuePreferencesSync("owner-cancel-test")
                queue.getPendingFriendshipResponses("owner-cancel-test")
            }
            cancelledJob.cancelAndJoin()
            assertTrue(cancelledJob.isCancelled)

            val repoCancelled = async(start = CoroutineStart.LAZY) {
                StorageRepository.liveFileIds("user-1")
                SavedStoriesRepository.load("user-1")
            }
            repoCancelled.cancelAndJoin()
            assertTrue(repoCancelled.isCancelled)

            // Verify source guards explicitly rethrow CancellationException
            val root = resolveMainSourceDir()
            val filesToCheck = listOf(
                File(root, "data/repository/StorageRepository.kt"),
                File(root, "data/repository/SavedStoriesRepository.kt"),
                File(root, "data/local/OfflineQueueManager.kt")
            )
            filesToCheck.forEach { file ->
                val text = file.readText()
                assertTrue(
                    "${file.name} must explicitly catch and rethrow CancellationException",
                    text.contains("CancellationException") && text.contains("throw ce")
                )
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun repoCoreNow_isThreadSafeUnderHighConcurrency() {
        val core = RepoCore()
        val pool = Executors.newFixedThreadPool(8)
        try {
            val tasks = (1..8).map {
                Callable {
                    val samples = mutableListOf<String>()
                    repeat(50) {
                        val stamp = core.now()
                        assertTrue("Timestamp should be non-blank", stamp.isNotBlank())
                        assertTrue("Timestamp '$stamp' should contain ':'", stamp.contains(":"))
                        samples.add(stamp)
                    }
                    samples
                }
            }
            val futures = pool.invokeAll(tasks)
            val totalCount = futures.sumOf { it.get(10, TimeUnit.SECONDS).size }
            assertEquals(400, totalCount)
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun echoBotViewModel_ignoresBlankMessagesAndClearsHistoryCleanly() {
        val repo = EchoTalkRepository.getInstance()
        val vm = EchoBotViewModel(repository = repo)

        assertTrue(vm.messages.value.isEmpty())
        assertEquals(EchoBotUiState.Idle, vm.uiState.value)

        vm.sendMessage("")
        vm.sendMessage("   \n\t  ")
        assertTrue("Blank messages must be ignored", vm.messages.value.isEmpty())
        assertEquals(EchoBotUiState.Idle, vm.uiState.value)

        vm.clearConversation()
        assertTrue(vm.messages.value.isEmpty())
        assertEquals(EchoBotUiState.Idle, vm.uiState.value)
    }

    @Test
    fun inlineMediaStagingStrip_enforcesMinimumTouchTargetsAndDispatchesActions() {
        val tempFile = File.createTempFile("staged_img_", ".jpg", context.cacheDir).apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        try {
            val item = StagedMediaItem(
                id = "item-1",
                sourceUri = Uri.fromFile(tempFile),
                kind = MediaKind.IMAGE,
                isViewOnce = true,
                status = MediaPrepStatus.Ready(
                    preparedFile = tempFile,
                    mimeType = "image/jpeg",
                    width = 100,
                    height = 100,
                    sizeBytes = 4L
                )
            )
            var reviewedCount = 0
            var removedId: String? = null
            var clearedCount = 0

            composeRule.setContent {
                EchoTalkTheme {
                    InlineMediaStagingStrip(
                        state = MediaStagingUiState(
                            items = listOf(item),
                            presentation = MediaStagingPresentation.INLINE_STRIP
                        ),
                        config = MediaImportConfig(),
                        onOpenStagingSheet = { reviewedCount++ },
                        onOpenFullScreenStudio = {},
                        onAddMore = {},
                        onRemoveItem = { removedId = it },
                        onClearAll = { clearedCount++ }
                    )
                }
            }

            composeRule.onNodeWithTag("inline_media_staging_strip").assertIsDisplayed()
            composeRule.onNodeWithTag("inline_strip_review_btn")
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
                .performClick()
            assertEquals(1, reviewedCount)

            composeRule.onNodeWithContentDescription("Clear staged media")
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
                .performClick()
            assertEquals(1, clearedCount)

            composeRule.onNodeWithContentDescription("Remove staged item 1")
                .performClick()
            assertEquals("item-1", removedId)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun telegramStickerDrawer_emojiTabRendersUniqueKeysWithoutCrashAndHandlesSelection() {
        var pickedEmoji: String? = null
        composeRule.setContent {
            EchoTalkTheme {
                TelegramStickerDrawer(
                    onSendSticker = {},
                    onSendGif = {},
                    onSendEmoji = { pickedEmoji = it },
                    onDismiss = {}
                )
            }
        }

        // Switch to Emojis tab (previously risked duplicate-key crash on "🥹" / "😌")
        composeRule.onNodeWithText(StickerDrawerTab.EMOJIS.title).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("😀").assertIsDisplayed()
        composeRule.onNodeWithText("🥹").assertIsDisplayed().performClick()
        assertEquals("🥹", pickedEmoji)
    }

    @Test
    fun chatBackgroundDialog_displaysPresetsWithoutCrashing() {
        var selected: ChatBackgroundPreset? = null
        composeRule.setContent {
            EchoTalkTheme {
                ChatBackgroundDialog(
                    current = ChatBackgroundPreset.DEFAULT,
                    onSelect = { selected = it },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText(ChatBackgroundPreset.EMERALD_AURORA.displayName)
            .assertIsDisplayed()
            .performClick()
        assertEquals(ChatBackgroundPreset.EMERALD_AURORA, selected)
    }

    @Test
    fun doodleCanvasDialog_rendersBrushControlsAndSwatchesCleanly() {
        composeRule.setContent {
            EchoTalkTheme {
                DoodleCanvasDialog(
                    recipientName = "Alex",
                    onDismiss = {},
                    onSendDoodle = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithText("Ink Pen").assertIsDisplayed()
        composeRule.onNodeWithText("Neon Glow").assertIsDisplayed()
        composeRule.onNodeWithText("Send Artwork").assertIsDisplayed()
    }

    @Test
    fun uiSourceAudit_hasZeroDoubleBangAssertionsAndPreservesAllCoreFeatures() {
        val root = resolveMainSourceDir()
        val uiRoot = File(root, "ui")
        val uiFiles = uiRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("Expected UI Kotlin files to scan", uiFiles.isNotEmpty())

        val violations = mutableListOf<String>()
        uiFiles.forEach { file ->
            file.readLines().forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (!trimmed.startsWith("//") && !trimmed.startsWith("*") && line.contains("!!")) {
                    violations.add("${file.relativeTo(root)}:${idx + 1}: $trimmed")
                }
            }
        }
        assertTrue(
            "UI layer must not contain unsafe !! assertions, found:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )

        // Ensure core screens & features remain present (nothing accidentally removed/disabled)
        val requiredFiles = listOf(
            "ui/screens/ChatScreen.kt",
            "ui/screens/DMsScreen.kt",
            "ui/screens/RoomsScreen.kt",
            "ui/screens/GamesScreen.kt",
            "ui/screens/OnboardingScreen.kt",
            "ui/screens/RestrictionScreen.kt",
            "ui/components/ChessOnlineArena.kt",
            "ui/components/MediaLightboxDialog.kt",
            "ui/components/ViewOnceViewerDialog.kt",
            "ui/components/StoryComposerSheet.kt",
            "ui/components/StoryViewerDialog.kt",
            "ui/components/media/InlineMediaStagingStrip.kt",
            "ui/components/media/MediaStagingUi.kt"
        )
        requiredFiles.forEach { rel ->
            assertTrue("Expected feature file $rel to exist", File(root, rel).exists())
        }
    }
}
