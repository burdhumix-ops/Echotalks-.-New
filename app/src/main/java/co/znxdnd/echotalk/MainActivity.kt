package co.znxdnd.echotalk

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import co.znxdnd.echotalk.ai.GeminiChatService
import co.znxdnd.echotalk.ai.configureAppCheck
import co.znxdnd.echotalk.calling.CallState
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.model.CompanionAppEvent
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceStore
import co.znxdnd.echotalk.data.experience.ExperienceToggleKeys
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.ChessOnlineRepository
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.SessionMode
import co.znxdnd.echotalk.data.theme.ThemeScheduleStore
import co.znxdnd.echotalk.di.DatabaseModule
import co.znxdnd.echotalk.fcm.FcmNotificationManager
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.components.EmbeddedYouTubeAudioHost
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.SoundscapePlayer
import co.znxdnd.echotalk.ui.layout.LocalAdaptiveLayout
import co.znxdnd.echotalk.ui.layout.rememberAdaptiveLayoutState
import co.znxdnd.echotalk.ui.motion.requestHighestRefreshRate
import co.znxdnd.echotalk.ui.screens.vault.VaultViewModel
import co.znxdnd.echotalk.ui.shell.MainFeatureOverlaysHost
import co.znxdnd.echotalk.ui.shell.MainOnboardingGateContent
import co.znxdnd.echotalk.ui.shell.MainSystemModalsHost
import co.znxdnd.echotalk.ui.shell.MainTabsScaffold
import co.znxdnd.echotalk.ui.shell.handleShellNotificationTarget
import co.znxdnd.echotalk.ui.shell.rememberMainShellUiState
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.EchoTalkTheme
import co.znxdnd.echotalk.ui.theme.LiveThemeBackground
import co.znxdnd.echotalk.ui.theme.LiveThemePalettes
import co.znxdnd.echotalk.ui.theme.MintGlowSmokeBackground
import co.znxdnd.echotalk.ui.theme.SpecialArtworkBackground
import co.znxdnd.echotalk.ui.theme.ThemeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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

        configureAppCheck(this, intent)
        syncSystemAnimatorScale()
        co.znxdnd.echotalk.data.notifications.NotificationChannels.createAll(this)
        DatabaseModule.provideFirestore(this)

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
            repository.settings.collect { s -> applyFeedbackSettings(s, personalizationManager.config.value) }
        }
        lifecycleScope.launch {
            personalizationManager.config.collect { cfg -> applyFeedbackSettings(repository.settings.value, cfg) }
        }

        lifecycleScope.launch(co.znxdnd.echotalk.utils.AppDispatchers.default) {
            co.znxdnd.echotalk.startup.CacheFirst.warm(applicationContext)
            co.znxdnd.echotalk.utils.ResilienceGuardian.runStartupSelfRepair(applicationContext, repository, queueMgr)
            co.znxdnd.echotalk.calling.CallController.initialize(applicationContext)
            FcmNotificationManager.initialize(applicationContext)
            co.znxdnd.echotalk.data.experience.ExperienceCoordinator.getInstance(applicationContext)
            co.znxdnd.echotalk.data.local.SyncManager.getInstance(applicationContext)
            co.znxdnd.echotalk.audio.SoundEffectManager.getInstance(applicationContext)
            co.znxdnd.echotalk.audio.UiSoundManager.getInstance(applicationContext)
            co.znxdnd.echotalk.audio.ChessSoundManager.getInstance(applicationContext)
            soundManagersReady.set(true)
            withContext(co.znxdnd.echotalk.utils.AppDispatchers.main) {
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
            val personalizationConfig by personalizationManager.config.collectAsState()
            val appSettings by repository.settings.collectAsState()
            val safetyVaultViewModel: VaultViewModel = viewModel()

            val shellState = rememberMainShellUiState(
                openSettingsOnLaunch = repository.settings.value.openSettingsOnLaunch,
                personalizationConfig = personalizationConfig
            )

            LaunchedEffect(previewReadOnlyNotice) {
                previewReadOnlyNotice?.let { notice ->
                    Toast.makeText(this@MainActivity, notice, Toast.LENGTH_SHORT).show()
                    repository.clearPreviewReadOnlyNotice()
                }
            }
            LaunchedEffect(appSettings.openSettingsOnLaunch) {
                if (!shellState.appliedLaunchSettingsTab && appSettings.openSettingsOnLaunch) {
                    shellState.appliedLaunchSettingsTab = true
                    shellState.currentTab = NavTab.SETTINGS
                }
            }
            // Tab dispatch: NavTab.SETTINGS -> handled by MainTabsScaffold

            var preferredLightTheme by remember {
                mutableStateOf(if (!ThemeManager.isDark(activeTheme)) activeTheme else AppTheme.IOS_GLASS)
            }
            var preferredDarkTheme by remember {
                mutableStateOf(if (ThemeManager.isDark(activeTheme)) activeTheme else AppTheme.MIDNIGHT_SLATE)
            }
            LaunchedEffect(activeTheme) {
                if (ThemeManager.isDark(activeTheme)) preferredDarkTheme = activeTheme else preferredLightTheme = activeTheme
            }
            suspend fun evaluateThemeSchedule() {
                if (repository.sessionMode.value != SessionMode.AUTHENTICATED || repository.isOwnerPreviewActive()) return
                val targetDark = ThemeScheduleStore.getInstance(this@MainActivity).getState().shouldBeDarkNow() ?: return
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

            val notificationRepo = remember { co.znxdnd.echotalk.data.notifications.NotificationRepository.getInstance() }
            val notificationUnreadTotal by notificationRepo.unreadTotal.collectAsState()
            val notifPermHelper = remember { co.znxdnd.echotalk.data.notifications.NotificationPermission.getInstance(this@MainActivity) }
            val showNotifRationale by notifPermHelper.showRationalePrompt.collectAsState()
            val firstMessageSentSignal by repository.firstMessageSentSignal.collectAsState()

            LaunchedEffect(firstMessageSentSignal) {
                if (firstMessageSentSignal > 0) notifPermHelper.onFirstMessageSent()
            }
            LaunchedEffect(pendingOpenNotificationCenter) {
                if (pendingOpenNotificationCenter) {
                    shellState.showNotificationCenter = true
                    pendingOpenNotificationCenter = false
                }
            }

            val companionController = remember { LivingCompanionController.getInstance(this@MainActivity) }
            val companionUiState by companionController.uiState.collectAsState()
            val isHydratingRemote by repository.isHydratingRemote.collectAsState()
            val pendingChessNav by remember { ChessOnlineRepository.getInstance().pendingNavigation }.collectAsState()
            LaunchedEffect(pendingChessNav) {
                if (pendingChessNav != null) {
                    shellState.challengeGameId = "chess"
                    shellState.challengeOpponent = pendingChessNav?.opponentName
                    shellState.currentTab = NavTab.ARCADE
                }
            }

            val isImmersive = activeRoomId != null || (activePartnerId != null && !adaptiveLayout.isTwoPaneSplit)
            val onboardingManager = remember { co.znxdnd.echotalk.auth.OnboardingManager.getInstance(this) }
            val onboardingState by onboardingManager.state.collectAsState()
            val accountState by onboardingManager.accountState.collectAsState()
            val tourState by onboardingManager.tourState.collectAsState()
            val authManager = remember { co.znxdnd.echotalk.auth.AuthManager.getInstance(this@MainActivity) }
            val wasReactivatedOnSignIn by authManager.wasReactivatedOnSignIn.collectAsState()
            val isAuthReconnecting by authManager.isDegradedReconnecting.collectAsState()
            val isRetryingAuthSync by authManager.isRetryingDegradedSyncNow.collectAsState()

            LaunchedEffect(wasReactivatedOnSignIn) {
                if (wasReactivatedOnSignIn) {
                    Toast.makeText(this@MainActivity, "Welcome back! Your profile is active again.", Toast.LENGTH_LONG).show()
                    authManager.consumeReactivationNotice()
                }
            }

            val appLockManager = remember { co.znxdnd.echotalk.security.AppLockManager.getInstance(this) }
            val isAppLocked by appLockManager.isLocked.collectAsState()

            BackHandler(
                enabled = shellState.hasRootOverlay || (!isImmersive && !shellState.showSettingsDialog && shellState.currentTab != NavTab.DISCOVER)
            ) {
                shellState.handleBack(isImmersive)
            }

            val callController = remember { co.znxdnd.echotalk.calling.CallController.getInstance() }
            val callUiState by callController.uiState.collectAsState()
            val pendingCallPermissions by callController.permissionPromptTrigger.collectAsState()
            val callRemoteTrack by callController.remoteVideoTrack.collectAsState()
            val callLocalTrack by callController.localVideoTrack.collectAsState()

            val notificationPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { }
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

            val expSettingsRepo = remember { co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository.getInstance(this@MainActivity) }
            val expFeaturesRepo = remember { co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository.getInstance() }
            val mainScope = rememberCoroutineScope()

            LaunchedEffect(currentUser.id) {
                if (currentUser.id.isNotBlank()) {
                    onboardingManager.evaluateOnboarding(currentUser.id)
                    expSettingsRepo.load()
                    mainScope.launch(Dispatchers.IO) {
                        runCatching { co.znxdnd.echotalk.ui.screens.profile.prefetchOwnProfile(currentUser) }
                    }
                    val opened = expFeaturesRepo.openDueTimeCapsulesOncePerSession().getOrDefault(0)
                    if (opened > 0) shellState.openedTimeCapsuleCount = opened
                    if (ExperienceFeatureRules.isEnabled(expSettingsRepo.toggles.value, ExperienceToggleKeys.QUIET_ROOM_INVITES)) {
                        val incomingInvite = expFeaturesRepo.currentQuietRooms().getOrDefault(emptyList())
                            .firstOrNull { it.status == "invited" && !it.iAmHost }
                        if (incomingInvite != null) shellState.pendingQuietInvite = incomingInvite
                    }
                } else {
                    co.znxdnd.echotalk.ui.screens.profile.ProfileSnapshotCache.shared.clear()
                    onboardingManager.evaluateOnboarding(null)
                    shellState.openedTimeCapsuleCount = 0
                    shellState.pendingQuietInvite = null
                    shellState.activeQuietSession = null
                }
            }

            LaunchedEffect(onboardingState) {
                when (onboardingState) {
                    is co.znxdnd.echotalk.auth.OnboardingState.AuthenticationRequired -> {
                        shellState.resetOnSignOut()
                        co.znxdnd.echotalk.data.notifications.NotificationRealtime.getInstance(this@MainActivity).stop()
                        notificationRepo.clearSessionState()
                    }
                    is co.znxdnd.echotalk.auth.OnboardingState.Completed -> {
                        co.znxdnd.echotalk.data.notifications.NotificationRealtime.getInstance(this@MainActivity)
                            .startForSignedInUser(currentUser.id)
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
                            co.znxdnd.echotalk.data.repository.StoriesRepository.getInstance(this@MainActivity).sweepExpiredStories()
                            co.znxdnd.echotalk.data.stories.StoryCleanup.runCleanupIfNeeded(this@MainActivity)
                            co.znxdnd.echotalk.translation.OfflineTranslationManager.getInstance(this@MainActivity)
                                .queueDefaultPacksOnSignIn(repository.settings.value.allowMobileDataTranslationPacks)
                            evaluateThemeSchedule()
                            co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder.hydrate(this@MainActivity) { currentUser.id }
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
                    shellState.currentTab = NavTab.DMS
                    pendingNotificationPartnerId = null
                }
            }
            LaunchedEffect(pendingOpenFriendRequests, onboardingState) {
                if (pendingOpenFriendRequests && onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                    repository.setActiveRoom(null)
                    repository.setActivePartner(null)
                    shellState.currentTab = NavTab.DMS
                    pendingOpenFriendRequests = false
                }
            }
            LaunchedEffect(pendingNotificationRoomId, onboardingState) {
                val roomId = pendingNotificationRoomId
                if (!roomId.isNullOrBlank() && onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                    repository.setActivePartner(null)
                    repository.setActiveRoom(roomId)
                    shellState.currentTab = NavTab.ROOMS
                    pendingNotificationRoomId = null
                }
            }
            LaunchedEffect(pendingNotificationProfileId, onboardingState) {
                val profileId = pendingNotificationProfileId
                if (!profileId.isNullOrBlank() && onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                    shellState.selectedProfileUser = users.firstOrNull { it.id == profileId }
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
                        shellState.selectedProfileUser = localMatch
                    } else {
                        val found = co.znxdnd.echotalk.ui.components.defaultFindPeopleRpc(handle, 5)
                            .getOrNull()
                            ?.firstOrNull { co.znxdnd.echotalk.ui.screens.profile.UsernameRules.normalize(it.username.orEmpty()) == handle }
                        if (found != null) {
                            shellState.selectedProfileUser = User(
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

            LaunchedEffect(shellState.currentTab) {
                if (!repository.isOwnerPreviewActive()) {
                    personalizationManager.setLastSelectedTab(shellState.currentTab.id)
                }
                if (onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                    companionController.onAppEvent(CompanionAppEvent.ScreenChanged(shellState.currentTab.id))
                }
            }
            LaunchedEffect(activeRoomId) {
                val roomId = activeRoomId
                if (!roomId.isNullOrBlank()) {
                    companionController.onAppEvent(CompanionAppEvent.RoomJoined(roomId))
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
                    activePartnerId?.let { personalizationManager.recordConversationOpened(it) }
                }
            }
            LaunchedEffect(appSettings.keepMusicPlayingInBackground) {
                MusicPlaybackManager.getInstance().setKeepPlayingInBackground(appSettings.keepMusicPlayingInBackground)
            }
            LaunchedEffect(onboardingState, currentUser.id) {
                MusicPlaybackManager.getInstance().attachContext(
                    context = this@MainActivity,
                    currentUserIdProvider = { repository.resolveCanonicalAccountId() ?: repository.currentUser.value.id },
                    currentUserNameProvider = { repository.currentUser.value.name },
                    syncBroadcaster = { event -> repository.broadcastMusicSync(event) }
                )
            }
            LaunchedEffect(callUiState.isIncomingVisible, callUiState.isModalVisible) {
                if (callUiState.isIncomingVisible || callUiState.isModalVisible) {
                    MusicPlaybackManager.getInstance().onVoiceRecordingOrCallStarted()
                }
            }

            EchoTalkTheme(theme = activeTheme) {
                CompositionLocalProvider(LocalAdaptiveLayout provides adaptiveLayout) {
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
                        } else {
                            LiveThemePalettes.forTheme(activeTheme)?.let { livePalette ->
                                LiveThemeBackground(palette = livePalette, modifier = Modifier.fillMaxSize())
                            }
                        }
                        if (onboardingState is co.znxdnd.echotalk.auth.OnboardingState.Completed) {
                            EmbeddedYouTubeAudioHost()
                        }

                        val isRestricted = accountState in setOf("disabled_under_review", "permanently_blocked") ||
                            (accountState == "warned" && shellState.acknowledgedWarningUid != currentUser.id)
                        val isGateActive = shellState.showUserGuideScreen ||
                            isRestricted ||
                            onboardingState !is co.znxdnd.echotalk.auth.OnboardingState.Completed

                        if (isGateActive) {
                            MainOnboardingGateContent(
                                context = this@MainActivity,
                                onboardingState = onboardingState,
                                accountState = accountState,
                                currentUser = currentUser,
                                shellState = shellState,
                                repository = repository,
                                onboardingManager = onboardingManager,
                                authManager = authManager
                            )
                        } else {
                            MainTabsScaffold(
                                context = this@MainActivity,
                                shellState = shellState,
                                repository = repository,
                                aiService = aiService,
                                personalizationManager = personalizationManager,
                                onboardingManager = onboardingManager,
                                authManager = authManager,
                                connectivityWatcher = connectivityWatcher,
                                expFeaturesRepo = expFeaturesRepo,
                                companionController = companionController,
                                companionUiState = companionUiState,
                                tourState = tourState,
                                callUiState = callUiState,
                                currentUser = currentUser,
                                users = users,
                                ownerPreviewSession = ownerPreviewSession,
                                activeRoomId = activeRoomId,
                                activePartnerId = activePartnerId,
                                notificationUnreadTotal = notificationUnreadTotal,
                                showOfflineBanner = showOfflineBanner,
                                isAuthReconnecting = isAuthReconnecting,
                                isRetryingAuthSync = isRetryingAuthSync,
                                isHydratingRemote = isHydratingRemote,
                                isAppLocked = isAppLocked,
                                isImmersive = isImmersive,
                                adaptiveLayout = adaptiveLayout,
                                notificationPermLauncher = notificationPermLauncher,
                                onHandleNotificationTarget = { row ->
                                    handleShellNotificationTarget(
                                        row = row,
                                        shellState = shellState,
                                        repository = repository,
                                        notificationRepo = notificationRepo,
                                        callController = callController,
                                        users = users,
                                        coroutineScope = coroutineScope
                                    )
                                },
                                mainScope = mainScope
                            )

                            MainFeatureOverlaysHost(
                                shellState = shellState,
                                repository = repository,
                                soundscapePlayer = soundscapePlayer,
                                notificationRepo = notificationRepo,
                                callController = callController,
                                onboardingManager = onboardingManager,
                                authManager = authManager,
                                currentUser = currentUser,
                                users = users,
                                vaultEntries = vaultEntries,
                                isRoleGatewayUnlocked = isRoleGatewayUnlocked,
                                accountState = accountState,
                                onHandleNotificationTarget = { row ->
                                    handleShellNotificationTarget(
                                        row = row,
                                        shellState = shellState,
                                        repository = repository,
                                        notificationRepo = notificationRepo,
                                        callController = callController,
                                        users = users,
                                        coroutineScope = coroutineScope
                                    )
                                },
                                coroutineScope = coroutineScope
                            )

                            MainSystemModalsHost(
                                context = this@MainActivity,
                                shellState = shellState,
                                repository = repository,
                                notifPermHelper = notifPermHelper,
                                companionController = companionController,
                                callController = callController,
                                appLockManager = appLockManager,
                                onboardingManager = onboardingManager,
                                safetyVaultViewModel = safetyVaultViewModel,
                                currentUser = currentUser,
                                ownerPreviewSession = ownerPreviewSession,
                                safetyReviewerRole = safetyReviewerRole,
                                isRoleGatewayUnlocked = isRoleGatewayUnlocked,
                                showNotifRationale = showNotifRationale,
                                isAppLocked = isAppLocked,
                                isImmersive = isImmersive,
                                onboardingState = onboardingState,
                                tourState = tourState,
                                callUiState = callUiState,
                                callRemoteTrack = callRemoteTrack,
                                callLocalTrack = callLocalTrack,
                                adaptiveLayout = adaptiveLayout,
                                notificationPermLauncher = notificationPermLauncher,
                                coroutineScope = coroutineScope
                            )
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
            co.znxdnd.echotalk.auth.EmailLinkAuthManager.getInstance(this).captureIncomingIntent(launchIntent)
        }
        val destinations = co.znxdnd.echotalk.core.navigation.NotificationDeepLinkRouter.parseIntent(
            intent = launchIntent,
            clearConsumedExtras = true
        )
        destinations.forEach { dest ->
            when (dest) {
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.ChessChallenge -> {
                    ChessOnlineRepository.getInstance().setPendingNavigation(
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
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.DirectMessage -> pendingNotificationPartnerId = dest.partnerId
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.FriendRequest -> {
                    if (!dest.userId.isNullOrBlank()) pendingNotificationPartnerId = dest.userId else pendingOpenFriendRequests = true
                }
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.LiveRoom -> pendingNotificationRoomId = dest.roomId
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.UserProfile -> pendingNotificationProfileId = dest.userId
                is co.znxdnd.echotalk.core.navigation.DeepLinkDestination.UsernameProfile -> pendingNotificationProfileUsername = dest.username
                co.znxdnd.echotalk.core.navigation.DeepLinkDestination.NotificationCenter -> pendingOpenNotificationCenter = true
                else -> Unit
            }
        }
    }

    override fun onPause() {
        super.onPause()
        co.znxdnd.echotalk.data.notifications.NotificationRealtime.getInstance(this).onAppBackgrounded()
        co.znxdnd.echotalk.audio.ChessHaptics.getInstance(this).isAppInForeground = false
        LivingCompanionController.getInstance(this).onAppBackgrounded()
        if (SupabaseConfig.isConfigured &&
            !repository.isPreSignInPreviewSession.value &&
            !repository.isOwnerPreviewActive() &&
            repository.sessionMode.value == SessionMode.AUTHENTICATED
        ) {
            lifecycleScope.launch {
                withTimeoutOrNull(8_000L) {
                    runCatching {
                        val repo = SupabaseSocialRepository.getInstance()
                        repo.setPresenceSharingEnabled(false)
                        repo.updatePresenceHeartbeat(online = false, ghostMode = repository.settings.value.ghostMode, force = true)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        soundscapePlayer.stop()
        MusicPlaybackManager.getInstance().onAppBackgrounded(repository.settings.value.keepMusicPlayingInBackground)
        co.znxdnd.echotalk.security.AppLockManager.getInstance(this).onAppBackgrounded()
    }

    override fun onResume() {
        super.onResume()
        co.znxdnd.echotalk.core.debug.HeapSampler.sampleIfDue()
        requestHighestRefreshRate()
        syncSystemAnimatorScale()
        co.znxdnd.echotalk.data.notifications.NotificationRealtime.getInstance(this).onAppForegrounded()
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
                withTimeoutOrNull(10_000L) {
                    runCatching {
                        val repo = SupabaseSocialRepository.getInstance()
                        val visibleOnline = repository.settings.value.onlineStatus && !repository.settings.value.ghostMode
                        repo.setPresenceSharingEnabled(visibleOnline)
                        repo.updatePresenceHeartbeat(
                            online = repository.settings.value.onlineStatus,
                            ghostMode = repository.settings.value.ghostMode,
                            force = true
                        )
                        co.znxdnd.echotalk.data.repository.StoriesRepository.getInstance(this@MainActivity).sweepExpiredStories()
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val openPartnerId = repository.activePartnerId.value
        val scroll = if (!openPartnerId.isNullOrBlank()) repository.getScrollPosition("dm:$openPartnerId") else 0 to 0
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
        co.znxdnd.echotalk.data.notifications.NotificationRealtime.getInstance(this).stop()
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

@androidx.compose.runtime.Composable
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
                    overflow = TextOverflow.Ellipsis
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

