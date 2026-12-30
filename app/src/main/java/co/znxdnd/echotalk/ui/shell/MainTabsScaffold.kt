package co.znxdnd.echotalk.ui.shell

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import co.znxdnd.echotalk.OwnerPreviewBanner
import co.znxdnd.echotalk.ai.GeminiChatService
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.auth.OnboardingManager
import co.znxdnd.echotalk.auth.TourState
import co.znxdnd.echotalk.calling.CallUiState
import co.znxdnd.echotalk.companion.awareness.TouchEventData
import co.znxdnd.echotalk.companion.awareness.TouchInteractionType
import co.znxdnd.echotalk.companion.awareness.TouchPosition
import co.znxdnd.echotalk.companion.controller.CompanionUiState
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.ui.FloatingLivingCompanionOverlay
import co.znxdnd.echotalk.core.network.ConnectivityWatcher
import co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.OwnerPreviewSession
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder
import co.znxdnd.echotalk.ui.components.AdaptiveNavigationRail
import co.znxdnd.echotalk.ui.components.BottomNavBar
import co.znxdnd.echotalk.ui.components.DoubleTapScrollDetector
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.components.FloatingMusicMiniPlayer
import co.znxdnd.echotalk.ui.components.FullMusicPlayerPage
import co.znxdnd.echotalk.ui.components.KeyboardNavBarController
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.components.NavBarRevealHandle
import co.znxdnd.echotalk.ui.components.NavBarScreenMemory
import co.znxdnd.echotalk.ui.components.NavBarVisibility
import co.znxdnd.echotalk.ui.components.NavTab
import co.znxdnd.echotalk.ui.components.OfflineStatusBanner
import co.znxdnd.echotalk.ui.components.PermissionRationaleDialog
import co.znxdnd.echotalk.ui.components.TopBar
import co.znxdnd.echotalk.ui.components.animatedNavBarBottomPadding
import co.znxdnd.echotalk.ui.components.hasHiddenTabUnread
import co.znxdnd.echotalk.ui.components.notifications.InAppBannerHost
import co.znxdnd.echotalk.ui.components.performNavToggleHaptic
import co.znxdnd.echotalk.ui.components.tourFocusTabForStep
import co.znxdnd.echotalk.ui.layout.AdaptiveLayoutState
import co.znxdnd.echotalk.ui.layout.AdaptiveNavigationMode
import co.znxdnd.echotalk.ui.screens.DMsScreen
import co.znxdnd.echotalk.ui.screens.DiscoverScreen
import co.znxdnd.echotalk.ui.screens.GamesScreen
import co.znxdnd.echotalk.ui.screens.GeminiChatScreen
import co.znxdnd.echotalk.ui.screens.ProfileScreen
import co.znxdnd.echotalk.ui.screens.RoomsScreen
import co.znxdnd.echotalk.ui.screens.SettingsScreen
import co.znxdnd.echotalk.ui.screens.experience.QuietRoomInvitationCard
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun MainTabsScaffold(
    context: Context,
    shellState: MainShellUiState,
    repository: EchoTalkRepository,
    aiService: GeminiChatService,
    personalizationManager: PersonalizationManager,
    onboardingManager: OnboardingManager,
    authManager: AuthManager,
    connectivityWatcher: ConnectivityWatcher,
    expFeaturesRepo: ExperienceFeaturesRepository,
    companionController: LivingCompanionController,
    companionUiState: CompanionUiState,
    tourState: TourState,
    callUiState: CallUiState,
    currentUser: User,
    users: List<User>,
    ownerPreviewSession: OwnerPreviewSession?,
    activeRoomId: String?,
    activePartnerId: String?,
    notificationUnreadTotal: Int,
    showOfflineBanner: Boolean,
    isAuthReconnecting: Boolean,
    isRetryingAuthSync: Boolean,
    isHydratingRemote: Boolean,
    isAppLocked: Boolean,
    isImmersive: Boolean,
    adaptiveLayout: AdaptiveLayoutState,
    notificationPermLauncher: ActivityResultLauncher<String>,
    onHandleNotificationTarget: (NotificationRow) -> Unit,
    mainScope: CoroutineScope
) {
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val isKeyboardOpen = imeBottomPx > navBottomPx + 8
    val customNavLayout by CustomizationStateHolder.navLayout.collectAsState()
    val hasCustomNavLayout by CustomizationStateHolder.hasCustomNavLayout.collectAsState()
    val navBarClearanceHeight = if (hasCustomNavLayout && customNavLayout.items.isNotEmpty()) {
        customNavLayout.navSize().barHeight
    } else {
        co.znxdnd.echotalk.ui.components.BottomBarStateSpecs.FIXED_HEIGHT_DP.dp
    }
    val navBarScreenMemory = remember { NavBarScreenMemory() }
    val navBarKeyboardController = remember { KeyboardNavBarController() }
    val navBarDoubleTapDetector = remember { DoubleTapScrollDetector() }
    val navBarView = LocalView.current
    val navBarHapticsEnabled = remember(navBarView) {
        EchoHapticManager.getInstance(navBarView.context).isVibrationEnabled
    }
    val navBarVisibility = remember {
        NavBarVisibility(
            onVisibilityChanged = { visible ->
                navBarScreenMemory.record(shellState.currentTab.id, visible)
                performNavToggleHaptic(view = navBarView, hapticsEnabled = navBarHapticsEnabled)
            }
        )
    }
    LaunchedEffect(shellState.currentTab.id) {
        navBarScreenMemory.switchScreen(shellState.currentTab.id, navBarVisibility)
    }
    LaunchedEffect(isKeyboardOpen, shellState.currentTab) {
        navBarKeyboardController.onKeyboardChanged(
            isKeyboardOpen = isKeyboardOpen,
            inChat = shellState.currentTab == NavTab.DMS,
            visibility = navBarVisibility
        )
    }
    val animatedBottomClearance = animatedNavBarBottomPadding(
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

    val hasBlockingOverlay = shellState.hasBlockingOverlay(
        isCallIncoming = callUiState.isIncomingVisible,
        isCallModal = callUiState.isModalVisible
    )
    val isAidenOverlayVisible = companionUiState.isCompanionEnabled &&
        !callUiState.isIncomingVisible &&
        !callUiState.isModalVisible &&
        !adaptiveLayout.isShortAndNarrow &&
        !hasBlockingOverlay &&
        companionUiState.isVisible &&
        companionUiState.isForegrounded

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
                                onOpenSettings = { shellState.showSettingsDialog = true },
                                onOpenSoundscapes = { shellState.showSoundscapeDialog = true },
                                onOpenVault = { shellState.showVaultDialog = true },
                                onTriggerBackdoor = { shellState.openDebugBackdoorIfEnabled() },
                                notificationUnreadTotal = notificationUnreadTotal,
                                onOpenNotifications = { shellState.showNotificationCenter = true },
                                onOpenSearch = { shellState.showSearchOverlay = true },
                                onOpenExploreHub = { shellState.showQuickExploreSheet = true },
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
                            activeTab = shellState.currentTab,
                            onTabSelected = { tab ->
                                shellState.currentTab = tab
                                shellState.challengeGameId = null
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
                            .padding(top = immersiveTopPad, bottom = immersiveBottomPad)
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
                            if (shellState.openedTimeCapsuleCount > 0) {
                                Surface(
                                    onClick = {
                                        shellState.openedTimeCapsuleCount = 0
                                        shellState.showLettersOverlay = true
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .testTag("time_capsule_opened_banner")
                                ) {
                                    Text(
                                        text = "A time capsule has opened. It's in your letters.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                    )
                                }
                            }
                            shellState.pendingQuietInvite?.let { invite ->
                                QuietRoomInvitationCard(
                                    session = invite,
                                    onAccept = {
                                        mainScope.launch {
                                            expFeaturesRepo.respondQuietRoom(invite.id, accept = true)
                                                .onSuccess {
                                                    shellState.pendingQuietInvite = null
                                                    shellState.activeQuietSession = invite.copy(status = "active")
                                                }
                                        }
                                    },
                                    onDecline = {
                                        mainScope.launch {
                                            expFeaturesRepo.respondQuietRoom(invite.id, accept = false)
                                            shellState.pendingQuietInvite = null
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                            AnimatedContent(
                                modifier = Modifier.weight(1f),
                                targetState = shellState.currentTab,
                                transitionSpec = {
                                    val fromIdx = NavTab.allTabs.indexOf(initialState)
                                    val toIdx = NavTab.allTabs.indexOf(targetState)
                                    EchoAnimations.smoothSwitchSpec<NavTab>(isForward = toIdx >= fromIdx).invoke(this)
                                },
                                label = "TabSwitch"
                            ) { tab ->
                                when (tab) {
                                    NavTab.DISCOVER -> DiscoverScreen(
                                        repository = repository,
                                        onStartDM = { user ->
                                            repository.setActivePartner(user.id)
                                            shellState.currentTab = NavTab.DMS
                                        },
                                        onViewProfile = { user -> shellState.selectedProfileUser = user },
                                        onLaunchGameChallenge = { gameId, oppName ->
                                            shellState.challengeGameId = gameId
                                            shellState.challengeOpponent = oppName
                                            shellState.currentTab = NavTab.ARCADE
                                        },
                                        onOpenCollections = { shellState.showCollectionsOverlay = true },
                                        onOpenLanguagePartners = { shellState.showLanguagePartnersOverlay = true },
                                        onOpenMoments = { highlightId ->
                                            shellState.momentsHighlightedId = highlightId
                                            shellState.showMomentsOverlay = true
                                        },
                                        onOpenTopic = { topicId ->
                                            shellState.forumInitialTopicId = topicId
                                            shellState.showForumsOverlay = true
                                        },
                                        onOpenLetter = { partnerOrLetterId ->
                                            shellState.letterInitialPartnerId = partnerOrLetterId
                                            shellState.showLettersOverlay = true
                                        },
                                        onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true },
                                        aidenOverlayVisible = isAidenOverlayVisible
                                    )
                                    NavTab.ROOMS -> RoomsScreen(
                                        repository = repository,
                                        onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true },
                                        onOpenPremium = {
                                            shellState.settingsInitialCategory = "premium"
                                            shellState.showSettingsDialog = true
                                        },
                                        aidenOverlayVisible = isAidenOverlayVisible
                                    )
                                    NavTab.DMS -> DMsScreen(
                                        repository = repository,
                                        onLaunchGameChallenge = { gameId, oppName ->
                                            shellState.challengeGameId = gameId
                                            shellState.challengeOpponent = oppName
                                            shellState.currentTab = NavTab.ARCADE
                                        },
                                        onViewProfile = { user -> shellState.selectedProfileUser = user },
                                        aiService = aiService,
                                        onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true },
                                        onOpenPremium = {
                                            shellState.settingsInitialCategory = "premium"
                                            shellState.showSettingsDialog = true
                                        },
                                        aidenOverlayVisible = isAidenOverlayVisible
                                    )
                                    NavTab.AI -> GeminiChatScreen(
                                        onNavigateToTab = { navTab ->
                                            shellState.currentTab = navTab
                                            shellState.challengeGameId = null
                                        },
                                        onStartDMWithDraft = { userId, draft ->
                                            if (draft.isNotBlank()) {
                                                personalizationManager.saveDmDraft(userId, draft)
                                            }
                                            repository.setActivePartner(userId)
                                            shellState.currentTab = NavTab.DMS
                                        },
                                        onOpenSoundscapes = { shellState.showSoundscapeDialog = true },
                                        onOpenVault = { shellState.showVaultDialog = true },
                                        onLaunchGame = { gameId ->
                                            shellState.challengeGameId = gameId
                                            shellState.challengeOpponent = "Friend"
                                            shellState.currentTab = NavTab.ARCADE
                                        }
                                    )
                                    NavTab.ARCADE -> GamesScreen(
                                        repository = repository,
                                        initialGameId = shellState.challengeGameId,
                                        opponentName = shellState.challengeOpponent,
                                        aidenOverlayVisible = isAidenOverlayVisible,
                                        onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true }
                                    )
                                    NavTab.PROFILE -> ProfileScreen(
                                        repository = repository,
                                        onOpenVault = { shellState.showVaultDialog = true },
                                        onOpenSoundscapes = { shellState.showSoundscapeDialog = true },
                                        onTriggerBackdoor = { shellState.openDebugBackdoorIfEnabled() },
                                        onOpenVerification = { shellState.showBlueTickVerification = true },
                                        onOpenSetupPreferences = {
                                            onboardingManager.openProfilePreferencesSetup(currentUser.id)
                                        },
                                        onOpenPremium = {
                                            shellState.settingsInitialCategory = "premium"
                                            shellState.showSettingsDialog = true
                                        },
                                        onOpenSavedMessages = { shellState.showCollectionsOverlay = true },
                                        onViewScannedProfile = { scanned -> shellState.selectedProfileUser = scanned },
                                        onOpenMoments = { highlightId ->
                                            shellState.momentsHighlightedId = highlightId
                                            shellState.showMomentsOverlay = true
                                        },
                                        aidenOverlayVisible = isAidenOverlayVisible,
                                        onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true }
                                    )
                                    NavTab.SETTINGS -> SettingsScreen(
                                        repository = repository,
                                        onTriggerBackdoor = { shellState.openDebugBackdoorIfEnabled() },
                                        onOpenVault = { shellState.showVaultDialog = true },
                                        onOpenSafetyVault = { shellState.showSafetyVaultScreen = true },
                                        onDismiss = { shellState.currentTab = NavTab.DISCOVER },
                                        onOpenEditProfile = { shellState.showEditProfileDialog = true },
                                        onReplayOnboarding = {
                                            onboardingManager.replayOnboarding(currentUser.id)
                                        },
                                        onOpenUserGuide = { shellState.showUserGuideScreen = true },
                                        onOpenBlueTickVerification = { shellState.showBlueTickVerification = true },
                                        onOpenVerificationReview = { shellState.showVerificationReview = true },
                                        onOpenNotificationSettings = { shellState.showNotificationSettings = true },
                                        onOpenCollections = { shellState.showCollectionsOverlay = true },
                                        onOpenLanguages = { shellState.showLanguageSettingsOverlay = true },
                                        onOpenDrafts = { shellState.showDraftsOverlay = true },
                                        onOpenSupport = { shellState.showSupportScreen = true },
                                        onOpenSafetyCenter = { shellState.showSafetyCenterScreen = true },
                                        onOpenPrivacyData = { shellState.showPrivacyDataScreen = true },
                                        requestDeleteAccountKey = shellState.settingsDeleteRequestKey
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val showFloatingBottomBar = !isImmersive &&
                !isKeyboardOpen &&
                adaptiveLayout.navigationMode == AdaptiveNavigationMode.BOTTOM_BAR
            val activeTourTargetTab = if (tourState.isVisible && !tourState.showCelebration) {
                tourFocusTabForStep(tourState.stepIndex)
            } else {
                null
            }
            val riseOffsetPx = with(density) { co.znxdnd.echotalk.ui.components.BottomBarStateSpecs.HIDE_RISE_OFFSET_DP.dp.roundToPx() }
            AnimatedVisibility(
                visible = showFloatingBottomBar && navBarVisibility.isVisible,
                enter = slideInVertically(
                    initialOffsetY = { riseOffsetPx },
                    animationSpec = tween(durationMillis = 180)
                ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                exit = slideOutVertically(
                    targetOffsetY = { fullHeight -> fullHeight + 24 },
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)
                ) + fadeOut(animationSpec = tween(durationMillis = 150)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                BottomNavBar(
                    activeTab = shellState.currentTab,
                    onTabSelected = { tab ->
                        shellState.currentTab = tab
                        shellState.challengeGameId = null
                    },
                    dmBadgeCount = notificationUnreadTotal,
                    currentUser = currentUser,
                    tourFocusTab = activeTourTargetTab,
                    onTabBoundsChanged = { tab, rect ->
                        shellState.tourTabBounds[tab] = rect
                    },
                    onHideBar = { navBarVisibility.hide() },
                    onDoubleTapActiveTab = { tab ->
                        if (navBarDoubleTapDetector.registerTap(tab.id, isAlreadyActive = true)) {
                            repository.triggerScrollToTop(tab.id)
                        }
                    }
                )
            }
            AnimatedVisibility(
                visible = showFloatingBottomBar && !navBarVisibility.isVisible,
                enter = slideInVertically(
                    initialOffsetY = { fullHeight -> fullHeight },
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 380f)
                ) + fadeIn(animationSpec = tween(durationMillis = 140)),
                exit = fadeOut(animationSpec = tween(durationMillis = 100)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                val showHiddenUnreadDot = hasHiddenTabUnread(
                    activeTabId = shellState.currentTab.id,
                    unreadByTabId = mapOf(NavTab.DMS.id to notificationUnreadTotal)
                )
                NavBarRevealHandle(
                    onShowBar = { navBarVisibility.show() },
                    showUnreadDot = showHiddenUnreadDot
                )
            }

            val rubyController = remember(context) {
                co.znxdnd.echotalk.companion.controller.LivingCompanionController.getRubyInstance(context)
            }
            val rubyOverlayUiState by rubyController.uiState.collectAsState()
            if (companionUiState.isCompanionEnabled &&
                !callUiState.isIncomingVisible &&
                !callUiState.isModalVisible &&
                !adaptiveLayout.isShortAndNarrow
            ) {
                FloatingLivingCompanionOverlay(
                    controller = companionController,
                    isImmersiveScreen = isImmersive,
                    isPaused = hasBlockingOverlay || !companionUiState.isVisible || !companionUiState.isForegrounded,
                    onOpenStudio = { shellState.showCompanionStudio = true },
                    activeScreenId = shellState.currentTab.id
                )
            } else if (rubyOverlayUiState.isCompanionEnabled &&
                !callUiState.isIncomingVisible &&
                !callUiState.isModalVisible &&
                !adaptiveLayout.isShortAndNarrow
            ) {
                FloatingLivingCompanionOverlay(
                    controller = rubyController,
                    isImmersiveScreen = isImmersive,
                    isPaused = hasBlockingOverlay || !rubyOverlayUiState.isVisible || !rubyOverlayUiState.isForegrounded,
                    onOpenStudio = { shellState.showCompanionStudio = true },
                    activeScreenId = shellState.currentTab.id,
                    characterSlot = { slotMod ->
                        val rubyMusicState by MusicPlaybackManager.getInstance().playbackState.collectAsState()
                        co.znxdnd.echotalk.companion.ruby.Ruby3DView(
                            bodyAction = "Idle",
                            companionEvent = co.znxdnd.echotalk.companion.ruby.RubyCompanionEvent.CURIOUS_LOOK,
                            eventToken = shellState.currentTab.ordinal.toLong() + 1L,
                            isMusicPlaying = rubyMusicState.isPlaying,
                            isVisible = !hasBlockingOverlay && rubyOverlayUiState.isVisible,
                            enableHairTouchPhysics = false,
                            modifier = slotMod
                        )
                    }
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
                MusicPlaybackManager.getInstance()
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
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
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
                shellState.currentTab = NavTab.DMS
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
                FullMusicPlayerPage(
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
                onOpenNotification = onHandleNotificationTarget,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}
