package co.znxdnd.echotalk

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import co.znxdnd.echotalk.ai.GeminiChatService
import co.znxdnd.echotalk.ai.configureAppCheck
import co.znxdnd.echotalk.calling.CallState
import co.znxdnd.echotalk.companion.awareness.TouchEventData
import co.znxdnd.echotalk.companion.awareness.TouchInteractionType
import co.znxdnd.echotalk.companion.awareness.TouchPosition
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.model.CompanionAppEvent
import co.znxdnd.echotalk.companion.ui.CompanionStudioDialog
import co.znxdnd.echotalk.companion.ui.FloatingLivingCompanionOverlay
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.SupabaseAuthService
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.SessionMode
import co.znxdnd.echotalk.di.DatabaseModule
import co.znxdnd.echotalk.fcm.FcmNotificationManager
import androidx.lifecycle.viewmodel.compose.viewModel
import co.znxdnd.echotalk.ui.components.*
import co.znxdnd.echotalk.ui.screens.*
import co.znxdnd.echotalk.ui.screens.guide.GuideHubScreen
import co.znxdnd.echotalk.data.experience.ExperienceStore
import co.znxdnd.echotalk.ui.screens.vault.VaultCaseScreen
import co.znxdnd.echotalk.ui.screens.vault.VaultQueueScreen
import co.znxdnd.echotalk.ui.screens.vault.VaultViewModel
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.MintGlowSmokeBackground
import co.znxdnd.echotalk.ui.theme.SpecialArtworkBackground
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import co.znxdnd.echotalk.ui.layout.AdaptiveNavigationMode
import co.znxdnd.echotalk.ui.layout.rememberAdaptiveLayoutState
import co.znxdnd.echotalk.data.notifications.NotificationChannels
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationPermission
import co.znxdnd.echotalk.data.notifications.NotificationRealtime
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.ui.components.notifications.InAppBannerHost
import co.znxdnd.echotalk.ui.screens.notifications.NotificationCenterScreen
import co.znxdnd.echotalk.ui.screens.notifications.NotificationSettingsScreen
import co.znxdnd.echotalk.ui.screens.verification.BlueTickVerificationScreen
import co.znxdnd.echotalk.ui.screens.verification.VerificationReviewScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.znxdnd.echotalk.data.collections.CollectionSummary
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.theme.ThemeScheduleStore
import co.znxdnd.echotalk.ui.screens.collections.CollectionDetailScreen
import co.znxdnd.echotalk.ui.screens.collections.CollectionsScreen
import co.znxdnd.echotalk.ui.screens.drafts.DraftsScreen
import co.znxdnd.echotalk.ui.screens.forums.ForumScreen
import co.znxdnd.echotalk.ui.screens.letters.LettersInboxScreen
import co.znxdnd.echotalk.ui.screens.communities.CommunitiesScreen
import co.znxdnd.echotalk.ui.screens.languages.LanguagePartnersScreen
import co.znxdnd.echotalk.ui.screens.languages.LanguageSettingsScreen
import co.znxdnd.echotalk.ui.screens.moments.MomentsScreen
import co.znxdnd.echotalk.ui.screens.privacy.PrivacyDataScreen
import co.znxdnd.echotalk.ui.screens.safety.SafetyCenterScreen
import co.znxdnd.echotalk.ui.screens.search.SearchScreen
import co.znxdnd.echotalk.ui.screens.support.SupportScreen
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.ui.motion.requestHighestRefreshRate

class MainActivity : ComponentActivity() {

    private val repository = EchoTalkRepository.getInstance()
    private val aiService = GeminiChatService()
    private val soundscapePlayer = SoundscapePlayer()
    private var pendingNotificationPartnerId by mutableStateOf<String?>(null)
    private var pendingNotificationRoomId by mutableStateOf<String?>(null)
    private var pendingNotificationProfileId by mutableStateOf<String?>(null)
    private var pendingNotificationProfileUsername by mutableStateOf<String?>(null)
    private var pendingOpenFriendRequests by mutableStateOf(false)
    private var pendingOpenNotificationCenter by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory App Check configuration with launch Intent before UI or Firebase operations
        configureAppCheck(this, intent)
        syncSystemAnimatorScale()

        // Create notification channels once at app start
        NotificationChannels.createAll(this)

        // STEP 2: Initialize Firestore client via DatabaseModule for real-time chat data storage
        DatabaseModule.provideFirestore(this)

        // STEP 3: Minimal synchronous setup needed for theme, Room/offline queue, and first frame
        val roomDb = co.znxdnd.echotalk.data.local.AppRoomDatabase.getInstance(this)
        repository.setRoomDatabase(roomDb)
        val queueMgr = co.znxdnd.echotalk.data.local.OfflineQueueManager.getInstance(this)
        repository.setOfflineQueueManager(queueMgr)
        repository.initSettings(this)
        ExperienceStore.init(this)
        val performanceManager = co.znxdnd.echotalk.utils.PerformanceManager.getInstance(this)
        val hapticManager = co.znxdnd.echotalk.utils.EchoHapticManager.initialize(this)
        val personalizationManager = co.znxdnd.echotalk.data.personalization.PersonalizationManager.getInstance(this)
        val restoredSnapshot = co.znxdnd.echotalk.core.state.RestoreStateStore.restoreFromBundle(savedInstanceState)
        if (!restoredSnapshot.openChatId.isNullOrBlank()) {
            repository.setActivePartner(restoredSnapshot.openChatId)
            if (restoredSnapshot.scrollIndex > 0 || restoredSnapshot.scrollOffset > 0) {
                repository.saveScrollPosition(
                    "dm:${restoredSnapshot.openChatId}",
                    restoredSnapshot.scrollIndex,
                    restoredSnapshot.scrollOffset
                )
            }
            if (restoredSnapshot.draftText.isNotEmpty()) {
                personalizationManager.saveDmDraft(restoredSnapshot.openChatId, restoredSnapshot.draftText)
            }
        }
        val chessHaptics = co.znxdnd.echotalk.audio.ChessHaptics.getInstance(this)

        val soundManagersReady = java.util.concurrent.atomic.AtomicBoolean(false)

        fun applyFeedbackSettings(
            repoSettings: co.znxdnd.echotalk.data.local.EchoSettings,
            pConfig: co.znxdnd.echotalk.data.personalization.PersonalizationConfig
        ) {
            hapticManager.isVibrationEnabled = repoSettings.notificationVibration && pConfig.hapticFeedbackEnabled
            hapticManager.setIntensityLevel(
                if (pConfig.hapticIntensity == co.znxdnd.echotalk.data.personalization.HapticIntensity.FIRM_EXPRESSIVE) 1.35f else 0.9f
            )
            chessHaptics.enabled = repoSettings.chessHapticsEnabled && repoSettings.notificationVibration
            chessHaptics.intensity = repoSettings.chessHapticsIntensity
            if (soundManagersReady.get()) {
                val muteAudio = !repoSettings.notificationSound || !pConfig.soundEffectsEnabled
                co.znxdnd.echotalk.audio.SoundEffectManager.getInstance(applicationContext).setMuted(muteAudio)
                co.znxdnd.echotalk.audio.UiSoundManager.getInstance(applicationContext).setMuted(muteAudio)
                co.znxdnd.echotalk.audio.ChessSoundManager.getInstance(applicationContext).setMuted(!repoSettings.chessSoundsEnabled || muteAudio)
            }
            co.znxdnd.echotalk.ui.interaction.MotionConfiguration.syncGlobalMotionState(
                personalizationConfig = pConfig,
                settings = repoSettings
            )
        }

        applyFeedbackSettings(repository.settings.value, personalizationManager.config.value)
        lifecycleScope.launch {
            repository.settings.collect { s ->
                applyFeedbackSettings(s, personalizationManager.config.value)
            }
        }
        lifecycleScope.launch {
            personalizationManager.config.collect { cfg ->
                applyFeedbackSettings(repository.settings.value, cfg)
            }
        }

        // Defer non-first-frame audio SoundPool preloads, WorkManager schedules, FCM, CallController,
        // ExperienceCoordinator, and startup self-repair off the synchronous onCreate critical path.
        lifecycleScope.launch(co.znxdnd.echotalk.utils.AppDispatchers.default) {
            co.znxdnd.echotalk.startup.CacheFirst.warm(applicationContext)
            co.znxdnd.echotalk.utils.ResilienceGuardian.runStartupSelfRepair(applicationContext, repository, queueMgr)
            co.znxdnd.echotalk.calling.CallController.initialize(applicationContext)
            co.znxdnd.echotalk.fcm.FcmNotificationManager.initialize(applicationContext)
            co.znxdnd.echotalk.data.experience.ExperienceCoordinator.getInstance(applicationContext)
            co.znxdnd.echotalk.data.local.SyncManager.getInstance(applicationContext)
            co.znxdnd.echotalk.audio.SoundEffectManager.getInstance(applicationContext)
            co.znxdnd.echotalk.audio.UiSoundManager.getInstance(applicationContext)
            co.znxdnd.echotalk.audio.ChessSoundManager.getInstance(applicationContext)
            soundManagersReady.set(true)
            kotlinx.coroutines.withContext(co.znxdnd.echotalk.utils.AppDispatchers.main) {
                applyFeedbackSettings(repository.settings.value, personalizationManager.config.value)
            }
            performanceManager.refreshMetrics()
        }

        enableEdgeToEdge()

