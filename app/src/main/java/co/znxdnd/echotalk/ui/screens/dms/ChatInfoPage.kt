package co.znxdnd.echotalk.ui.screens.dms

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.data.chat.SharedMediaFilter
import co.znxdnd.echotalk.data.chat.SharedTab
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.ChatRoom
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.components.UserAvatar
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import coil.compose.AsyncImage

/**
 * Instagram-style Chat Info Page opened by tapping a partner's name or avatar in a DM header.
 * Combines full chat controls (Mute, Search, Call, Video, Theme/Wallpaper, Nicknames,
 * Disappearing messages, Share profile, Create group, Restrict, Block, Report, Clear/Delete)
 * with Telegram-style shared media tabs (empty tabs hidden; View Once/deleted/expired excluded).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatInfoPage(
    partner: User,
    currentUser: User,
    messages: List<ChatMessage>,
    allRooms: List<ChatRoom>,
    isMuted: Boolean,
    isRestricted: Boolean,
    isBlocked: Boolean,
    partnerNickname: String?,
    myNickname: String?,
    disappearingSeconds: Int?,
    respectPrivacyOnlineText: String,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit,
    onSearchInChat: () -> Unit,
    onMuteForDuration: (Long?) -> Unit,
    onOpenThemeWallpaper: () -> Unit,
    onSaveNicknames: (partnerNick: String?, myNick: String?) -> Unit,
    onSetDisappearingSeconds: (Int?) -> Unit,
    onShareProfile: () -> Unit,
    onCreateGroupWithPartner: () -> Unit,
    onToggleRestrict: () -> Unit,
    onToggleBlock: () -> Unit,
    onReport: (String) -> Unit,
    onClearHistory: (forBoth: Boolean) -> Unit,
    onDeleteChat: (forBoth: Boolean) -> Unit,
    onShowMessageInChat: (ChatMessage) -> Unit,
    onForwardMessage: (ChatMessage) -> Unit,
    onSaveMediaMessage: (ChatMessage) -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit,
    onOpenMediaItem: (ChatMessage) -> Unit,
    onOpenGroupRoom: (ChatRoom) -> Unit = {},
    onLoadOlderMedia: (() -> Unit)? = null,
    hasMoreOlderMedia: Boolean = false
) {
    BackHandler { onBack() }

    val buckets = remember(messages, allRooms, currentUser.name, partner.name, partner.id) {
        SharedMediaFilter.categorize(
            messages = messages,
            allRooms = allRooms,
            currentUserName = currentUser.name,
            partnerName = partner.name,
            partnerId = partner.id
        )
    }
    val visibleTabs = remember(buckets) { buckets.visibleTabs() }
    var selectedTab by remember(visibleTabs) {
        mutableStateOf(visibleTabs.firstOrNull())
    }
    LaunchedEffect(visibleTabs) {
        if (selectedTab == null || selectedTab !in visibleTabs) {
            selectedTab = visibleTabs.firstOrNull()
        }
    }

    var showFullscreenPhotos by remember { mutableStateOf(false) }
    var showMuteSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showNicknamesDialog by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var longPressedMedia by remember { mutableStateOf<ChatMessage?>(null) }

    val photosForPager = remember(partner) {
        buildList {
            if (!partner.avatarUrl.isNullOrBlank()) add(partner.avatarUrl)
            partner.photos.filter { it.isNotBlank() && it != partner.avatarUrl }.forEach { add(it) }
        }
    }
    val displayTitle = partnerNickname?.takeIf { it.isNotBlank() } ?: partner.name

    Surface(
        color = echoScaffoldContainerColor(),
        modifier = Modifier
            .fillMaxSize()
            .echoScreenBackground()
            .testTag("chat_info_page")
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            // Compact sticky navigation bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("chat_info_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to chat")
                }
                Text(
                    text = "Chat info",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showMoreSheet = true },
                    modifier = Modifier.testTag("chat_info_top_more_button")
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("chat_info_list"),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                // Hero header (collapses naturally as you scroll)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .clickable(enabled = photosForPager.isNotEmpty()) {
                                    showFullscreenPhotos = true
                                }
                                .testTag("chat_info_avatar")
                        ) {
                            UserAvatar(
                                displayName = partner.name,
                                avatarUrl = partner.avatarUrl,
                                userId = partner.id,
                                size = 96.dp,
                                contentDescription = "${partner.name} photo"
                            )
                        }
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("chat_info_display_name")
                        )
                        if (partner.handle.isNotBlank()) {
                            Text(
                                text = "@${partner.handle.removePrefix("@")}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = respectPrivacyOnlineText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (respectPrivacyOnlineText.startsWith("Online", ignoreCase = true)) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Primary action bar: Profile, Mute, Search, More + Call & Video
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ChatInfoActionButton(
                                icon = Icons.Default.Person,
                                label = "Profile",
                                testTag = "chat_info_btn_profile",
                                onClick = onOpenProfile
                            )
                            ChatInfoActionButton(
                                icon = if (isMuted) Icons.Default.NotificationsOff else Icons.Default.Notifications,
                                label = if (isMuted) "Muted" else "Mute",
                                testTag = "chat_info_btn_mute",
                                onClick = { showMuteSheet = true }
                            )
                            ChatInfoActionButton(
                                icon = Icons.Default.Search,
                                label = "Search",
                                testTag = "chat_info_btn_search",
                                onClick = onSearchInChat
                            )
                            ChatInfoActionButton(
                                icon = Icons.Default.Call,
                                label = "Call",
                                testTag = "chat_info_btn_call",
                                onClick = onAudioCall
                            )
                            ChatInfoActionButton(
                                icon = Icons.Default.Videocam,
                                label = "Video",
                                testTag = "chat_info_btn_video",
                                onClick = onVideoCall
                            )
                            ChatInfoActionButton(
                                icon = Icons.Default.MoreHoriz,
                                label = "More",
                                testTag = "chat_info_btn_more",
                                onClick = { showMoreSheet = true }
                            )
                        }
                    }
                }

                // Quick options cards
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Column {
                            ChatInfoOptionRow(
                                icon = Icons.Default.Palette,
                                title = "Theme & wallpaper",
                                subtitle = "Applies to this chat for both of you",
                                testTag = "chat_info_option_theme",
                                onClick = onOpenThemeWallpaper
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                            ChatInfoOptionRow(
                                icon = Icons.Default.Badge,
                                title = "Nicknames",
                                subtitle = listOfNotNull(
                                    partnerNickname?.takeIf { it.isNotBlank() },
                                    myNickname?.takeIf { it.isNotBlank() }?.let { "You: $it" }
                                ).joinToString(" · ").ifBlank { "Visible to both of you" },
                                testTag = "chat_info_option_nicknames",
                                onClick = { showNicknamesDialog = true }
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                            ChatInfoOptionRow(
                                icon = Icons.Default.Timer,
                                title = "Disappearing messages",
                                subtitle = formatDisappearingLabel(disappearingSeconds),
                                testTag = "chat_info_option_disappearing",
                                onClick = { showDisappearingDialog = true }
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                            ChatInfoOptionRow(
                                icon = Icons.Default.Share,
                                title = "Share profile",
                                subtitle = "Send ${partner.name}'s profile to another chat",
                                testTag = "chat_info_option_share",
                                onClick = onShareProfile
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                            ChatInfoOptionRow(
                                icon = Icons.Default.GroupAdd,
                                title = "Create group with ${partner.name}",
                                subtitle = "Start a group chat together",
                                testTag = "chat_info_option_create_group",
                                onClick = onCreateGroupWithPartner
                            )
                        }
                    }
                }

                // Safety & destructive options
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Column {
                            ChatInfoOptionRow(
                                icon = Icons.Default.MarkChatRead,
                                title = if (isRestricted) "Unrestrict" else "Restrict",
                                subtitle = if (isRestricted) "Move back to main inbox" else "Move to Message requests silently",
                                testTag = "chat_info_option_restrict",
                                onClick = onToggleRestrict
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                            ChatInfoOptionRow(
                                icon = Icons.Default.Block,
                                title = if (isBlocked) "Unblock ${partner.name}" else "Block ${partner.name}",
                                subtitle = if (isBlocked) "Allow messages again" else "Stop their messages and profile access",
                                isDestructive = !isBlocked,
                                testTag = "chat_info_option_block",
                                onClick = onToggleBlock
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                            ChatInfoOptionRow(
                                icon = Icons.Default.Flag,
                                title = "Report",
                                subtitle = "Send a report with reason",
                                isDestructive = true,
                                testTag = "chat_info_option_report",
                                onClick = { showReportDialog = true }
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                            ChatInfoOptionRow(
                                icon = Icons.Default.CleaningServices,
                                title = "Clear history",
                                subtitle = "Remove messages in this chat",
                                isDestructive = true,
                                testTag = "chat_info_option_clear_history",
                                onClick = { showClearDialog = true }
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
                            ChatInfoOptionRow(
                                icon = Icons.Default.DeleteForever,
                                title = "Delete chat",
                                subtitle = "Delete this conversation",
                                isDestructive = true,
                                testTag = "chat_info_option_delete_chat",
                                onClick = { showDeleteDialog = true }
                            )
                        }
                    }
                }

                // Sticky shared-between-you tabs (empty tabs hidden!)
                if (visibleTabs.isNotEmpty()) {
                    stickyHeader {
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                ScrollableTabRow(
                                    selectedTabIndex = visibleTabs.indexOf(selectedTab).coerceAtLeast(0),
                                    edgePadding = 12.dp,
                                    modifier = Modifier.testTag("chat_info_shared_tabs")
                                ) {
                                    visibleTabs.forEach { tab ->
                                        Tab(
                                            selected = selectedTab == tab,
                                            onClick = { selectedTab = tab },
                                            text = {
                                                Text(
                                                    text = tab.label,
                                                    maxLines = 1,
                                                    fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            modifier = Modifier.testTag("chat_info_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when (selectedTab) {
                        SharedTab.MEDIA -> {
                            val monthGroups = buckets.mediaGroupedByMonth()
                            monthGroups.forEach { group ->
                                item(key = "month_${group.monthLabel}") {
                                    Text(
                                        text = group.monthLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                                val rows = group.items.chunked(3)
                                items(rows, key = { row -> "media_row_${group.monthLabel}_${row.first().id}" }) { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 2.dp, vertical = 1.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        row.forEach { msg ->
                                            val isVid = SharedMediaFilter.isVideo(msg)
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                                    .combinedClickable(
                                                        onClick = { onOpenMediaItem(msg) },
                                                        onLongClick = { longPressedMedia = msg }
                                                    )
                                                    .testTag("shared_media_tile_${msg.id}")
                                            ) {
                                                val model = msg.mediaUrl
                                                if (!model.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = rememberBoundedImageRequest(model, 160.dp, 160.dp),
                                                        contentDescription = msg.text.ifBlank { "Shared media" },
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                if (isVid) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = Color.Black.copy(alpha = 0.65f),
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .padding(4.dp)
                                                    ) {
                                                        Text(
                                                            text = msg.videoDurationLabel ?: msg.audioDuration ?: "VIDEO",
                                                            color = Color.White,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        repeat(3 - row.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                        SharedTab.FILES -> {
                            items(buckets.files, key = { "file_${it.id}" }) { msg ->
                                SharedListRow(
                                    icon = Icons.Default.Description,
                                    title = msg.fileName ?: msg.text.ifBlank { "Document" },
                                    subtitle = msg.timestamp,
                                    onClick = { onOpenMediaItem(msg) },
                                    onLongClick = { longPressedMedia = msg }
                                )
                            }
                        }
                        SharedTab.LINKS -> {
                            items(buckets.links, key = { "link_${it.id}" }) { msg ->
                                val firstLink = SharedMediaFilter.extractLinks(msg.text).firstOrNull().orEmpty()
                                SharedListRow(
                                    icon = Icons.Default.Link,
                                    title = firstLink,
                                    subtitle = msg.text.take(80),
                                    onClick = { onShowMessageInChat(msg) },
                                    onLongClick = { longPressedMedia = msg }
                                )
                            }
                        }
                        SharedTab.VOICE -> {
                            items(buckets.voice, key = { "voice_${it.id}" }) { msg ->
                                SharedListRow(
                                    icon = Icons.Default.Mic,
                                    title = "Voice note · ${msg.audioDuration ?: "0:00"}",
                                    subtitle = "${msg.sender} · ${msg.timestamp}",
                                    onClick = { onShowMessageInChat(msg) },
                                    onLongClick = { longPressedMedia = msg }
                                )
                            }
                        }
                        SharedTab.MUSIC -> {
                            items(buckets.music, key = { "music_${it.id}" }) { msg ->
                                SharedListRow(
                                    icon = Icons.Default.MusicNote,
                                    title = msg.musicTrack?.title ?: msg.text.ifBlank { "Shared track" },
                                    subtitle = msg.musicTrack?.artist ?: msg.timestamp,
                                    onClick = { onShowMessageInChat(msg) },
                                    onLongClick = { longPressedMedia = msg }
                                )
                            }
                        }
                        SharedTab.GIFS -> {
                            val rows = buckets.gifs.chunked(3)
                            items(rows, key = { "gif_row_${it.first().id}" }) { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp, vertical = 1.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    row.forEach { msg ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .combinedClickable(
                                                    onClick = { onOpenMediaItem(msg) },
                                                    onLongClick = { longPressedMedia = msg }
                                                )
                                        ) {
                                            if (!msg.mediaUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = rememberBoundedImageRequest(msg.mediaUrl, 160.dp, 160.dp),
                                                    contentDescription = "Shared GIF",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color.Black.copy(alpha = 0.65f),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(4.dp)
                                            ) {
                                                Text("GIF", color = Color.White, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                            }
                                        }
                                    }
                                    repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                                }
                            }
                        }
                        SharedTab.GROUPS -> {
                            items(buckets.groupsInCommon, key = { "group_${it.id}" }) { room ->
                                SharedListRow(
                                    icon = Icons.Default.Groups,
                                    title = room.name,
                                    subtitle = "${room.memberCount} members",
                                    onClick = { onOpenGroupRoom(room) },
                                    onLongClick = {}
                                )
                            }
                        }
                        null -> Unit
                    }

                    if (hasMoreOlderMedia && onLoadOlderMedia != null) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = onLoadOlderMedia,
                                    modifier = Modifier.testTag("chat_info_load_older_button")
                                ) {
                                    Text("Load older items")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Full-screen swipeable profile photos dialog
    if (showFullscreenPhotos && photosForPager.isNotEmpty()) {
        Dialog(
            onDismissRequest = { showFullscreenPhotos = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val pagerState = rememberPagerState(pageCount = { photosForPager.size })
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { showFullscreenPhotos = false }
            ) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { idx ->
                    AsyncImage(
                        model = photosForPager[idx],
                        contentDescription = "Photo ${idx + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    text = "${pagerState.currentPage + 1} / ${photosForPager.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 16.dp)
                )
                IconButton(
                    onClick = { showFullscreenPhotos = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(8.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }

    // Mute duration picker
    if (showMuteSheet) {
        AlertDialog(
            onDismissRequest = { showMuteSheet = false },
            title = { Text("Mute notifications") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val options = listOf(
                        "1 hour" to 3_600_000L,
                        "8 hours" to 28_800_000L,
                        "1 day" to 86_400_000L,
                        "Forever" to Long.MAX_VALUE
                    )
                    options.forEach { (label, ms) ->
                        TextButton(
                            onClick = {
                                onMuteForDuration(ms)
                                showMuteSheet = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label) }
                    }
                    if (isMuted) {
                        TextButton(
                            onClick = {
                                onMuteForDuration(null)
                                showMuteSheet = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Unmute", color = MaterialTheme.colorScheme.primary) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showMuteSheet = false }) { Text("Cancel") } }
        )
    }

    // More options dialog
    if (showMoreSheet) {
        AlertDialog(
            onDismissRequest = { showMoreSheet = false },
            title = { Text("More options") },
            text = {
                Column {
                    TextButton(onClick = { showMoreSheet = false; onOpenThemeWallpaper() }, modifier = Modifier.fillMaxWidth()) { Text("Theme & wallpaper") }
                    TextButton(onClick = { showMoreSheet = false; showNicknamesDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Nicknames") }
                    TextButton(onClick = { showMoreSheet = false; showDisappearingDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Disappearing messages") }
                    TextButton(onClick = { showMoreSheet = false; onShareProfile() }, modifier = Modifier.fillMaxWidth()) { Text("Share profile") }
                    TextButton(onClick = { showMoreSheet = false; onCreateGroupWithPartner() }, modifier = Modifier.fillMaxWidth()) { Text("Create group") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showMoreSheet = false }) { Text("Close") } }
        )
    }

    // Nicknames editor dialog
    if (showNicknamesDialog) {
        var partnerDraft by remember { mutableStateOf(partnerNickname.orEmpty()) }
        var myDraft by remember { mutableStateOf(myNickname.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showNicknamesDialog = false },
            title = { Text("Chat nicknames") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Visible to both of you inside this chat.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = partnerDraft,
                        onValueChange = { partnerDraft = it.take(48) },
                        label = { Text(partner.name) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("nickname_partner_input")
                    )
                    OutlinedTextField(
                        value = myDraft,
                        onValueChange = { myDraft = it.take(48) },
                        label = { Text("You (${currentUser.name})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("nickname_self_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveNicknames(partnerDraft.trim().ifEmpty { null }, myDraft.trim().ifEmpty { null })
                        showNicknamesDialog = false
                    },
                    modifier = Modifier.testTag("nickname_save_button")
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNicknamesDialog = false }) { Text("Cancel") } }
        )
    }

    // Disappearing messages picker
    if (showDisappearingDialog) {
        var customDays by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDisappearingDialog = false },
            title = { Text("Disappearing messages") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val presets = listOf(
                        "Off" to null,
                        "1 day" to 86_400,
                        "1 week" to 604_800,
                        "1 month" to 2_592_000
                    )
                    presets.forEach { (label, secs) ->
                        TextButton(
                            onClick = {
                                onSetDisappearingSeconds(secs)
                                showDisappearingDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label) }
                    }
                    OutlinedTextField(
                        value = customDays,
                        onValueChange = { customDays = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Custom days") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val days = customDays.toIntOrNull()
                        if (days != null && days > 0) {
                            onSetDisappearingSeconds(days * 86_400)
                        }
                        showDisappearingDialog = false
                    }
                ) { Text("Apply custom") }
            },
            dismissButton = { TextButton(onClick = { showDisappearingDialog = false }) { Text("Close") } }
        )
    }

    // Report dialog
    if (showReportDialog) {
        var reason by remember { mutableStateOf("Harassment or spam") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report ${partner.name}") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(200) },
                    label = { Text("Reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onReport(reason.trim().ifEmpty { "Safety concern" })
                        showReportDialog = false
                    }
                ) { Text("Submit", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("Cancel") } }
        )
    }

    // Clear history confirmation (for you / for both)
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear chat history?") },
            text = { Text("Choose whether to clear this history just for you or for both people.") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showClearDialog = false; onClearHistory(false) }) { Text("For me") }
                    TextButton(onClick = { showClearDialog = false; onClearHistory(true) }) {
                        Text("For both", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("Cancel") } }
        )
    }

    // Delete chat confirmation (for you / for both)
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete chat?") },
            text = { Text("Choose whether to delete this chat just for you or for both people.") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showDeleteDialog = false; onDeleteChat(false) }) { Text("For me") }
                    TextButton(onClick = { showDeleteDialog = false; onDeleteChat(true) }) {
                        Text("For both", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        )
    }

    // Shared media item long-press actions
    val targetMedia = longPressedMedia
    if (targetMedia != null) {
        AlertDialog(
            onDismissRequest = { longPressedMedia = null },
            title = { Text("Shared item") },
            text = {
                Column {
                    TextButton(onClick = { longPressedMedia = null; onShowMessageInChat(targetMedia) }, modifier = Modifier.fillMaxWidth()) { Text("Show in chat") }
                    TextButton(onClick = { longPressedMedia = null; onForwardMessage(targetMedia) }, modifier = Modifier.fillMaxWidth()) { Text("Forward") }
                    TextButton(onClick = { longPressedMedia = null; onSaveMediaMessage(targetMedia) }, modifier = Modifier.fillMaxWidth()) { Text("Save") }
                    TextButton(onClick = { longPressedMedia = null; onDeleteMessage(targetMedia) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { longPressedMedia = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ChatInfoActionButton(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

@Composable
private fun ChatInfoOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = tint)
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SharedListRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun formatDisappearingLabel(seconds: Int?): String = when {
    seconds == null || seconds <= 0 -> "Off"
    seconds == 86_400 -> "1 day"
    seconds == 604_800 -> "1 week"
    seconds == 2_592_000 -> "1 month"
    seconds % 86_400 == 0 -> "${seconds / 86_400} days"
    else -> "${seconds / 3600} hours"
}
