package co.znxdnd.echotalk.ui.screens.dms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.experience.ExperiencePart4Store
import co.znxdnd.echotalk.data.experience.Part4ToggleKeys
import co.znxdnd.echotalk.data.experience.ReplyLaterEntry
import co.znxdnd.echotalk.data.folders.DmFolder
import co.znxdnd.echotalk.data.folders.DmFoldersLogic
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.PartitionedFriendRequests
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.model.UserStoryGroup
import co.znxdnd.echotalk.data.personalization.PersonalizationConfig
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.CrewLoadState
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.StoriesRepository
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.LimitKey
import co.znxdnd.echotalk.premium.limit
import co.znxdnd.echotalk.premium.premiumTargetLimit
import co.znxdnd.echotalk.ui.components.LocalFloatingBottomBarClearance
import co.znxdnd.echotalk.ui.components.StoriesBar
import co.znxdnd.echotalk.ui.components.UNDO_SNACKBAR_DURATION_MS
import co.znxdnd.echotalk.ui.components.showUndo
import co.znxdnd.echotalk.ui.components.part4.ReplyLaterSectionCard
import co.znxdnd.echotalk.ui.components.part4.WeeklyFriendshipPulseCard
import co.znxdnd.echotalk.ui.components.part4.WhileYouWereAwayCard
import co.znxdnd.echotalk.ui.components.viewportFadeIn
import co.znxdnd.echotalk.ui.screens.requests.MessageRequestsHub
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.EchoMetrics
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun DmInboxPane(
    paneModifier: Modifier,
    repository: EchoTalkRepository,
    personalizationManager: PersonalizationManager,
    personalizationConfig: PersonalizationConfig,
    storiesRepository: StoriesRepository,
    part4Store: ExperiencePart4Store,
    part4Toggles: Map<String, Boolean>,
    replyLaterItems: List<ReplyLaterEntry>,
    whileAwayDismissed: Boolean,
    onDismissWhileAway: () -> Unit,
    users: List<User>,
    currentUser: User,
    dms: Map<String, List<ChatMessage>>,
    acceptedPartners: List<User>,
    requestPartners: List<User>,
    unreadPartners: List<User>,
    archivedPartners: List<User>,
    filteredPartners: List<User>,
    archivedPartnerIds: Set<String>,
    pinnedPartnerIds: Set<String>,
    typingParticipants: Map<String, Boolean>,
    activePartner: User?,
    activePartnerId: String?,
    selectedFolderTab: String,
    onSelectFolderTab: (String) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    partitionedRequests: PartitionedFriendRequests,
    crewLoadState: CrewLoadState,
    crewLoadError: String?,
    inFlightFriendRequestIds: Set<String>,
    dmPermissions: String,
    privacySyncError: String?,
    storyGroups: List<UserStoryGroup>,
    pendingCleanupCount: Int,
    dmListState: LazyListState,
    isTwoPaneSplit: Boolean,
    dissolvingConversationIds: SnapshotStateList<String>,
    snackbarHostState: SnackbarHostState,
    onOpenBackgroundDialog: () -> Unit,
    onOpenFirestoreCloudChats: () -> Unit,
    onOpenStoryComposer: () -> Unit,
    onOpenStoryGroup: (UserStoryGroup) -> Unit,
    onOpenLettersInbox: () -> Unit,
    onSelectPartnerForActions: (User) -> Unit,
    onRequestDeletePartner: (User) -> Unit,
    ghostMode: Boolean = false,
    showOnlineStatus: Boolean = true,
    onUpdateGhostMode: (Boolean) -> Unit = {},
    onUpdateShowOnlineStatus: (Boolean) -> Unit = {},
    entitlements: Entitlements = Entitlements.FREE,
    onPinLimitReached: ((Int, Int) -> Unit)? = null,
    onFolderLimitReached: ((Int, Int) -> Unit)? = null,
    customFolders: List<DmFolder> = emptyList(),
    onOpenCreateFolder: (() -> Unit)? = null,
    onEditFolder: ((DmFolder) -> Unit)? = null,
    onViewPartnerProfile: (User) -> Unit = {},
    onOpenRubyChat: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val mutedPartnerIds by repository.mutedPartnerIds.collectAsState()
    var openSwipePartnerId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedFolderTab) {
        openSwipePartnerId = null
    }
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val isAuroraPulseList = ThemeManager.colors.isAuroraPulse

    Box(modifier = paneModifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .echoScreenBackground()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        echoAdaptiveSurfaceColor(
                            AuroraGlassTint.DIALOG,
                            MaterialTheme.colorScheme.surface.copy(
                                alpha = co.znxdnd.echotalk.ui.screens.profile.ProfileBlurSpecs.COMPACT_BAR_SURFACE_ALPHA
                            )
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 2.dp)
                    .testTag("inbox_glass_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Chats",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${acceptedPartners.size} • ${partitionedRequests.totalPendingCount} req",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                var showInboxQrScanner by remember { mutableStateOf(false) }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showInboxQrScanner = true },
                        modifier = Modifier.size(48.dp).testTag("inbox_scan_qr_btn")
                    ) {
                        Icon(
                            Icons.Default.QrCodeScanner,
                            contentDescription = "Scan profile QR",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenBackgroundDialog,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Default.Palette,
                            contentDescription = "Theme",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val target = activePartner
                                ?: acceptedPartners.firstOrNull()
                                ?: requestPartners.firstOrNull()
                                ?: users.firstOrNull { it.id != currentUser.id }
                            if (target != null) {
                                repository.setActivePartner(target.id)
                                onOpenFirestoreCloudChats()
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = "Start a conversation first to open Cloud Chats",
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Default.CloudSync,
                            contentDescription = "Cloud Chats",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (showInboxQrScanner) {
                    co.znxdnd.echotalk.ui.screens.profile.QrScanSheet(
                        onProfileScanned = { scannedUsername ->
                            coroutineScope.launch {
                                val matchedUser = users.firstOrNull {
                                    it.handle.removePrefix("@").equals(scannedUsername, ignoreCase = true)
                                } ?: co.znxdnd.echotalk.ui.components.defaultFindPeopleRpc(scannedUsername, 5)
                                    .getOrDefault(emptyList())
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
                                if (matchedUser != null) {
                                    onViewPartnerProfile(matchedUser)
                                } else {
                                    snackbarHostState.showSnackbar("No profile found for @$scannedUsername")
                                }
                            }
                        },
                        onDismiss = { showInboxQrScanner = false }
                    )
                }
            }

            co.znxdnd.echotalk.ui.components.PeopleSearchBar(
                onSelectPerson = { person ->
                    repository.setActivePartner(person.id)
                },
                testTagPrefix = "chats_people_search",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )

            val folderTabs = remember {
                listOf(
                    "all" to "All Chats",
                    "personal" to "Personal",
                    "unread" to "Unread",
                    "requests" to "Requests",
                    "archive" to "Archive"
                )
            }

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(folderTabs, key = { it.first }, contentType = { "dm_folder_tab" }) { (id, title) ->
                    val isSelected = selectedFolderTab == id
                    val count = when (id) {
                        "unread" -> unreadPartners.count { !archivedPartnerIds.contains(it.id) }
                        "requests" -> partitionedRequests.totalPendingCount
                        "archive" -> archivedPartners.size
                        else -> 0
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) (if (isAuroraPulseList) AuroraPulseRoyalBlue else MaterialTheme.colorScheme.primary)
                        else echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                        border = if (!isSelected && isAuroraPulseList) auroraGlassBorder(0.75f, AuroraGlassTint.CYAN) else null,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                onSelectFolderTab(id)
                                personalizationManager.setLastDmSearchState(searchQuery, id)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = title,
                                fontSize = EchoTypeScale.label.fontSize,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            if (count > 0) {
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(
                                            minWidth = EchoMetrics.unreadBadgeMinSize,
                                            minHeight = EchoMetrics.unreadBadgeMinSize
                                        )
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.tertiary
                                        )
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$count",
                                        fontSize = EchoTypeScale.minFontSize,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onTertiary
                                    )
                                }
                            }
                        }
                    }
                }
                items(customFolders, key = { DmFoldersLogic.tabIdFor(it.id) }, contentType = { "dm_custom_folder_tab" }) { folder ->
                    val tabId = DmFoldersLogic.tabIdFor(folder.id)
                    val isSelected = selectedFolderTab == tabId
                    val memberCount = folder.memberPartnerIds.count { id -> !archivedPartnerIds.contains(id) }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) (if (isAuroraPulseList) AuroraPulseRoyalBlue else MaterialTheme.colorScheme.primary)
                        else echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                        border = if (!isSelected && isAuroraPulseList) auroraGlassBorder(0.75f, AuroraGlassTint.CYAN) else null,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("dm_custom_folder_tab_${folder.id}")
                            .combinedClickable(
                                onClick = {
                                    EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                    onSelectFolderTab(tabId)
                                    personalizationManager.setLastDmSearchState(searchQuery, tabId)
                                },
                                onLongClick = {
                                    EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                    onEditFolder?.invoke(folder)
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = folder.name,
                                fontSize = EchoTypeScale.label.fontSize,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            if (memberCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(
                                            minWidth = EchoMetrics.unreadBadgeMinSize,
                                            minHeight = EchoMetrics.unreadBadgeMinSize
                                        )
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.secondaryContainer
                                        )
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$memberCount",
                                        fontSize = EchoTypeScale.minFontSize,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "dm_add_folder_pill", contentType = "dm_folder_tab") {
                    val folderLimit = entitlements.limit(LimitKey.FOLDERS)
                    val premiumFolderLimit = entitlements.premiumTargetLimit(LimitKey.FOLDERS)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = echoAdaptiveSurfaceColor(
                            AuroraGlassTint.CYAN,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        border = if (isAuroraPulseList) auroraGlassBorder(0.75f, AuroraGlassTint.CYAN) else null,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("dm_add_folder_button")
                            .clickable {
                                EchoHapticManager.getInstance(context).performTelegramDmContextMenu(view)
                                if (customFolders.size >= folderLimit) {
                                    onFolderLimitReached?.invoke(folderLimit, premiumFolderLimit)
                                } else {
                                    onOpenCreateFolder?.invoke()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add folder",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Folder",
                                fontSize = EchoTypeScale.label.fontSize,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp)
            ) {
                TextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = "Search chats and messages...",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    onSearchQueryChange("")
                                    personalizationManager.setLastDmSearchState("", selectedFolderTab)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = EchoMetrics.searchBarHeight)
                        .clip(RoundedCornerShape(16.dp))
                        .testTag("dm_inbox_search_input"),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
            }

            if (personalizationConfig.personalizationEnabled && personalizationConfig.recentDmSearches.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(
                        personalizationConfig.recentDmSearches,
                        key = { it },
                        contentType = { "recent_dm_search" }
                    ) { recent ->
                        Surface(
                            onClick = { onSearchQueryChange(recent) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = recent,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                    item(key = "recent_dm_search_clear", contentType = "recent_dm_search_clear") {
                        TextButton(
                            onClick = { personalizationManager.clearDmRecentSearches() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text(text = "Clear", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            StoriesBar(
                currentUser = currentUser,
                storyGroups = storyGroups,
                pendingCleanupCount = pendingCleanupCount,
                onCreateStory = onOpenStoryComposer,
                onOpenStoryGroup = onOpenStoryGroup,
                onRetryPendingCleanup = {
                    coroutineScope.launch {
                        storiesRepository.sweepExpiredStories()
                        storiesRepository.refreshStories(users, currentUser)
                    }
                },
                modifier = Modifier.padding(top = 2.dp, bottom = 0.dp)
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(top = 2.dp)
            )

            if (selectedFolderTab == "requests") {
                MessageRequestsHub(
                    partitioned = partitionedRequests,
                    searchQuery = searchQuery,
                    crewLoadState = crewLoadState,
                    crewLoadError = crewLoadError,
                    inFlightIds = inFlightFriendRequestIds,
                    dmPermissions = dmPermissions,
                    privacySyncError = privacySyncError,
                    bottomClearance = floatingBottomClearance,
                    onRetryLoad = { repository.refreshCrew() },
                    onAccept = { uid ->
                        coroutineScope.launch {
                            repository.acceptRequestSuspend(uid).onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Could not accept request.")
                            }
                        }
                    },
                    onDecline = { uid ->
                        coroutineScope.launch {
                            repository.declineRequestSuspend(uid).onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Could not decline request.")
                            }
                        }
                    },
                    onCancel = { uid ->
                        coroutineScope.launch {
                            repository.cancelFriendRequestSuspend(uid).onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Could not cancel request.")
                            }
                        }
                    },
                    onOpenPartner = { partner -> repository.setActivePartner(partner.id) },
                    onUpdateDmPermissions = { perm ->
                        coroutineScope.launch {
                            repository.updateDmPermissionsSuspend(perm).onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Could not update message privacy.")
                            }
                        }
                    },
                    onDismissPrivacyError = { repository.clearPrivacySyncError() },
                    ghostMode = ghostMode,
                    showOnlineStatus = showOnlineStatus,
                    onUpdateGhostMode = onUpdateGhostMode,
                    onUpdateShowOnlineStatus = onUpdateShowOnlineStatus
                )
            } else {
                PullToRefreshBox(
                    isRefreshing = crewLoadState == CrewLoadState.LOADING,
                    onRefresh = {
                        repository.refreshCrew()
                        repository.hydrateFromSupabase()
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("dm_inbox_pull_refresh")
                ) {
                LazyColumn(
                    state = dmListState,
                    contentPadding = PaddingValues(bottom = floatingBottomClearance + 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (part4Toggles[Part4ToggleKeys.WEEKLY_FRIENDSHIP_PULSE] == true) {
                        item(key = "weekly_friendship_pulse_card", contentType = "weekly_friendship_pulse_card") {
                            val activeFriendNames = remember(acceptedPartners, dms) {
                                acceptedPartners.filter { !dms[it.id].isNullOrEmpty() }.map { it.name }
                            }
                            val totalWeeklyMsgs = remember(dms) {
                                val cutoff = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
                                dms.values.sumOf { list -> list.count { it.timestampMillis == 0L || it.timestampMillis >= cutoff } }
                            }
                            WeeklyFriendshipPulseCard(
                                summaryText = ExperiencePart4Store.buildWeeklyFriendshipPulse(activeFriendNames, totalWeeklyMsgs)
                            )
                        }
                    }
                    if (part4Toggles[Part4ToggleKeys.WHILE_YOU_WERE_AWAY] == true && !whileAwayDismissed && unreadPartners.isNotEmpty()) {
                        item(key = "while_you_were_away_card", contentType = "while_you_were_away_card") {
                            val awaySummary = remember(unreadPartners) {
                                ExperiencePart4Store.buildWhileYouWereAway(unreadPartners.map { it.name })
                            }
                            if (awaySummary != null) {
                                WhileYouWereAwayCard(
                                    summaryText = awaySummary,
                                    onDismiss = onDismissWhileAway
                                )
                            }
                        }
                    }
                    if (part4Toggles[Part4ToggleKeys.REPLY_LATER_REMINDERS] == true && replyLaterItems.isNotEmpty()) {
                        item(key = "reply_later_section_card", contentType = "reply_later_section_card") {
                            ReplyLaterSectionCard(
                                entries = replyLaterItems,
                                onOpenChat = { targetPartnerId -> repository.setActivePartner(targetPartnerId) },
                                onDismissEntry = { msgId -> part4Store.removeReplyLater(msgId) }
                            )
                        }
                    }
                    item(key = "dms_letters_and_ruby_entry", contentType = "dms_letters_and_ruby_entry") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onOpenLettersInbox,
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("dms_letters_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MailOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Letters",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Slow mail with friends",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            co.znxdnd.echotalk.companion.ruby.RubyFriendsListRow(
                                onOpenRubyChat = onOpenRubyChat,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (filteredPartners.isEmpty()) {
                        item(key = "dm_empty_folder", contentType = "empty_state") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 200.dp)
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .clip(RoundedCornerShape(20.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selectedFolderTab != "archive" && crewLoadState == CrewLoadState.LOADING) {
                                    CircularProgressIndicator()
                                } else if (selectedFolderTab != "archive" && crewLoadState == CrewLoadState.ERROR) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                                    ) {
                                        Text(
                                            text = crewLoadError ?: "Could not load requests and friends right now.",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.error,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = { repository.refreshCrew() },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("dm_crew_error_retry_button")
                                        ) {
                                            Text("Retry", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else if (searchQuery.isNotBlank()) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.search_empty_results),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                onSearchQueryChange("")
                                                personalizationManager.setLastDmSearchState("", selectedFolderTab)
                                            },
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("dm_inbox_search_clear_button")
                                        ) {
                                            Text(stringResource(R.string.search_clear_query))
                                        }
                                    }
                                } else {
                                    Text(
                                        text = when {
                                            selectedFolderTab == "unread" -> "No unread messages"
                                            selectedFolderTab == "requests" -> "No pending message requests"
                                            selectedFolderTab == "archive" -> "Archived chats appear here. Swipe a chat to the left to see its options."
                                            DmFoldersLogic.folderIdFromTab(selectedFolderTab) != null ->
                                                "No chats in this folder yet. Long-press the folder tab to add chats."
                                            else -> "No conversations found"
                                        },
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            filteredPartners,
                            key = { _, partner -> partner.id },
                            contentType = { _, _ -> "dm_partner_row" }
                        ) { index, partner ->
                            val thread = dms[partner.id] ?: emptyList()
                            val isArchived = archivedPartnerIds.contains(partner.id)
                            val isPinned = pinnedPartnerIds.contains(partner.id)
                            val isMuted = mutedPartnerIds.contains(partner.id)
                            val isArchivedTab = selectedFolderTab == "archive"
                            val isSelectedInSplit = isTwoPaneSplit && partner.id == activePartnerId

                            val unseenReactionPartnersRepo by repository.unseenReactionPartners.collectAsState()
                            val hasUnseenReaction = unseenReactionPartnersRepo.contains(partner.id) ||
                                co.znxdnd.echotalk.data.local.EmojiDrawerPreferences.getInstance(context).hasUnseenReaction(partner.id)

                            Box(
                                modifier = Modifier
                                    .animateItem()
                                    .viewportFadeIn(staggerIndex = index % 6, key = partner.id, slideOffsetDp = 12f)
                            ) {
                                DmConversationRow(
                                    partner = partner,
                                    thread = thread,
                                    currentUserName = currentUser.name,
                                    isPartnerRowTyping = typingParticipants[partner.id] == true,
                                    isArchived = isArchived,
                                    isPinned = isPinned,
                                    isMuted = isMuted,
                                    hasUnseenReaction = hasUnseenReaction,
                                    isArchivedTab = isArchivedTab,
                                    isSelectedInSplit = isSelectedInSplit,
                                    isAuroraPulseList = isAuroraPulseList,
                                    isDissolvingConv = dissolvingConversationIds.contains(partner.id),
                                    isSwipeOpen = openSwipePartnerId == partner.id,
                                    onSwipeOpenChange = { shouldOpen ->
                                        openSwipePartnerId = if (shouldOpen) partner.id else if (openSwipePartnerId == partner.id) null else openSwipePartnerId
                                    },
                                    onDissolved = {
                                        val deletedMessages = repository.deleteConversation(partner.id)
                                        dissolvingConversationIds.remove(partner.id)
                                        coroutineScope.launch {
                                            showUndo(
                                                hostState = snackbarHostState,
                                                message = "Conversation with ${partner.name} deleted",
                                                durationMs = UNDO_SNACKBAR_DURATION_MS,
                                                onUndo = { repository.restoreConversation(partner.id, deletedMessages) }
                                            )
                                        }
                                    },
                                    onSwipePinToggle = {
                                        if (!isPinned && !repository.canPinMoreConversations(partner.id)) {
                                            openSwipePartnerId = null
                                            onPinLimitReached?.invoke(
                                                repository.currentPinnedChatsLimit(),
                                                repository.premiumPinnedChatsLimit()
                                            )
                                        } else {
                                            repository.togglePinConversation(partner.id)
                                            openSwipePartnerId = null
                                        }
                                    },
                                    onSwipeMuteToggle = {
                                        repository.toggleMuteConversation(partner.id)
                                        openSwipePartnerId = null
                                    },
                                    onSwipeDelete = {
                                        openSwipePartnerId = null
                                        onRequestDeletePartner(partner)
                                    },
                                    onSwipeArchiveToggle = {
                                        openSwipePartnerId = null
                                        if (isArchived || isArchivedTab) {
                                            repository.unarchiveConversation(partner.id)
                                            coroutineScope.launch {
                                                showUndo(
                                                    hostState = snackbarHostState,
                                                    message = "${partner.name} moved to All Chats",
                                                    durationMs = UNDO_SNACKBAR_DURATION_MS,
                                                    onUndo = { repository.archiveConversation(partner.id) }
                                                )
                                            }
                                        } else {
                                            repository.archiveConversation(partner.id)
                                            coroutineScope.launch {
                                                showUndo(
                                                    hostState = snackbarHostState,
                                                    message = "${partner.name} archived",
                                                    durationMs = UNDO_SNACKBAR_DURATION_MS,
                                                    onUndo = { repository.unarchiveConversation(partner.id) }
                                                )
                                            }
                                        }
                                    },
                                    onOpenPartner = {
                                        openSwipePartnerId = null
                                        repository.setActivePartner(partner.id)
                                    },
                                    onOpenActions = {
                                        openSwipePartnerId = null
                                        onSelectPartnerForActions(partner)
                                    }
                                )
                            }
                        }
                    }
                }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                val firstPartner = acceptedPartners.firstOrNull() ?: requestPartners.firstOrNull()
                if (firstPartner != null) {
                    repository.setActivePartner(firstPartner.id)
                }
            },
            containerColor = if (isAuroraPulseList) AuroraPulseRoyalBlue else MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = floatingBottomClearance + 14.dp)
                .size(50.dp)
        ) {
            Icon(Icons.Default.Edit, contentDescription = "Compose Message", modifier = Modifier.size(22.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = floatingBottomClearance + 12.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(14.dp),
                containerColor = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG, Color(0xFF1E293B)),
                contentColor = if (isAuroraPulseList) AuroraPulseInkPrimary else Color.White,
                actionColor = if (isAuroraPulseList) AuroraPulseRoyalBlue else Color(0xFF38BDF8)
            )
        }
    }
}
