package co.znxdnd.echotalk.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.view.HapticFeedbackConstants
import co.znxdnd.echotalk.utils.EchoHaptics
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.isVisibleInPicker
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import kotlinx.coroutines.launch
import androidx.compose.animation.animateColorAsState
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.interaction.AnchorRole
import co.znxdnd.echotalk.companion.interaction.InteractionAnchor
import co.znxdnd.echotalk.companion.interaction.InteractiveResponseType
import co.znxdnd.echotalk.companion.interaction.registerInteractiveElement
import co.znxdnd.echotalk.companion.physics.SurfaceMaterial
import co.znxdnd.echotalk.companion.physics.SurfaceShape
import co.znxdnd.echotalk.companion.physics.registerPhysicsSurface
import co.znxdnd.echotalk.companion.ui.CompanionStudioDialog
import co.znxdnd.echotalk.companion.ui.ProfileCompanionCard
import co.znxdnd.echotalk.data.albums.ProfileAlbum
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.stories.SavedStoryRow
import co.znxdnd.echotalk.data.theme.ThemeScheduleStore
import co.znxdnd.echotalk.premium.DataStorePremiumCache
import co.znxdnd.echotalk.premium.LazyPremiumBadge
import co.znxdnd.echotalk.premium.PremiumRepository
import co.znxdnd.echotalk.ui.components.BlueTickBadge
import co.znxdnd.echotalk.ui.components.EditProfileDialog
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.components.defaultFindPeopleRpc
import co.znxdnd.echotalk.ui.components.media.MediaViewer
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.components.presence.PresenceChip
import co.znxdnd.echotalk.ui.components.presence.PresencePickerSheet
import co.znxdnd.echotalk.ui.components.profile.AlbumsSection
import co.znxdnd.echotalk.ui.components.profile.ProfileStoriesShelf
import co.znxdnd.echotalk.ui.components.profile.QuestionCardsSection
import co.znxdnd.echotalk.ui.components.profile.SavedStoryViewer
import co.znxdnd.echotalk.ui.components.viewportFadeIn
import co.znxdnd.echotalk.ui.screens.albums.AlbumDetailScreen
import co.znxdnd.echotalk.ui.screens.profile.AvatarFullScreenViewer
import co.znxdnd.echotalk.ui.screens.profile.PreviewAsOthersBar
import co.znxdnd.echotalk.ui.screens.profile.ProfileAccentGate
import co.znxdnd.echotalk.ui.screens.profile.ProfileAccentPicker
import co.znxdnd.echotalk.ui.screens.profile.ProfilePlaylistBar
import co.znxdnd.echotalk.ui.screens.profile.ProfilePlaylistRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileShareSheet
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabKind
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabSettings
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabVisibilityRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabsView
import co.znxdnd.echotalk.ui.screens.profile.ProfileTrack
import co.znxdnd.echotalk.ui.screens.profile.ProfileVisibilitySheet
import co.znxdnd.echotalk.ui.screens.profile.QrScanSheet
import co.znxdnd.echotalk.ui.screens.profile.SharedMediaItem
import co.znxdnd.echotalk.ui.screens.profile.TabContentState
import co.znxdnd.echotalk.ui.screens.profile.fetchProfileTracks
import co.znxdnd.echotalk.ui.screens.profile.formatProfileFactLine
import co.znxdnd.echotalk.ui.screens.profile.removeProfileTrack
import co.znxdnd.echotalk.ui.screens.profile.saveProfileTrackOrder
import co.znxdnd.echotalk.ui.layout.LocalAdaptiveLayout
import androidx.compose.ui.graphics.Brush
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseCyan
import co.znxdnd.echotalk.ui.theme.AuroraPulseElectricBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseMagenta
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseTurquoise
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
import co.znxdnd.echotalk.ui.theme.LiveThemePalettes
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.specialBorderOrNull
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.getCountryFlag
import co.znxdnd.echotalk.utils.getGenderIcon

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProfileScreen(
    repository: EchoTalkRepository,
    onOpenVault: () -> Unit,
    onOpenSoundscapes: () -> Unit,
    onTriggerBackdoor: () -> Unit,
    onOpenVerification: () -> Unit = {},
    onOpenSetupPreferences: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
    onOpenSavedMessages: () -> Unit = {},
    onViewScannedProfile: (User) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    val currentUser by repository.currentUser.collectAsState()
    val activeTheme by repository.theme.collectAsState()
    val users by repository.users.collectAsState()
    val appSettings by repository.settings.collectAsState()

    var isEditingBio by remember { mutableStateOf(false) }
    var editedBio by remember(currentUser.bio) { mutableStateOf(currentUser.bio) }
    var isGhostMode by remember { mutableStateOf(!currentUser.online) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showCompanionStudio by remember { mutableStateOf(false) }
    var selectedSavedStory by remember { mutableStateOf<SavedStoryRow?>(null) }
    var showPresencePicker by remember { mutableStateOf(false) }
    var selectedAlbum by remember { mutableStateOf<ProfileAlbum?>(null) }
    var albumRefreshKey by remember { mutableIntStateOf(0) }
    var showAvatarViewer by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showVisibilitySheet by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var previewAsOthers by remember { mutableStateOf(false) }
    var isEditingPlaylist by remember { mutableStateOf(false) }
    var profileTracks by remember(currentUser.id) { mutableStateOf<List<ProfileTrack>>(emptyList()) }
    var selectedAccentId by remember(currentUser.profileAccentId) { mutableStateOf(currentUser.profileAccentId) }
    var tabSettings by remember(currentUser.profileTabSettings) {
        mutableStateOf(currentUser.profileTabSettings ?: ProfileTabSettings())
    }
    val premiumRepo: PremiumRepository = remember(context) {
        PremiumRepository.getOrInit(DataStorePremiumCache.getInstance(context))
    }
    val entitlements: co.znxdnd.echotalk.premium.Entitlements by premiumRepo.state.collectAsState()
    val playbackState by co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().playbackState.collectAsState()
    var mediaViewerItems by remember { mutableStateOf<List<MediaViewerItem>?>(null) }
    var showTimeCapsulesScreen by remember { mutableStateOf(false) }
    val expSettingsRepo = remember(context) {
        co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository.getInstance(context)
    }
    val expToggles by expSettingsRepo.toggles.collectAsState()
    val timeCapsulesOn = co.znxdnd.echotalk.data.experience.ExperienceFeatureRules.isEnabled(
        expToggles,
        co.znxdnd.echotalk.data.experience.ExperienceToggleKeys.TIME_CAPSULES
    )
    LaunchedEffect(Unit) { expSettingsRepo.load() }
    val presenceRepo = remember { PresenceRepository.getInstance() }
    val myPresence by presenceRepo.myPresence.collectAsState()
    val undoTrackRemoval = remember {
        co.znxdnd.echotalk.ui.screens.profile.UndoRemovalController<ProfileTrack>(durationMs = 5_000L)
    }
    var pendingUndoJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val profileSnackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(currentUser.id) {
        if (currentUser.id.isNotBlank()) {
            val cache = co.znxdnd.echotalk.ui.screens.profile.ProfileSnapshotCache.shared
            cache.getValid(currentUser.id)?.let { snap ->
                if (profileTracks.isEmpty()) profileTracks = snap.tracks
            }
            presenceRepo.presenceFor(currentUser.id)
            fetchProfileTracks(currentUser.id).onSuccess { tracks ->
                profileTracks = tracks
                cache.put(
                    currentUser.id,
                    co.znxdnd.echotalk.ui.screens.profile.ProfileCachedSnapshot(
                        user = currentUser,
                        tracks = tracks,
                        tabSettings = tabSettings
                    )
                )
            }
        }
    }
    val companionController = remember(context) { LivingCompanionController.getInstance(context) }
    val profileScope = rememberCoroutineScope()

    val isPreviewSession by repository.isPreSignInPreviewSession.collectAsState()
    val showPersonaSwitcher = !SupabaseConfig.isConfigured || isPreviewSession
    val isRoleGatewayUnlocked by repository.isRoleGatewayUnlocked.collectAsState()
    val isUserAdminOrOwner = isRoleGatewayUnlocked && (currentUser.role == "owner" || currentUser.role == "admin")

    val adaptiveLayout = LocalAdaptiveLayout.current
    val isShort = adaptiveLayout.isShortAndNarrow
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val expCoordinator = remember(context) {
        co.znxdnd.echotalk.data.experience.ExperienceCoordinator.getInstance(context)
    }
    val savedMoments by expCoordinator.personalMomentsManager.savedMoments.collectAsState()

    val effectiveAccent = ProfileAccentGate.effectiveAccent(
        isPremium = entitlements.isPremium,
        selectedAccentId = selectedAccentId,
        themePrimary = MaterialTheme.colorScheme.primary
    )
    val visibleOwnMusic = ProfileTabVisibilityRules.canViewerSee(
        visibilityKey = tabSettings.musicVisibility,
        isOwner = true,
        isFriend = false,
        previewAsOthers = previewAsOthers
    )
    val visibleOwnPhotos = ProfileTabVisibilityRules.canViewerSee(
        visibilityKey = tabSettings.photosVisibility,
        isOwner = true,
        isFriend = false,
        previewAsOthers = previewAsOthers
    )
    val visibleOwnMoments = ProfileTabVisibilityRules.canViewerSee(
        visibilityKey = tabSettings.momentsVisibility,
        isOwner = true,
        isFriend = false,
        previewAsOthers = previewAsOthers
    )
    val ownTabStates = remember(currentUser.photos, savedMoments, profileTracks, visibleOwnPhotos, visibleOwnMoments, visibleOwnMusic) {
        mapOf(
            ProfileTabKind.PHOTOS to if (!visibleOwnPhotos || currentUser.photos.isEmpty()) {
                TabContentState.Empty
            } else {
                TabContentState.Loaded(
                    currentUser.photos.mapIndexed { idx, url ->
                        SharedMediaItem(id = "photo_$idx", kind = "photos", url = url, title = "Photo ${idx + 1}")
                    }
                )
            },
            ProfileTabKind.MOMENTS to if (!visibleOwnMoments || savedMoments.isEmpty()) {
                TabContentState.Empty
            } else {
                TabContentState.Loaded(
                    savedMoments.map { moment ->
                        SharedMediaItem(id = moment.id, kind = "moments", url = "", title = moment.snippet.ifBlank { moment.title })
                    }
                )
            },
            ProfileTabKind.MUSIC to if (!visibleOwnMusic || profileTracks.isEmpty()) {
                TabContentState.Empty
            } else {
                TabContentState.Loaded(
                    profileTracks.map { t ->
                        SharedMediaItem(id = t.id, kind = "music", url = t.artwork, title = "${t.title} — ${t.artist}")
                    }
                )
            }
        )
    }
    val ownTabCounts = remember(ownTabStates) {
        ownTabStates.mapValues { (_, st) -> (st as? TabContentState.Loaded)?.items?.size ?: 0 }
    }
    val ownTabs = remember(ownTabCounts) {
        ProfileTabRules.visibleTabs(isOwnProfile = true, countsByTab = ownTabCounts)
    }
    val dmsMap by repository.dms.collectAsState()
    val checklistDismissedState = remember {
        mutableStateOf(co.znxdnd.echotalk.ui.screens.profile.ProfileOptionalPreferences.isChecklistDismissed(context))
    }
    val bioSuggestionDismissedState = remember {
        mutableStateOf(co.znxdnd.echotalk.ui.screens.profile.ProfileOptionalPreferences.isBioSuggestionDismissed(context))
    }
    val checklistItems = remember(currentUser, profileTracks.size, tabSettings.mainTab) {
        co.znxdnd.echotalk.ui.screens.profile.ProfileCompletionRules.items(
            hasPhoto = currentUser.avatarUrl.isNotBlank() || currentUser.photos.isNotEmpty(),
            hasBanner = currentUser.bannerUrl.isNotBlank(),
            hasBio = currentUser.bio.isNotBlank(),
            hasSong = profileTracks.isNotEmpty(),
            hasMainTab = tabSettings.mainTab.isNotBlank(),
            hasLanguageOrInterest = currentUser.countryDeclared
        )
    }
    val giftMsgs = remember(currentUser.name, dmsMap) {
        dmsMap.values.flatten()
            .filter { it.sender != currentUser.name && it.text.contains("virtual gift", ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isShort) 8.dp else 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = floatingBottomClearance + 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (isShort) 8.dp else 12.dp)
    ) {
        item(key = "profile_screen_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Profile",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { showQrScanner = true },
                        modifier = Modifier.size(48.dp).testTag("profile_scan_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Scan profile QR",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { showVisibilitySheet = true },
                        modifier = Modifier.size(48.dp).testTag("profile_visibility_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Profile tab privacy",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { showShareSheet = true },
                        modifier = Modifier.size(48.dp).testTag("profile_share_sheet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCode2,
                            contentDescription = "Share profile QR",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                clipboardManager.setText(AnnotatedString(currentUser.handle))
                                Toast.makeText(context, "Copied ${currentUser.handle}", Toast.LENGTH_SHORT).show()
                            }
                            .testTag("profile_copy_handle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = currentUser.handle,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = stringResource(R.string.profile_copy_handle),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // 1. Main Profile Card
        item(key = "profile_main_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .viewportFadeIn(staggerIndex = 0, key = "profile_main_card")
                    .registerPhysicsSurface(
                        surfaceId = "profile_main_card_surface",
                        material = SurfaceMaterial.INTERACTIVE_CARD,
                        shape = SurfaceShape.RECTANGLE
                    )
                    .registerInteractiveElement(
                        elementId = "profile_main_card_surface",
                        isInteractive = true,
                        isGrabbable = true,
                        isPullable = true,
                        isSittable = true,
                        anchors = listOf(
                            InteractionAnchor("profile_card_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                            InteractionAnchor("profile_card_hang", AnchorRole.HANG_EDGE, 0.12f, 0f),
                            InteractionAnchor("profile_card_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                        ),
                        responseType = InteractiveResponseType.ELASTIC_NUDGE,
                        isSafeForAutonomousPlay = true
                    )
                    .clip(RoundedCornerShape(26.dp)),
                shape = RoundedCornerShape(26.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
                tonalElevation = if (ThemeManager.colors.isAuroraPulse) 0.dp else 2.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(if (isShort) 12.dp else 18.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isShort) 8.dp else 14.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isShort) 8.dp else 14.dp)
                    ) {
                        // Large Avatar (renders uploaded avatar image with letter fallback)
                        val profilePhotoUrls = remember(currentUser.photos, currentUser.avatarUrl) {
                            currentUser.photos.filter { it.isNotBlank() }.ifEmpty {
                                listOfNotNull(currentUser.avatarUrl.takeIf { it.isNotBlank() })
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(if (isShort) 48.dp else 64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable {
                                    showAvatarViewer = true
                                }
                                .testTag("profile_avatar_tap_target"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (currentUser.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest(
                                        data = currentUser.avatarUrl,
                                        width = 64.dp
                                    ),
                                    contentDescription = currentUser.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Text(
                                    text = currentUser.name.take(1).uppercase(),
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = currentUser.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (currentUser.isVerified) {
                                    BlueTickBadge(size = 16.dp)
                                }
                                LazyPremiumBadge(userId = currentUser.id)
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = currentUser.handle,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(text = "•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${getCountryFlag(currentUser.countryCode)} ${currentUser.country}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(text = getGenderIcon(currentUser.gender), fontSize = 12.sp)
                            }

                            Text(
                                text = formatProfileFactLine(currentUser.handle, currentUser.createdAt).ifBlank { "Age: ${currentUser.age} years" },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("own_profile_fact_line")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PresenceChip(
                                    state = myPresence,
                                    onClick = { showPresencePicker = true }
                                )
                                AssistChip(
                                    onClick = { showPresencePicker = true },
                                    label = { Text("Set status", fontSize = 11.sp) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("profile_set_status_button")
                                )
                            }
                        }
                    }

                    // Bio section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Bio / Mission",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isEditingBio) "Done" else "Edit",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable {
                                    if (isEditingBio) {
                                        val cleanBio = editedBio.trim()
                                        profileScope.launch {
                                            repository.updateCurrentUserProfile(
                                                name = currentUser.name,
                                                handle = currentUser.handle,
                                                bio = cleanBio,
                                                gender = currentUser.gender,
                                                age = currentUser.age,
                                                country = currentUser.country,
                                                countryCode = currentUser.countryCode,
                                                photos = currentUser.photos,
                                                bannerUrl = currentUser.bannerUrl,
                                                audioPreviewTitle = currentUser.audioPreviewTitle
                                            )
                                        }
                                    }
                                    isEditingBio = !isEditingBio
                                }
                            )
                        }

                        if (isEditingBio) {
                            val bioBringRequester = remember { BringIntoViewRequester() }
                            OutlinedTextField(
                                value = editedBio,
                                onValueChange = { editedBio = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(bioBringRequester)
                                    .onFocusChanged {
                                        if (it.isFocused) {
                                            profileScope.launch { bioBringRequester.bringIntoView() }
                                        }
                                    },
                                shape = RoundedCornerShape(10.dp),
                                singleLine = false
                            )
                        } else {
                            Text(
                                text = currentUser.bio.ifBlank { "Active EchoTalk participant & sound enthusiast." },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 16.sp
                            )
                        }

                        // Dedicated Edit Profile Portal Button
                        Button(
                            onClick = { showEditProfileDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("profile_edit_suite_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Edit Profile Suite (Photos, Banners, Audio)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = {
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                val shareText = "Join me on EchoTalks! Find me at ${currentUser.handle} (${currentUser.name})."
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "EchoTalks Invite")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share EchoTalks Profile"))
                                }.onFailure {
                                    clipboardManager.setText(AnnotatedString(shareText))
                                    Toast.makeText(context, "Invite copied to clipboard", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("profile_share_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.profile_share_invite),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedButton(
                            onClick = {
                                EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                onOpenSetupPreferences()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("profile_setup_preferences_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.profile_setup_preferences),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                }
            }
        }

        // 1A-V2. Preview-as-others, Playlist Bar, Profile Tabs & Premium Accent
        item(key = "profile_v2_preview_toggle") {
            PreviewAsOthersBar(
                enabled = previewAsOthers,
                onToggle = { previewAsOthers = it }
            )
        }
        if (profileTracks.isNotEmpty() && visibleOwnMusic) {
            item(key = "profile_v2_playlist") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!previewAsOthers) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Profile music (${profileTracks.size}/20)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { isEditingPlaylist = !isEditingPlaylist },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("profile_playlist_edit_toggle")
                            ) {
                                Text(if (isEditingPlaylist) "Done" else "Reorder / remove")
                            }
                        }
                    }
                    ProfilePlaylistBar(
                        tracks = profileTracks,
                        visibility = tabSettings.musicVisibility,
                        isOwner = true,
                        isFriend = false,
                        isEditMode = isEditingPlaylist && !previewAsOthers,
                        playingTrackId = playbackState.takeIf { it.isPlaying }?.activeMessageId,
                        backgroundPlaybackEnabled = appSettings.keepMusicPlayingInBackground,
                        onPlayTrack = { track ->
                            val platform = if (track.source.equals("upload", ignoreCase = true)) "Uploaded" else "Licensed"
                            val playable = co.znxdnd.echotalk.data.model.MusicTrack(
                                videoId = track.trackRef.ifBlank { track.id },
                                title = track.title,
                                artist = track.artist,
                                thumbnailUrl = track.artwork,
                                durationSeconds = (track.durationMs / 1000L).toInt().coerceAtLeast(1),
                                previewAudioUrl = track.trackRef.takeIf { it.startsWith("https://") },
                                sourcePlatform = platform
                            )
                            co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().toggleTrackPlayback(
                                track = playable,
                                messageId = track.id,
                                conversationId = null,
                                isPreviewMode = false
                            )
                        },
                        onPausePlayback = {
                            co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().pause()
                        },
                        onRemoveTrack = { track ->
                            profileTracks = profileTracks.filterNot { it.id == track.id }
                            pendingUndoJob?.cancel()
                            undoTrackRemoval.stage(track) { doomed ->
                                removeProfileTrack(doomed.id).onFailure { err ->
                                    profileTracks = profileTracks + doomed
                                    Toast.makeText(context, err.message ?: "Could not remove track.", Toast.LENGTH_SHORT).show()
                                }.onSuccess {
                                    co.znxdnd.echotalk.ui.screens.profile.ProfileSnapshotCache.shared.invalidate(currentUser.id)
                                }
                            }
                            pendingUndoJob = profileScope.launch {
                                val res = profileSnackbarHostState.showSnackbar(
                                    message = "Removed ${track.title}",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Long
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    undoTrackRemoval.undo()?.let { restored ->
                                        profileTracks = (profileTracks + restored).sortedBy { it.position }
                                    }
                                } else {
                                    undoTrackRemoval.commitIfPending()
                                }
                            }
                        },
                        onMoveTrack = { fromIdx, toIdx ->
                            val reordered = ProfilePlaylistRules.reorder(profileTracks, fromIdx, toIdx)
                            profileTracks = reordered
                            profileScope.launch {
                                saveProfileTrackOrder(reordered)
                            }
                        }
                    )
                }
            }
        }
        item(key = "profile_v2_tabs") {
            ProfileTabsView(
                tabs = ownTabs,
                initialTab = ProfileTabRules.initialTab(
                    preferredMainTab = ProfileTabKind.fromKey(tabSettings.mainTab),
                    availableTabs = ownTabs,
                    countsByTab = ownTabCounts
                ),
                isOwnProfile = !previewAsOthers,
                statesByTab = ownTabStates,
                onTabOpened = {},
                onRetryTab = {},
                onOpenPhoto = { item ->
                    if (item.url.isNotBlank()) {
                        mediaViewerItems = listOf(
                            MediaViewerItem(
                                id = item.id,
                                imageUrl = item.url,
                                caption = currentUser.name,
                                collectionKind = "profile",
                                collectionRefId = currentUser.id
                            )
                        )
                    }
                },
                onOpenLink = {},
                onPlayAudio = { item ->
                    val matchingTrack = profileTracks.firstOrNull { it.id == item.id }
                    if (matchingTrack != null) {
                        val platform = if (matchingTrack.source.equals("upload", ignoreCase = true)) "Uploaded" else "Licensed"
                        co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().toggleTrackPlayback(
                            track = co.znxdnd.echotalk.data.model.MusicTrack(
                                videoId = matchingTrack.trackRef.ifBlank { matchingTrack.id },
                                title = matchingTrack.title,
                                artist = matchingTrack.artist,
                                thumbnailUrl = matchingTrack.artwork,
                                durationSeconds = (matchingTrack.durationMs / 1000L).toInt().coerceAtLeast(1),
                                previewAudioUrl = matchingTrack.trackRef.takeIf { it.startsWith("https://") },
                                sourcePlatform = platform
                            ),
                            messageId = matchingTrack.id,
                            conversationId = null,
                            isPreviewMode = false
                        )
                    }
                },
                onOpenSavedMessages = onOpenSavedMessages,
                onSaveItem = { item ->
                    profileScope.launch {
                        profileSnackbarHostState.showSnackbar("Saved ${item.title.ifBlank { "item" }}")
                    }
                },
                onForwardItem = { item ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, item.url.ifBlank { item.title })
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Forward"))
                },
                onSetAsMainPhoto = { item ->
                    if (item.url.isNotBlank()) {
                        val reordered = listOf(item.url) + currentUser.photos.filterNot { it == item.url }
                        profileScope.launch {
                            repository.updateCurrentUserProfile(
                                name = currentUser.name,
                                handle = currentUser.handle,
                                bio = currentUser.bio,
                                gender = currentUser.gender,
                                age = currentUser.age,
                                country = currentUser.country,
                                countryCode = currentUser.countryCode,
                                photos = reordered,
                                bannerUrl = currentUser.bannerUrl,
                                audioPreviewTitle = currentUser.audioPreviewTitle
                            )
                            profileSnackbarHostState.showSnackbar("Updated main photo")
                        }
                    }
                },
                onDeleteItem = { item ->
                    if (item.url.isNotBlank()) {
                        val nextPhotos = currentUser.photos.filterNot { it == item.url }
                        profileScope.launch {
                            repository.updateCurrentUserProfile(
                                name = currentUser.name,
                                handle = currentUser.handle,
                                bio = currentUser.bio,
                                gender = currentUser.gender,
                                age = currentUser.age,
                                country = currentUser.country,
                                countryCode = currentUser.countryCode,
                                photos = nextPhotos,
                                bannerUrl = currentUser.bannerUrl,
                                audioPreviewTitle = currentUser.audioPreviewTitle
                            )
                            profileSnackbarHostState.showSnackbar("Photo removed")
                        }
                    }
                },
                indicatorColor = effectiveAccent
            )
        }
        if (!previewAsOthers) {
            item(key = "profile_v2_owner_stats") {
                co.znxdnd.echotalk.ui.screens.profile.OwnerMediaStatsLine(
                    photoCount = currentUser.photos.size,
                    songCount = profileTracks.size,
                    momentCount = savedMoments.size
                )
            }
            if (co.znxdnd.echotalk.ui.screens.profile.ProfileCompletionRules.shouldShowCard(checklistItems, checklistDismissedState.value)) {
                item(key = "profile_v2_completion_card") {
                    co.znxdnd.echotalk.ui.screens.profile.ProfileCompletionChecklistCard(
                        items = checklistItems,
                        showBioSuggestion = co.znxdnd.echotalk.ui.screens.profile.ProfileCompletionRules.shouldShowBioSuggestion(
                            hasBio = currentUser.bio.isNotBlank(),
                            createdAtMillis = currentUser.createdAt,
                            dismissed = bioSuggestionDismissedState.value
                        ),
                        onItemClick = { item ->
                            when (item.id) {
                                "main_tab" -> showVisibilitySheet = true
                                else -> showEditProfileDialog = true
                            }
                        },
                        onDismiss = {
                            checklistDismissedState.value = true
                            co.znxdnd.echotalk.ui.screens.profile.ProfileOptionalPreferences.setChecklistDismissed(context, true)
                        },
                        onDismissBioSuggestion = {
                            bioSuggestionDismissedState.value = true
                            co.znxdnd.echotalk.ui.screens.profile.ProfileOptionalPreferences.setBioSuggestionDismissed(context, true)
                        }
                    )
                }
            }
            item(key = "profile_v2_at_a_glance") {
                co.znxdnd.echotalk.ui.screens.profile.ProfileAtAGlanceCard(
                    friendsCount = users.count { it.isFriend },
                    songsCount = profileTracks.size,
                    momentsCount = savedMoments.size,
                    photosCount = currentUser.photos.size
                )
            }
            item(key = "profile_v2_find_on_echotalk") {
                co.znxdnd.echotalk.ui.screens.profile.FindOnEchoTalkButton(
                    onClick = { onViewScannedProfile(currentUser) }
                )
            }
            if (giftMsgs.isNotEmpty()) {
                item(key = "profile_v2_private_gifts") {
                    co.znxdnd.echotalk.ui.screens.profile.PrivateReceivedGiftsCard(
                        isOwner = true,
                        giftMessages = giftMsgs
                    )
                }
            }
            item(key = "profile_v2_accent_picker") {
                ProfileAccentPicker(
                    isPremium = entitlements.isPremium,
                    selectedAccentId = selectedAccentId,
                    onSelectAccent = { picked ->
                        selectedAccentId = picked
                        repository.setAuthoritativeCurrentUser(currentUser.copy(profileAccentId = picked))
                    },
                    onSeePremium = onOpenPremium
                )
            }
        }

        // 1A-Stories. Saved Stories Shelf
        item(key = "profile_stories_shelf") {
            ProfileStoriesShelf(
                posterId = currentUser.id,
                isCurrentUser = true,
                onStoryClick = { selectedSavedStory = it }
            )
        }

        // 1B. Blue Tick Verification Status & Submission
        item(key = "profile_verification_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .viewportFadeIn(staggerIndex = 1, key = "profile_verification_card")
                    .registerPhysicsSurface(
                        surfaceId = "profile_verification_card_surface",
                        material = SurfaceMaterial.INTERACTIVE_CARD,
                        shape = SurfaceShape.RECTANGLE
                    )
                    .registerInteractiveElement(
                        elementId = "profile_verification_card_surface",
                        isInteractive = true,
                        isGrabbable = true,
                        isSittable = true,
                        anchors = listOf(
                            InteractionAnchor("verify_card_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                            InteractionAnchor("verify_card_hang", AnchorRole.HANG_EDGE, 0.12f, 0f),
                            InteractionAnchor("verify_card_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                        ),
                        responseType = InteractiveResponseType.PEEK_EDGE,
                        isSafeForAutonomousPlay = true
                    )
                    .clip(RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, MaterialTheme.colorScheme.surfaceContainerHigh),
                tonalElevation = if (ThemeManager.colors.isAuroraPulse) 0.dp else 2.dp
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (currentUser.isVerified) {
                                BlueTickBadge(size = 20.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = "Verification",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "Blue Tick Verification",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when {
                                currentUser.isVerified -> Color(0x330095F6)
                                currentUser.verificationStatus == "pending" -> Color(0x33F59E0B)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = when {
                                    currentUser.isVerified -> "Verified"
                                    currentUser.verificationStatus == "pending" -> "In Review"
                                    else -> "Not verified yet"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    currentUser.isVerified -> Color(0xFF0095F6)
                                    currentUser.verificationStatus == "pending" -> Color(0xFFF59E0B)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = if (currentUser.isVerified) {
                            "Your account has the blue tick badge."
                        } else {
                            "Take a quick camera picture to request the blue tick badge. Your picture is deleted after review."
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )

                    if (!currentUser.isVerified) {
                        Button(
                            onClick = { onOpenVerification() },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_get_blue_tick_button")
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Get the blue tick",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }



        // 1C. Living Companion Studio Card
        item(key = "profile_companion_card") {
            Box(modifier = Modifier.viewportFadeIn(staggerIndex = 2, key = "profile_companion_card")) {
                ProfileCompanionCard(
                    controller = companionController,
                    onOpenStudio = { showCompanionStudio = true }
                )
            }
        }

        // 1D. Saved Moments & Reflections
        item(key = "profile_saved_moments_card", contentType = "saved_moments") {
            var showAddNoteDialog by remember { mutableStateOf(false) }
            var noteDraftTitle by remember { mutableStateOf("") }
            var noteDraftBody by remember { mutableStateOf("") }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .viewportFadeIn(staggerIndex = 2, key = "profile_saved_moments_card")
                    .clip(RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
                tonalElevation = if (ThemeManager.colors.isAuroraPulse) 0.dp else 2.dp
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Saved Moments",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Saved Moments (${savedMoments.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        TextButton(
                            onClick = { showAddNoteDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 32.dp)
                        ) {
                            Text("+ Add Note", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (savedMoments.isEmpty()) {
                        Text(
                            text = "Long-press any message in a chat or room and tap Save Moment, or add a personal note here.",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            savedMoments.take(5).forEach { moment ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${moment.title} • ${moment.sourceLabel}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = moment.snippet,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                expCoordinator.personalMomentsManager.removeMoment(moment.id)
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove saved moment",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showAddNoteDialog) {
                Dialog(onDismissRequest = { showAddNoteDialog = false }) {
                    Surface(
                        modifier = Modifier.imePadding(),
                        shape = RoundedCornerShape(22.dp),
                        color = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG),
                        border = if (ThemeManager.colors.isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.DIALOG) else null
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Save a Personal Note",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedTextField(
                                value = noteDraftTitle,
                                onValueChange = { if (it.length <= 50) noteDraftTitle = it },
                                label = { Text("Title (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = noteDraftBody,
                                onValueChange = { if (it.length <= 220) noteDraftBody = it },
                                label = { Text("Moment or thought") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showAddNoteDialog = false }) {
                                    Text("Cancel")
                                }
                                Button(
                                    enabled = noteDraftBody.isNotBlank(),
                                    onClick = {
                                        expCoordinator.personalMomentsManager.saveCustomReflection(
                                            title = noteDraftTitle,
                                            note = noteDraftBody
                                        )
                                        companionController.onMomentSavedContext()
                                        noteDraftTitle = ""
                                        noteDraftBody = ""
                                        showAddNoteDialog = false
                                    }
                                ) {
                                    Text("Save")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1E. Profile Question Cards
        item(key = "profile_question_cards") {
            QuestionCardsSection(
                userId = currentUser.id,
                isOwnProfile = true,
                modifier = Modifier.viewportFadeIn(staggerIndex = 2, key = "profile_question_cards")
            )
        }

        // 1F. Photo Albums Shelf
        item(key = "profile_albums_section") {
            AlbumsSection(
                userId = currentUser.id,
                isOwnProfile = true,
                refreshKey = albumRefreshKey,
                onOpenAlbum = { selectedAlbum = it },
                modifier = Modifier.viewportFadeIn(staggerIndex = 2, key = "profile_albums_section")
            )
        }

        // 2. Modern 6-Theme Color Switcher
        item(key = "profile_theme_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .viewportFadeIn(staggerIndex = 3, key = "profile_theme_card")
                    .registerPhysicsSurface(
                        surfaceId = "profile_theme_card_surface",
                        material = SurfaceMaterial.INTERACTIVE_CARD,
                        shape = SurfaceShape.RECTANGLE
                    )
                    .registerInteractiveElement(
                        elementId = "profile_theme_card_surface",
                        isInteractive = true,
                        isGrabbable = true,
                        isSittable = true,
                        anchors = listOf(
                            InteractionAnchor("theme_card_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                            InteractionAnchor("theme_card_hang", AnchorRole.HANG_EDGE, 0.12f, 0f),
                            InteractionAnchor("theme_card_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                        ),
                        responseType = InteractiveResponseType.ELASTIC_NUDGE,
                        isSafeForAutonomousPlay = true
                    )
                    .clip(RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, MaterialTheme.colorScheme.surfaceContainerHigh),
                tonalElevation = if (ThemeManager.colors.isAuroraPulse) 0.dp else 2.dp
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Color Themes (${AppTheme.entries.count { it.isVisibleInPicker() }} Styles)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(text = "Instant UI Switch", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    val semanticColors = ThemeManager.semanticColors
                    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTheme.entries.filter { it.isVisibleInPicker() }.forEach { t ->
                            val isSelected = activeTheme == t
                            val rowHighlight = when (t) {
                                AppTheme.AURORA_PULSE -> AuroraPulseCyan.copy(alpha = 0.24f)
                                else -> semanticColors.pinkHighlight.copy(alpha = 0.22f)
                            }
                            val animatedBg by animateColorAsState(
                                targetValue = if (isSelected) rowHighlight else echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceVariant),
                                label = "ThemeSelectionBg"
                            )
                            val animatedBorder by animateColorAsState(
                                targetValue = if (isSelected) semanticColors.selectedBorder else if (isAuroraPulse) Color.White.copy(alpha = 0.65f) else Color.Transparent,
                                label = "ThemeSelectionBorder"
                            )
                            val swatchColors = when (t) {
                                AppTheme.BLACK -> listOf(Color(0xFF000000), Color(0xFF141418), Color(0xFFFFFFFF))
                                AppTheme.EMBER_SMOKE -> listOf(LiveThemePalettes.EmberSmoke.base, LiveThemePalettes.EmberSmoke.smoke2, LiveThemePalettes.EmberSmoke.smoke3)
                                AppTheme.OCEAN_HAZE -> listOf(LiveThemePalettes.OceanHaze.base, LiveThemePalettes.OceanHaze.smoke2, LiveThemePalettes.OceanHaze.smoke3)
                                AppTheme.VIOLET_DUSK -> listOf(LiveThemePalettes.VioletDusk.base, LiveThemePalettes.VioletDusk.smoke2, LiveThemePalettes.VioletDusk.smoke3)
                                AppTheme.FOREST_MIST -> listOf(LiveThemePalettes.ForestMist.base, LiveThemePalettes.ForestMist.smoke2, LiveThemePalettes.ForestMist.smoke3)
                                AppTheme.ROSE_CLOUD -> listOf(LiveThemePalettes.RoseCloud.base, LiveThemePalettes.RoseCloud.smoke2, LiveThemePalettes.RoseCloud.smoke3)
                                AppTheme.AURORA_PULSE -> listOf(AuroraPulseTurquoise, AuroraPulseCyan, AuroraPulseElectricBlue, AuroraPulseViolet, AuroraPulseMagenta)
                                AppTheme.AURORA_BLOOM -> listOf(Color(0xFF7BE4D5), Color(0xFF7FA3FF), Color(0xFFF39CC3))
                                AppTheme.MINT_GLOW -> listOf(co.znxdnd.echotalk.ui.theme.MintGlowPrimary, co.znxdnd.echotalk.ui.theme.MintGlowBg, co.znxdnd.echotalk.ui.theme.MintGlowCard)
                                AppTheme.MINT_GLOW_LIVE -> listOf(co.znxdnd.echotalk.ui.theme.MintGlowSmokeBright, co.znxdnd.echotalk.ui.theme.MintGlowSmokeMist, co.znxdnd.echotalk.ui.theme.MintGlowBg)
                                AppTheme.PINK_BLUSH -> listOf(co.znxdnd.echotalk.ui.theme.PinkBlushPrimary, co.znxdnd.echotalk.ui.theme.PinkBlushSoftRose, co.znxdnd.echotalk.ui.theme.PinkBlushBg)
                                AppTheme.CLASSIC -> listOf(Color(0xFF2563EB), Color(0xFF60A5FA), Color(0xFFF1F5F9))
                                AppTheme.IOS_GLASS -> listOf(co.znxdnd.echotalk.ui.theme.IosGlassAccent, co.znxdnd.echotalk.ui.theme.IosGlassBg, co.znxdnd.echotalk.ui.theme.IosGlassSurface)
                                AppTheme.WARM_SAND -> listOf(co.znxdnd.echotalk.ui.theme.WarmSandAccent, co.znxdnd.echotalk.ui.theme.WarmSandBg, co.znxdnd.echotalk.ui.theme.WarmSandSurface)
                                AppTheme.MIDNIGHT_EMERALD -> listOf(co.znxdnd.echotalk.ui.theme.EmeraldAccent, co.znxdnd.echotalk.ui.theme.EmeraldBg, co.znxdnd.echotalk.ui.theme.EmeraldCard)
                                AppTheme.OBSIDIAN -> listOf(co.znxdnd.echotalk.ui.theme.ObsidianAccent, co.znxdnd.echotalk.ui.theme.ObsidianBg, co.znxdnd.echotalk.ui.theme.ObsidianCard)
                                AppTheme.VELVET_ROSE_GOLD -> listOf(co.znxdnd.echotalk.ui.theme.VelvetRoseGoldPrimary, co.znxdnd.echotalk.ui.theme.VelvetMidnightSlateBg, co.znxdnd.echotalk.ui.theme.VelvetGoldAccent)
                                AppTheme.MIDNIGHT_SLATE -> listOf(Color(0xFF38BDF8), Color(0xFF0F172A), Color(0xFF818CF8))
                                AppTheme.SPECIAL_AIKO -> listOf(Color(0xFFD9607F), Color(0xFFF4A7BC), Color(0xFF8E8CC9))
                                AppTheme.SPECIAL_WEB -> listOf(Color(0xFFC9A7EB), Color(0xFF0E0814), Color(0xFFE88AC0))
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        profileScope.launch {
                                            ThemeScheduleStore.getInstance(context).suppressForToday()
                                        }
                                        repository.setTheme(t)
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = animatedBg
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(Brush.linearGradient(swatchColors))
                                                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                            )
                                            Column {
                                                Text(
                                                    text = t.displayName,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (isSelected) {
                                                        if (isAuroraPulse) AuroraPulseRoyalBlue else semanticColors.selectedBorder
                                                    } else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(text = t.description, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = "Active",
                                                tint = if (isAuroraPulse) AuroraPulseRoyalBlue else semanticColors.selectedBorder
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

        // 3. Switch Persona Simulation (only in preview / unconfigured local mode)
        if (showPersonaSwitcher) {
            item(key = "profile_persona_card") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .viewportFadeIn(staggerIndex = 4, key = "profile_persona_card")
                        .registerPhysicsSurface(
                            surfaceId = "profile_persona_card_surface",
                            material = SurfaceMaterial.INTERACTIVE_CARD,
                            shape = SurfaceShape.RECTANGLE
                        )
                        .registerInteractiveElement(
                            elementId = "profile_persona_card_surface",
                            isInteractive = true,
                            isGrabbable = true,
                            isSittable = true,
                            anchors = listOf(
                                InteractionAnchor("persona_card_sit", AnchorRole.SIT_SPOT, 0.5f, 0f),
                                InteractionAnchor("persona_card_hang", AnchorRole.HANG_EDGE, 0.14f, 0f),
                                InteractionAnchor("persona_card_peek", AnchorRole.PEEK_CORNER, 0.9f, 0f)
                            ),
                            responseType = InteractiveResponseType.PEEK_EDGE,
                            isSafeForAutonomousPlay = true
                        )
                        .clip(RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    color = echoAdaptiveSurfaceColor(AuroraGlassTint.PINK, MaterialTheme.colorScheme.surfaceContainerHigh),
                    tonalElevation = if (ThemeManager.colors.isAuroraPulse) 0.dp else 2.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Switch Active Persona / Viewpoint",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Preview the app from another crew member's perspective:",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            users.take(4).forEach { u ->
                                val isMe = u.id == currentUser.id
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { repository.setCurrentUser(u) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = u.name.take(1), fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                        Text(text = u.name.split(" ")[0], fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }



        if (timeCapsulesOn) {
            item(key = "time_capsules_entry") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimeCapsulesScreen = true }
                        .testTag("profile_time_capsules_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Time capsules",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Letters that open on a day you choose",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

    }
    SnackbarHost(
        hostState = profileSnackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = floatingBottomClearance + 12.dp, start = 16.dp, end = 16.dp)
            .testTag("profile_snackbar_host")
    )
    }

    selectedSavedStory?.let { storyRow ->
        SavedStoryViewer(
            row = storyRow,
            isCurrentUser = true,
            onDismiss = { selectedSavedStory = null }
        )
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            currentUser = currentUser,
            repository = repository,
            onDismiss = { showEditProfileDialog = false }
        )
    }

    if (showCompanionStudio) {
        CompanionStudioDialog(
            controller = companionController,
            onDismiss = { showCompanionStudio = false }
        )
    }

    if (showPresencePicker) {
        PresencePickerSheet(
            initialState = myPresence,
            onDismiss = { showPresencePicker = false }
        )
    }

    selectedAlbum?.let { album ->
        Dialog(
            onDismissRequest = { selectedAlbum = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AlbumDetailScreen(
                album = album,
                ownerUserId = currentUser.id,
                isOwnAlbum = true,
                onBack = { selectedAlbum = null },
                onChanged = { albumRefreshKey++ }
            )
        }
    }

    mediaViewerItems?.let { viewerList ->
        MediaViewer(
            items = viewerList,
            initialIndex = 0,
            onDismiss = { mediaViewerItems = null }
        )
    }

    if (showTimeCapsulesScreen) {
        val friendsList = remember(users, currentUser.id) {
            users.filter { it.id != currentUser.id && (it.isFriend || it.friendStatus == "accepted") }
        }
        Dialog(
            onDismissRequest = { showTimeCapsulesScreen = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            co.znxdnd.echotalk.ui.screens.experience.TimeCapsuleScreen(
                friends = friendsList,
                onBack = { showTimeCapsulesScreen = false }
            )
        }
    }

    if (showAvatarViewer) {
        AvatarFullScreenViewer(
            avatarUrl = currentUser.avatarUrl,
            displayName = currentUser.name,
            onDismiss = { showAvatarViewer = false }
        )
    }

    if (showShareSheet) {
        ProfileShareSheet(
            username = currentUser.handle,
            displayName = currentUser.name,
            onDismiss = { showShareSheet = false },
            onOpenSavedMessages = onOpenSavedMessages
        )
    }

    if (showVisibilitySheet) {
        ProfileVisibilitySheet(
            initialSettings = tabSettings,
            onSaved = { saved ->
                tabSettings = saved
                repository.setAuthoritativeCurrentUser(currentUser.copy(profileTabSettings = saved))
                Toast.makeText(context, "Profile tab settings saved.", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showVisibilitySheet = false }
        )
    }

    if (showQrScanner) {
        QrScanSheet(
            onProfileScanned = { scannedUsername ->
                profileScope.launch {
                    val found = users.firstOrNull {
                        it.handle.removePrefix("@").equals(scannedUsername, ignoreCase = true)
                    } ?: defaultFindPeopleRpc(scannedUsername, 5).getOrDefault(emptyList())
                        .firstOrNull { (it.username ?: "").equals(scannedUsername, ignoreCase = true) }
                        ?.let { person ->
                            User(
                                id = person.id,
                                name = person.displayName,
                                handle = "@${person.username ?: scannedUsername}",
                                avatarUrl = person.avatarUrl,
                                isVerified = person.isVerified
                            )
                        }
                    if (found != null) {
                        onViewScannedProfile(found)
                    } else {
                        Toast.makeText(context, "No profile found for @$scannedUsername", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { showQrScanner = false }
        )
    }
}
