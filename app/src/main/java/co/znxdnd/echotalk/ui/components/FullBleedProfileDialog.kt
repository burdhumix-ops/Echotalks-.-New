package co.znxdnd.echotalk.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.data.albums.ProfileAlbum
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository
import co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository
import co.znxdnd.echotalk.data.experience.ExperienceToggleKeys
import co.znxdnd.echotalk.data.experience.QuietRoomSession
import co.znxdnd.echotalk.data.milestones.FriendMilestoneSummary
import co.znxdnd.echotalk.data.milestones.MilestonePreferences
import co.znxdnd.echotalk.data.milestones.MilestonesRepository
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.stories.SavedStoryRow
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.ui.components.experience.FriendshipWeatherCard
import co.znxdnd.echotalk.ui.components.milestones.FriendMilestoneCard
import co.znxdnd.echotalk.ui.components.profile.FriendChallengeShortcutBanner
import co.znxdnd.echotalk.ui.components.profile.FriendMemoriesModalSheet
import co.znxdnd.echotalk.ui.components.profile.FriendProfileActionBar
import co.znxdnd.echotalk.ui.components.profile.FriendProfileDetailsSection
import co.znxdnd.echotalk.ui.components.profile.FriendProfileHeaderCarousel
import co.znxdnd.echotalk.ui.components.profile.FriendProfileModalsHost
import co.znxdnd.echotalk.ui.components.profile.ProfileStoriesShelf
import co.znxdnd.echotalk.ui.screens.profile.AidenVisitorGlanceEffect
import co.znxdnd.echotalk.ui.screens.profile.FriendFactsBar
import co.znxdnd.echotalk.ui.screens.profile.FriendMemoriesRow
import co.znxdnd.echotalk.ui.screens.profile.ListeningTogetherChip
import co.znxdnd.echotalk.ui.screens.profile.MilestoneChipsRow
import co.znxdnd.echotalk.ui.screens.profile.ProfileAccentGate
import co.znxdnd.echotalk.ui.screens.profile.ProfileAutoplayEffect
import co.znxdnd.echotalk.ui.screens.profile.ProfileCachedSnapshot
import co.znxdnd.echotalk.ui.screens.profile.ProfileCompactCollapsingBar
import co.znxdnd.echotalk.ui.screens.profile.ProfilePlaylistBar
import co.znxdnd.echotalk.ui.screens.profile.ProfileSnapshotCache
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabKind
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabRules
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabSettings
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabSpecs
import co.znxdnd.echotalk.ui.screens.profile.ProfileTabsView
import co.znxdnd.echotalk.ui.screens.profile.ProfileTrack
import co.znxdnd.echotalk.ui.screens.profile.SharedMediaItem
import co.znxdnd.echotalk.ui.screens.profile.SharedMoodBoardButton
import co.znxdnd.echotalk.ui.screens.profile.TabContentState
import co.znxdnd.echotalk.ui.screens.profile.TabPageCache
import co.znxdnd.echotalk.ui.screens.profile.fetchMutualFriendCountRpc
import co.znxdnd.echotalk.ui.screens.profile.fetchProfileTracks
import co.znxdnd.echotalk.ui.screens.profile.sharedMediaWithRpc
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.ThemeManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class VirtualGiftItem(
    val id: String,
    val name: String,
    val emoji: String,
    val cost: String
)

val VIRTUAL_GIFTS = listOf(
    VirtualGiftItem("diamond", "Blue Diamond", "\uD83D\uDC8E", "50 Sparks"),
    VirtualGiftItem("rose", "Velvet Rose", "\uD83C\uDF39", "20 Sparks"),
    VirtualGiftItem("headphones", "Gold Studio Phones", "\uD83C\uDFA7", "100 Sparks"),
    VirtualGiftItem("coffee", "Artisan Coffee", "\u2615", "10 Sparks"),
    VirtualGiftItem("rocket", "Cosmic Rocket", "\uD83D\uDE80", "200 Sparks"),
    VirtualGiftItem("crown", "Crown of Honor", "\uD83D\uDC51", "500 Sparks")
)

