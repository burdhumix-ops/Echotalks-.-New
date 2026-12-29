package co.znxdnd.echotalk.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.ruby.RubyCrossTabChatDialog
import co.znxdnd.echotalk.companion.ruby.RubyCrossTabCompanionCard
import co.znxdnd.echotalk.companion.ruby.RubyPrefsStore
import co.znxdnd.echotalk.companion.ui.ProfileCompanionCard
import co.znxdnd.echotalk.data.albums.ProfileAlbum
import co.znxdnd.echotalk.data.experience.ExperienceCoordinator
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository
import co.znxdnd.echotalk.data.experience.ExperienceToggleKeys
import co.znxdnd.echotalk.data.experience.SavedMoment
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.remote.SupabaseConfig
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.stories.SavedStoryRow
import co.znxdnd.echotalk.data.theme.ThemeScheduleStore
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.premium.DataStorePremiumCache
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumRepository
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.components.media.MediaViewerItem
import co.znxdnd.echotalk.ui.components.profile.AlbumsSection
import co.znxdnd.echotalk.ui.components.profile.ProfileStoriesShelf
import co.znxdnd.echotalk.ui.components.profile.QuestionCardsSection
import co.znxdnd.echotalk.ui.components.viewportFadeIn
import co.znxdnd.echotalk.ui.layout.LocalAdaptiveLayout
import co.znxdnd.echotalk.ui.screens.profile.AddSavedMomentNoteDialog
import co.znxdnd.echotalk.ui.screens.profile.FindOnEchoTalkButton
import co.znxdnd.echotalk.ui.screens.profile.OwnProfileHeaderRow
import co.znxdnd.echotalk.ui.screens.profile.OwnProfileMainCard
import co.znxdnd.echotalk.ui.screens.profile.OwnProfileModalsHost
import co.znxdnd.echotalk.ui.screens.profile.OwnProfilePersonaSwitcherCard
import co.znxdnd.echotalk.ui.screens.profile.OwnProfilePlaylistBlock
import co.znxdnd.echotalk.ui.screens.profile.OwnProfileSavedMomentsCard
import co.znxdnd.echotalk.ui.screens.profile.OwnProfileThemesCard
import co.znxdnd.echotalk.ui.screens.profile.OwnProfileTimeCapsulesCard
import co.znxdnd.echotalk.ui.screens.profile.OwnProfileVerificationCard
import co.znxdnd.echotalk.ui.screens.profile.OwnerMediaStatsLine
import co.znxdnd.echotalk.ui.screens.profile.PreviewAsOthersBar
import co.znxdnd.echotalk.ui.screens.profile.PrivateReceivedGiftsCard
import co.znxdnd.echotalk.ui.screens.profile.ProfileAccentGate
import co.znxdnd.echotalk.ui.screens.profile.ProfileAccentPicker
import co.znxdnd.echotalk.ui.screens.profile.ProfileCachedSnapshot
import co.znxdnd.echotalk.ui.screens.profile.ProfileCompletionChecklistCard
import co.znxdnd.echotalk.ui.screens.profile.ProfileCompletionRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileOptionalPreferences
import co.znxdnd.echotalk.ui.screens.profile.ProfilePlaylistRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileSnapshotCache
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabKind
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabSettings
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabVisibilityRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabsView
import co.znxdnd.echotalk.ui.screens.profile.ProfileTrack
import co.znxdnd.echotalk.ui.screens.profile.SharedMediaItem
import co.znxdnd.echotalk.ui.screens.profile.TabContentState
import co.znxdnd.echotalk.ui.screens.profile.UndoRemovalController
import co.znxdnd.echotalk.ui.screens.profile.fetchProfileTracks
import co.znxdnd.echotalk.ui.screens.profile.removeProfileTrack
import co.znxdnd.echotalk.ui.screens.profile.saveProfileTrackOrder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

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
    onViewScannedProfile: (User) -> Unit = {},
    onOpenMoments: (String?) -> Unit = {},
    aidenOverlayVisible: Boolean = false,
    onOpenSafetyCenter: (() -> Unit)? = null,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()
    val activeTheme by repository.theme.collectAsState()
    val users by repository.users.collectAsState()
    val appSettings by repository.settings.collectAsState()

    var isEditingBio by remember { mutableStateOf(false) }
    var editedBio by remember(currentUser.bio) { mutableStateOf(currentUser.bio) }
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
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var previewAsOthers by remember { mutableStateOf(false) }
    var isEditingPlaylist by remember { mutableStateOf(false) }
    var profileTracks by remember(currentUser.id) { mutableStateOf<List<ProfileTrack>>(emptyList()) }
    var selectedAccentId by remember(currentUser.profileAccentId) { mutableStateOf(currentUser.profileAccentId) }
    var tabSettings by remember(currentUser.profileTabSettings) {
        mutableStateOf(currentUser.profileTabSettings ?: ProfileTabSettings())
    }

    val premiumRepo = remember(context) { PremiumRepository.getOrInit(DataStorePremiumCache.getInstance(context)) }
    val entitlements: Entitlements by premiumRepo.state.collectAsState()
    val playbackState by MusicPlaybackManager.getInstance().playbackState.collectAsState()
    var mediaViewerItems by remember { mutableStateOf<List<MediaViewerItem>?>(null) }
    var showTimeCapsulesScreen by remember { mutableStateOf(false) }
    var showRubyChat by remember { mutableStateOf(false) }
    val rubyState = remember(showRubyChat) { RubyPrefsStore.load(context) }

    val expSettingsRepo = remember(context) { ExperienceSettingsRepository.getInstance(context) }
    val expToggles by expSettingsRepo.toggles.collectAsState()
    val timeCapsulesOn = ExperienceFeatureRules.isEnabled(expToggles, ExperienceToggleKeys.TIME_CAPSULES)
    LaunchedEffect(Unit) { expSettingsRepo.load() }

    val presenceRepo = remember { PresenceRepository.getInstance() }
    val myPresence by presenceRepo.myPresence.collectAsState()
    val undoTrackRemoval = remember { UndoRemovalController<ProfileTrack>(durationMs = 5_000L) }
    var pendingUndoJob by remember { mutableStateOf<Job?>(null) }
    val undoMomentRemoval = remember { UndoRemovalController<SavedMoment>(durationMs = 5_000L) }
    var pendingMomentUndoJob by remember { mutableStateOf<Job?>(null) }
    val profileSnackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(currentUser.id) {
        if (currentUser.id.isNotBlank()) {
            val cache = ProfileSnapshotCache.shared
            cache.getValid(currentUser.id)?.let { snap ->
                if (profileTracks.isEmpty()) profileTracks = snap.tracks
            }
            presenceRepo.presenceFor(currentUser.id)
            fetchProfileTracks(currentUser.id).onSuccess { tracks ->
                profileTracks = tracks
                cache.put(currentUser.id, ProfileCachedSnapshot(user = currentUser, tracks = tracks, tabSettings = tabSettings))
            }
        }
    }

    val companionController = remember(context) { LivingCompanionController.getInstance(context) }
    val profileScope = rememberCoroutineScope()
    val isPreviewSession by repository.isPreSignInPreviewSession.collectAsState()
    val showPersonaSwitcher = !SupabaseConfig.isConfigured || isPreviewSession

    val adaptiveLayout = LocalAdaptiveLayout.current
    val isShort = adaptiveLayout.isShortAndNarrow
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val expCoordinator = remember(context) { ExperienceCoordinator.getInstance(context) }
    val savedMoments by expCoordinator.personalMomentsManager.savedMoments.collectAsState()

    val effectiveAccent = ProfileAccentGate.effectiveAccent(
        isPremium = entitlements.isPremium,
        selectedAccentId = selectedAccentId,
        themePrimary = MaterialTheme.colorScheme.primary
    )
    val visibleOwnMusic = ProfileTabVisibilityRules.canViewerSee(tabSettings.musicVisibility, isOwner = true, isFriend = false, previewAsOthers = previewAsOthers)
    val visibleOwnPhotos = ProfileTabVisibilityRules.canViewerSee(tabSettings.photosVisibility, isOwner = true, isFriend = false, previewAsOthers = previewAsOthers)
    val visibleOwnMoments = ProfileTabVisibilityRules.canViewerSee(tabSettings.momentsVisibility, isOwner = true, isFriend = false, previewAsOthers = previewAsOthers)

    val ownTabStates = remember(currentUser.photos, savedMoments, profileTracks, visibleOwnPhotos, visibleOwnMoments, visibleOwnMusic) {
        mapOf(
            ProfileTabKind.PHOTOS to if (!visibleOwnPhotos || currentUser.photos.isEmpty()) TabContentState.Empty else TabContentState.Loaded(
                currentUser.photos.mapIndexed { idx, url -> SharedMediaItem(id = "photo_$idx", kind = "photos", url = url, title = "Photo ${idx + 1}") }
            ),
            ProfileTabKind.MOMENTS to if (!visibleOwnMoments || savedMoments.isEmpty()) TabContentState.Empty else TabContentState.Loaded(
                savedMoments.map { m -> SharedMediaItem(id = m.id, kind = "moments", url = "", title = m.snippet.ifBlank { m.title }) }
            ),
            ProfileTabKind.MUSIC to if (!visibleOwnMusic || profileTracks.isEmpty()) TabContentState.Empty else TabContentState.Loaded(
                profileTracks.map { t -> SharedMediaItem(id = t.id, kind = "music", url = t.artwork, title = "${t.title} — ${t.artist}") }
            )
        )
    }
    val ownTabCounts = remember(ownTabStates) { ownTabStates.mapValues { (_, st) -> (st as? TabContentState.Loaded)?.items?.size ?: 0 } }
    val ownTabs = remember(ownTabCounts) { ProfileTabRules.visibleTabs(isOwnProfile = true, countsByTab = ownTabCounts) }
    val dmsMap by repository.dms.collectAsState()
    val checklistDismissedState = remember { mutableStateOf(ProfileOptionalPreferences.isChecklistDismissed(context)) }
    val bioSuggestionDismissedState = remember { mutableStateOf(ProfileOptionalPreferences.isBioSuggestionDismissed(context)) }
    val checklistItems = remember(currentUser, profileTracks.size, tabSettings.mainTab) {
        ProfileCompletionRules.items(
            hasPhoto = currentUser.avatarUrl.isNotBlank() || currentUser.photos.isNotEmpty(),
            hasBanner = currentUser.bannerUrl.isNotBlank(),
            hasBio = currentUser.bio.isNotBlank(),
            hasSong = profileTracks.isNotEmpty(),
            hasMainTab = tabSettings.mainTab.isNotBlank(),
            hasLanguageOrInterest = currentUser.countryDeclared
        )
    }
    val giftMsgs = remember(currentUser.name, dmsMap) {
        dmsMap.values.flatten().filter { it.sender != currentUser.name && it.text.contains("virtual gift", ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = if (isShort) 8.dp else 16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = floatingBottomClearance + 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (isShort) 8.dp else 12.dp)
        ) {
            item(key = "profile_screen_header", contentType = "header") {
                OwnProfileHeaderRow(
                    handle = currentUser.handle,
                    onOpenQrScanner = { showQrScanner = true },
                    onOpenVisibilitySheet = { showVisibilitySheet = true },
                    onOpenShareSheet = { showShareSheet = true }
                )
            }
            item(key = "profile_main_card", contentType = "main_card") {
                OwnProfileMainCard(
                    currentUser = currentUser,
                    myPresence = myPresence,
                    isShort = isShort,
                    isEditingBio = isEditingBio,
                    editedBio = editedBio,
                    onEditedBioChange = { editedBio = it },
                    onToggleEditBio = { commit ->
                        if (commit) {
                            val cleanBio = editedBio.trim()
                            profileScope.launch {
                                repository.updateCurrentUserProfile(
                                    name = currentUser.name, handle = currentUser.handle, bio = cleanBio,
                                    gender = currentUser.gender, age = currentUser.age, country = currentUser.country,
                                    countryCode = currentUser.countryCode, photos = currentUser.photos,
                                    bannerUrl = currentUser.bannerUrl, audioPreviewTitle = currentUser.audioPreviewTitle
                                )
                            }
                        }
                        isEditingBio = !isEditingBio
                    },
                    onOpenAvatarViewer = { showAvatarViewer = true },
                    onOpenPresencePicker = { showPresencePicker = true },
                    onOpenEditProfileDialog = { showEditProfileDialog = true },
                    onOpenSetupPreferences = onOpenSetupPreferences
                )
            }
            item(key = "profile_v2_preview_toggle", contentType = "preview_toggle") {
                PreviewAsOthersBar(enabled = previewAsOthers, onToggle = { previewAsOthers = it })
            }
            if (profileTracks.isNotEmpty() && visibleOwnMusic) {
                item(key = "profile_v2_playlist", contentType = "playlist") {
                    OwnProfilePlaylistBlock(
                        profileTracks = profileTracks,
                        musicVisibility = tabSettings.musicVisibility,
                        previewAsOthers = previewAsOthers,
                        isEditingPlaylist = isEditingPlaylist,
                        onToggleEditPlaylist = { isEditingPlaylist = !isEditingPlaylist },
                        playingTrackId = playbackState.takeIf { it.isPlaying }?.activeMessageId,
                        backgroundPlaybackEnabled = appSettings.keepMusicPlayingInBackground,
                        onRemoveTrack = { track ->
                            profileTracks = profileTracks.filterNot { it.id == track.id }
                            pendingUndoJob?.cancel()
                            undoTrackRemoval.stage(track) { doomed ->
                                removeProfileTrack(doomed.id).onFailure { err ->
                                    profileTracks = profileTracks + doomed
                                    Toast.makeText(context, err.message ?: "Could not remove track.", Toast.LENGTH_SHORT).show()
                                }.onSuccess {
                                    ProfileSnapshotCache.shared.invalidate(currentUser.id)
                                }
                            }
                            pendingUndoJob = profileScope.launch {
                                val res = profileSnackbarHostState.showSnackbar("Removed ${track.title}", actionLabel = "Undo", duration = SnackbarDuration.Long)
                                if (res == SnackbarResult.ActionPerformed) {
                                    undoTrackRemoval.undo()?.let { restored -> profileTracks = (profileTracks + restored).sortedBy { it.position } }
                                } else {
                                    undoTrackRemoval.commitIfPending()
                                }
                            }
                        },
                        onMoveTrack = { fromIdx, toIdx ->
                            val reordered = ProfilePlaylistRules.reorder(profileTracks, fromIdx, toIdx)
                            profileTracks = reordered
                            profileScope.launch { saveProfileTrackOrder(reordered) }
                        }
                    )
                }
            }
            item(key = "profile_v2_tabs", contentType = "tabs") {
                ProfileTabsView(
                    tabs = ownTabs,
                    initialTab = ProfileTabRules.initialTab(ProfileTabKind.fromKey(tabSettings.mainTab), ownTabs, ownTabCounts),
                    isOwnProfile = !previewAsOthers,
                    statesByTab = ownTabStates,
                    onTabOpened = {},
                    onRetryTab = {},
                    onOpenPhoto = { item ->
                        if (item.url.isNotBlank()) {
                            mediaViewerItems = listOf(MediaViewerItem(item.id, item.url, currentUser.name, "profile", currentUser.id))
                        }
                    },
                    onOpenLink = {},
                    onPlayAudio = { item ->
                        val t = profileTracks.firstOrNull { it.id == item.id }
                        if (t != null) {
                            val platform = if (t.source.equals("upload", ignoreCase = true)) "Uploaded" else "Licensed"
                            MusicPlaybackManager.getInstance().toggleTrackPlayback(
                                track = MusicTrack(t.trackRef.ifBlank { t.id }, t.title, t.artist, t.artwork, (t.durationMs / 1000L).toInt().coerceAtLeast(1), t.trackRef.takeIf { it.startsWith("https://") }, platform),
                                messageId = t.id, conversationId = null, isPreviewMode = false
                            )
                        }
                    },
                    onOpenMoment = { item -> onOpenMoments(item.id) },
                    onOpenSavedMessages = onOpenSavedMessages,
                    onSaveItem = { item -> profileScope.launch { profileSnackbarHostState.showSnackbar("Saved ${item.title.ifBlank { "item" }}") } },
                    onForwardItem = { item ->
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, item.url.ifBlank { item.title }) }, "Forward"))
                    },
                    onSetAsMainPhoto = { item ->
                        if (item.url.isNotBlank()) {
                            val reordered = listOf(item.url) + currentUser.photos.filterNot { it == item.url }
                            profileScope.launch {
                                repository.updateCurrentUserProfile(currentUser.name, currentUser.handle, currentUser.bio, currentUser.gender, currentUser.age, currentUser.country, currentUser.countryCode, reordered, currentUser.bannerUrl, currentUser.audioPreviewTitle)
                                profileSnackbarHostState.showSnackbar("Updated main photo")
                            }
                        }
                    },
                    onDeleteItem = { item ->
                        if (item.url.isNotBlank()) {
                            val nextPhotos = currentUser.photos.filterNot { it == item.url }
                            profileScope.launch {
                                repository.updateCurrentUserProfile(currentUser.name, currentUser.handle, currentUser.bio, currentUser.gender, currentUser.age, currentUser.country, currentUser.countryCode, nextPhotos, currentUser.bannerUrl, currentUser.audioPreviewTitle)
                                profileSnackbarHostState.showSnackbar("Photo removed")
                            }
                        }
                    },
                    indicatorColor = effectiveAccent
                )
            }
            if (!previewAsOthers) {
                item(key = "profile_v2_owner_stats") {
                    OwnerMediaStatsLine(currentUser.photos.size, profileTracks.size, savedMoments.size)
                }
                if (ProfileCompletionRules.shouldShowCard(checklistItems, checklistDismissedState.value)) {
                    item(key = "profile_v2_completion_card") {
                        ProfileCompletionChecklistCard(
                            items = checklistItems,
                            showBioSuggestion = ProfileCompletionRules.shouldShowBioSuggestion(currentUser.bio.isNotBlank(), currentUser.createdAt, bioSuggestionDismissedState.value),
                            onItemClick = { item -> if (item.id == "main_tab") showVisibilitySheet = true else showEditProfileDialog = true },
                            onDismiss = { checklistDismissedState.value = true; ProfileOptionalPreferences.setChecklistDismissed(context, true) },
                            onDismissBioSuggestion = { bioSuggestionDismissedState.value = true; ProfileOptionalPreferences.setBioSuggestionDismissed(context, true) }
                        )
                    }
                }
                item(key = "profile_v2_at_a_glance") {
                    co.znxdnd.echotalk.ui.screens.profile.ProfileAtAGlanceCard(users.count { it.isFriend }, profileTracks.size, savedMoments.size, currentUser.photos.size)
                }
                item(key = "profile_v2_find_on_echotalk") {
                    FindOnEchoTalkButton(onClick = { onViewScannedProfile(currentUser) })
                }
                if (giftMsgs.isNotEmpty()) {
                    item(key = "profile_v2_private_gifts") { PrivateReceivedGiftsCard(isOwner = true, giftMessages = giftMsgs) }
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
            item(key = "profile_stories_shelf") {
                ProfileStoriesShelf(posterId = currentUser.id, isCurrentUser = true, onStoryClick = { selectedSavedStory = it })
            }
            item(key = "profile_verification_card") {
                OwnProfileVerificationCard(currentUser = currentUser, onOpenVerification = onOpenVerification)
            }
            item(key = "profile_companion_card") {
                Box(modifier = Modifier.viewportFadeIn(staggerIndex = 2, key = "profile_companion_card")) {
                    ProfileCompanionCard(controller = companionController, onOpenStudio = { showCompanionStudio = true })
                }
            }
            item(key = "profile_ruby_companion_card") {
                RubyCrossTabCompanionCard(
                    tabId = "profile",
                    rubyVisitsEnabled = rubyState.settings.rubyVisitsChats,
                    aidenOverlayVisible = aidenOverlayVisible,
                    onOpenRubyChat = { showRubyChat = true }
                )
            }
            item(key = "profile_saved_moments_card", contentType = "saved_moments") {
                OwnProfileSavedMomentsCard(
                    savedMoments = savedMoments,
                    onAddNoteClick = { showAddNoteDialog = true },
                    onRemoveMoment = { moment ->
                        expCoordinator.personalMomentsManager.removeMoment(moment.id)
                        pendingMomentUndoJob?.cancel()
                        undoMomentRemoval.stage(moment) {}
                        pendingMomentUndoJob = profileScope.launch {
                            val res = profileSnackbarHostState.showSnackbar(
                                message = "Removed saved moment",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Long
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                undoMomentRemoval.undo()?.let { restored ->
                                    expCoordinator.personalMomentsManager.restoreMoment(restored)
                                }
                            } else {
                                undoMomentRemoval.commitIfPending()
                            }
                        }
                    },
                    onOpenMoment = onOpenMoments,
                    onOpenMomentsFeed = { onOpenMoments(null) }
                )
            }
            item(key = "profile_question_cards") {
                QuestionCardsSection(userId = currentUser.id, isOwnProfile = true, modifier = Modifier.viewportFadeIn(staggerIndex = 2, key = "profile_question_cards"))
            }
            item(key = "profile_albums_section") {
                AlbumsSection(userId = currentUser.id, isOwnProfile = true, refreshKey = albumRefreshKey, onOpenAlbum = { selectedAlbum = it }, modifier = Modifier.viewportFadeIn(staggerIndex = 2, key = "profile_albums_section"))
            }
            item(key = "profile_theme_card") {
                OwnProfileThemesCard(
                    activeTheme = activeTheme,
                    onSelectTheme = { picked ->
                        profileScope.launch { ThemeScheduleStore.getInstance(context).suppressForToday() }
                        repository.setTheme(picked)
                    }
                )
            }
            if (showPersonaSwitcher) {
                item(key = "profile_persona_card") {
                    OwnProfilePersonaSwitcherCard(users = users, currentUserId = currentUser.id, onSelectUser = { repository.setCurrentUser(it) })
                }
            }
            if (timeCapsulesOn) {
                item(key = "time_capsules_entry") { OwnProfileTimeCapsulesCard(onOpenTimeCapsules = { showTimeCapsulesScreen = true }) }
            }
        }
        SnackbarHost(
            hostState = profileSnackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = floatingBottomClearance + 12.dp, start = 16.dp, end = 16.dp).testTag("profile_snackbar_host")
        )
    }

    if (showAddNoteDialog) {
        AddSavedMomentNoteDialog(
            onDismiss = { showAddNoteDialog = false },
            onSaveNote = { title, body ->
                expCoordinator.personalMomentsManager.saveCustomReflection(title = title, note = body)
                companionController.onMomentSavedContext()
                showAddNoteDialog = false
            }
        )
    }

    OwnProfileModalsHost(
        currentUser = currentUser,
        users = users,
        repository = repository,
        companionController = companionController,
        myPresence = myPresence,
        tabSettings = tabSettings,
        selectedSavedStory = selectedSavedStory,
        onDismissSavedStory = { selectedSavedStory = null },
        showEditProfileDialog = showEditProfileDialog,
        onDismissEditProfileDialog = { showEditProfileDialog = false },
        showCompanionStudio = showCompanionStudio,
        onDismissCompanionStudio = { showCompanionStudio = false },
        showPresencePicker = showPresencePicker,
        onDismissPresencePicker = { showPresencePicker = false },
        selectedAlbum = selectedAlbum,
        onDismissAlbum = { selectedAlbum = null },
        onAlbumChanged = { albumRefreshKey++ },
        mediaViewerItems = mediaViewerItems,
        onDismissMediaViewer = { mediaViewerItems = null },
        showTimeCapsulesScreen = showTimeCapsulesScreen,
        onDismissTimeCapsulesScreen = { showTimeCapsulesScreen = false },
        showAvatarViewer = showAvatarViewer,
        onDismissAvatarViewer = { showAvatarViewer = false },
        showShareSheet = showShareSheet,
        onDismissShareSheet = { showShareSheet = false },
        onOpenSavedMessages = onOpenSavedMessages,
        showVisibilitySheet = showVisibilitySheet,
        onSaveTabSettings = { saved ->
            tabSettings = saved
            repository.setAuthoritativeCurrentUser(currentUser.copy(profileTabSettings = saved))
        },
        onDismissVisibilitySheet = { showVisibilitySheet = false },
        showQrScanner = showQrScanner,
        onViewScannedProfile = onViewScannedProfile,
        onDismissQrScanner = { showQrScanner = false }
    )

    RubyCrossTabChatDialog(
        visible = showRubyChat,
        onDismiss = { showRubyChat = false },
        onOpenSafetyCenter = onOpenSafetyCenter
    )
    // Delegated to OwnProfileMainCard:
    // profile_copy_handle_button copies handle via clipboardManager.setText with EchoHaptics.tick haptic feedback
}