        setContent {
            val coroutineScope = rememberCoroutineScope()
            val activeTheme by repository.theme.collectAsState()
            val currentUser by repository.currentUser.collectAsState()
            val isRoleGatewayUnlocked by repository.isRoleGatewayUnlocked.collectAsState()
            val safetyReviewerRole by repository.safetyReviewerRole.collectAsState()
            val activeRoomId by repository.activeRoomId.collectAsState()
            val activePartnerId by repository.activePartnerId.collectAsState()
            val users by repository.users.collectAsState()
            val vaultEntries by repository.adminVault.collectAsState()
            val ownerPreviewSession by repository.ownerPreviewSession.collectAsState()
            val previewReadOnlyNotice by repository.previewReadOnlyNotice.collectAsState()
            val isOffline by repository.isOffline.collectAsState()
            val connectivityWatcher = remember { co.znxdnd.echotalk.core.network.ConnectivityWatcher.getInstance(this@MainActivity) }
            val isDeviceOnline by connectivityWatcher.isOnline.collectAsState()
            val showOfflineBanner = !isDeviceOnline || isOffline
            val adaptiveLayout = rememberAdaptiveLayoutState()

            LaunchedEffect(previewReadOnlyNotice) {
                previewReadOnlyNotice?.let { notice ->
                    android.widget.Toast.makeText(this@MainActivity, notice, android.widget.Toast.LENGTH_SHORT).show()
                    repository.clearPreviewReadOnlyNotice()
                }
            }

            val personalizationConfig by personalizationManager.config.collectAsState()
            val navTabSaver = remember {
                Saver<NavTab, String>(
                    save = { it.name },
                    restore = { savedName ->
                        NavTab.entries.find { it.name == savedName } ?: NavTab.DISCOVER
                    }
                )
            }
            var currentTab by rememberSaveable(stateSaver = navTabSaver) {
                mutableStateOf(
                    if (repository.settings.value.openSettingsOnLaunch) {
                        NavTab.SETTINGS
                    } else if (personalizationConfig.personalizationEnabled) {
                        NavTab.entries.find { it.id == personalizationConfig.lastSelectedTabId } ?: NavTab.DISCOVER
                    } else {
                        NavTab.DISCOVER
                    }
                )
            }
            val appSettings by repository.settings.collectAsState()
            var appliedLaunchSettingsTab by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(appSettings.openSettingsOnLaunch) {
                if (!appliedLaunchSettingsTab && appSettings.openSettingsOnLaunch) {
                    appliedLaunchSettingsTab = true
                    currentTab = NavTab.SETTINGS
                }
            }
            var showSettingsDialog by rememberSaveable { mutableStateOf(false) }
            var settingsInitialCategory by rememberSaveable { mutableStateOf<String?>(null) }
            var showSoundscapeDialog by rememberSaveable { mutableStateOf(false) }
            var showVaultDialog by rememberSaveable { mutableStateOf(false) }
            var showSafetyVaultScreen by rememberSaveable { mutableStateOf(false) }
            var activeSafetyCaseId by rememberSaveable { mutableStateOf<String?>(null) }
            val safetyVaultViewModel: VaultViewModel = viewModel()
            var showPasscodeDialog by rememberSaveable { mutableStateOf(false) }
            var showEditProfileDialog by rememberSaveable { mutableStateOf(false) }
            var showCompanionStudio by rememberSaveable { mutableStateOf(false) }
            var selectedProfileUser by remember { mutableStateOf<User?>(null) }
            var showNotificationCenter by rememberSaveable { mutableStateOf(false) }
            var showNotificationSettings by rememberSaveable { mutableStateOf(false) }
            var showBlueTickVerification by rememberSaveable { mutableStateOf(false) }
            var showVerificationReview by rememberSaveable { mutableStateOf(false) }
            var showForumsOverlay by rememberSaveable { mutableStateOf(false) }
            var forumInitialTopicId by rememberSaveable { mutableStateOf<String?>(null) }
            var showLettersOverlay by rememberSaveable { mutableStateOf(false) }
            var letterInitialPartnerId by rememberSaveable { mutableStateOf<String?>(null) }
            var showCommunitiesOverlay by rememberSaveable { mutableStateOf(false) }
            var communityInitialId by rememberSaveable { mutableStateOf<String?>(null) }
            var showSearchOverlay by rememberSaveable { mutableStateOf(false) }
            var showMomentsOverlay by rememberSaveable { mutableStateOf(false) }
            var momentsHighlightedId by rememberSaveable { mutableStateOf<String?>(null) }
            var showCollectionsOverlay by rememberSaveable { mutableStateOf(false) }
            var selectedCollection by remember { mutableStateOf<CollectionSummary?>(null) }
            var showLanguageSettingsOverlay by rememberSaveable { mutableStateOf(false) }
            var showLanguagePartnersOverlay by rememberSaveable { mutableStateOf(false) }
            var showDraftsOverlay by rememberSaveable { mutableStateOf(false) }
            var showSupportScreen by rememberSaveable { mutableStateOf(false) }
            var showSafetyCenterScreen by rememberSaveable { mutableStateOf(false) }
            var showRestrictionAppeal by rememberSaveable { mutableStateOf(false) }
            var restrictionAppealAccountState by rememberSaveable { mutableStateOf("warned") }
            var showPrivacyDataScreen by rememberSaveable { mutableStateOf(false) }
            var showQuickExploreSheet by rememberSaveable { mutableStateOf(false) }
            var settingsDeleteRequestKey by rememberSaveable { mutableIntStateOf(0) }

            var preferredLightTheme by remember {
                mutableStateOf(if (!ThemeManager.isDark(activeTheme)) activeTheme else AppTheme.IOS_GLASS)
            }
            var preferredDarkTheme by remember {
                mutableStateOf(if (ThemeManager.isDark(activeTheme)) activeTheme else AppTheme.MIDNIGHT_SLATE)
            }
            LaunchedEffect(activeTheme) {
                if (ThemeManager.isDark(activeTheme)) {
                    preferredDarkTheme = activeTheme
                } else {
                    preferredLightTheme = activeTheme
                }
            }
            suspend fun evaluateThemeSchedule() {
                if (repository.sessionMode.value != SessionMode.AUTHENTICATED ||
                    repository.isOwnerPreviewActive()
                ) return
                val schedule = ThemeScheduleStore.getInstance(this@MainActivity).getState()
                val targetDark = schedule.shouldBeDarkNow() ?: return
                val currentlyDark = ThemeManager.isDark(repository.theme.value)
                if (targetDark && !currentlyDark) {
                    personalizationManager.setActiveCustomTheme(null)
                    repository.updateTheme(preferredDarkTheme)
                } else if (!targetDark && currentlyDark) {
                    personalizationManager.setActiveCustomTheme(null)
                    repository.updateTheme(preferredLightTheme)
                }
            }
            val composeLifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(composeLifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        coroutineScope.launch { evaluateThemeSchedule() }
                    }
                }
                composeLifecycleOwner.lifecycle.addObserver(observer)
                onDispose { composeLifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val notificationRepo = remember { NotificationRepository.getInstance() }
            val notificationUnreadTotal by notificationRepo.unreadTotal.collectAsState()
            val notifPermHelper = remember { NotificationPermission.getInstance(this@MainActivity) }
            val showNotifRationale by notifPermHelper.showRationalePrompt.collectAsState()
            val firstMessageSentSignal by repository.firstMessageSentSignal.collectAsState()

            LaunchedEffect(firstMessageSentSignal) {
                if (firstMessageSentSignal > 0) {
                    notifPermHelper.onFirstMessageSent()
                }
            }

            LaunchedEffect(pendingOpenNotificationCenter) {
                if (pendingOpenNotificationCenter) {
                    showNotificationCenter = true
                    pendingOpenNotificationCenter = false
                }
            }

            val companionController = remember { LivingCompanionController.getInstance(this@MainActivity) }
            val companionUiState by companionController.uiState.collectAsState()
            val isHydratingRemote by repository.isHydratingRemote.collectAsState()

            // Challenge launcher state from DMs, Discover, deep link, or push notification to Arcade
            var challengeGameId by rememberSaveable { mutableStateOf<String?>(null) }
            var challengeOpponent by rememberSaveable { mutableStateOf<String?>(null) }
            val pendingChessNav by remember {
                co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance().pendingNavigation
            }.collectAsState()
            LaunchedEffect(pendingChessNav) {
                if (pendingChessNav != null) {
                    challengeGameId = "chess"
                    challengeOpponent = pendingChessNav?.opponentName
                    currentTab = NavTab.ARCADE
                }
            }

            // Hide bars only for full-screen rooms or single-pane DM chats; keep rail & inbox visible in 2-pane DM split
            val isImmersive = activeRoomId != null || (activePartnerId != null && !adaptiveLayout.isTwoPaneSplit)

            // DM Badge: count pending message requests
            val pendingCount = users.count { !it.isFriend }

            val onboardingManager = remember { co.znxdnd.echotalk.auth.OnboardingManager.getInstance(this) }
            val onboardingState by onboardingManager.state.collectAsState()
            val accountState by onboardingManager.accountState.collectAsState()
            var acknowledgedWarningUid by rememberSaveable { mutableStateOf<String?>(null) }
            val tourState by onboardingManager.tourState.collectAsState()
            val tourTabBounds = remember { mutableStateMapOf<NavTab, androidx.compose.ui.geometry.Rect>() }
            val authManager = remember { co.znxdnd.echotalk.auth.AuthManager.getInstance(this@MainActivity) }
            val wasReactivatedOnSignIn by authManager.wasReactivatedOnSignIn.collectAsState()
            val isAuthReconnecting by authManager.isDegradedReconnecting.collectAsState()
            val isRetryingAuthSync by authManager.isRetryingDegradedSyncNow.collectAsState()
            var showUserGuideScreen by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(wasReactivatedOnSignIn) {
                if (wasReactivatedOnSignIn) {
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        "Welcome back! Your profile is active again.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                    authManager.consumeReactivationNotice()
                }
            }

            val appLockManager = remember { co.znxdnd.echotalk.security.AppLockManager.getInstance(this) }
            val isAppLocked by appLockManager.isLocked.collectAsState()

            val hasRootOverlay = showUserGuideScreen ||
                showCompanionStudio ||
                selectedProfileUser != null ||
                showEditProfileDialog ||
                showSoundscapeDialog ||
                showSafetyVaultScreen ||
                showVaultDialog ||
                showPasscodeDialog ||
                showNotificationCenter ||
                showNotificationSettings ||
                showBlueTickVerification ||
                showVerificationReview ||
                showForumsOverlay ||
                showLettersOverlay ||
                showCommunitiesOverlay ||
                showSearchOverlay ||
                showMomentsOverlay ||
                showCollectionsOverlay ||
                showLanguageSettingsOverlay ||
                showLanguagePartnersOverlay ||
                showDraftsOverlay ||
                showSupportScreen ||
                showSafetyCenterScreen ||
                showRestrictionAppeal ||
                showPrivacyDataScreen ||
                showQuickExploreSheet

            BackHandler(
                enabled = hasRootOverlay || (!isImmersive && !showSettingsDialog && currentTab != NavTab.DISCOVER)
            ) {
                when {
                    showQuickExploreSheet -> showQuickExploreSheet = false
                    showRestrictionAppeal -> showRestrictionAppeal = false
                    showSafetyCenterScreen -> showSafetyCenterScreen = false
                    showPrivacyDataScreen -> showPrivacyDataScreen = false
                    showSupportScreen -> showSupportScreen = false
                    showDraftsOverlay -> showDraftsOverlay = false
                    showLanguagePartnersOverlay -> showLanguagePartnersOverlay = false
                    showLanguageSettingsOverlay -> showLanguageSettingsOverlay = false
                    selectedCollection != null -> selectedCollection = null
                    showCollectionsOverlay -> showCollectionsOverlay = false
                    showMomentsOverlay -> {
                        showMomentsOverlay = false
                        momentsHighlightedId = null
                    }
                    showSearchOverlay -> showSearchOverlay = false
                    showNotificationSettings -> showNotificationSettings = false
                    showNotificationCenter -> showNotificationCenter = false
                    showBlueTickVerification -> showBlueTickVerification = false
                    showVerificationReview -> showVerificationReview = false
                    showForumsOverlay -> {
                        showForumsOverlay = false
                        forumInitialTopicId = null
                    }
                    showLettersOverlay -> {
                        showLettersOverlay = false
                        letterInitialPartnerId = null
                    }
                    showCommunitiesOverlay -> {
                        showCommunitiesOverlay = false
                        communityInitialId = null
                    }
                    activeSafetyCaseId != null -> activeSafetyCaseId = null
                    showSafetyVaultScreen -> showSafetyVaultScreen = false
                    showUserGuideScreen -> showUserGuideScreen = false
                    showCompanionStudio -> showCompanionStudio = false
                    selectedProfileUser != null -> selectedProfileUser = null
                    showEditProfileDialog -> showEditProfileDialog = false
                    showSoundscapeDialog -> showSoundscapeDialog = false
                    showVaultDialog -> showVaultDialog = false
                    showPasscodeDialog -> showPasscodeDialog = false
                    !isImmersive && !showSettingsDialog && currentTab != NavTab.DISCOVER -> {
                        currentTab = NavTab.DISCOVER
                        challengeGameId = null
                    }
                }
            }

            val callController = remember { co.znxdnd.echotalk.calling.CallController.getInstance() }
            val callUiState by callController.uiState.collectAsState()
            val pendingCallPermissions by callController.permissionPromptTrigger.collectAsState()
            val callRemoteTrack by callController.remoteVideoTrack.collectAsState()
            val callLocalTrack by callController.localVideoTrack.collectAsState()
            var hasRequestedNotifPerm by rememberSaveable { mutableStateOf(false) }

            fun handleNotificationTarget(row: NotificationRow) {
                coroutineScope.launch {
                    notificationRepo.markRead(row.id)
                }
                when (val dest = co.znxdnd.echotalk.core.navigation.NotificationDeepLinkRouter.fromNotificationRow(row)) {
                    is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.DirectMessage -> {
                        repository.setActiveRoom(null)
                        repository.setActivePartner(dest.partnerId)
                        currentTab = NavTab.DMS
                        showNotificationCenter = false
                    }
                    is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.FriendRequest -> {
                        repository.setActiveRoom(null)
                        if (!dest.userId.isNullOrBlank()) {
                            repository.setActivePartner(dest.userId)
                        } else {
                            repository.setActivePartner(null)
                        }
                        currentTab = NavTab.DMS
                        showNotificationCenter = false
                    }
                    is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.LiveRoom -> {
                        repository.setActivePartner(null)
                        repository.setActiveRoom(dest.roomId)
                        currentTab = NavTab.ROOMS
                        showNotificationCenter = false
                    }
                    is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.UserProfile -> {
                        selectedProfileUser = users.firstOrNull { it.id == dest.userId }
                            ?: User(id = dest.userId, name = row.actorName?.takeIf { it.isNotBlank() } ?: "Member")
                        showNotificationCenter = false
                    }
                    is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.IncomingOrActiveCall -> {
                        val callerId = dest.callerId.orEmpty()
                        if (callerId.isNotBlank()) {
                            val partnerUser = users.firstOrNull { it.id == callerId } ?: User(
                                id = callerId,
                                name = dest.callerName?.takeIf { it.isNotBlank() } ?: "EchoTalk Member"
                            )
                            callController.startOutgoingCall(partnerUser, CallType.AUDIO)
                        }
                        showNotificationCenter = false
                    }
                    co.znxdnd.echotalk.core.navigation.DeepLinkDestination.Verification -> {
                        showBlueTickVerification = true
                        showNotificationCenter = false
                    }
                    is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.ForumTopic -> {
                        forumInitialTopicId = dest.topicId
                        showForumsOverlay = true
                        showNotificationCenter = false
                    }
                    is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.Letters -> {
                        letterInitialPartnerId = dest.partnerId
                        showLettersOverlay = true
                        showNotificationCenter = false
                    }
                    is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.Community -> {
                        communityInitialId = dest.communityId
                        showCommunitiesOverlay = true
                        showNotificationCenter = false
                    }
                    else -> {
                        showNotificationCenter = false
                    }
                }
            }

            val notificationPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { /* User decision respected gracefully */ }

            val callPermissionsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                val permanentlyDenied = results.mapValues { (perm, granted) ->
                    !granted && !ActivityCompat.shouldShowRequestPermissionRationale(this@MainActivity, perm)
                }
                callController.onPermissionsResult(results, permanentlyDenied)
            }