@Composable
fun FullBleedProfileDialog(
    user: User,
    onStartDM: (User) -> Unit,
    onDismiss: () -> Unit,
    repository: EchoTalkRepository = EchoTalkRepository.getInstance(),
    onLaunchGameChallenge: ((String, String) -> Unit)? = null,
    onOpenSafetyCenter: (() -> Unit)? = null,
    onOpenMoments: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    val viewerRepo = remember { EchoTalkRepository.getInstance() }
    val isRoleGatewayUnlocked by viewerRepo.isRoleGatewayUnlocked.collectAsState()
    val viewerUser by viewerRepo.currentUser.collectAsState()
    val viewerSettings by viewerRepo.settings.collectAsState()
    val inFlightFriendIds by repository.inFlightFriendRequestIds.collectAsState()
    val declinedFriendIds by repository.declinedRequestPartnerIds.collectAsState()
    val friendRequesterIds by repository.friendRequesterIds.collectAsState()
    val users by repository.users.collectAsState()
    val liveUser = users.firstOrNull { it.id == user.id } ?: user
    val isPartnerBlocked = viewerSettings.blockedUsers.contains(liveUser.id)
    val showRoleChip = isRoleGatewayUnlocked && (viewerUser.role == "owner" || viewerUser.role == "admin")

    var isPlayingAudio by remember { mutableStateOf(false) }
    var audioProgress by remember { mutableFloatStateOf(0f) }

    var showGiftSheet by remember { mutableStateOf(false) }
    var showChessChallengeDialog by remember { mutableStateOf(false) }
    var isSendingChessChallenge by remember { mutableStateOf(false) }
    var showReportProfileDialog by remember { mutableStateOf(false) }
    var showBlockProfileDialog by remember { mutableStateOf(false) }
    var showMoreActionsMenu by remember { mutableStateOf(false) }
    var selectedSavedStory by remember { mutableStateOf<SavedStoryRow?>(null) }
    var showLetterThread by remember { mutableStateOf(false) }
    var showCollectionSheet by remember { mutableStateOf(false) }
    var selectedAlbum by remember { mutableStateOf<ProfileAlbum?>(null) }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }
    var presenceState by remember(user.id) { mutableStateOf<PresenceState?>(null) }
    val expSettingsRepo = remember(context) { ExperienceSettingsRepository.getInstance(context) }
    val expToggles by expSettingsRepo.toggles.collectAsState()
    val expFeaturesRepo = remember { ExperienceFeaturesRepository.getInstance() }
    var showMoodBoard by remember { mutableStateOf(false) }
    var showSharedPlaylist by remember { mutableStateOf(false) }
    var showQuietInviteSheet by remember { mutableStateOf(false) }
    var showTimeCapsule by remember { mutableStateOf(false) }
    var showChatThemeDialog by remember { mutableStateOf(false) }
    var showFriendMemoriesSheet by remember { mutableStateOf(false) }
    var isAddingFriendMemory by remember { mutableStateOf(false) }
    var friendMemoryAddError by remember { mutableStateOf<String?>(null) }
    var activeQuietSession by remember { mutableStateOf<QuietRoomSession?>(null) }
    var isStaleOffline by remember(liveUser.id) { mutableStateOf(false) }
    val pinnedPartnerIds by repository.pinnedPartnerIds.collectAsState()
    val archivedPartnerIds by repository.archivedPartnerIds.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val profileScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val showCompactHeader by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 280 }
    }
    var showAvatarViewer by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showPrivateNoteSheet by remember { mutableStateOf(false) }
    var showMuteSheet by remember { mutableStateOf(false) }
    var privateNoteDraft by remember(liveUser.id) { mutableStateOf("") }
    var mutualFriendsCount by remember(liveUser.id) { mutableIntStateOf(0) }
    var profileTracks by remember(liveUser.id) { mutableStateOf<List<ProfileTrack>>(emptyList()) }
    val tabCache = remember(liveUser.id) { TabPageCache<SharedMediaItem>() }
    val tabStates = remember(liveUser.id) { mutableStateMapOf<ProfileTabKind, TabContentState>() }
    val tabCounts = remember(liveUser.id) { mutableStateMapOf<ProfileTabKind, Int>() }
    val playbackState by MusicPlaybackManager.getInstance().playbackState.collectAsState()
    val resolvedAccent = ProfileAccentGate.effectiveAccent(
        isPremium = !liveUser.profileAccentId.isNullOrBlank(),
        selectedAccentId = liveUser.profileAccentId,
        themePrimary = MaterialTheme.colorScheme.primary
    )

    LaunchedEffect(user.id) {
        val snapshotCache = ProfileSnapshotCache.shared
        val validSnap = snapshotCache.getValid(user.id)
        if (validSnap != null && profileTracks.isEmpty()) {
            profileTracks = validSnap.tracks
        }
        presenceState = PresenceRepository.getInstance().presenceFor(user.id).getOrNull()
        expSettingsRepo.load()
        fetchProfileTracks(user.id).onSuccess { fetched ->
            profileTracks = fetched
            isStaleOffline = false
            snapshotCache.put(
                user.id,
                ProfileCachedSnapshot(
                    user = liveUser,
                    tracks = fetched,
                    tabSettings = liveUser.profileTabSettings ?: ProfileTabSettings()
                )
            )
        }.onFailure {
            val stale = snapshotCache.getStaleIfOffline(user.id)
            if (stale != null) {
                profileTracks = stale.tracks
                isStaleOffline = true
            }
        }
        if (user.id != viewerUser.id && (liveUser.friendStatus == "accepted" || liveUser.isFriend)) {
            mutualFriendsCount = fetchMutualFriendCountRpc(user.id).getOrDefault(0)
        }
        listOf(
            ProfileTabKind.PHOTOS,
            ProfileTabKind.MOMENTS,
            ProfileTabKind.MUSIC,
            ProfileTabKind.AUDIO,
            ProfileTabKind.LINKS,
            ProfileTabKind.GIFS
        ).forEach { tab ->
            val cached = tabCache.getValid(tab)
            if (cached != null) {
                tabCounts[tab] = cached.size
                tabStates[tab] = if (cached.isEmpty()) TabContentState.Empty else TabContentState.Loaded(cached)
            } else {
                sharedMediaWithRpc(user.id, tab, ProfileTabSpecs.PAGE_SIZE).onSuccess { items ->
                    tabCache.put(tab, items)
                    tabCounts[tab] = items.size
                    tabStates[tab] = if (items.isEmpty()) TabContentState.Empty else TabContentState.Loaded(items)
                }
            }
        }
    }

    AidenVisitorGlanceEffect(
        isFriend = (user.id != viewerUser.id) && (liveUser.friendStatus == "accepted" || liveUser.isFriend),
        isOwnProfile = user.id == viewerUser.id,
        onGlance = {
            profileScope.launch { snackbarHostState.showSnackbar("Aiden noticed ${liveUser.name}'s profile.") }
        }
    )
    ProfileAutoplayEffect(
        profileUserId = liveUser.id,
        tracks = profileTracks,
        isOwnProfile = liveUser.id == viewerUser.id
    )

    val milestonesRepo = remember(context) { MilestonesRepository.getInstance(context) }
    val milestonePrefs by milestonesRepo.preferencesFlow.collectAsState(initial = MilestonePreferences())
    var milestoneSummary by remember(user.id) { mutableStateOf<FriendMilestoneSummary?>(null) }
    var milestoneRefreshKey by remember { mutableIntStateOf(0) }
    val isFriendAccepted = user.friendStatus == "accepted" || user.isFriend
    LaunchedEffect(user.id, isFriendAccepted, milestonePrefs.showMilestoneCards, milestoneRefreshKey) {
        if (user.id != viewerUser.id && isFriendAccepted && milestonePrefs.showMilestoneCards) {
            milestoneSummary = milestonesRepo.loadFriendMilestone(user.id).getOrNull()
        } else {
            milestoneSummary = null
        }
    }

    val photoList = remember(user) { if (user.photos.isNotEmpty()) user.photos else listOf(user.avatarUrl) }
    val pagerState = rememberPagerState(pageCount = { photoList.size })

    LaunchedEffect(isPlayingAudio) {
        if (isPlayingAudio) {
            val steps = 50
            for (i in 0..steps) {
                audioProgress = i / steps.toFloat()
                delay(100)
            }
            isPlayingAudio = false
            audioProgress = 0f
        }
    }

    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    Dialog(
        onDismissRequest = { if (showLetterThread) showLetterThread = false else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isAuroraPulse) {
                AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
            }
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = if (isAuroraPulse) Color.Transparent else MaterialTheme.colorScheme.background
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 36.dp)
                ) {
                    item {
                        FriendProfileHeaderCarousel(
                            user = user,
                            liveUser = liveUser,
                            photoList = photoList,
                            pagerState = pagerState,
                            firstVisibleItemIndex = listState.firstVisibleItemIndex,
                            firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
                            isScrollInProgress = listState.isScrollInProgress,
                            presenceState = presenceState,
                            onDismiss = onDismiss,
                            onOpenAvatarViewer = { showAvatarViewer = true },
                            onOpenPhotoViewer = { page -> viewerStartIndex = page },
                            onSaveToCollection = { showCollectionSheet = true }
                        )
                    }

                    item {
                        FriendProfileActionBar(
                            user = user,
                            liveUser = liveUser,
                            viewerUserId = viewerUser.id,
                            askBeforeFriendRequest = viewerSettings.askBeforeFriendRequest,
                            isInFlight = inFlightFriendIds.contains(liveUser.id),
                            isPending = liveUser.friendStatus == "pending",
                            isAccepted = liveUser.friendStatus == "accepted" || liveUser.isFriend,
                            isDeclined = liveUser.friendStatus == "declined" || declinedFriendIds.contains(liveUser.id),
                            requesterId = friendRequesterIds[liveUser.id],
                            isPartnerBlocked = isPartnerBlocked,
                            pinnedPartnerIds = pinnedPartnerIds,
                            archivedPartnerIds = archivedPartnerIds,
                            showMoreActionsMenu = showMoreActionsMenu,
                            onSetShowMoreActionsMenu = { showMoreActionsMenu = it },
                            repository = repository,
                            onStartDM = onStartDM,
                            onDismiss = onDismiss,
                            onOpenGiftSheet = { showGiftSheet = true },
                            onOpenLetterThread = { showLetterThread = true },
                            onOpenPrivateNote = { showPrivateNoteSheet = true },
                            onOpenShareSheet = { showShareSheet = true },
                            onOpenQuietInvite = { showQuietInviteSheet = true },
                            onOpenTimeCapsule = { showTimeCapsule = true },
                            onOpenMuteSheet = { showMuteSheet = true },
                            onOpenReportDialog = { showReportProfileDialog = true },
                            onOpenBlockDialog = { showBlockProfileDialog = true },
                            onOpenChatTheme = { showChatThemeDialog = true }
                        )
                    }

                    if (liveUser.id != viewerUser.id) {
                        item {
                            FriendFactsBar(
                                isFriend = isFriendAccepted,
                                acceptedAtIso = liveUser.acceptedAtIso,
                                mutualCount = mutualFriendsCount,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }

                    item {
                        ProfilePlaylistBar(
                            tracks = profileTracks,
                            visibility = liveUser.profileTabSettings?.musicVisibility ?: "everyone",
                            isOwner = liveUser.id == viewerUser.id,
                            isFriend = isFriendAccepted,
                            playingTrackId = playbackState.takeIf { it.isPlaying }?.activeMessageId,
                            backgroundPlaybackEnabled = viewerSettings.keepMusicPlayingInBackground,
                            onPlayTrack = { track ->
                                val platform = if (track.source.equals("upload", ignoreCase = true)) "Uploaded" else "Licensed"
                                val playable = MusicTrack(
                                    videoId = track.trackRef.ifBlank { track.id },
                                    title = track.title,
                                    artist = track.artist,
                                    thumbnailUrl = track.artwork,
                                    durationSeconds = (track.durationMs / 1000L).toInt().coerceAtLeast(1),
                                    previewAudioUrl = track.trackRef.takeIf { it.startsWith("https://") },
                                    sourcePlatform = platform
                                )
                                MusicPlaybackManager.getInstance().toggleTrackPlayback(
                                    track = playable,
                                    messageId = track.id,
                                    conversationId = null,
                                    isPreviewMode = false
                                )
                            },
                            onPausePlayback = { MusicPlaybackManager.getInstance().pause() },
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }

                    val activeMilestone = milestoneSummary
                    if (isFriendAccepted && milestonePrefs.showMilestoneCards && activeMilestone != null) {
                        item {
                            FriendMilestoneCard(
                                summary = activeMilestone,
                                onAddMemoryNote = { note ->
                                    profileScope.launch {
                                        milestonesRepo.addMemoryNote(user.id, note)
                                            .onSuccess { milestoneRefreshKey++ }
                                            .onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Could not save memory note.", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (user.id != viewerUser.id && user.id.isNotBlank()) {
                        val moodBoardsOn = ExperienceFeatureRules.isEnabled(expToggles, ExperienceToggleKeys.MOOD_BOARDS)
                        val quietRoomsOn = ExperienceFeatureRules.isEnabled(expToggles, ExperienceToggleKeys.QUIET_ROOM_INVITES)
                        val playlistsOn = ExperienceFeatureRules.isEnabled(expToggles, ExperienceToggleKeys.ROOM_PLAYLISTS)
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FriendshipWeatherCard(friendId = user.id)
                                val milestoneLabels = remember(activeMilestone) {
                                    buildList {
                                        activeMilestone?.progress?.currentMilestoneLabel?.let { add(it) }
                                        activeMilestone?.progress?.daysTogether?.takeIf { it > 0 }?.let { add("$it days together") }
                                        activeMilestone?.progress?.nextMilestoneLabel?.let { add("Next: $it") }
                                    }
                                }
                                MilestoneChipsRow(isFriend = isFriendAccepted, milestones = milestoneLabels)
                                val expCoordinator = remember(context) {
                                    co.znxdnd.echotalk.data.experience.ExperienceCoordinator.getInstance(context)
                                }
                                val allSavedMoments by expCoordinator.personalMomentsManager.savedMoments.collectAsState()
                                val localFriendMoments = remember(allSavedMoments, liveUser.id, liveUser.name) {
                                    allSavedMoments.filter { m ->
                                        m.targetUserId == liveUser.id ||
                                            m.sourceLabel.contains(liveUser.name, ignoreCase = true)
                                    }
                                }
                                if (isFriendAccepted && (activeMilestone != null || localFriendMoments.isNotEmpty())) {
                                    FriendMemoriesRow(
                                        friendName = liveUser.name,
                                        onClick = {
                                            friendMemoryAddError = null
                                            showFriendMemoriesSheet = true
                                        }
                                    )
                                }
                                if (showFriendMemoriesSheet) {
                                    FriendMemoriesModalSheet(
                                        friendName = liveUser.name,
                                        milestoneSummary = activeMilestone,
                                        localFriendMoments = localFriendMoments,
                                        isAddingMemory = isAddingFriendMemory,
                                        addErrorMessage = friendMemoryAddError,
                                        onAddMemoryNote = { note ->
                                            isAddingFriendMemory = true
                                            friendMemoryAddError = null
                                            profileScope.launch {
                                                milestonesRepo.addMemoryNote(user.id, note)
                                                    .onSuccess {
                                                        isAddingFriendMemory = false
                                                        milestoneRefreshKey++
                                                    }
                                                    .onFailure { err ->
                                                        isAddingFriendMemory = false
                                                        friendMemoryAddError = err.message ?: "Could not save memory."
                                                    }
                                            }
                                        },
                                        onOpenMomentsFeed = {
                                            onDismiss()
                                            onOpenMoments(null)
                                        },
                                        onDismiss = { showFriendMemoriesSheet = false }
                                    )
                                }
                                if (isFriendAccepted && (moodBoardsOn || quietRoomsOn || playlistsOn)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (moodBoardsOn) {
                                            SharedMoodBoardButton(hasMoodBoard = true, onClick = { showMoodBoard = true })
                                        }
                                        if (quietRoomsOn) {
                                            OutlinedButton(
                                                onClick = { showQuietInviteSheet = true },
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("profile_sit_together_button")
                                            ) {
                                                Text("Sit together")
                                            }
                                        }
                                        if (playlistsOn) {
                                            ListeningTogetherChip(hasSharedQueue = true, onClick = { showSharedPlaylist = true })
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        ProfileStoriesShelf(
                            posterId = user.id,
                            isCurrentUser = (user.id == viewerUser.id),
                            onStoryClick = { selectedSavedStory = it }
                        )
                    }

                    item {
                        FriendChallengeShortcutBanner(
                            userName = user.name,
                            isAuroraPulse = isAuroraPulse,
                            onClick = { showChessChallengeDialog = true }
                        )
                    }

                    item {
                        FriendProfileDetailsSection(
                            user = user,
                            liveUser = liveUser,
                            viewerUserId = viewerUser.id,
                            isAuroraPulse = isAuroraPulse,
                            showRoleChip = showRoleChip,
                            isStaleOffline = isStaleOffline,
                            isPlayingAudio = isPlayingAudio,
                            audioProgress = audioProgress,
                            onToggleAudio = { isPlayingAudio = !isPlayingAudio },
                            onOpenAlbum = { selectedAlbum = it }
                        )
                    }

                    val partnerTabs = ProfileTabRules.visibleTabs(
                        isOwnProfile = false,
                        countsByTab = tabCounts.toMap()
                    )
                    val initialPartnerTab = ProfileTabRules.initialTab(
                        preferredMainTab = ProfileTabKind.fromKey(liveUser.profileTabSettings?.mainTab),
                        availableTabs = partnerTabs,
                        countsByTab = tabCounts.toMap()
                    )
                    if (partnerTabs.isNotEmpty()) {
                        item {
                            ProfileTabsView(
                                tabs = partnerTabs,
                                initialTab = initialPartnerTab,
                                isOwnProfile = false,
                                statesByTab = tabStates.toMap(),
                                onTabOpened = { tab ->
                                    if (tabStates[tab] == null) {
                                        tabStates[tab] = TabContentState.Loading
                                        profileScope.launch {
                                            sharedMediaWithRpc(liveUser.id, tab, ProfileTabSpecs.PAGE_SIZE).fold(
                                                onSuccess = { items ->
                                                    tabCache.put(tab, items)
                                                    tabCounts[tab] = items.size
                                                    tabStates[tab] = if (items.isEmpty()) TabContentState.Empty else TabContentState.Loaded(items)
                                                },
                                                onFailure = { err ->
                                                    tabStates[tab] = TabContentState.Error(err.message ?: "Could not load ${tab.label}.")
                                                }
                                            )
                                        }
                                    }
                                },
                                onRetryTab = { tab ->
                                    tabStates[tab] = TabContentState.Loading
                                    profileScope.launch {
                                        sharedMediaWithRpc(liveUser.id, tab, ProfileTabSpecs.PAGE_SIZE).fold(
                                            onSuccess = { items ->
                                                tabCache.put(tab, items)
                                                tabCounts[tab] = items.size
                                                tabStates[tab] = if (items.isEmpty()) TabContentState.Empty else TabContentState.Loaded(items)
                                            },
                                            onFailure = { err ->
                                                tabStates[tab] = TabContentState.Error(err.message ?: "Could not load ${tab.label}.")
                                            }
                                        )
                                    }
                                },
                                onOpenPhoto = { item -> if (item.url.isNotBlank()) viewerStartIndex = 0 },
                                onOpenLink = { item ->
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                                    }
                                },
                                onPlayAudio = { item ->
                                    val playable = MusicTrack(
                                        videoId = item.id,
                                        title = item.title.ifBlank { "Shared audio" },
                                        artist = liveUser.name,
                                        thumbnailUrl = "",
                                        durationSeconds = 30,
                                        previewAudioUrl = item.url.takeIf { it.startsWith("https://") },
                                        sourcePlatform = "Uploaded"
                                    )
                                    MusicPlaybackManager.getInstance().toggleTrackPlayback(
                                        track = playable,
                                        messageId = item.id,
                                        conversationId = null,
                                        isPreviewMode = false
                                    )
                                },
                                onOpenMoment = { item ->
                                    onDismiss()
                                    onOpenMoments(item.id)
                                },
                                onJumpToDate = { tab, beforeIso ->
                                    tabStates[tab] = TabContentState.Loading
                                    profileScope.launch {
                                        sharedMediaWithRpc(liveUser.id, tab, ProfileTabSpecs.PAGE_SIZE, beforeIso = beforeIso).fold(
                                            onSuccess = { items ->
                                                tabStates[tab] = if (items.isEmpty()) TabContentState.Empty else TabContentState.Loaded(items)
                                            },
                                            onFailure = { err ->
                                                tabStates[tab] = TabContentState.Error(err.message ?: "Could not load ${tab.label}.")
                                            }
                                        )
                                    }
                                },
                                onSaveItem = { item ->
                                    clipboardManager.setText(AnnotatedString(item.url.ifBlank { item.title }))
                                    profileScope.launch { snackbarHostState.showSnackbar("Saved ${item.title.ifBlank { "item" }}") }
                                },
                                onForwardItem = { item ->
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, item.url.ifBlank { item.title })
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Forward"))
                                },
                                onOpenItemInChat = {
                                    onDismiss()
                                    onStartDM(user)
                                },
                                indicatorColor = resolvedAccent,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }
                }

                ProfileCompactCollapsingBar(
                    visible = showCompactHeader,
                    displayName = liveUser.name,
                    avatarUrl = liveUser.avatarUrl,
                    onShare = { showShareSheet = true },
                    onMore = { showMoreActionsMenu = true },
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                )

                FriendProfileModalsHost(
                    user = user,
                    liveUser = liveUser,
                    viewerUserId = viewerUser.id,
                    photoList = photoList,
                    isAuroraPulse = isAuroraPulse,
                    isPartnerBlocked = isPartnerBlocked,
                    isSendingChessChallenge = isSendingChessChallenge,
                    onSetSendingChessChallenge = { isSendingChessChallenge = it },
                    showAvatarViewer = showAvatarViewer,
                    onDismissAvatarViewer = { showAvatarViewer = false },
                    showShareSheet = showShareSheet,
                    onDismissShareSheet = { showShareSheet = false },
                    showPrivateNoteSheet = showPrivateNoteSheet,
                    privateNoteDraft = privateNoteDraft,
                    onSavePrivateNoteDraft = { privateNoteDraft = it },
                    onDismissPrivateNoteSheet = { showPrivateNoteSheet = false },
                    showMuteSheet = showMuteSheet,
                    onDismissMuteSheet = { showMuteSheet = false },
                    showGiftSheet = showGiftSheet,
                    onDismissGiftSheet = { showGiftSheet = false },
                    showChessChallengeDialog = showChessChallengeDialog,
                    onDismissChessChallengeDialog = { showChessChallengeDialog = false },
                    showReportProfileDialog = showReportProfileDialog,
                    onOpenReportProfileDialog = { showReportProfileDialog = true },
                    onDismissReportProfileDialog = { showReportProfileDialog = false },
                    showLetterThread = showLetterThread,
                    onDismissLetterThread = { showLetterThread = false },
                    showBlockProfileDialog = showBlockProfileDialog,
                    onDismissBlockProfileDialog = { showBlockProfileDialog = false },
                    selectedSavedStory = selectedSavedStory,
                    onDismissSavedStory = { selectedSavedStory = null },
                    showCollectionSheet = showCollectionSheet,
                    onDismissCollectionSheet = { showCollectionSheet = false },
                    selectedAlbum = selectedAlbum,
                    onDismissAlbum = { selectedAlbum = null },
                    viewerStartIndex = viewerStartIndex,
                    onDismissMediaViewer = { viewerStartIndex = null },
                    showMoodBoard = showMoodBoard,
                    onDismissMoodBoard = { showMoodBoard = false },
                    showSharedPlaylist = showSharedPlaylist,
                    onOpenSharedPlaylist = { showSharedPlaylist = true },
                    onDismissSharedPlaylist = { showSharedPlaylist = false },
                    showQuietInviteSheet = showQuietInviteSheet,
                    onDismissQuietInviteSheet = { showQuietInviteSheet = false },
                    activeQuietSession = activeQuietSession,
                    onSetActiveQuietSession = { activeQuietSession = it },
                    showTimeCapsule = showTimeCapsule,
                    onDismissTimeCapsule = { showTimeCapsule = false },
                    repository = repository,
                    viewerRepo = viewerRepo,
                    expFeaturesRepo = expFeaturesRepo,
                    snackbarHostState = snackbarHostState,
                    profileScope = profileScope,
                    onDismissProfile = onDismiss,
                    onLaunchGameChallenge = onLaunchGameChallenge,
                    onOpenSafetyCenter = onOpenSafetyCenter,
                    showChatThemeDialog = showChatThemeDialog,
                    onDismissChatThemeDialog = { showChatThemeDialog = false }
                )

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
                )
            }
        }
    }
}

// Delegated modular architecture notes:
// Action row is delegated to FriendProfileActionBar:
// FlowRow(
//     text = "Message",
//     "Gift" (testTag("profile_gift_button")),
//     More actions: "Voice Call", "Video Call", "Share", "Copy link", "Mute", "Report", "Block"
//     profile_more_actions_button, profile_report_button, profile_block_button
// )
// Modals and safety reporting are delegated to FriendProfileModalsHost:
//     showReportProfileDialog = true triggers SafetyReportDialog(...)
// Runtime hooks and secondary components:
//     AidenVisitorGlanceEffect, ProfileAutoplayEffect, TranslateBioRow, ProfileBioTranslationHelper,
//     TimeCapsuleScreen, togglePinConversation, archiveConversation, ProfileContactCardHelper

