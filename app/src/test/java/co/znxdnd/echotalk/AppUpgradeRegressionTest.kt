package co.znxdnd.echotalk

import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.auth.AuthDiagnostics
import co.znxdnd.echotalk.auth.FirebaseProviderSync
import co.znxdnd.echotalk.auth.LinkedAccountsGateway
import co.znxdnd.echotalk.auth.LinkedAccountsManager
import co.znxdnd.echotalk.auth.LinkedProviderInfo
import co.znxdnd.echotalk.auth.PhoneAuthState
import co.znxdnd.echotalk.auth.ProviderSyncOutcome
import co.znxdnd.echotalk.auth.ProviderSyncTransport
import co.znxdnd.echotalk.data.local.OfflineQueuePolicy
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.media.MusicPlaybackNotificationController
import co.znxdnd.echotalk.media.MusicPlaybackState
import co.znxdnd.echotalk.media.PlaybackEngine
import co.znxdnd.echotalk.ui.components.CountryDialCodes
import co.znxdnd.echotalk.ui.components.PhoneAuthDialog
import co.znxdnd.echotalk.ui.layout.AdaptiveNavigationMode
import co.znxdnd.echotalk.ui.layout.FoldPostureState
import co.znxdnd.echotalk.ui.layout.FoldableKind
import co.znxdnd.echotalk.ui.layout.HingeOrientation
import co.znxdnd.echotalk.ui.layout.HingeTelemetry
import co.znxdnd.echotalk.ui.layout.computeAdaptiveLayoutState
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.util.concurrent.Callable
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpgradeRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = RobolectricTestCleanup.createTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        RobolectricTestCleanup.setUpDeterministicTest(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        LinkedAccountsManager.resetForTesting()
        FirebaseProviderSync.resetForTesting()
    }

    @After
    fun tearDown() {
        LinkedAccountsManager.resetForTesting()
        FirebaseProviderSync.resetForTesting()
        MusicPlaybackNotificationController.resetForTests()
        RobolectricTestCleanup.tearDownDeterministicTest(testDispatcher)
    }

    @Test
    fun foldableRecognition_distinguishesEveryFormFactorAndPostureWithoutMistake() {
        // Flip cover (Z Flip 5/6)
        val flipCover = computeAdaptiveLayoutState(widthDp = 360.dp, heightDp = 374.dp)
        assertEquals(FoldableKind.FLIP_COVER, flipCover.foldableKind)
        assertEquals(AdaptiveNavigationMode.FLIP_SIDE_RAIL, flipCover.navigationMode)
        assertTrue(flipCover.isFlipCover)

        // Flip unfolded flat (tall narrow clamshell inner screen with FLAT horizontal hinge)
        val flipUnfolded = computeAdaptiveLayoutState(
            widthDp = 412.dp,
            heightDp = 915.dp,
            hinge = HingeTelemetry(
                hasHinge = true,
                orientation = HingeOrientation.HORIZONTAL,
                hingePositionDp = 457.dp,
                featureState = FoldPostureState.FLAT
            )
        )
        assertEquals(FoldableKind.FLIP_UNFOLDED, flipUnfolded.foldableKind)
        assertEquals(FoldPostureState.FLAT, flipUnfolded.foldPosture)
        assertFalse(flipUnfolded.isTabletop)
        assertFalse(flipUnfolded.isBook)

        // Flip Flex half-opened posture
        val flipFlex = computeAdaptiveLayoutState(
            widthDp = 412.dp,
            heightDp = 915.dp,
            hinge = HingeTelemetry(
                hasHinge = true,
                orientation = HingeOrientation.HORIZONTAL,
                hingePositionDp = 457.dp,
                hingeThicknessDp = 8.dp,
                featureState = FoldPostureState.HALF_OPENED
            )
        )
        assertEquals(FoldableKind.FLIP_FLEX_HALF_OPENED, flipFlex.foldableKind)
        assertTrue(flipFlex.isTabletop)
        assertFalse(flipFlex.isBook)

        // Book-style inner display FLAT (no hinge reported): MUST stay FLAT, NOT Tabletop!
        val bookFlatNoHinge = computeAdaptiveLayoutState(widthDp = 674.dp, heightDp = 841.dp)
        assertEquals(FoldableKind.BOOK_UNFOLDED_FLAT, bookFlatNoHinge.foldableKind)
        assertEquals(FoldPostureState.FLAT, bookFlatNoHinge.foldPosture)
        assertFalse(bookFlatNoHinge.isTabletop)
        assertFalse(bookFlatNoHinge.isBook)

        // Book-style half-opened in PORTRAIT (vertical hinge): isBook MUST be true, isTabletop MUST be false!
        val bookHalfOpened = computeAdaptiveLayoutState(
            widthDp = 674.dp,
            heightDp = 841.dp,
            isLandscape = false,
            hinge = HingeTelemetry(
                hasHinge = true,
                orientation = HingeOrientation.VERTICAL,
                hingePositionDp = 337.dp,
                hingeThicknessDp = 10.dp,
                featureState = FoldPostureState.HALF_OPENED
            )
        )
        assertEquals(FoldableKind.BOOK_HALF_OPENED, bookHalfOpened.foldableKind)
        assertTrue(bookHalfOpened.isBook)
        assertFalse("Book posture in portrait must not also be Tabletop", bookHalfOpened.isTabletop)
        assertEquals(332.dp, bookHalfOpened.leftPaneWidthDp)
        assertEquals(332.dp, bookHalfOpened.rightPaneWidthDp)

        // Dual-screen span (separating & occluded vertical hinge)
        val dualScreen = computeAdaptiveLayoutState(
            widthDp = 900.dp,
            heightDp = 600.dp,
            hinge = HingeTelemetry(
                hasHinge = true,
                orientation = HingeOrientation.VERTICAL,
                hingePositionDp = 450.dp,
                hingeThicknessDp = 24.dp,
                isSeparating = true,
                isOccluded = true,
                featureState = FoldPostureState.FLAT
            )
        )
        assertEquals(FoldableKind.DUAL_SCREEN_SPAN, dualScreen.foldableKind)
        assertTrue(dualScreen.isDualScreenSpan)
        assertEquals(438.dp, dualScreen.leftPaneWidthDp)
        assertEquals(438.dp, dualScreen.rightPaneWidthDp)

        // Standard tablet slab
        val tablet = computeAdaptiveLayoutState(widthDp = 1024.dp, heightDp = 768.dp)
        assertEquals(FoldableKind.TABLET_EXPANDED, tablet.foldableKind)
        assertEquals(AdaptiveNavigationMode.RAIL_PERMANENT_LABELED, tablet.navigationMode)
        assertEquals(4, tablet.gridColumns)
    }

    @Test
    fun countryCodePicker_combinesDialCodeAndPreservesInternationalPaste() {
        val uk = CountryDialCodes.ALL.first { it.iso == "GB" }
        assertEquals("+447700900123", CountryDialCodes.combineToE164(uk, "07700 900-123"))
        assertEquals("+4915112345678", CountryDialCodes.combineToE164(uk, "+49 151 12345678"))

        var sentE164: String? = null
        composeRule.setContent {
            EchoTalkTheme {
                PhoneAuthDialog(
                    state = PhoneAuthState.Idle,
                    isSignedInForLinkOrReauth = false,
                    onSendCode = { phone, _, _ -> sentE164 = phone },
                    onVerifyCode = { _, _, _ -> },
                    onChangeNumber = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("phone_auth_country_picker_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithTag("country_picker_search_input").performTextInput("United Kingdom")
        composeRule.onNodeWithTag("country_option_GB").performClick()
        composeRule.onNodeWithTag("phone_auth_number_input").performTextInput("07700 900123")
        composeRule.onNodeWithTag("phone_auth_send_button").performClick()

        assertEquals("+447700900123", sentE164)
    }

    @Test
    fun linkedAccountsManager_preventsUnlinkingLastProviderAndAllowsSafeUnlink() = runBlocking {
        val manager = LinkedAccountsManager.getInstance(context)
        val fake = FakeLinkedAccountsGateway(
            mutableListOf(LinkedProviderInfo("google.com", "Google", "a***@example.com"))
        )
        manager.gatewayForTesting = fake

        // Cannot unlink the last remaining sign-in method
        val blocked = manager.unlinkProvider("google.com")
        assertTrue(blocked.isFailure)
        assertTrue(blocked.exceptionOrNull()?.message?.contains("last one", ignoreCase = true) == true)

        // Add phone provider; unlinking one succeeds cleanly
        fake.providers.add(LinkedProviderInfo("phone", "Phone (SMS)", "•••• 4567"))
        val ok = manager.unlinkProvider("phone")
        assertTrue(ok.isSuccess)
        assertEquals(1, ok.getOrThrow().size)
        assertEquals("google.com", ok.getOrThrow().first().providerId)
    }

    @Test
    fun firebaseProviderSync_handlesUnconfiguredNoTokenSuccessAndHttpFailure() = runBlocking {
        val sync = FirebaseProviderSync.getInstance(context)
        val fake = FakeSyncTransport()
        sync.transportForTesting = fake

        // Skipped when unconfigured
        fake.configured = false
        assertEquals(
            ProviderSyncOutcome.SkippedUnconfigured,
            sync.syncAuthenticatedProvider("uid-1", "phone")
        )

        // Skipped when no Firebase ID token available
        fake.configured = true
        fake.token = null
        assertEquals(
            ProviderSyncOutcome.SkippedNoSession,
            sync.syncAuthenticatedProvider("uid-1", "phone")
        )

        // Success on HTTP 200
        fake.token = "tok-abc"
        fake.httpResult = Result.success(200)
        val ok = sync.syncAuthenticatedProvider("uid-1", "email_link", AuthDiagnostics.maskEmail("alice@example.com"))
        assertEquals(ProviderSyncOutcome.Synced, ok)
        assertEquals("Bearer tok-abc", fake.lastBearer)
        assertTrue(fake.lastBody?.contains("email_link") == true)

        // Failure mapped cleanly on HTTP 401
        fake.httpResult = Result.success(401)
        val fail = sync.syncAuthenticatedProvider("uid-1", "phone")
        assertTrue(fail is ProviderSyncOutcome.Failed)
        assertTrue((fail as ProviderSyncOutcome.Failed).reason.contains("401"))
    }

    @Test
    fun offlineQueuePolicy_formatsThreadSafelyJittersBackoffAndDebouncesReconnects() {
        val pool = Executors.newFixedThreadPool(4)
        try {
            val tasks = (0 until 20).map { idx ->
                Callable { OfflineQueuePolicy.formatTimestamp(1_700_000_000_000L + idx * 60_000L) }
            }
            val results = pool.invokeAll(tasks).map { it.get() }
            assertTrue(results.all { it.isNotBlank() })
        } finally {
            pool.shutdownNow()
        }

        // Jitter stays within [1_000, 32_000]
        assertTrue(OfflineQueuePolicy.computeJitteredBackoffDelayMs(0, randomUnit = 0.0) in 1_000L..32_000L)
        assertTrue(OfflineQueuePolicy.computeJitteredBackoffDelayMs(2, randomUnit = 1.0) in 1_000L..32_000L)
        assertEquals(32_000L, OfflineQueuePolicy.computeJitteredBackoffDelayMs(10, jitterFraction = 0f))

        // Reconnect debounce
        assertTrue(OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 1_000L, lastFlushTriggerMs = 0L))
        assertFalse(OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 1_500L, lastFlushTriggerMs = 1_000L))
        assertTrue(OfflineQueuePolicy.shouldTriggerReconnectFlush(nowMs = 2_600L, lastFlushTriggerMs = 1_000L))
    }

    @Test
    fun musicNotificationController_hasAccessibleBgActionLabelAndReleasesIconSafely() {
        val state = MusicPlaybackState(
            activeTrack = MusicTrack(
                videoId = "trk-1",
                title = "Night Drive",
                artist = "Synthwave",
                thumbnailUrl = "",
                durationSeconds = 180,
                sourcePlatform = "EchoTalk Licensed"
            ),
            activeEngine = PlaybackEngine.NATIVE_STREAM,
            isPlaying = true,
            isBuffering = false
        )
        val notification = MusicPlaybackNotificationController.buildNotification(
            context = context,
            state = state,
            keepInBackground = true
        )
        assertNotNull(notification)
        val actions = notification!!.actions ?: emptyArray()
        assertTrue(actions.isNotEmpty())
        assertTrue("Expected icon-only background toggle action", actions.any { it.title?.toString().isNullOrEmpty() })
        assertTrue("Expected Pause action", actions.any { it.title?.toString() == "Pause" })
        assertTrue("Expected Stop action", actions.any { it.title?.toString() == "Stop" })

        // Releasing cached bitmap must be safe even when called repeatedly
        MusicPlaybackNotificationController.clearCachedLargeIcon()
        MusicPlaybackNotificationController.clearCachedLargeIcon()
    }

    @Test
    fun bottomNavBar_rendersCompactGlassPillWithAllMainTabs() {
        val barHeight = co.znxdnd.echotalk.ui.components.BottomBarLayoutMath.COMPACT_BAR_HEIGHT_DP
        val expandedHeight = co.znxdnd.echotalk.ui.components.BottomBarLayoutMath.EXPANDED_BAR_HEIGHT_DP
        assertTrue("Bar height must remain >= 48dp for touch targets", barHeight >= 48f)
        assertEquals("Expanded bar height must stay fixed at 56dp with no upward growth", barHeight, expandedHeight, 0.001f)
        assertEquals(56f, barHeight, 0.001f)

        var selected = co.znxdnd.echotalk.ui.components.NavTab.DMS
        composeRule.setContent {
            EchoTalkTheme {
                co.znxdnd.echotalk.ui.components.BottomNavBar(
                    activeTab = selected,
                    onTabSelected = { selected = it },
                    dmBadgeCount = 3,
                    currentUser = null
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("floating_bottom_nav_bar")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(56.dp)
        composeRule.onNodeWithTag("nav_tab_profile").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_dms").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_discover").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_bar_expand_chevron").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bottom_bar_tab_row")
            .performScrollToNode(hasTestTag("nav_tab_settings"))
        composeRule.onNodeWithTag("nav_tab_settings").assertIsDisplayed().performClick()
        assertEquals(co.znxdnd.echotalk.ui.components.NavTab.SETTINGS, selected)
    }

    private class FakeLinkedAccountsGateway(
        val providers: MutableList<LinkedProviderInfo>
    ) : LinkedAccountsGateway {
        override fun getLinkedProviders(): List<LinkedProviderInfo> = providers.toList()
        override suspend fun unlink(providerId: String): Result<Unit> {
            providers.removeAll { it.providerId == providerId }
            return Result.success(Unit)
        }
    }

    private class FakeSyncTransport : ProviderSyncTransport {
        var configured = true
        var token: String? = null
        var httpResult: Result<Int> = Result.success(200)
        var lastBearer: String? = null
        var lastBody: String? = null

        override fun isSupabaseConfigured(): Boolean = configured
        override suspend fun currentFirebaseIdToken(): String? = token
        override suspend fun postSyncPayload(
            url: String,
            anonKey: String,
            firebaseIdToken: String,
            jsonBody: String
        ): Result<Int> {
            lastBearer = "Bearer $firebaseIdToken"
            lastBody = jsonBody
            return httpResult
        }
    }
}
