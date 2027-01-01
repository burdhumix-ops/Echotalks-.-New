package co.znxdnd.echotalk.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import co.znxdnd.echotalk.audio.UiSoundManager
import co.znxdnd.echotalk.auth.AuthManager
import co.znxdnd.echotalk.data.discover.DiscoverRepository
import co.znxdnd.echotalk.data.local.OfflineQueueManager
import co.znxdnd.echotalk.data.local.SyncManager
import co.znxdnd.echotalk.data.personalization.AnimationLevel
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.security.AppLockManager
import co.znxdnd.echotalk.ui.components.*
import co.znxdnd.echotalk.ui.components.discover.DiscoverHiddenListSheet
import co.znxdnd.echotalk.ui.components.presence.PresencePickerSheet
import co.znxdnd.echotalk.ui.screens.experience.ExperienceSettingsScreen
import co.znxdnd.echotalk.ui.screens.settings.*
import co.znxdnd.echotalk.ui.screens.storage.ManageStorageScreen
import co.znxdnd.echotalk.ui.theme.*
import co.znxdnd.echotalk.companion.identity.CompanionIdentity
import co.znxdnd.echotalk.companion.ruby.RubyCompanionSettingsPage
import co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder
import co.znxdnd.echotalk.navigation.custom.DiscardNavChangesDialog
import co.znxdnd.echotalk.navigation.custom.NavEditorContent
import co.znxdnd.echotalk.navigation.custom.NavEditorState
import co.znxdnd.echotalk.navigation.custom.NavIconCatalog
import co.znxdnd.echotalk.premium.DataStorePremiumCache
import co.znxdnd.echotalk.premium.PlanUiModel
import co.znxdnd.echotalk.premium.PremiumBilling
import co.znxdnd.echotalk.premium.PremiumPage
import co.znxdnd.echotalk.premium.PremiumProducts
import co.znxdnd.echotalk.premium.PremiumRepository
import co.znxdnd.echotalk.ui.components.part6.AidenCharacterSettingsPage
import co.znxdnd.echotalk.ui.components.part6.AppFeatures
import co.znxdnd.echotalk.ui.components.part6.AppIconPickerPage
import co.znxdnd.echotalk.ui.components.part6.CustomizationDashboardPage
import co.znxdnd.echotalk.ui.components.part6.CustomizationDestination
import co.znxdnd.echotalk.ui.motion.EchoMotion
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.PerformanceManager
import co.znxdnd.echotalk.weather.DiscardWeatherChangesDialog
import co.znxdnd.echotalk.weather.WeatherEditorState
import co.znxdnd.echotalk.weather.WeatherPrefs
import co.znxdnd.echotalk.weather.WeatherSettingsContent
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    repository: EchoTalkRepository,
    onDismiss: () -> Unit,
    onTriggerBackdoor: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSafetyVault: () -> Unit = {},
    onOpenEditProfile: () -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onOpenUserGuide: () -> Unit = {},
    onOpenBlueTickVerification: () -> Unit = {},
    onOpenVerificationReview: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenCollections: () -> Unit = {},
    onOpenLanguages: () -> Unit = {},
    onOpenDrafts: () -> Unit = {},
    onOpenSupport: () -> Unit = {},
    onOpenSafetyCenter: () -> Unit = {},
    onOpenPrivacyData: () -> Unit = {},
    requestDeleteAccountKey: Int = 0,
    initialCategory: String? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val mainListState = rememberLazyListState()
    var mainSearchQuery by remember { mutableStateOf("") }
    val dividerThresholdPx = remember(density) { with(density) { EchoGlassHeaderSpecs.DIVIDER_SCROLL_THRESHOLD.roundToPx() } }
    val isMainHeaderCollapsed by remember {
        derivedStateOf {
            mainListState.firstVisibleItemIndex > 0 || mainListState.firstVisibleItemScrollOffset > 24
        }
    }
    val showMainHeaderDivider by remember(dividerThresholdPx) {
        derivedStateOf {
            mainListState.firstVisibleItemIndex > 0 || mainListState.firstVisibleItemScrollOffset >= dividerThresholdPx
        }
    }

    val currentUser by repository.currentUser.collectAsState()
    val activeTheme by repository.theme.collectAsState()
    val users by repository.users.collectAsState()
    val settings by repository.settings.collectAsState()
    val isOffline by repository.isOffline.collectAsState()

    val offlineQueueManager = remember { OfflineQueueManager.getInstance(context) }
    val roomTasks by offlineQueueManager.pendingTasks.collectAsState(initial = emptyList())

    val personalizationManager = remember { PersonalizationManager.getInstance(context) }
    val personalizationConfig by personalizationManager.config.collectAsState()
    val myPresence by PresenceRepository.getInstance().myPresence.collectAsState()

    val appLockManager = remember { AppLockManager.getInstance(context) }
    val isPinLockEnabled by appLockManager.isPinEnabled.collectAsState()
    val isBiometricLockEnabled by appLockManager.isBiometricEnabled.collectAsState()
    val lockOnBackground by appLockManager.lockOnBackground.collectAsState()

    val authManager = remember { AuthManager.getInstance(context) }
    val isAuthSignedIn by authManager.isSignedIn.collectAsState()
    val authIdToken by authManager.idToken.collectAsState()
    val isGoogleSignedIn = remember(currentUser.id, isAuthSignedIn, authIdToken) {
        authManager.isGoogleAccountSession()
    }
    val googleEmail by authManager.userEmail.collectAsState()

    val isRoleGatewayUnlocked by repository.isRoleGatewayUnlocked.collectAsState()
    val safetyReviewerRole by repository.safetyReviewerRole.collectAsState()
    val ownerPreviewSession by repository.ownerPreviewSession.collectAsState()
    val isOfficialOwner = ownerPreviewSession == null &&
        (currentUser.isOfficialOwner || (isRoleGatewayUnlocked && currentUser.role == "owner"))
    val isOwner = isOfficialOwner || (ownerPreviewSession == null && isRoleGatewayUnlocked && currentUser.role == "owner")
    val isSafetyReviewer = ownerPreviewSession == null && (!safetyReviewerRole.isNullOrBlank() || isOfficialOwner)
    val canOpenOwnerCenter = isOwner || isSafetyReviewer
    var selectedCategory by remember(initialCategory) { mutableStateOf<String?>(initialCategory) }
    var showPresencePicker by remember { mutableStateOf(false) }
    var showLittleThingsScreen by remember { mutableStateOf(false) }
    val savedNavLayout by CustomizationStateHolder.navLayout.collectAsState()
    val weatherPrefs by CustomizationStateHolder.weatherPrefs.collectAsState()
    var navEditorState by remember(savedNavLayout) { mutableStateOf(NavEditorState(savedNavLayout, savedNavLayout)) }
    var navEditorMessage by remember { mutableStateOf<String?>(null) }
    var showDiscardNavDialog by remember { mutableStateOf(false) }
    var weatherEditorState by remember(weatherPrefs) { mutableStateOf(WeatherEditorState(weatherPrefs, weatherPrefs)) }
    var weatherEditorMessage by remember { mutableStateOf<String?>(null) }
    var showDiscardWeatherDialog by remember { mutableStateOf(false) }
    val premiumRepo = remember(context) {
        PremiumRepository.getOrInit(DataStorePremiumCache.getInstance(context))
    }
    val entitlements by premiumRepo.state.collectAsState()
    val premiumBilling = remember(context, premiumRepo, coroutineScope) {
        PremiumBilling(context, premiumRepo, coroutineScope)
    }
    val billingProducts by premiumBilling.productDetails.collectAsState()
    val billingStatusMsg by premiumBilling.statusMessage.collectAsState()
    var selectedPlanId by remember { mutableStateOf<String?>(PremiumProducts.MONTHLY) }
    var premiumStatusMsg by remember { mutableStateOf<String?>(null) }

    DisposableEffect(premiumBilling) {
        premiumBilling.connect()
        onDispose { premiumBilling.endConnection() }
    }

    LaunchedEffect(context) {
        CustomizationStateHolder.hydrate(context) { currentUser.id }
    }

    fun navigateBack() {
        when (selectedCategory) {
            "nav_editor" -> {
                if (navEditorState.isDirty) {
                    showDiscardNavDialog = true
                } else {
                    navEditorMessage = null
                    selectedCategory = "customization"
                }
            }
            "weather_effects" -> {
                if (weatherEditorState.isDirty) {
                    showDiscardWeatherDialog = true
                } else {
                    weatherEditorMessage = null
                    selectedCategory = "customization"
                }
            }
            "aiden_character", "app_icon", "personalization" -> selectedCategory = "customization"
            "ruby_companion" -> selectedCategory = null
            "customization", "premium" -> selectedCategory = null
            null -> onDismiss()
            else -> selectedCategory = null
        }
    }

    BackHandler { navigateBack() }

    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showChangeEmailDialog by remember { mutableStateOf(false) }
    var showEmailLinkDialog by remember { mutableStateOf(false) }
    var emailLinkStatus by remember { mutableStateOf<String?>(null) }
    var emailLinkError by remember { mutableStateOf<String?>(null) }
    val emailLinkManager = remember(context) {
        co.znxdnd.echotalk.auth.EmailLinkAuthManager.getInstance(context)
    }
    val isSendingEmailLink by emailLinkManager.isBusy.collectAsState()
    val linkedAccountsManager = remember(context) {
        co.znxdnd.echotalk.auth.LinkedAccountsManager.getInstance(context)
    }
    var linkedProviders by remember(currentUser.id) {
        mutableStateOf(linkedAccountsManager.loadLinkedProviders())
    }
    var showGoogleAuthDialog by remember { mutableStateOf(false) }
    val googleAuthManager = remember(context) {
        co.znxdnd.echotalk.auth.GoogleAuthManager.getInstance(context)
    }
    val googleAuthState by googleAuthManager.state.collectAsState()
    var showPhoneAuthDialog by remember { mutableStateOf(false) }
    val phoneAuthManager = remember(context) {
        co.znxdnd.echotalk.auth.PhoneAuthManager.getInstance(context)
    }
    val phoneAuthState by phoneAuthManager.state.collectAsState()
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var isLoggingOut by remember { mutableStateOf(false) }
    var showDeactivateConfirmDialog by remember { mutableStateOf(false) }
    var isDeactivating by remember { mutableStateOf(false) }
    var deactivateErrorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deleteAccountStep by remember { mutableIntStateOf(1) }
    var deleteAccountPassword by remember { mutableStateOf("") }
    var deletePasswordVisible by remember { mutableStateOf(false) }
    var deleteAccountConfirmText by remember { mutableStateOf("") }
    var deleteAccountError by remember { mutableStateOf<String?>(null) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var showBlockedUsersDialog by remember { mutableStateOf(false) }
    var showReportUserDialog by remember { mutableStateOf(false) }
    var showHelpFaqDialog by remember { mutableStateOf(false) }
    var showReportProblemDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showUserGuideDialog by remember { mutableStateOf(false) }
    var showPrivacyPinDialog by remember { mutableStateOf(false) }
    var showHiddenListSheet by remember { mutableStateOf(false) }
    var showConfirmTurnOffDiscoverDialog by remember { mutableStateOf(false) }
    var showDevicesSheet by remember { mutableStateOf(false) }

    val discoverRepo = remember { DiscoverRepository.getInstance() }
    var discoverForEveryone by remember { mutableStateOf(true) }
    var isUpdatingDiscoverSetting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching {
            discoverRepo.appSettings().onSuccess { settings ->
                discoverForEveryone = settings.discoverEnabled
            }
        }
    }

    fun applyDiscoverSetting(value: Boolean) {
        isUpdatingDiscoverSetting = true
        coroutineScope.launch {
            discoverRepo.setDiscoverEnabled(value)
                .onSuccess {
                    discoverForEveryone = value
                    isUpdatingDiscoverSetting = false
                }
                .onFailure { err ->
                    isUpdatingDiscoverSetting = false
                    val msg = err.message?.takeIf { it.isNotBlank() } ?: "Failed to update Discover setting"
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
        }
    }

    LaunchedEffect(requestDeleteAccountKey) {
        if (requestDeleteAccountKey > 0) {
            selectedCategory = "account"
            deleteAccountStep = 1
            deleteAccountPassword = ""
            deletePasswordVisible = false
            deleteAccountConfirmText = ""
            deleteAccountError = null
            showDeleteAccountDialog = true
        }
    }

    // Mic permission launcher
    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micPermissionGranted = granted
    }

    val themeColors = ThemeManager.colors
    val isAuroraPulse = themeColors.isAuroraPulse

    Box(modifier = Modifier.fillMaxSize()) {
        themeColors.artworkResId?.let { artworkRes ->
            SpecialArtworkBackground(
                artworkResId = artworkRes,
                veilTop = themeColors.artworkVeilTop,
                veilBottom = themeColors.artworkVeilBottom,
                modifier = Modifier.matchParentSize()
            )
        }
        if (isAuroraPulse) {
            AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
        }
        LiveThemePalettes.forTheme(activeTheme)?.let { livePalette ->
            LiveThemeBackground(palette = livePalette, modifier = Modifier.matchParentSize())
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = echoScaffoldContainerColor(),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = LocalFloatingBottomBarClearance.current)
                )
            },
            topBar = {
                val topBarTitle = when (selectedCategory) {
                    null -> "Settings"
                    "account" -> "Account & Profile"
                    "appearance" -> "Appearance & Themes"
                    "privacy" -> "Privacy & Safety"
                    "notifications" -> "Notifications & Haptics"
                    "chats" -> "Chats & Messages"
                    "rooms" -> "Rooms & Voice Calls"
                    "storage" -> "Local Storage & Cache"
                    "manage_storage" -> "Storage"
                    "performance" -> "Performance & Sync"
                    "chess" -> "Chess & Arcade"
                    "help" -> "Help & About"
                    "owner" -> "Owner Command Center"
                    "premium" -> "Premium"
                    "customization" -> "Customization"
                    "nav_editor" -> "Navigation Bar"
                    "weather_effects" -> "Weather Effects"
                    "aiden_character" -> CompanionIdentity.DISPLAY_NAME
                    "ruby_companion" -> "Ruby (Companion)"
                    "app_icon" -> "App Icon"
                    "personalization" -> "Personalization"
                    else -> "Settings"
                }
                val isCollapsed = if (selectedCategory == null) isMainHeaderCollapsed else true
                val showDivider = if (selectedCategory == null) showMainHeaderDivider else true
                EchoGlassTopBar(
                    title = topBarTitle,
                    collapsed = isCollapsed,
                    showDivider = showDivider,
                    onBack = {
                        EchoHapticManager.getInstance(context).performPixelClick(view)
                        navigateBack()
                    },
                    backIcon = if (selectedCategory != null) Icons.AutoMirrored.Filled.ArrowBack else Icons.Default.Close,
                    backContentDescription = if (selectedCategory != null) "Back to Settings" else "Close Settings",
                    onCollapsedSearchClick = if (selectedCategory == null) {
                        {
                            coroutineScope.launch {
                                mainListState.animateScrollToItem(0)
                            }
                        }
                    } else null,
                    actions = {
                        if (selectedCategory == null && canOpenOwnerCenter) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        EchoHapticManager.getInstance(context).performPixelClick(view)
                                        selectedCategory = "owner"
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isOwner) "OWNER" else "SAFETY",
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = {
                        val forward = targetState != null
                        if (forward) {
                            slideInHorizontally(tween(EchoMotion.SLOW_MS, easing = EchoMotion.Standard)) { it / 3 } togetherWith
                                slideOutHorizontally(tween(EchoMotion.SLOW_MS, easing = EchoMotion.Standard)) { -it / 3 }
                        } else {
                            slideInHorizontally(tween(EchoMotion.SLOW_MS, easing = EchoMotion.Standard)) { -it / 3 } togetherWith
                                slideOutHorizontally(tween(EchoMotion.SLOW_MS, easing = EchoMotion.Standard)) { it / 3 }
                        }
                    },
                    label = "SettingsNavigationTransition"
                ) { category ->
                    when (category) {
                        null -> {
                            SettingsMainIngredientsPage(
                                currentUser = currentUser,
                                isGoogleSignedIn = isGoogleSignedIn,
                                googleEmail = googleEmail,
                                activeThemeName = activeTheme.name,
                                isOwner = canOpenOwnerCenter,
                                discoverForEveryone = discoverForEveryone,
                                isUpdatingDiscoverSetting = isUpdatingDiscoverSetting,
                                onToggleDiscoverForEveryone = { newValue ->
                                    if (!newValue) {
                                        showConfirmTurnOffDiscoverDialog = true
                                    } else {
                                        applyDiscoverSetting(true)
                                    }
                                },
                                onSelectCategory = { catId ->
                                    EchoHapticManager.getInstance(context).performPixelClick(view)
                                    selectedCategory = catId
                                },
                                onSelectSearchEntry = { entry ->
                                    EchoHapticManager.getInstance(context).performPixelClick(view)
                                    when (entry.id) {
                                        "status" -> showPresencePicker = true
                                        "account_access", "my_preferences" -> selectedCategory = "account"
                                        "saved" -> onOpenCollections()
                                        "languages" -> onOpenLanguages()
                                        "drafts" -> onOpenDrafts()
                                        "verification" -> onOpenBlueTickVerification()
                                        "little_things", "appearance", "high_contrast_accessibility" -> selectedCategory = "appearance"
                                        "notifications" -> onOpenNotificationSettings()
                                        "privacy_data" -> onOpenPrivacyData()
                                        "safety_center" -> onOpenSafetyCenter()
                                        "privacy" -> selectedCategory = "privacy"
                                        "chats", "quick_replies", "music_background", "open_settings_on_launch" -> selectedCategory = "chats"
                                        "rooms" -> selectedCategory = "rooms"
                                        "storage", "storage_local" -> selectedCategory = "storage"
                                        "storage_drive" -> selectedCategory = "manage_storage"
                                        "performance", "personalization" -> selectedCategory = "performance"
                                        "chess" -> selectedCategory = "chess"
                                        "help", "support" -> selectedCategory = "help"
                                        else -> {}
                                    }
                                },
                                onOpenEditProfile = onOpenEditProfile,
                                onOpenLanguages = onOpenLanguages,
                                onSignOut = { showLogoutConfirmDialog = true },
                                onDeleteAccount = {
                                    selectedCategory = "account"
                                    showDeleteAccountDialog = true
                                },
                                listState = mainListState,
                                searchQuery = mainSearchQuery,
                                onSearchQueryChange = { mainSearchQuery = it },
                                onSelectRegistryEntry = { entry ->
                                    EchoHapticManager.getInstance(context).performPixelClick(view)
                                    when (entry.route) {
                                        "action:status" -> showPresencePicker = true
                                        "action:saved" -> onOpenCollections()
                                        "action:drafts" -> onOpenDrafts()
                                        "action:verification" -> onOpenBlueTickVerification()
                                        "action:safety_center" -> onOpenSafetyCenter()
                                        "action:privacy_data" -> onOpenPrivacyData()
                                        "action:languages" -> onOpenLanguages()
                                        "admin:discover" -> Unit
                                        else -> selectedCategory = entry.route
                                    }
                                }
                            )
                        }
                        "account" -> {
                            SettingsAccountPage(
                                currentUser = currentUser,
                                isGoogleSignedIn = isGoogleSignedIn,
                                myPresence = myPresence,
                                semanticTokens = ThemeManager.getSemanticTokens(activeTheme),
                                onOpenStatus = { showPresencePicker = true },
                                onOpenSaved = onOpenCollections,
                                onOpenLanguages = onOpenLanguages,
                                onOpenDrafts = onOpenDrafts,
                                onOpenEditProfile = onOpenEditProfile,
                                onOpenBlueTickVerification = onOpenBlueTickVerification,
                                onOpenNotificationSettings = onOpenNotificationSettings,
                                onOpenLittleThings = { selectedCategory = "appearance" },
                                onOpenDevices = { showDevicesSheet = true },
                                onChangeEmail = { showChangeEmailDialog = true },
                                onChangePassword = { showChangePasswordDialog = true },
                                onOpenGoogleAuth = {
                                    googleAuthManager.reset()
                                    showGoogleAuthDialog = true
                                },
                                onOpenEmailLink = {
                                    emailLinkStatus = null
                                    emailLinkError = null
                                    showEmailLinkDialog = true
                                },
                                onOpenPhoneAuth = {
                                    phoneAuthManager.reset()
                                    showPhoneAuthDialog = true
                                },
                                linkedProviders = linkedProviders,
                                onUnlinkProvider = { providerId ->
                                    coroutineScope.launch {
                                        linkedAccountsManager.unlinkProvider(providerId)
                                            .onSuccess { updated ->
                                                linkedProviders = updated
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Sign-in method unlinked.",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            .onFailure { err ->
                                                android.widget.Toast.makeText(
                                                    context,
                                                    err.message ?: "Could not unlink provider.",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                    }
                                },
                                onSignOut = { showLogoutConfirmDialog = true },
                                onDeactivateAccount = { showDeactivateConfirmDialog = true },
                                onDeleteAccount = { showDeleteAccountDialog = true },
                                currentEmail = googleEmail.orEmpty()
                            )
                        }
                        "appearance" -> {
                            ExperienceSettingsScreen(
                                onBack = { selectedCategory = null }
                            )
                        }
                        "privacy" -> {
                            SettingsPrivacyPage(
                                settings = settings,
                                personalizationEnabled = personalizationConfig.personalizationEnabled,
                                isPinLockEnabled = isPinLockEnabled,
                                isBiometricLockEnabled = isBiometricLockEnabled,
                                lockOnBackground = lockOnBackground,
                                semanticColors = ThemeManager.getSemanticColors(activeTheme),
                                onUpdateGhostMode = { repository.updateGhostMode(it) },
                                onUpdateProfileVisibility = { repository.updateProfileVisibility(it) },
                                onUpdateOnlineStatus = { repository.updateOnlineStatus(it) },
                                onUpdateReadReceipts = { repository.updateReadReceipts(it) },
                                onUpdateTypingIndicators = { repository.updateTypingIndicators(it) },
                                onUpdateDmPermissions = { repository.updateDmPermissions(it) },
                                onTogglePersonalization = { personalizationManager.setPersonalizationEnabled(it) },
                                onClearPersonalizationData = { personalizationManager.clearPersonalizationData() },
                                onOpenPinSetup = { showPrivacyPinDialog = true },
                                onToggleLockOnBackground = { appLockManager.setLockOnBackground(it) },
                                onLockNow = { appLockManager.lockNow() },
                                onOpenBlockedUsers = { showBlockedUsersDialog = true },
                                onOpenReportUser = { showReportUserDialog = true },
                                onOpenSafetyCenter = onOpenSafetyCenter,
                                onOpenPrivacyData = onOpenPrivacyData,
                                currentUserId = currentUser.id
                            )
                        }
                        "premium" -> {
                            val monthlyDetails = billingProducts.firstOrNull { it.productId == PremiumProducts.MONTHLY }
                            val yearlyDetails = billingProducts.firstOrNull { it.productId == PremiumProducts.YEARLY }
                            val monthlyOffer = monthlyDetails?.subscriptionOfferDetails?.firstOrNull()
                            val yearlyOffer = yearlyDetails?.subscriptionOfferDetails?.firstOrNull()
                            val monthlyPrice = monthlyOffer?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
                            val yearlyPrice = yearlyOffer?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
                            val plans = remember(monthlyPrice, yearlyPrice) {
                                listOf(
                                    PlanUiModel(
                                        id = PremiumProducts.MONTHLY,
                                        title = "Monthly",
                                        price = monthlyPrice ?: "Price loads from Google Play",
                                        period = "Billed monthly",
                                        isPriceLoaded = monthlyPrice != null
                                    ),
                                    PlanUiModel(
                                        id = PremiumProducts.YEARLY,
                                        title = "Yearly",
                                        price = yearlyPrice ?: "Price loads from Google Play",
                                        period = "Billed annually",
                                        isRecommended = true,
                                        isPriceLoaded = yearlyPrice != null
                                    )
                                )
                            }
                            PremiumPage(
                                entitlements = entitlements,
                                plans = plans,
                                selectedPlanId = selectedPlanId,
                                statusMessage = billingStatusMsg ?: premiumStatusMsg,
                                isBusy = false,
                                onSelectPlan = { selectedPlanId = it },
                                onSubscribe = {
                                    val activity = context as? android.app.Activity
                                    val chosenDetails = if (selectedPlanId == PremiumProducts.YEARLY) yearlyDetails else monthlyDetails
                                    val chosenOffer = if (selectedPlanId == PremiumProducts.YEARLY) yearlyOffer else monthlyOffer
                                    if (activity != null && chosenDetails != null && chosenOffer != null) {
                                        premiumBilling.buy(activity, chosenDetails, chosenOffer.offerToken)
                                    } else {
                                        premiumStatusMsg = "Premium purchases aren't set up yet."
                                    }
                                },
                                onRestore = {
                                    premiumBilling.restore()
                                },
                                onManageSubscription = {
                                    premiumBilling.openManageSubscriptions(context)
                                },
                                onClose = { selectedCategory = null }
                            )
                        }
                        "customization" -> {
                            CustomizationDashboardPage(
                                features = AppFeatures(
                                    character = true,
                                    notifications = true,
                                    themes = true,
                                    animations = true,
                                    appIcon = true,
                                    personalization = true
                                ),
                                onSelect = { destination ->
                                    selectedCategory = when (destination) {
                                        CustomizationDestination.NavigationBar -> {
                                            navEditorState = NavEditorState(savedNavLayout, savedNavLayout)
                                            navEditorMessage = null
                                            "nav_editor"
                                        }
                                        CustomizationDestination.WeatherEffects -> {
                                            weatherEditorState = WeatherEditorState(weatherPrefs, weatherPrefs)
                                            weatherEditorMessage = null
                                            "weather_effects"
                                        }
                                        CustomizationDestination.Personalization -> "personalization"
                                        CustomizationDestination.AppIcon -> "app_icon"
                                        is CustomizationDestination.ExistingSettings -> when (destination.anchor) {
                                            "character" -> "aiden_character"
                                            "notifications" -> "notifications"
                                            "themes" -> "personalization"
                                            "animations" -> "performance"
                                            else -> null
                                        }
                                    }
                                }
                            )
                        }
                        "nav_editor" -> {
                            val specs = remember { NavIconCatalog.specs(NavTab.allTabs) }
                            NavEditorContent(
                                state = navEditorState,
                                specs = specs,
                                message = navEditorMessage,
                                onDraftChange = { navEditorState = navEditorState.withDraft(it) },
                                onMessage = { navEditorMessage = it },
                                onResetDraft = {
                                    navEditorState = navEditorState.withDraft(CustomizationStateHolder.defaultNavLayout())
                                },
                                onApply = {
                                    CustomizationStateHolder.applyNavLayout(context, navEditorState.draft) { currentUser.id }
                                    navEditorState = navEditorState.applied()
                                    navEditorMessage = "Navigation bar saved."
                                }
                            )
                        }
                        "weather_effects" -> {
                            WeatherSettingsContent(
                                prefs = weatherEditorState.draft,
                                message = weatherEditorMessage,
                                onPrefsChange = { next ->
                                    weatherEditorState = weatherEditorState.withDraft(next)
                                    weatherEditorMessage = null
                                },
                                onResetDraft = {
                                    weatherEditorState = weatherEditorState.withDraft(WeatherPrefs())
                                    weatherEditorMessage = null
                                },
                                onApply = {
                                    CustomizationStateHolder.updateWeatherPrefs(context, weatherEditorState.draft) { currentUser.id }
                                    weatherEditorState = weatherEditorState.applied()
                                    weatherEditorMessage = "Weather settings saved."
                                }
                            )
                        }
                        "aiden_character" -> {
                            AidenCharacterSettingsPage(
                                onOpenStudio = {
                                    selectedCategory = null
                                    onDismiss()
                                }
                            )
                        }
                        "ruby_companion" -> {
                            RubyCompanionSettingsPage()
                        }
                        "app_icon" -> {
                            AppIconPickerPage(
                                entitlements = entitlements,
                                onOpenPremium = { selectedCategory = "premium" }
                            )
                        }
                        "personalization" -> {
                            PersonalizationSettingsView(
                                repository = repository,
                                initialSection = "themes",
                                onOpenPremium = { selectedCategory = "premium" }
                            )
                        }
                        "notifications" -> {
                            SettingsNotificationsPage(
                                settings = settings,
                                onUpdateNotification = { opt, enabled -> repository.updateNotificationOption(opt, enabled) },
                                onUpdateQuickReactionEmoji = { emoji -> repository.updateQuickReactionEmoji(emoji) },
                                onUpdateReactionNotificationScope = { scope -> repository.updateReactionNotificationScope(scope) },
                                onUpdateHideReactionPreview = { hide -> repository.updateHideReactionPreview(hide) }
                            )
                        }
                        "chats" -> {
                            SettingsChatsPage(
                                settings = settings,
                                semanticTokens = ThemeManager.getSemanticTokens(activeTheme),
                                onUpdateReadReceipts = { repository.updateReadReceipts(it) },
                                onUpdateTypingIndicators = { repository.updateTypingIndicators(it) },
                                onUpdateEnterKey = { repository.updateEnterKeySends(it) },
                                onUpdateTimestamps = { repository.updateShowTimestamps(it) },
                                onUpdateAutoDownloadImages = { repository.updateAutoDownloadImages(it) },
                                onUpdateAutoDownloadAudio = { repository.updateAutoDownloadAudio(it) },
                                onUpdateKeepMusicInBackground = { repository.updateKeepMusicPlayingInBackground(it) },
                                onUpdateOpenSettingsOnLaunch = { repository.updateOpenSettingsOnLaunch(it) },
                                onClearLocalCache = {
                                    coroutineScope.launch {
                                        repository.clearLocalChatCache()
                                        Toast.makeText(context, "Local cache cleared", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                        "rooms" -> {
                            SettingsRoomsPage(
                                settings = settings,
                                micPermissionGranted = micPermissionGranted,
                                semanticTokens = ThemeManager.getSemanticTokens(activeTheme),
                                onUpdateInvitations = { repository.updateAllowRoomInvitations(it) },
                                onUpdateCalls = { repository.updateAllowIncomingCalls(it) },
                                onUpdateMuteRooms = { repository.updateMuteRoomNotifications(it) },
                                onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                            )
                        }
                        "storage" -> {
                            SettingsStoragePage(
                                repository = repository,
                                roomTasksCount = roomTasks.size,
                                googleEmail = googleEmail,
                                semanticTokens = ThemeManager.getSemanticTokens(activeTheme),
                                onOpenManageStorage = { selectedCategory = "manage_storage" },
                                onChangeEmail = { showChangeEmailDialog = true }
                            )
                        }
                        "manage_storage" -> {
                            ManageStorageScreen(
                                posterId = currentUser.id,
                                onBack = { selectedCategory = "storage" }
                            )
                        }
                        "performance" -> {
                            val perfManager = remember { PerformanceManager.getInstance(context) }
                            val activePerfProfile by perfManager.activeProfile.collectAsState()
                            val perfMetrics by perfManager.metrics.collectAsState()
                            val soundManager = remember { UiSoundManager.getInstance(context) }
                            val isUiSoundMuted by soundManager.isMuted.collectAsState()
                            val uiSoundVolume by soundManager.volume.collectAsState()
                            val syncManager = remember { SyncManager.getInstance(context) }
                            val syncState by syncManager.syncState.collectAsState()
                            val lastSyncTimestamp by syncManager.lastSyncTimestamp.collectAsState()
                            val pendingSyncCount by syncManager.pendingCount.collectAsState(initial = 0)
                            val reduceMotion = settings.reduceAnimations || personalizationConfig.animationLevel == AnimationLevel.OFF

                            SettingsPerformancePage(
                                perfManager = perfManager,
                                activePerfProfile = activePerfProfile,
                                perfMetrics = perfMetrics,
                                soundManager = soundManager,
                                isUiSoundMuted = isUiSoundMuted,
                                uiSoundVolume = uiSoundVolume,
                                reduceMotion = reduceMotion,
                                animationLevel = personalizationConfig.animationLevel,
                                syncManager = syncManager,
                                syncState = syncState.name,
                                lastSyncTimestamp = lastSyncTimestamp,
                                pendingSyncCount = pendingSyncCount,
                                semanticColors = ThemeManager.getSemanticColors(activeTheme),
                                onToggleSoundEffects = { soundManager.setMuted(!it) },
                                onSelectAnimationLevel = { personalizationManager.setAnimationLevel(it) },
                                onToggleReduceMotion = { repository.updateReduceAnimations(it) }
                            )
                        }
                        "chess" -> {
                            SettingsChessPage(
                                settings = settings,
                                repository = repository
                            )
                        }
                        "help" -> {
                            SettingsHelpPage(
                                onOpenSupport = onOpenSupport,
                                onOpenUserGuide = onOpenUserGuide,
                                onReplayOnboarding = onReplayOnboarding,
                                onShareApp = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Check out EchoTalks - an expressive chat and voice companion app!")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share EchoTalks"))
                                },
                                onOpenFaq = { showHelpFaqDialog = true },
                                onReportProblem = { showReportProblemDialog = true },
                                onOpenPrivacy = { showPrivacyPolicyDialog = true },
                                onOpenTerms = { showTermsDialog = true },
                                semanticColors = ThemeManager.getSemanticColors(activeTheme)
                            )
                        }
                        "owner" -> {
                            SettingsOwnerPage(
                                currentUser = currentUser,
                                users = users,
                                isOffline = isOffline,
                                repository = repository,
                                isOwner = isOwner,
                                isSafetyReviewer = isSafetyReviewer,
                                hasVerificationReviewerRole = !safetyReviewerRole.isNullOrBlank(),
                                onOpenVerificationReview = onOpenVerificationReview,
                                onOpenVault = onOpenVault,
                                onOpenSafetyVault = onOpenSafetyVault,
                                onChangePassword = { showChangePasswordDialog = true },
                                onDismissSettings = onDismiss
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialog hosts
    if (showLogoutConfirmDialog) {
        SettingsLogoutConfirmDialog(
            isLoggingOut = isLoggingOut,
            onLoggingOutChange = { isLoggingOut = it },
            authManager = authManager,
            onDismissDialog = { showLogoutConfirmDialog = false },
            onExitSettings = onDismiss
        )
    }

    if (showDeactivateConfirmDialog) {
        SettingsDeactivateConfirmDialog(
            isDeactivating = isDeactivating,
            errorMessage = deactivateErrorMessage,
            onDeactivatingChange = { isDeactivating = it },
            onErrorChange = { deactivateErrorMessage = it },
            authManager = authManager,
            semanticTokens = ThemeManager.getSemanticTokens(activeTheme),
            onDismissDialog = { showDeactivateConfirmDialog = false },
            onExitSettings = onDismiss
        )
    }

    if (showDeleteAccountDialog) {
        SettingsDeleteAccountDialog(
            step = deleteAccountStep,
            onStepChange = { deleteAccountStep = it },
            password = deleteAccountPassword,
            onPasswordChange = { deleteAccountPassword = it },
            passwordVisible = deletePasswordVisible,
            onPasswordVisibleChange = { deletePasswordVisible = it },
            confirmText = deleteAccountConfirmText,
            onConfirmTextChange = { deleteAccountConfirmText = it },
            errorMessage = deleteAccountError,
            onErrorChange = { deleteAccountError = it },
            isDeleting = isDeletingAccount,
            onDeletingChange = { isDeletingAccount = it },
            isGoogleSignedIn = authManager.isGoogleAccountSession(),
            authManager = authManager,
            semanticTokens = ThemeManager.getSemanticTokens(activeTheme),
            semanticColors = ThemeManager.getSemanticColors(activeTheme),
            onSwitchToDeactivate = {
                showDeleteAccountDialog = false
                showDeactivateConfirmDialog = true
            },
            onDismissDialog = { showDeleteAccountDialog = false },
            onExitSettings = onDismiss
        )
    }

    if (showBlockedUsersDialog) {
        SettingsBlockedUsersDialog(
            blockedUserIds = settings.blockedUsers.toList(),
            users = users,
            repository = repository,
            onDismiss = { showBlockedUsersDialog = false }
        )
    }

    if (showReportUserDialog) {
        SettingsReportUserDialog(
            repository = repository,
            semanticColors = ThemeManager.getSemanticColors(activeTheme),
            snackbarHostState = remember { SnackbarHostState() },
            onDismiss = { showReportUserDialog = false },
            onOpenSafetyCenter = onOpenSafetyCenter
        )
    }

    if (showHelpFaqDialog) {
        SettingsHelpFaqDialog(
            onDismiss = { showHelpFaqDialog = false }
        )
    }

    if (showReportProblemDialog) {
        SettingsReportProblemDialog(
            onDismiss = { showReportProblemDialog = false }
        )
    }

    if (showPrivacyPolicyDialog) {
        SettingsLegalInfoDialog(
            title = "Privacy Policy",
            body = "EchoTalks values your privacy and protects your communications with secure encryption.",
            confirmLabel = "Close",
            onDismiss = { showPrivacyPolicyDialog = false }
        )
    }

    if (showTermsDialog) {
        SettingsLegalInfoDialog(
            title = "Terms of Service",
            body = "By using EchoTalks, you agree to follow community guidelines and maintain respectful interactions.",
            confirmLabel = "Close",
            onDismiss = { showTermsDialog = false }
        )
    }

    if (showConfirmTurnOffDiscoverDialog) {
        SettingsTurnOffDiscoverDialog(
            onDismiss = { showConfirmTurnOffDiscoverDialog = false },
            onConfirm = {
                showConfirmTurnOffDiscoverDialog = false
                applyDiscoverSetting(false)
            }
        )
    }

    if (showPresencePicker) {
        PresencePickerSheet(
            initialState = myPresence,
            onDismiss = { showPresencePicker = false }
        )
    }

    if (showHiddenListSheet) {
        DiscoverHiddenListSheet(
            onDismiss = { showHiddenListSheet = false }
        )
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showChangePasswordDialog = false },
            onPasswordUpdated = { showChangePasswordDialog = false },
            isGoogleAccount = isGoogleSignedIn
        )
    }

    if (showChangeEmailDialog) {
        ChangeEmailDialog(
            currentEmail = googleEmail,
            onDismiss = { showChangeEmailDialog = false }
        )
    }

    if (showPrivacyPinDialog) {
        ConfigurePrivacyPinDialog(
            isPinCurrentlyEnabled = isPinLockEnabled,
            onVerifyCurrentPin = { pin -> appLockManager.verifyWithoutUnlocking(pin) },
            onSaveNewPin = { pin ->
                if (appLockManager.setPin(pin)) {
                    Toast.makeText(context, "Privacy PIN updated", Toast.LENGTH_SHORT).show()
                }
            },
            onDisablePin = { pin ->
                if (appLockManager.disablePin(pin)) {
                    Toast.makeText(context, "Privacy PIN disabled", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showPrivacyPinDialog = false }
        )
    }

    if (showDevicesSheet) {
        DeviceSessionsSheet(
            onDismiss = { showDevicesSheet = false }
        )
    }

    if (showDiscardNavDialog) {
        DiscardNavChangesDialog(
            onDiscard = {
                showDiscardNavDialog = false
                navEditorState = NavEditorState(savedNavLayout, savedNavLayout)
                navEditorMessage = null
                selectedCategory = "customization"
            },
            onKeepEditing = { showDiscardNavDialog = false }
        )
    }

    if (showDiscardWeatherDialog) {
        DiscardWeatherChangesDialog(
            onDiscard = {
                showDiscardWeatherDialog = false
                weatherEditorState = WeatherEditorState(weatherPrefs, weatherPrefs)
                weatherEditorMessage = null
                selectedCategory = "customization"
            },
            onKeepEditing = { showDiscardWeatherDialog = false }
        )
    }

    if (showGoogleAuthDialog) {
        LaunchedEffect(googleAuthState) {
            val authOk = googleAuthState as? co.znxdnd.echotalk.auth.GoogleAuthState.Authenticated ?: return@LaunchedEffect
            showGoogleAuthDialog = false
            linkedProviders = linkedAccountsManager.loadLinkedProviders()
            if (authOk.mode == co.znxdnd.echotalk.auth.GoogleAuthMode.LINK_ACCOUNT ||
                authOk.mode == co.znxdnd.echotalk.auth.GoogleAuthMode.SIGN_IN
            ) {
                coroutineScope.launch {
                    co.znxdnd.echotalk.auth.FirebaseProviderSync
                        .getInstance(context)
                        .syncAuthenticatedProvider(
                            firebaseUid = authOk.user.uid,
                            provider = "google",
                            displayHint = co.znxdnd.echotalk.auth.AuthDiagnostics.maskEmail(authOk.user.email)
                        )
                }
            }
            val toastText = when (authOk.mode) {
                co.znxdnd.echotalk.auth.GoogleAuthMode.LINK_ACCOUNT -> "Google account linked to your profile."
                co.znxdnd.echotalk.auth.GoogleAuthMode.REAUTHENTICATE -> "Account verified with Google."
                co.znxdnd.echotalk.auth.GoogleAuthMode.SIGN_IN -> "Signed in with Google."
            }
            android.widget.Toast.makeText(context, toastText, android.widget.Toast.LENGTH_SHORT).show()
            googleAuthManager.reset()
        }

        co.znxdnd.echotalk.ui.components.GoogleAuthDialog(
            state = googleAuthState,
            isSignedInForLinkOrReauth = true,
            initialMode = co.znxdnd.echotalk.auth.GoogleAuthMode.LINK_ACCOUNT,
            onContinueWithGoogle = { mode ->
                coroutineScope.launch {
                    googleAuthManager.authenticate(context, mode)
                }
            },
            onDismiss = {
                showGoogleAuthDialog = false
                googleAuthManager.reset()
            }
        )
    }

    if (showEmailLinkDialog) {
        co.znxdnd.echotalk.ui.components.EmailLinkSendDialog(
            initialEmail = googleEmail.orEmpty(),
            isSending = isSendingEmailLink,
            statusMessage = emailLinkStatus,
            errorMessage = emailLinkError,
            onSendLink = { targetEmail ->
                emailLinkStatus = null
                emailLinkError = null
                coroutineScope.launch {
                    val res = emailLinkManager.sendSignInLink(targetEmail)
                    res.onSuccess {
                        emailLinkStatus = "Check your inbox and tap the link to complete verification."
                    }.onFailure { err ->
                        emailLinkError = err.message ?: "Could not send email link."
                    }
                }
            },
            onDismiss = {
                showEmailLinkDialog = false
                emailLinkStatus = null
                emailLinkError = null
            }
        )
    }

    if (showPhoneAuthDialog) {
        LaunchedEffect(phoneAuthState) {
            val verified = phoneAuthState as? co.znxdnd.echotalk.auth.PhoneAuthState.Verified ?: return@LaunchedEffect
            showPhoneAuthDialog = false
            linkedProviders = linkedAccountsManager.loadLinkedProviders()
            if (verified.mode == co.znxdnd.echotalk.auth.PhoneAuthMode.LINK_ACCOUNT ||
                verified.mode == co.znxdnd.echotalk.auth.PhoneAuthMode.SIGN_IN
            ) {
                coroutineScope.launch {
                    co.znxdnd.echotalk.auth.FirebaseProviderSync
                        .getInstance(context)
                        .syncAuthenticatedProvider(
                            firebaseUid = verified.user.uid,
                            provider = "phone",
                            displayHint = co.znxdnd.echotalk.auth.AuthDiagnostics.maskPhone(verified.user.phoneNumber)
                        )
                }
            }
            val toastText = when (verified.mode) {
                co.znxdnd.echotalk.auth.PhoneAuthMode.LINK_ACCOUNT -> "Phone number linked to your account."
                co.znxdnd.echotalk.auth.PhoneAuthMode.REAUTHENTICATE -> "Account verified with phone number."
                co.znxdnd.echotalk.auth.PhoneAuthMode.SIGN_IN -> "Signed in with phone number."
            }
            android.widget.Toast.makeText(context, toastText, android.widget.Toast.LENGTH_SHORT).show()
            phoneAuthManager.reset()
        }

        co.znxdnd.echotalk.ui.components.PhoneAuthDialog(
            state = phoneAuthState,
            isSignedInForLinkOrReauth = true,
            initialMode = co.znxdnd.echotalk.auth.PhoneAuthMode.LINK_ACCOUNT,
            onSendCode = { number, mode, isResend ->
                val activity = context.settingsFindActivity()
                if (activity == null) {
                    android.widget.Toast.makeText(
                        context,
                        "Unable to open phone verification from this context.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                } else {
                    phoneAuthManager.sendVerificationCode(
                        rawPhoneNumber = number,
                        activity = activity,
                        mode = mode,
                        isResend = isResend
                    )
                }
            },
            onVerifyCode = { code, verificationId, mode ->
                coroutineScope.launch {
                    phoneAuthManager.verifyCode(
                        rawSmsCode = code,
                        verificationIdOverride = verificationId,
                        modeOverride = mode
                    )
                }
            },
            onChangeNumber = { phoneAuthManager.changePhoneNumber() },
            onDismiss = {
                showPhoneAuthDialog = false
                phoneAuthManager.reset()
            }
        )
    }
}