            LaunchedEffect(pendingCallPermissions) {
                val perms = pendingCallPermissions
                if (!perms.isNullOrEmpty()) {
                    callController.onPermissionPromptLaunched()
                    callPermissionsLauncher.launch(perms.toTypedArray())
                }
            }

            var openedTimeCapsuleCount by remember { mutableStateOf(0) }
            var pendingQuietInvite by remember { mutableStateOf<co.znxdnd.echotalk.data.experience.QuietRoomSession?>(null) }
            var activeQuietSession by remember { mutableStateOf<co.znxdnd.echotalk.data.experience.QuietRoomSession?>(null) }
            val expSettingsRepo = remember { co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository.getInstance(this@MainActivity) }
            val expFeaturesRepo = remember { co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository.getInstance() }
            val mainScope = rememberCoroutineScope()

            LaunchedEffect(currentUser.id) {
                if (currentUser.id.isNotBlank()) {
                    onboardingManager.evaluateOnboarding(currentUser.id)
                    expSettingsRepo.load()
                    mainScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching {
                            co.znxdnd.echotalk.ui.screens.profile.prefetchOwnProfile(currentUser)
                        }
                    }
                    val opened = expFeaturesRepo.openDueTimeCapsulesOncePerSession().getOrDefault(0)
                    if (opened > 0) {
                        openedTimeCapsuleCount = opened
                    }
                    val quietOn = co.znxdnd.echotalk.data.experience.ExperienceFeatureRules.isEnabled(
                        expSettingsRepo.toggles.value,
                        co.znxdnd.echotalk.data.experience.ExperienceToggleKeys.QUIET_ROOM_INVITES
                    )
                    if (quietOn) {
                        val currentQuiets = expFeaturesRepo.currentQuietRooms().getOrDefault(emptyList())
                        val incomingInvite = currentQuiets.firstOrNull { it.status == "invited" && !it.iAmHost }
                        if (incomingInvite != null) {
                            pendingQuietInvite = incomingInvite
                        }
                    }
                } else {
                    co.znxdnd.echotalk.ui.screens.profile.ProfileSnapshotCache.shared.clear()
                    onboardingManager.evaluateOnboarding(null)
                    openedTimeCapsuleCount = 0
                    pendingQuietInvite = null
                    activeQuietSession = null
                }
            }

            LaunchedEffect(onboardingState) {
                when (onboardingState) {
                    is co.znxdnd.echotalk.auth.OnboardingState.AuthenticationRequired -> {
                        // Reset all active navigation tabs, dialogs, and overlays on logout / signed-out state
                        currentTab = NavTab.DISCOVER
                        showSettingsDialog = false
                        showSoundscapeDialog = false
                        showVaultDialog = false
                        showSafetyVaultScreen = false
                        activeSafetyCaseId = null
                        showPasscodeDialog = false
                        showEditProfileDialog = false
                        showCompanionStudio = false
                        selectedProfileUser = null
                        challengeGameId = null
                        challengeOpponent = null
                        showUserGuideScreen = false
                        acknowledgedWarningUid = null
                        showNotificationCenter = false
                        showNotificationSettings = false
                        showBlueTickVerification = false
                        showVerificationReview = false
                        showForumsOverlay = false
                        showLettersOverlay = false
                        showCommunitiesOverlay = false
                        showSearchOverlay = false
                        showMomentsOverlay = false
                        momentsHighlightedId = null
                        showCollectionsOverlay = false
                        selectedCollection = null
                        showLanguageSettingsOverlay = false
                        showLanguagePartnersOverlay = false
                        showDraftsOverlay = false
                        showSupportScreen = false
                        showSafetyCenterScreen = false
                        showRestrictionAppeal = false
                        showPrivacyDataScreen = false
                        NotificationRealtime.getInstance(this@MainActivity).stop()
                        NotificationRepository.getInstance().clearSessionState()
                    }
                    is co.znxdnd.echotalk.auth.OnboardingState.Completed -> {
                        NotificationRealtime.getInstance(this@MainActivity).startForSignedInUser(currentUser.id)
                        if (SupabaseConfig.isConfigured &&
                            !repository.isPreSignInPreviewSession.value &&
                            repository.sessionMode.value == SessionMode.AUTHENTICATED
                        ) {
                            repository.hydrateFromSupabase()
                            FcmNotificationManager.syncCurrentTokenToBackend()
                            SupabaseSocialRepository.getInstance().startGlobalPresence(
                                ghostMode = repository.settings.value.ghostMode,
                                showOnlineStatus = repository.settings.value.onlineStatus
                            )
                            callController.startIncomingCallListenerIfSignedIn()
                            co.znxdnd.echotalk.data.repository.StoriesRepository.getInstance(this@MainActivity)
                                .sweepExpiredStories()
                            co.znxdnd.echotalk.data.stories.StoryCleanup.runCleanupIfNeeded(this@MainActivity)
                            co.znxdnd.echotalk.translation.OfflineTranslationManager
                                .getInstance(this@MainActivity)
                                .queueDefaultPacksOnSignIn(repository.settings.value.allowMobileDataTranslationPacks)
                            evaluateThemeSchedule()
                            co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder
                                .hydrate(this@MainActivity) { currentUser.id }
                            lifecycleScope.launch {
                                co.znxdnd.echotalk.premium.PremiumRepository
                                    .getOrInit(co.znxdnd.echotalk.premium.DataStorePremiumCache.getInstance(this@MainActivity))
                                    .refresh()
                            }
                        }
                        handleLaunchIntentExtras(intent)
                        companionController.onAppEvent(CompanionAppEvent.AppOpened)
                    }
                    else -> Unit
                }
            }

            LaunchedEffect(pendingNotificationPartnerId, onboardingState) {
                val partnerId = pendingNotificationPartnerId
                if (!partnerId.isNullOrBlank() && onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                    repository.setActiveRoom(null)
                    repository.setActivePartner(partnerId)
                    currentTab = NavTab.DMS
                    pendingNotificationPartnerId = null
                }
            }

            LaunchedEffect(pendingOpenFriendRequests, onboardingState) {
                if (pendingOpenFriendRequests && onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                    repository.setActiveRoom(null)
                    repository.setActivePartner(null)
                    currentTab = NavTab.DMS
                    pendingOpenFriendRequests = false
                }
            }

            LaunchedEffect(pendingNotificationRoomId, onboardingState) {
                val roomId = pendingNotificationRoomId
                if (!roomId.isNullOrBlank() && onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                    repository.setActivePartner(null)
                    repository.setActiveRoom(roomId)
                    currentTab = NavTab.ROOMS
                    pendingNotificationRoomId = null
                }
            }

            LaunchedEffect(pendingNotificationProfileId, onboardingState) {
                val profileId = pendingNotificationProfileId
                if (!profileId.isNullOrBlank() && onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                    selectedProfileUser = users.firstOrNull { it.id == profileId }
                        ?: User(id = profileId, name = "Member")
                    pendingNotificationProfileId = null
                }
            }

            LaunchedEffect(pendingNotificationProfileUsername, onboardingState) {
                val handle = pendingNotificationProfileUsername
                if (!handle.isNullOrBlank() && onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                    val localMatch = users.firstOrNull {
                        co.znxdnd.echotalk.ui.screens.profile.UsernameRules.normalize(it.handle) == handle
                    }
                    if (localMatch != null) {
                        selectedProfileUser = localMatch
                    } else {
                        val found = co.znxdnd.echotalk.ui.components.defaultFindPeopleRpc(handle, 5)
                            .getOrNull()
                            ?.firstOrNull {
                                co.znxdnd.echotalk.ui.screens.profile.UsernameRules.normalize(it.username.orEmpty()) == handle
                            }
                        if (found != null) {
                            selectedProfileUser = User(
                                id = found.id,
                                name = found.displayName,
                                handle = found.username.orEmpty(),
                                avatarUrl = found.avatarUrl,
                                isVerified = found.isVerified
                            )
                        }
                    }
                    pendingNotificationProfileUsername = null
                }
            }

            LaunchedEffect(currentTab) {
                if (!repository.isOwnerPreviewActive()) {
                    personalizationManager.setLastSelectedTab(currentTab.id)
                }
                if (onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                    companionController.onAppEvent(CompanionAppEvent.ScreenChanged(currentTab.id))
                }
            }

            LaunchedEffect(activeRoomId) {
                if (!activeRoomId.isNullOrBlank()) {
                    companionController.onAppEvent(CompanionAppEvent.RoomJoined(activeRoomId!!))
                }
            }

            LaunchedEffect(callUiState.state) {
                if (callUiState.state == CallState.CONNECTED) {
                    companionController.onAppEvent(CompanionAppEvent.CallConnected)
                }
            }

            LaunchedEffect(isHydratingRemote) {
                companionController.onAppEvent(CompanionAppEvent.OperationLoading(isHydratingRemote))
            }

            LaunchedEffect(activePartnerId) {
                if (!repository.isOwnerPreviewActive()) {
                    activePartnerId?.let { partnerId ->
                        personalizationManager.recordConversationOpened(partnerId)
                    }
                }
            }

            LaunchedEffect(appSettings.keepMusicPlayingInBackground) {
                co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance()
                    .setKeepPlayingInBackground(appSettings.keepMusicPlayingInBackground)
            }

            LaunchedEffect(onboardingState, currentUser.id) {
                co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().attachContext(
                    context = this@MainActivity,
                    currentUserIdProvider = {
                        repository.resolveCanonicalAccountId() ?: repository.currentUser.value.id
                    },
                    currentUserNameProvider = { repository.currentUser.value.name },
                    syncBroadcaster = { event -> repository.broadcastMusicSync(event) }
                )
            }

            LaunchedEffect(callUiState.isIncomingVisible, callUiState.isModalVisible) {
                if (callUiState.isIncomingVisible || callUiState.isModalVisible) {
                    co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().onVoiceRecordingOrCallStarted()
                }
            }

            EchoTalkTheme(theme = activeTheme) {
                CompositionLocalProvider(
                    co.znxdnd.echotalk.ui.layout.LocalAdaptiveLayout provides adaptiveLayout
                ) {
                val themeColors = ThemeManager.colors
                SideEffect {
                    val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                    insetsController.isAppearanceLightStatusBars = !themeColors.isDark
                    insetsController.isAppearanceLightNavigationBars = !themeColors.isDark
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    themeColors.artworkResId?.let { artworkRes ->
                        SpecialArtworkBackground(
                            artworkResId = artworkRes,
                            veilTop = themeColors.artworkVeilTop,
                            veilBottom = themeColors.artworkVeilBottom,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (themeColors.isAuroraPulse) {
                        AuroraPulseLivingBackground(modifier = Modifier.fillMaxSize())
                    } else if (themeColors.isMintGlowLive) {
                        MintGlowSmokeBackground(modifier = Modifier.fillMaxSize())
                    }
                    if (onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                        EmbeddedYouTubeAudioHost()
                    }
                    when {
                        showUserGuideScreen -> {
                            GuideHubScreen(
                                onBack = { showUserGuideScreen = false },
                                onOpenSupport = { showSupportScreen = true }
                            )
                        }
                    onboardingState is co.znxdnd.echotalk.auth.OnboardingState.AuthenticationRequired -> {
                        AuthScreen(
                            onAuthSuccess = { uid ->
                                val sbUser = SupabaseAuthService.getInstance(this@MainActivity).currentUser.value
                                val fbUser = try { FirebaseAuth.getInstance().currentUser } catch (_: Throwable) { null }
                                val activeManagerUid = authManager.resolveActiveUserId()
                                val resolvedUid = sbUser?.id
                                    ?: activeManagerUid?.takeIf { it.isNotBlank() }
                                    ?: fbUser?.uid
                                    ?: uid
                                val alreadyActivated =
                                    resolvedUid.isNotBlank() &&
                                        repository.resolveCanonicalAccountId() == resolvedUid &&
                                        repository.sessionMode.value == co.znxdnd.echotalk.data.repository.SessionMode.AUTHENTICATED
                                if (!alreadyActivated) {
                                    when {
                                        sbUser != null -> {
                                            repository.activateAuthenticatedSession(
                                                canonicalUid = sbUser.id,
                                                initialUser = User(
                                                    id = sbUser.id,
                                                    name = sbUser.displayName?.ifBlank { "EchoTalker" } ?: "EchoTalker",
                                                    role = "member"
                                                ),
                                                firebaseUid = fbUser?.uid
                                            )
                                            repository.hydrateFromSupabase()
                                        }
                                        fbUser != null -> {
                                            repository.activateAuthenticatedSession(
                                                canonicalUid = resolvedUid,
                                                initialUser = User(
                                                    id = resolvedUid,
                                                    name = fbUser.displayName?.ifBlank { "EchoTalker" } ?: "EchoTalker",
                                                    role = "member"
                                                ),
                                                firebaseUid = fbUser.uid
                                            )
                                        }
                                        uid.isNotBlank() -> {
                                            repository.activateAuthenticatedSession(canonicalUid = uid)
                                        }
                                    }
                                } else if (sbUser != null) {
                                    repository.hydrateFromSupabase()
                                }
                                onboardingManager.evaluateOnboarding(resolvedUid)
                            },
                            onPreSignInPreviewSuccess = { uid ->
                                if (BuildConfig.DEBUG) {
                                    onboardingManager.enterPreSignInPreview(uid)
                                }
                            }
                        )
                    }
                    onboardingState is co.znxdnd.echotalk.auth.OnboardingState.CheckingAccount ||
                    onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .echoScreenBackground(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Connecting to EchoTalks...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    accountState in setOf("disabled_under_review", "permanently_blocked") ||
                        (accountState == "warned" && acknowledgedWarningUid != currentUser.id) -> {
                        val restrictScope = rememberCoroutineScope()
                        RestrictionScreen(
                            accountState = accountState,
                            onRefreshState = {
                                onboardingManager.refreshAccountState()
                            },
                            onContinueAfterWarning = {
                                acknowledgedWarningUid = currentUser.id
                            },
                            onSignOut = {
                                restrictScope.launch {
                                    authManager.signOutSuspend()
                                }
                            }
                        )
                    }
                    onboardingState is co.znxdnd.echotalk.auth.OnboardingState.ProfileSetup ||
                    onboardingState is co.znxdnd.echotalk.auth.OnboardingState.NeedsProfileSetup -> {
                        val targetUid = when (val s = onboardingState) {
                            is co.znxdnd.echotalk.auth.OnboardingState.ProfileSetup -> s.userId
                            is co.znxdnd.echotalk.auth.OnboardingState.NeedsProfileSetup -> s.userId
                            else -> currentUser.id
                        }
                        ProfileSetupScreen(
                            repository = repository,
                            onComplete = {
                                onboardingManager.setLocalProfileCompleted(targetUid, true)
                                onboardingManager.evaluateOnboarding(targetUid)
                            }
                        )
                    }
                    onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Guide ||
                    onboardingState is co.znxdnd.echotalk.auth.OnboardingState.InProgress -> {
                        val targetUid = when (val s = onboardingState) {
                            is co.znxdnd.echotalk.auth.OnboardingState.Guide -> s.userId
                            is co.znxdnd.echotalk.auth.OnboardingState.InProgress -> s.userId
                            else -> currentUser.id
                        }
                        val onboardingViewModel: OnboardingViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
                        OnboardingScreen(
                            viewModel = onboardingViewModel,
                            onFinish = {
                                onboardingManager.evaluateOnboarding(targetUid)
                            }
                        )
                    }
                    onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completing -> {
                        val targetUid = (onboardingState as co.znxdnd.echotalk.auth.OnboardingState.Completing).userId
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .echoScreenBackground(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Finalizing your setup...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                if (BuildConfig.DEBUG) {
                                    Spacer(modifier = Modifier.height(20.dp))
                                    TextButton(
                                        onClick = { onboardingManager.emergencyEnterApp(targetUid) }
                                    ) {
                                        Text(
                                            text = "Taking too long? Enter EchoTalks",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                    onboardingState is co.znxdnd.echotalk.auth.OnboardingState.RecoverableError -> {
                        val errorState = onboardingState as co.znxdnd.echotalk.auth.OnboardingState.RecoverableError
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .echoScreenBackground(),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .padding(16.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 6.dp,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Setup Notice",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = errorState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Button(
                                        onClick = { onboardingManager.recoverFromStuckState(errorState.userId) },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Resume Setup")
                                    }
                                    if (BuildConfig.DEBUG && errorState.canContinueToApp) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = { onboardingManager.emergencyEnterApp(errorState.userId) },
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Enter EchoTalks")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                        val imeBottomPx = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)
                        val navBottomPx = WindowInsets.navigationBars.getBottom(androidx.compose.ui.platform.LocalDensity.current)
                        val isKeyboardOpen = imeBottomPx > navBottomPx + 8
                        val customNavLayout by co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder.navLayout.collectAsState()
                        val hasCustomNavLayout by co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder.hasCustomNavLayout.collectAsState()
                        val navBarClearanceHeight = if (hasCustomNavLayout && customNavLayout.items.isNotEmpty()) {
                            customNavLayout.navSize().barHeight + 12.dp
                        } else {
                            // Default floating pill bar is 62.dp + 12.dp vertical padding = 74.dp, plus 10.dp breathing space
                            84.dp
                        }
                        val navBarScreenMemory = remember {
                            co.znxdnd.echotalk.ui.components.NavBarScreenMemory()
                        }
                        val navBarKeyboardController = remember {
                            co.znxdnd.echotalk.ui.components.KeyboardNavBarController()
                        }
                        val navBarDoubleTapDetector = remember {
                            co.znxdnd.echotalk.ui.components.DoubleTapScrollDetector()
                        }
                        val navBarView = androidx.compose.ui.platform.LocalView.current
                        val navBarHapticsEnabled = remember(navBarView) {
                            co.znxdnd.echotalk.utils.EchoHapticManager.getInstance(navBarView.context).isVibrationEnabled
                        }
                        val navBarVisibility = remember {
                            co.znxdnd.echotalk.ui.components.NavBarVisibility(
                                onVisibilityChanged = { visible ->
                                    navBarScreenMemory.record(currentTab.id, visible)
                                    co.znxdnd.echotalk.ui.components.performNavToggleHaptic(
                                        view = navBarView,
                                        hapticsEnabled = navBarHapticsEnabled
                                    )
                                }
                            )
                        }
                        LaunchedEffect(currentTab.id) {
                            navBarScreenMemory.switchScreen(currentTab.id, navBarVisibility)
                        }
                        LaunchedEffect(isKeyboardOpen, currentTab) {
                            navBarKeyboardController.onKeyboardChanged(
                                isKeyboardOpen = isKeyboardOpen,
                                inChat = currentTab == NavTab.DMS,
                                visibility = navBarVisibility
                            )
                        }
                        val animatedBottomClearance = co.znxdnd.echotalk.ui.components.animatedNavBarBottomPadding(
                            isBarVisible = navBarVisibility.isVisible,
                            barHeight = navBarClearanceHeight,
                            navBarInset = navBarBottomInset
                        )
                        val floatingBarClearance = if (
                            isImmersive ||
                            isKeyboardOpen ||
                            adaptiveLayout.navigationMode != AdaptiveNavigationMode.BOTTOM_BAR
                        ) {
                            0.dp
                        } else {
                            animatedBottomClearance
                        }

                        CompositionLocalProvider(LocalFloatingBottomBarClearance provides floatingBarClearance) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .echoScreenBackground()
                                    .pointerInput(companionController, companionUiState.isCompanionEnabled) {
                                        if (!companionUiState.isCompanionEnabled) return@pointerInput
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                val primary = event.changes.firstOrNull() ?: continue
                                                val touchType = when (event.type) {
                                                    PointerEventType.Press -> TouchInteractionType.PRESS
                                                    PointerEventType.Move -> TouchInteractionType.DRAG_MOVE
                                                    PointerEventType.Release -> TouchInteractionType.RELEASE
                                                    else -> null
                                                }
                                                if (touchType != null) {
                                                    val delta = primary.position - primary.previousPosition
                                                    companionController.onUserPointerEvent(
                                                        TouchEventData(
                                                            type = touchType,
                                                            position = TouchPosition(primary.position.x, primary.position.y),
                                                            deltaX = delta.x,
                                                            deltaY = delta.y
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                            ) {
                                Scaffold(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .nestedScroll(navBarVisibility.nestedScrollConnection),
                                    containerColor = echoScaffoldContainerColor(),
                                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                    topBar = {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .windowInsetsPadding(
                                                    WindowInsets.statusBars
                                                        .union(WindowInsets.displayCutout)
                                                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                                                )
                                        ) {
                                            if (ownerPreviewSession != null) {
                                                OwnerPreviewBanner(
                                                    targetUser = currentUser,
                                                    onExit = { repository.exitOwnerPreview() }
                                                )
                                            }
                                            if (!isImmersive) {
                                                TopBar(
                                                    currentUser = currentUser,
                                                    onOpenSettings = { showSettingsDialog = true },
                                                    onOpenSoundscapes = { showSoundscapeDialog = true },
                                                    onOpenVault = { showVaultDialog = true },
                                                    onTriggerBackdoor = { if (BuildConfig.DEBUG) showPasscodeDialog = true },
                                                    notificationUnreadTotal = notificationUnreadTotal,
                                                    onOpenNotifications = { showNotificationCenter = true },
                                                    onOpenSearch = { showSearchOverlay = true },
                                                    onOpenExploreHub = { showQuickExploreSheet = true },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                ) { innerPadding ->
                                    val immersiveTopPad = if (isImmersive) {
                                        WindowInsets.statusBars
                                            .union(WindowInsets.displayCutout)
                                            .asPaddingValues()
                                            .calculateTopPadding()
                                    } else {
                                        innerPadding.calculateTopPadding()
                                    }
                                    val immersiveBottomPad = if (isImmersive) navBarBottomInset else 0.dp
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .windowInsetsPadding(
                                                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                                            )
                                    ) {
                                        if (!isImmersive && adaptiveLayout.navigationMode != AdaptiveNavigationMode.BOTTOM_BAR) {
                                            AdaptiveNavigationRail(
                                                activeTab = currentTab,
                                                onTabSelected = { tab ->
                                                    currentTab = tab
                                                    challengeGameId = null
                                                },
                                                mode = adaptiveLayout.navigationMode,
                                                dmBadgeCount = notificationUnreadTotal,
                                                currentUser = currentUser
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .padding(
                                                    top = immersiveTopPad,
                                                    bottom = immersiveBottomPad
                                                )
                                                .then(
                                                    if (isImmersive) {
                                                        Modifier.consumeWindowInsets(
                                                            WindowInsets.statusBars.union(WindowInsets(bottom = immersiveBottomPad))
                                                        )
                                                    } else Modifier
                                                )
                                        ) {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            OfflineStatusBanner(
                                                visible = showOfflineBanner || isAuthReconnecting,
                                                isReconnecting = isHydratingRemote || isAuthReconnecting,
                                                canRetryWhileReconnecting = isAuthReconnecting && !isRetryingAuthSync && !isHydratingRemote,
                                                onRetry = {
                                                    connectivityWatcher.refreshStatus()
                                                    mainScope.launch { authManager.retrySupabaseSyncFromMemory() }
                                                    repository.hydrateFromSupabase()
                                                }
                                            )
                                            if (openedTimeCapsuleCount > 0) {
                                                androidx.compose.material3.Surface(
                                                    onClick = {
                                                        openedTimeCapsuleCount = 0
                                                        showLettersOverlay = true
                                                    },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                                        .testTag("time_capsule_opened_banner")
                                                ) {
                                                    androidx.compose.material3.Text(
                                                        text = "A time capsule has opened. It's in your letters.",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                                    )
                                                }
                                            }
                                            pendingQuietInvite?.let { invite ->
                                                co.znxdnd.echotalk.ui.screens.experience.QuietRoomInvitationCard(
                                                    session = invite,
                                                    onAccept = {
                                                        mainScope.launch {
                                                            expFeaturesRepo.respondQuietRoom(invite.id, accept = true)
                                                                .onSuccess {
                                                                    pendingQuietInvite = null
                                                                    activeQuietSession = invite.copy(status = "active")
                                                                }
                                                        }
                                                    },
                                                    onDecline = {
                                                        mainScope.launch {
                                                            expFeaturesRepo.respondQuietRoom(invite.id, accept = false)
                                                            pendingQuietInvite = null
                                                        }
                                                    },
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                                )
                                            }
                                            AnimatedContent(
                                                modifier = Modifier.weight(1f),
                                                targetState = currentTab,
                                            transitionSpec = {
                                                val fromIdx = NavTab.allTabs.indexOf(initialState)
                                                val toIdx = NavTab.allTabs.indexOf(targetState)
                                                EchoAnimations.smoothSwitchSpec<NavTab>(isForward = toIdx >= fromIdx).invoke(this)
                                            },
                                            label = "TabSwitch"
                                        ) { tab ->
                                            when (tab) {
                                                NavTab.DISCOVER -> {
                                                    DiscoverScreen(
                                                        repository = repository,
                                                        onStartDM = { user ->
                                                            repository.setActivePartner(user.id)
                                                            currentTab = NavTab.DMS
                                                        },
                                                        onViewProfile = { user ->
                                                            selectedProfileUser = user
                                                        },
                                                        onLaunchGameChallenge = { gameId, oppName ->
                                                            challengeGameId = gameId
                                                            challengeOpponent = oppName
                                                            currentTab = NavTab.ARCADE
                                                        },
                                                        onOpenCollections = { showCollectionsOverlay = true },
                                                        onOpenLanguagePartners = { showLanguagePartnersOverlay = true },
                                                        onOpenMoments = { highlightId ->
                                                            momentsHighlightedId = highlightId
                                                            showMomentsOverlay = true
                                                        },
                                                        onOpenTopic = { topicId ->
                                                            forumInitialTopicId = topicId
                                                            showForumsOverlay = true
                                                        },
                                                        onOpenLetter = { partnerOrLetterId ->
                                                            letterInitialPartnerId = partnerOrLetterId
                                                            showLettersOverlay = true
                                                        },
                                                        onOpenSafetyCenter = { showSafetyCenterScreen = true }
                                                    )
                                                }
                                                NavTab.ROOMS -> {
                                                    RoomsScreen(
                                                        repository = repository,
                                                        onOpenSafetyCenter = { showSafetyCenterScreen = true },
                                                        onOpenPremium = {
                                                            settingsInitialCategory = "premium"
                                                            showSettingsDialog = true
                                                        }
                                                    )
                                                }
                                                NavTab.DMS -> {
                                                    DMsScreen(
                                                        repository = repository,
                                                        onLaunchGameChallenge = { gameId, oppName ->
                                                            challengeGameId = gameId
                                                            challengeOpponent = oppName
                                                            currentTab = NavTab.ARCADE
                                                        },
                                                        onViewProfile = { user ->
                                                            selectedProfileUser = user
                                                        },
                                                        aiService = aiService,
                                                        onOpenSafetyCenter = { showSafetyCenterScreen = true },
                                                        onOpenPremium = {
                                                            settingsInitialCategory = "premium"
                                                            showSettingsDialog = true
                                                        }
                                                    )
                                                }
                                                NavTab.AI -> {
                                                    GeminiChatScreen(
                                                        onNavigateToTab = { tab ->
                                                            currentTab = tab
                                                            challengeGameId = null
                                                        },
                                                        onStartDMWithDraft = { userId, draft ->
                                                            if (draft.isNotBlank()) {
                                                                personalizationManager.saveDmDraft(userId, draft)
                                                            }
                                                            repository.setActivePartner(userId)
                                                            currentTab = NavTab.DMS
                                                        },
                                                        onOpenSoundscapes = { showSoundscapeDialog = true },
                                                        onOpenVault = { showVaultDialog = true },
                                                        onLaunchGame = { gameId ->
                                                            challengeGameId = gameId
                                                            challengeOpponent = "Friend"
                                                            currentTab = NavTab.ARCADE
                                                        }
                                                    )
                                                }
                                                NavTab.ARCADE -> {
                                                    GamesScreen(
                                                        repository = repository,
                                                        initialGameId = challengeGameId,
                                                        opponentName = challengeOpponent
                                                    )
                                                }
                                                NavTab.PROFILE -> {
                                                    ProfileScreen(
                                                        repository = repository,
                                                        onOpenVault = { showVaultDialog = true },
                                                        onOpenSoundscapes = { showSoundscapeDialog = true },
                                                        onTriggerBackdoor = { if (BuildConfig.DEBUG) showPasscodeDialog = true },
                                                        onOpenVerification = { showBlueTickVerification = true },
                                                        onOpenSetupPreferences = {
                                                            onboardingManager.openProfilePreferencesSetup(currentUser.id)
                                                        },
                                                        onOpenPremium = {
                                                            settingsInitialCategory = "premium"
                                                            showSettingsDialog = true
                                                        },
                                                        onOpenSavedMessages = { showCollectionsOverlay = true },
                                                        onViewScannedProfile = { scanned -> selectedProfileUser = scanned }
                                                    )
                                                }
                                                NavTab.SETTINGS -> {
                                                    SettingsScreen(
                                                        repository = repository,
                                                        onTriggerBackdoor = { if (BuildConfig.DEBUG) showPasscodeDialog = true },
                                                        onOpenVault = { showVaultDialog = true },
                                                        onOpenSafetyVault = { showSafetyVaultScreen = true },
                                                        onDismiss = { currentTab = NavTab.DISCOVER },
                                                        onOpenEditProfile = { showEditProfileDialog = true },
                                                        onReplayOnboarding = {
                                                            onboardingManager.replayOnboarding(currentUser.id)
                                                        },
                                                        onOpenUserGuide = { showUserGuideScreen = true },
                                                        onOpenBlueTickVerification = { showBlueTickVerification = true },
                                                        onOpenVerificationReview = { showVerificationReview = true },
                                                        onOpenNotificationSettings = { showNotificationSettings = true },
                                                        onOpenCollections = { showCollectionsOverlay = true },
                                                        onOpenLanguages = { showLanguageSettingsOverlay = true },
                                                        onOpenDrafts = { showDraftsOverlay = true },
                                                        onOpenSupport = { showSupportScreen = true },
                                                        onOpenSafetyCenter = { showSafetyCenterScreen = true },
                                                        onOpenPrivacyData = { showPrivacyDataScreen = true },
                                                        requestDeleteAccountKey = settingsDeleteRequestKey
                                                    )
                                                }
                                            }
                                        }
                                        }
                                        }
                                    }
                                }

                                // Overlapping frosted glass floating BottomNavBar (hidden cleanly when keyboard is open or side rail is used)
                                val showFloatingBottomBar = !isImmersive &&
                                    !isKeyboardOpen &&
                                    adaptiveLayout.navigationMode == AdaptiveNavigationMode.BOTTOM_BAR
                                val activeTourTargetTab = if (tourState.isVisible && !tourState.showCelebration) {
                                    tourFocusTabForStep(tourState.stepIndex)
                                } else {
                                    null
                                }
                                AnimatedVisibility(
                                    visible = showFloatingBottomBar && navBarVisibility.isVisible,
                                    enter = slideInVertically(
                                        initialOffsetY = { fullHeight -> fullHeight + 24 },
                                        animationSpec = androidx.compose.animation.core.spring(
                                            dampingRatio = 0.72f,
                                            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                                        )
                                    ) + scaleIn(
                                        initialScale = 0.90f,
                                        animationSpec = androidx.compose.animation.core.spring(
                                            dampingRatio = 0.72f,
                                            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                                        )
                                    ) + fadeIn(
                                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 160)
                                    ),
                                    exit = slideOutVertically(
                                        targetOffsetY = { fullHeight -> fullHeight + 24 },
                                        animationSpec = androidx.compose.animation.core.spring(
                                            dampingRatio = 0.88f,
                                            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                        )
                                    ) + scaleOut(
                                        targetScale = 0.92f,
                                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 150)
                                    ) + fadeOut(
                                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 130)
                                    ),
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                ) {
                                    BottomNavBar(
                                        activeTab = currentTab,
                                        onTabSelected = { tab ->
                                            currentTab = tab
                                            challengeGameId = null
                                        },
                                        dmBadgeCount = notificationUnreadTotal,
                                        currentUser = currentUser,
                                        tourFocusTab = activeTourTargetTab,
                                        onTabBoundsChanged = { tab, rect ->
                                            tourTabBounds[tab] = rect
                                        },
                                        onHideBar = {
                                            navBarVisibility.hide()
                                        },
                                        onDoubleTapActiveTab = { tab ->
                                            if (navBarDoubleTapDetector.registerTap(tab.id, isAlreadyActive = true)) {
                                                repository.triggerScrollToTop(tab.id)
                                            }
                                        }
                                    )
                                }
                                if (showFloatingBottomBar && !navBarVisibility.isVisible) {
                                    val showHiddenUnreadDot = co.znxdnd.echotalk.ui.components.hasHiddenTabUnread(
                                        activeTabId = currentTab.id,
                                        unreadByTabId = mapOf(NavTab.DMS.id to notificationUnreadTotal)
                                    )
                                    co.znxdnd.echotalk.ui.components.NavBarRevealHandle(
                                        onShowBar = { navBarVisibility.show() },
                                        showUnreadDot = showHiddenUnreadDot,
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }

                                // Non-blocking draggable Living Companion Overlay
                                val hasBlockingOverlay = showSettingsDialog ||
                                    showSoundscapeDialog ||
                                    showSafetyVaultScreen ||
                                    showVaultDialog ||
                                    showPasscodeDialog ||
                                    showEditProfileDialog ||
                                    showCompanionStudio ||
                                    showNotificationCenter ||
                                    showNotificationSettings ||
                                    showBlueTickVerification ||
                                    showVerificationReview ||
                                    showForumsOverlay ||
                                    showLettersOverlay ||
                                    showCommunitiesOverlay ||
                                    showSearchOverlay ||
                                    showMomentsOverlay ||
                                    showCollectionsOverlay ||
                                    showLanguageSettingsOverlay ||
                                    showLanguagePartnersOverlay ||
                                    showDraftsOverlay ||
                                    showSupportScreen ||
                                    showSafetyCenterScreen ||
                                    showRestrictionAppeal ||
                                    showPrivacyDataScreen ||
                                    showQuickExploreSheet ||
                                    selectedProfileUser != null ||
                                    callUiState.isIncomingVisible ||
                                    callUiState.isModalVisible

                                if (companionUiState.isCompanionEnabled &&
                                    !callUiState.isIncomingVisible &&
                                    !callUiState.isModalVisible &&
                                    !adaptiveLayout.isShortAndNarrow
                                ) {
                                    FloatingLivingCompanionOverlay(
                                        controller = companionController,
                                        isImmersiveScreen = isImmersive,
                                        isPaused = hasBlockingOverlay || !companionUiState.isVisible || !companionUiState.isForegrounded,
                                        onOpenStudio = { showCompanionStudio = true }
                                    )
                                }

                                val miniPlayerBottomPad = if (adaptiveLayout.navigationMode == AdaptiveNavigationMode.BOTTOM_BAR) {
                                    floatingBarClearance + 6.dp
                                } else {
                                    14.dp + navBarBottomInset
                                }
                                var showFullMusicPlayer by remember { mutableStateOf(false) }
                                var askedMusicNotifRationale by remember { mutableStateOf(false) }
                                var showMusicNotifRationale by remember { mutableStateOf(false) }
                                val musicNotifTrigger by remember {
                                    co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance()
                                        .playbackState
                                        .map { state ->
                                            Triple(
                                                state.activeTrack?.videoId,
                                                state.isPlaying,
                                                state.activeTrack?.isOnlineOnly ?: false
                                            )
                                        }
                                        .distinctUntilChanged()
                                }.collectAsState(initial = Triple<String?, Boolean, Boolean>(null, false, false))
                                LaunchedEffect(musicNotifTrigger.first, musicNotifTrigger.second, musicNotifTrigger.third) {
                                    val (videoId, isPlaying, isOnlineOnly) = musicNotifTrigger
                                    if (!askedMusicNotifRationale &&
                                        isPlaying &&
                                        videoId != null &&
                                        !isOnlineOnly &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        androidx.core.content.ContextCompat.checkSelfPermission(
                                            this@MainActivity,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                                    ) {
                                        askedMusicNotifRationale = true
                                        showMusicNotifRationale = true
                                    }
                                }
                                val openMusicConversation: (String?) -> Unit = { convOrPartnerId ->
                                    if (!convOrPartnerId.isNullOrBlank()) {
                                        val matchedPartner = users.firstOrNull {
                                            it.id == convOrPartnerId || repository.resolveMusicSyncConversationId(it.id) == convOrPartnerId
                                        }
                                        if (matchedPartner != null) {
                                            repository.setActivePartner(matchedPartner.id)
                                        }
                                    }
                                    currentTab = NavTab.DMS
                                }
                                FloatingMusicMiniPlayer(
                                    visible = !isImmersive &&
                                        !isKeyboardOpen &&
                                        !hasBlockingOverlay &&
                                        !isAppLocked &&
                                        !adaptiveLayout.isShortAndNarrow,
                                    onOpenConversation = openMusicConversation,
                                    onOpenFullPlayer = { showFullMusicPlayer = true },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = miniPlayerBottomPad)
                                )
                                if (showFullMusicPlayer) {
                                    co.znxdnd.echotalk.ui.components.FullMusicPlayerPage(
                                        onDismiss = { showFullMusicPlayer = false },
                                        onOpenConversation = openMusicConversation
                                    )
                                }
                                if (showMusicNotifRationale) {
                                    PermissionRationaleDialog(
                                        title = "Lock-screen music controls",
                                        body = "Show music controls when the screen is locked.",
                                        continueTestTag = "music_notif_rationale_allow_button",
                                        dismissTestTag = "music_notif_rationale_dismiss_button",
                                        onContinue = {
                                            showMusicNotifRationale = false
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        },
                                        onDismiss = { showMusicNotifRationale = false }
                                    )
                                }

                                InAppBannerHost(
                                    activePartnerId = activePartnerId,
                                    activeRoomId = activeRoomId,
                                    onOpenNotification = { handleNotificationTarget(it) },
                                    modifier = Modifier.align(Alignment.TopCenter)
                                )
                            }

                // Global Modals
                if (BuildConfig.DEBUG && showPasscodeDialog) {
                    PasscodeDialog(
                        onDismiss = { showPasscodeDialog = false },
                        onRoleGranted = { _ -> },
                        repository = repository,
                        isCurrentlyUnlocked = isRoleGatewayUnlocked,
                        serverRole = currentUser.role
                    )
                }

                if (showVaultDialog && isRoleGatewayUnlocked && (currentUser.role == "owner" || currentUser.role == "admin")) {
                    SecretVaultDialog(
                        vaultEntries = vaultEntries,
                        onDeleteEntry = { id -> repository.deleteVaultEntry(id) },
                        onClearAll = { repository.clearVault() },
                        onDismiss = { showVaultDialog = false }
                    )
                }

                if (showQuickExploreSheet) {
                    QuickExploreSheet(
                        actions = QuickExploreActions(
                            onOpenCommunities = { showCommunitiesOverlay = true },
                            onOpenForums = { showForumsOverlay = true },
                            onOpenMoments = { showMomentsOverlay = true },
                            onOpenLetters = { showLettersOverlay = true },
                            onOpenCollections = { showCollectionsOverlay = true },
                            onOpenLanguagePartners = { showLanguagePartnersOverlay = true },
                            onOpenDrafts = { showDraftsOverlay = true },
                            onOpenSoundscapes = { showSoundscapeDialog = true },
                            onOpenCompanionStudio = { showCompanionStudio = true },
                            onOpenLanguageSettings = { showLanguageSettingsOverlay = true },
                            onOpenUserGuide = { showUserGuideScreen = true },
                            onOpenSafetyCenter = { showSafetyCenterScreen = true },
                            onOpenPrivacyData = { showPrivacyDataScreen = true },
                            onOpenSupport = { showSupportScreen = true }
                        ),
                        onDismiss = { showQuickExploreSheet = false }
                    )
                }

                if (showSoundscapeDialog) {
                    SoundscapeDialog(
                        player = soundscapePlayer,
                        onDismiss = { showSoundscapeDialog = false }
                    )
                }

                if (showSettingsDialog) {
                    CompositionLocalProvider(LocalFloatingBottomBarClearance provides 0.dp) {
                        SettingsScreen(
                            repository = repository,
                            onTriggerBackdoor = { if (BuildConfig.DEBUG) showPasscodeDialog = true },
                            onOpenVault = { showVaultDialog = true },
                            onOpenSafetyVault = { showSafetyVaultScreen = true },
                            onDismiss = {
                                showSettingsDialog = false
                                settingsInitialCategory = null
                            },
                            onOpenEditProfile = { showEditProfileDialog = true },
                            onReplayOnboarding = {
                                onboardingManager.replayOnboarding(currentUser.id)
                            },
                            onOpenUserGuide = {
                                showUserGuideScreen = true
                            },
                            onOpenBlueTickVerification = { showBlueTickVerification = true },
                            onOpenVerificationReview = { showVerificationReview = true },
                            onOpenNotificationSettings = { showNotificationSettings = true },
                            onOpenCollections = { showCollectionsOverlay = true },
                            onOpenLanguages = { showLanguageSettingsOverlay = true },
                            onOpenDrafts = { showDraftsOverlay = true },
                            onOpenSupport = { showSupportScreen = true },
                            onOpenSafetyCenter = { showSafetyCenterScreen = true },
                            onOpenPrivacyData = { showPrivacyDataScreen = true },
                            requestDeleteAccountKey = settingsDeleteRequestKey,
                            initialCategory = settingsInitialCategory
                        )
                    }
                }

                if (showNotificationCenter) {
                    NotificationCenterScreen(
                        onBack = { showNotificationCenter = false },
                        onOpenTarget = { handleNotificationTarget(it) },
                        onOpenSettings = { showNotificationSettings = true },
                        onAcceptRequest = { row ->
                            val act = (row.actorId?.takeIf { it.isNotBlank() } ?: row.targetId).orEmpty()
                            if (act.isNotBlank()) {
                                repository.acceptRequestSuspend(act)
                            } else {
                                Result.failure(IllegalStateException("Invalid friend request."))
                            }
                        },
                        onDeclineRequest = { row ->
                            val act = (row.actorId?.takeIf { it.isNotBlank() } ?: row.targetId).orEmpty()
                            if (act.isNotBlank()) {
                                repository.declineRequestSuspend(act)
                            } else {
                                Result.failure(IllegalStateException("Invalid friend request."))
                            }
                        },
                        onCallBack = { row ->
                            val act = (row.actorId?.takeIf { it.isNotBlank() } ?: row.targetId).orEmpty()
                            if (act.isNotBlank()) {
                                val partnerUser = users.firstOrNull { it.id == act } ?: User(
                                    id = act,
                                    name = row.actorName?.takeIf { it.isNotBlank() } ?: "EchoTalk Member"
                                )
                                callController.startOutgoingCall(partnerUser, CallType.AUDIO)
                            }
                        },
                        onDismissCall = { row ->
                            coroutineScope.launch {
                                notificationRepo.markRead(row.id)
                            }
                        }
                    )
                }

                if (showNotificationSettings) {
                    NotificationSettingsScreen(
                        onBack = { showNotificationSettings = false }
                    )
                }

                if (showBlueTickVerification) {
                    BlueTickVerificationScreen(
                        onBack = { showBlueTickVerification = false }
                    )
                }

                if (showVerificationReview) {
                    VerificationReviewScreen(
                        onBack = { showVerificationReview = false }
                    )
                }

                if (showForumsOverlay) {
                    ForumScreen(
                        currentUserId = currentUser.id,
                        initialTopicId = forumInitialTopicId,
                        onBack = {
                            showForumsOverlay = false
                            forumInitialTopicId = null
                        },
                        onOpenSafetyCenter = { showSafetyCenterScreen = true }
                    )
                }

                if (showLettersOverlay) {
                    LettersInboxScreen(
                        currentUserId = currentUser.id,
                        friends = users.filter { it.isFriend },
                        initialPartnerId = letterInitialPartnerId,
                        onBack = {
                            showLettersOverlay = false
                            letterInitialPartnerId = null
                        },
                        onOpenSafetyCenter = { showSafetyCenterScreen = true }
                    )
                }

                if (showCommunitiesOverlay) {
                    CommunitiesScreen(
                        currentUserId = currentUser.id,
                        initialCommunityId = communityInitialId,
                        onBack = {
                            showCommunitiesOverlay = false
                            communityInitialId = null
                        },
                        onOpenSafetyCenter = { showSafetyCenterScreen = true }
                    )
                }

                if (showMomentsOverlay) {
                    MomentsScreen(
                        onBack = {
                            showMomentsOverlay = false
                            momentsHighlightedId = null
                        },
                        highlightedMomentId = momentsHighlightedId,
                        onNavigateToSafetyCenter = { showSafetyCenterScreen = true }
                    )
                }

                if (showCollectionsOverlay) {
                    val activeCollection = selectedCollection
                    if (activeCollection != null) {
                        CollectionDetailScreen(
                            collection = activeCollection,
                            onBack = { selectedCollection = null },
                            onOpenItem = { item ->
                                selectedCollection = null
                                showCollectionsOverlay = false
                                when (item.kind) {
                                    "profile" -> {
                                        val match = users.firstOrNull { it.id == item.refId }
                                            ?: User(id = item.refId, name = item.title.ifBlank { "Member" })
                                        selectedProfileUser = match
                                    }
                                    "forum_topic" -> {
                                        forumInitialTopicId = item.refId
                                        showForumsOverlay = true
                                    }
                                    "community" -> {
                                        communityInitialId = item.refId
                                        showCommunitiesOverlay = true
                                    }
                                    "event" -> {
                                        showCommunitiesOverlay = true
                                    }
                                    "letter" -> {
                                        letterInitialPartnerId = item.refId
                                        showLettersOverlay = true
                                    }
                                    "moment" -> {
                                        momentsHighlightedId = item.refId
                                        showMomentsOverlay = true
                                    }
                                    "room" -> {
                                        repository.setActivePartner(null)
                                        repository.setActiveRoom(item.refId)
                                        currentTab = NavTab.ROOMS
                                    }
                                }
                            }
                        )
                    } else {
                        CollectionsScreen(
                            onBack = { showCollectionsOverlay = false },
                            onOpenCollection = { selectedCollection = it }
                        )
                    }
                }

                if (showLanguageSettingsOverlay) {
                    LanguageSettingsScreen(
                        onBack = { showLanguageSettingsOverlay = false },
                        onOpenPartners = {
                            showLanguageSettingsOverlay = false
                            showLanguagePartnersOverlay = true
                        }
                    )
                }

                if (showLanguagePartnersOverlay) {
                    LanguagePartnersScreen(
                        onBack = { showLanguagePartnersOverlay = false },
                        onMessagePartner = { partner ->
                            repository.setActiveRoom(null)
                            repository.setActivePartner(partner.userId)
                            currentTab = NavTab.DMS
                            showLanguagePartnersOverlay = false
                        },
                        onOpenLanguageSettings = {
                            showLanguagePartnersOverlay = false
                            showLanguageSettingsOverlay = true
                        }
                    )
                }

                if (showDraftsOverlay) {
                    DraftsScreen(
                        onBack = { showDraftsOverlay = false }
                    )
                }

                if (showSearchOverlay) {
                    SearchScreen(
                        onDismiss = { showSearchOverlay = false },
                        onOpenResult = { result ->
                            showSearchOverlay = false
                            when (result.kind) {
                                "person" -> {
                                    val match = users.firstOrNull { it.id == result.ref }
                                        ?: User(id = result.ref, name = result.title.ifBlank { "Member" })
                                    selectedProfileUser = match
                                }
                                "topic" -> {
                                    forumInitialTopicId = result.ref
                                    showForumsOverlay = true
                                }
                                "community" -> {
                                    communityInitialId = result.ref
                                    showCommunitiesOverlay = true
                                }
                                "room" -> {
                                    repository.setActivePartner(null)
                                    repository.setActiveRoom(result.ref)
                                    currentTab = NavTab.ROOMS
                                }
                                "game", "arcade" -> {
                                    if (result.ref == "soundscapes") {
                                        showSoundscapeDialog = true
                                    } else {
                                        currentTab = NavTab.ARCADE
                                    }
                                }
                                "moment" -> {
                                    momentsHighlightedId = result.ref
                                    showMomentsOverlay = true
                                }
                            }
                        }
                    )
                }

                if (showSupportScreen) {
                    SupportScreen(
                        onBack = { showSupportScreen = false },
                        onOpenGuideHub = {
                            showSupportScreen = false
                            showUserGuideScreen = true
                        }
                    )
                }

                if (showPrivacyDataScreen) {
                    PrivacyDataScreen(
                        userId = currentUser.id,
                        displayName = currentUser.name,
                        avatarUrl = currentUser.avatarUrl,
                        onBack = { showPrivacyDataScreen = false },
                        onRequestDeleteAccount = {
                            showPrivacyDataScreen = false
                            settingsDeleteRequestKey += 1
                            showSettingsDialog = true
                        }
                    )
                }

                if (showSafetyCenterScreen) {
                    SafetyCenterScreen(
                        onBack = { showSafetyCenterScreen = false },
                        onOpenAppeal = { restriction ->
                            restrictionAppealAccountState = restriction.accountState.ifBlank {
                                accountState.ifBlank { "warned" }
                            }
                            showRestrictionAppeal = true
                        }
                    )
                }

                if (showRestrictionAppeal) {
                    RestrictionScreen(
                        accountState = restrictionAppealAccountState,
                        onRefreshState = {
                            onboardingManager.refreshAccountState()
                            showRestrictionAppeal = false
                        },
                        onContinueAfterWarning = {
                            showRestrictionAppeal = false
                        },
                        onSignOut = {
                            coroutineScope.launch { authManager.signOutSuspend() }
                        }
                    )
                }

                if (showNotifRationale) {
                    PermissionRationaleDialog(
                        title = androidx.compose.ui.res.stringResource(R.string.permission_notif_title),
                        body = androidx.compose.ui.res.stringResource(R.string.permission_notif_body),
                        continueTestTag = "notif_rationale_allow_button",
                        dismissTestTag = "notif_rationale_not_now_button",
                        onContinue = {
                            notifPermHelper.recordAskAndDismissRationale()
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onDismiss = {
                            notifPermHelper.recordRefusalOnDismiss()
                        }
                    )
                }

                if (showEditProfileDialog) {
                    EditProfileDialog(
                        currentUser = currentUser,
                        repository = repository,
                        onDismiss = { showEditProfileDialog = false }
                    )
                }

                if (selectedProfileUser != null) {
                    FullBleedProfileDialog(
                        user = selectedProfileUser!!,
                        onStartDM = { user ->
                            repository.setActivePartner(user.id)
                            currentTab = NavTab.DMS
                        },
                        onDismiss = { selectedProfileUser = null },
                        onLaunchGameChallenge = { gameId, oppName ->
                            challengeGameId = gameId
                            challengeOpponent = oppName
                            currentTab = NavTab.ARCADE
                        },
                        onOpenSafetyCenter = { showSafetyCenterScreen = true }
                    )
                }

                activeQuietSession?.let { session ->
                    androidx.compose.ui.window.Dialog(
                        onDismissRequest = { activeQuietSession = null },
                        properties = androidx.compose.ui.window.DialogProperties(
                            usePlatformDefaultWidth = false,
                            decorFitsSystemWindows = false
                        )
                    ) {
                        co.znxdnd.echotalk.ui.screens.experience.QuietRoomScreen(
                            session = session,
                            onClose = { activeQuietSession = null }
                        )
                    }
                }

                if (showCompanionStudio) {
                    CompanionStudioDialog(
                        controller = companionController,
                        onDismiss = { showCompanionStudio = false }
                    )
                }

                val canAccessSafetyVault = ownerPreviewSession == null &&
                    (!safetyReviewerRole.isNullOrBlank() ||
                        currentUser.isOfficialOwner ||
                        (isRoleGatewayUnlocked && currentUser.role == "owner"))
                if (showSafetyVaultScreen && canAccessSafetyVault) {
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(
                                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                            )
                    ) {
                        val openCaseId = activeSafetyCaseId
                        if (adaptiveLayout.isTwoPaneSplit) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .fillMaxHeight()
                                ) {
                                    VaultQueueScreen(
                                        onOpenCase = { caseId -> activeSafetyCaseId = caseId },
                                        onClose = {
                                            activeSafetyCaseId = null
                                            showSafetyVaultScreen = false
                                        },
                                        vaultViewModel = safetyVaultViewModel
                                    )
                                }
                                VerticalDivider(
                                    modifier = Modifier.fillMaxHeight(),
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .fillMaxHeight(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (openCaseId != null) {
                                        VaultCaseScreen(
                                            caseId = openCaseId,
                                            currentUserId = currentUser.id,
                                            onBack = { activeSafetyCaseId = null },
                                            vaultViewModel = safetyVaultViewModel
                                        )
                                    } else {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier
                                                .padding(24.dp)
                                                .testTag("vault_split_empty_detail")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.WarningAmber,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(40.dp)
                                            )
                                            Text(
                                                text = "Select a flagged case to review",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = "Audit trail logs every view and action.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (openCaseId != null) {
                            VaultCaseScreen(
                                caseId = openCaseId,
                                currentUserId = currentUser.id,
                                onBack = { activeSafetyCaseId = null },
                                vaultViewModel = safetyVaultViewModel
                            )
                        } else {
                            VaultQueueScreen(
                                onOpenCase = { caseId -> activeSafetyCaseId = caseId },
                                onClose = { showSafetyVaultScreen = false },
                                vaultViewModel = safetyVaultViewModel
                            )
                        }
                    }
                }

                // Global 1-to-1 Voice & Video Calling Overlays (Phase 1)
                if (callUiState.isIncomingVisible && callUiState.incomingInvite != null) {
                    IncomingCallOverlay(
                        invite = callUiState.incomingInvite!!,
                        onAccept = { callController.acceptIncomingCall() },
                        onReject = { callController.rejectIncomingCall() }
                    )
                }

                if (callUiState.isModalVisible) {
                    CallModalDialog(
                        uiState = callUiState,
                        remoteVideoTrack = callRemoteTrack,
                        localVideoTrack = callLocalTrack,
                        onInitRenderer = { renderer -> callController.initVideoRenderer(renderer) },
                        onToggleMute = { callController.toggleMute() },
                        onToggleCamera = { callController.toggleCamera() },
                        onFlipCamera = { callController.flipCamera() },
                        onSelectAudioRoute = { route -> callController.selectAudioRoute(route) },
                        onRetryPermission = { callController.retryPendingPermissions() },
                        onDismissPermissionRationale = { callController.dismissPermissionRationale() },
                        onEndCall = { callController.endCall() },
                        onDismissTerminal = { callController.dismissModal() }
                    )
                }

                if (isAppLocked &&
                    onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed &&
                    !callUiState.isIncomingVisible &&
                    !callUiState.isModalVisible
                ) {
                    AppLockScreenOverlay(
                        appLockManager = appLockManager,
                        userName = currentUser.name
                    )
                }

                val canShowFirstTimeTour = onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed &&
                    tourState.isVisible &&
                    !isImmersive &&
                    !isAppLocked &&
                    !callUiState.isIncomingVisible &&
                    !callUiState.isModalVisible &&
                    !showSettingsDialog &&
                    !showUserGuideScreen &&
                    !showEditProfileDialog &&
                    !showSoundscapeDialog &&
                    !showSafetyVaultScreen &&
                    !showVaultDialog &&
                    !showPasscodeDialog &&
                    !showCompanionStudio &&
                    !showSearchOverlay &&
                    !showMomentsOverlay &&
                    !showCollectionsOverlay &&
                    !showLanguageSettingsOverlay &&
                    !showLanguagePartnersOverlay &&
                    !showDraftsOverlay &&
                    !showSupportScreen &&
                    !showSafetyCenterScreen &&
                    !showRestrictionAppeal &&
                    !showPrivacyDataScreen &&
                    selectedProfileUser == null

                if (canShowFirstTimeTour) {
                    FirstTimeTourOverlay(
                        tourState = tourState,
                        tabBounds = tourTabBounds,
                        onNext = { onboardingManager.advanceTourStep() },
                        onBack = { onboardingManager.prevTourStep() },
                        onSkip = { onboardingManager.skipOrDismissTour() },
                        onFinishCelebration = { onboardingManager.skipOrDismissTour() }
                    )
                }

                val emailLinkManager = remember {
                    co.znxdnd.echotalk.auth.EmailLinkAuthManager.getInstance(this@MainActivity)
                }
                val emailLinkPrompt by emailLinkManager.promptState.collectAsState()
                val emailLinkBusy by emailLinkManager.isBusy.collectAsState()
                var emailLinkError by remember { mutableStateOf<String?>(null) }

                if (emailLinkPrompt !is co.znxdnd.echotalk.auth.EmailLinkPromptState.Idle) {
                    EmailLinkCompleteDialog(
                        promptState = emailLinkPrompt,
                        isBusy = emailLinkBusy,
                        errorMessage = emailLinkError,
                        onConfirm = { email, link, mode ->
                            emailLinkError = null
                            coroutineScope.launch {
                                val res = emailLinkManager.completeEmailLinkAction(
                                    rawEmail = email,
                                    emailLink = link,
                                    mode = mode
                                )
                                res.onSuccess { snapshot ->
                                    when (mode) {
                                        co.znxdnd.echotalk.auth.EmailLinkMode.SIGN_IN -> {
                                            repository.activateAuthenticatedSession(
                                                canonicalUid = snapshot.uid,
                                                initialUser = User(
                                                    id = snapshot.uid,
                                                    name = snapshot.email?.substringBefore("@")
                                                        ?.takeIf { it.isNotBlank() } ?: "EchoTalker",
                                                    role = "member"
                                                ),
                                                firebaseUid = snapshot.uid
                                            )
                                            coroutineScope.launch {
                                                co.znxdnd.echotalk.auth.FirebaseProviderSync
                                                    .getInstance(this@MainActivity)
                                                    .syncAuthenticatedProvider(
                                                        firebaseUid = snapshot.uid,
                                                        provider = "email_link",
                                                        displayHint = co.znxdnd.echotalk.auth.AuthDiagnostics.maskEmail(snapshot.email)
                                                    )
                                            }
                                            android.widget.Toast.makeText(
                                                this@MainActivity,
                                                "Signed in with email link.",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        co.znxdnd.echotalk.auth.EmailLinkMode.LINK_ACCOUNT -> {
                                            coroutineScope.launch {
                                                co.znxdnd.echotalk.auth.FirebaseProviderSync
                                                    .getInstance(this@MainActivity)
                                                    .syncAuthenticatedProvider(
                                                        firebaseUid = snapshot.uid,
                                                        provider = "email_link",
                                                        displayHint = co.znxdnd.echotalk.auth.AuthDiagnostics.maskEmail(snapshot.email)
                                                    )
                                            }
                                            android.widget.Toast.makeText(
                                                this@MainActivity,
                                                "Email linked to your account.",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        co.znxdnd.echotalk.auth.EmailLinkMode.REAUTHENTICATE -> {
                                            android.widget.Toast.makeText(
                                                this@MainActivity,
                                                "Account verified with email link.",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }.onFailure { err ->
                                    emailLinkError = err.message ?: "Could not verify email link."
                                }
                            }
                        },
                        onDismiss = {
                            emailLinkError = null
                            emailLinkManager.dismissPrompt()
                        }
                    )
                }
                        }
                    }
                }
            }
        }
    }
    }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntentExtras(intent)
    }

    private fun handleLaunchIntentExtras(launchIntent: Intent?) {
        runCatching {
            co.znxdnd.echotalk.auth.EmailLinkAuthManager.getInstance(this)
                .captureIncomingIntent(launchIntent)
        }
        val destinations = co.znxdnd.echotalk.core.navigation.NotificationDeepLinkRouter.parseIntent(
            intent = launchIntent,
            clearConsumedExtras = true
        )
        destinations.forEach { dest ->
            when (dest) {
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.ChessChallenge -> {
                    co.znxdnd.echotalk.data.remote.ChessOnlineRepository.getInstance().setPendingNavigation(
                        co.znxdnd.echotalk.data.remote.PendingChessNavigation(
                            challengeId = dest.challengeId,
                            challengeCode = dest.challengeCode,
                            gameId = dest.gameId,
                            opponentName = dest.opponentName
                        )
                    )
                }
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.IncomingOrActiveCall -> {
                    co.znxdnd.echotalk.calling.CallController.getInstance().handleNotificationOrDeepLinkIntent(
                        callId = dest.callId,
                        callTypeWire = dest.callTypeWire,
                        callerId = dest.callerId,
                        callerName = dest.callerName
                    )
                }
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.DirectMessage -> {
                    pendingNotificationPartnerId = dest.partnerId
                }
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.FriendRequest -> {
                    if (!dest.userId.isNullOrBlank()) {
                        pendingNotificationPartnerId = dest.userId
                    } else {
                        pendingOpenFriendRequests = true
                    }
                }
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.LiveRoom -> {
                    pendingNotificationRoomId = dest.roomId
                }
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.UserProfile -> {
                    pendingNotificationProfileId = dest.userId
                }
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.UsernameProfile -> {
                    pendingNotificationProfileUsername = dest.username
                }
                co.znxdnd.echotalk.core.navigation.DeepLinkDestination.NotificationCenter -> {
                    pendingOpenNotificationCenter = true
                }
                else -> Unit
            }
        }
    }

    override fun onPause() {
        super.onPause()
        NotificationRealtime.getInstance(this).onAppBackgrounded()
        co.znxdnd.echotalk.audio.ChessHaptics.getInstance(this).isAppInForeground = false
        LivingCompanionController.getInstance(this).onAppBackgrounded()
        if (SupabaseConfig.isConfigured &&
            !repository.isPreSignInPreviewSession.value &&
            !repository.isOwnerPreviewActive() &&
            repository.sessionMode.value == SessionMode.AUTHENTICATED
        ) {
            lifecycleScope.launch {
                kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                    runCatching {
                        val repo = SupabaseSocialRepository.getInstance()
                        repo.setPresenceSharingEnabled(false)
                        repo.updatePresenceHeartbeat(
                            online = false,
                            ghostMode = repository.settings.value.ghostMode,
                            force = true
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        soundscapePlayer.stop()
        co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance()
            .onAppBackgrounded(repository.settings.value.keepMusicPlayingInBackground)
        co.znxdnd.echotalk.security.AppLockManager.getInstance(this).onAppBackgrounded()
    }

    override fun onResume() {
        super.onResume()
        co.znxdnd.echotalk.core.debug.HeapSampler.sampleIfDue()
        requestHighestRefreshRate()
        syncSystemAnimatorScale()
        NotificationRealtime.getInstance(this).onAppForegrounded()
        co.znxdnd.echotalk.audio.ChessHaptics.getInstance(this).isAppInForeground = true
        co.znxdnd.echotalk.security.AppLockManager.getInstance(this).onAppForegrounded()
        LivingCompanionController.getInstance(this).onAppForegrounded()
        val queueMgr = co.znxdnd.echotalk.data.local.OfflineQueueManager.getInstance(this)
        co.znxdnd.echotalk.utils.ResilienceGuardian.onAppForegrounded(this, repository, queueMgr)
        if (SupabaseConfig.isConfigured &&
            !repository.isPreSignInPreviewSession.value &&
            !repository.isOwnerPreviewActive() &&
            repository.sessionMode.value == SessionMode.AUTHENTICATED
        ) {
            lifecycleScope.launch {
                kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                    runCatching {
                        val repo = SupabaseSocialRepository.getInstance()
                        val visibleOnline = repository.settings.value.onlineStatus && !repository.settings.value.ghostMode
                        repo.setPresenceSharingEnabled(visibleOnline)
                        repo.updatePresenceHeartbeat(
                            online = repository.settings.value.onlineStatus,
                            ghostMode = repository.settings.value.ghostMode,
                            force = true
                        )
                        co.znxdnd.echotalk.data.repository.StoriesRepository.getInstance(this@MainActivity)
                            .sweepExpiredStories()
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val openPartnerId = repository.activePartnerId.value
        val scroll = if (!openPartnerId.isNullOrBlank()) {
            repository.getScrollPosition("dm:$openPartnerId")
        } else 0 to 0
        val draft = if (!openPartnerId.isNullOrBlank()) {
            co.znxdnd.echotalk.data.personalization.PersonalizationManager.getInstance(this).getDmDraft(openPartnerId)
        } else ""
        co.znxdnd.echotalk.core.state.RestoreStateStore.saveToBundle(
            outState,
            co.znxdnd.echotalk.core.state.ChatRestoreSnapshot(
                openChatId = openPartnerId,
                scrollIndex = scroll.first,
                scrollOffset = scroll.second,
                draftText = draft
            )
        )
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            co.znxdnd.echotalk.media.MusicPlaybackNotificationController.clearCachedLargeIcon()
        }
    }

    override fun onDestroy() {
        NotificationRealtime.getInstance(this).stop()
        co.znxdnd.echotalk.audio.ChessHaptics.getInstance(this).isAppInForeground = false
        LivingCompanionController.getInstance(this).onAppBackgrounded()
        co.znxdnd.echotalk.security.AppLockManager.getInstance(this).onAppBackgrounded()
        if (SupabaseConfig.isConfigured) {
            SupabaseSocialRepository.getInstance().stopGlobalPresence()
        }
        soundscapePlayer.stop()
        co.znxdnd.echotalk.audio.SoundEffectManager.getInstance(this).release()
        co.znxdnd.echotalk.audio.UiSoundManager.getInstance(this).release()
        super.onDestroy()
    }

    private fun syncSystemAnimatorScale() {
        val scale = runCatching {
            android.provider.Settings.Global.getFloat(
                contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        EchoAnimations.systemAnimatorDisabledGlobal = scale <= 0f
    }
}

@Composable
fun OwnerPreviewBanner(
    targetUser: User,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("owner_preview_banner"),
        color = Color(0xFFF59E0B),
        contentColor = Color.Black
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = "Preview Warning",
                    modifier = Modifier.size(20.dp),
                    tint = Color.Black
                )
                Text(
                    text = "PREVIEW MODE (Read-Only) • ${targetUser.name}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    ),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onExit,
                modifier = Modifier.testTag("exit_owner_preview_button"),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = Color.Black
                )
            ) {
                Text(
                    text = "Exit Preview",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}
