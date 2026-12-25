package co.znxdnd.echotalk.ui.screens.communities

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.challenges.ChallengesRepository
import co.znxdnd.echotalk.data.challenges.CommunityChallenge
import co.znxdnd.echotalk.data.communities.CommunityComment
import co.znxdnd.echotalk.data.communities.CommunityEvent
import co.znxdnd.echotalk.data.communities.CommunityMember
import co.znxdnd.echotalk.data.communities.CommunityPoll
import co.znxdnd.echotalk.data.communities.CommunityPost
import co.znxdnd.echotalk.data.communities.CommunityRepository
import co.znxdnd.echotalk.data.communities.CommunitySummary
import co.znxdnd.echotalk.data.drafts.DraftContent
import co.znxdnd.echotalk.data.drafts.DraftRules
import co.znxdnd.echotalk.data.drafts.DraftsRepository
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.SafetyReportDialog
import co.znxdnd.echotalk.ui.components.challenges.ChallengesSection
import co.znxdnd.echotalk.ui.components.collections.AddToCollectionSheet
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import co.znxdnd.echotalk.ui.screens.vault.VaultReasonCodes
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.TimeZone

private data class CommunityReportTarget(
    val subjectUserId: String,
    val itemRef: String,
    val previewText: String,
    val title: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityDetailScreen(
    community: CommunitySummary,
    currentUserId: String,
    repository: CommunityRepository,
    onBack: () -> Unit,
    onMembershipChanged: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSafetyCenter: (() -> Unit)? = null,
    onLeftCommunity: ((CommunitySummary) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var refreshKey by remember { mutableIntStateOf(0) }

    var posts by remember { mutableStateOf<List<CommunityPost>>(emptyList()) }
    var events by remember { mutableStateOf<List<CommunityEvent>>(emptyList()) }
    var members by remember { mutableStateOf<List<CommunityMember>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var showCreatePostDialog by remember { mutableStateOf(false) }
    var activeChallengeForPost by remember { mutableStateOf<CommunityChallenge?>(null) }
    var showCreateEventDialog by remember { mutableStateOf(false) }
    var activeCommentsPost by remember { mutableStateOf<CommunityPost?>(null) }
    var reportTarget by remember { mutableStateOf<CommunityReportTarget?>(null) }
    var blockTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showLeaveConfirmDialog by remember { mutableStateOf(false) }
    var pendingOwnershipTransferTarget by remember { mutableStateOf<CommunityMember?>(null) }
    var showSaveCommunitySheet by remember { mutableStateOf(false) }
    var saveEventTarget by remember { mutableStateOf<CommunityEvent?>(null) }
    val appRepo = remember { EchoTalkRepository.getInstance() }
    val appSettings by appRepo.settings.collectAsState()

    BackHandler(
        enabled = !showCreatePostDialog &&
            !showCreateEventDialog &&
            activeCommentsPost == null &&
            reportTarget == null &&
            blockTarget == null &&
            !showLeaveConfirmDialog &&
            pendingOwnershipTransferTarget == null &&
            !showSaveCommunitySheet &&
            saveEventTarget == null
    ) {
        onBack()
    }

    LaunchedEffect(community.id, selectedTab, refreshKey) {
        isLoading = true
        errorText = null
        when (selectedTab) {
            0 -> repository.loadFeed(community.id)
                .onSuccess { posts = it; isLoading = false }
                .onFailure { errorText = it.message ?: "Could not load feed."; isLoading = false }
            1 -> repository.loadEvents(community.id)
                .onSuccess { events = it; isLoading = false }
                .onFailure { errorText = it.message ?: "Could not load events."; isLoading = false }
            else -> repository.loadMembers(community.id)
                .onSuccess { members = it; isLoading = false }
                .onFailure { errorText = it.message ?: "Could not load members."; isLoading = false }
        }
    }

    val isOwner = community.ownerId == currentUserId || community.myRole == "owner"
    val canModerate = isOwner || community.myRole == "moderator"

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .echoScreenBackground(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = community.name,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${CommunityMath.categoryLabel(community.category)} • ${community.memberCount} members",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("community_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showSaveCommunitySheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("community_bookmark_button")
                    ) {
                        Icon(Icons.Filled.BookmarkBorder, contentDescription = "Save community")
                    }
                    TextButton(
                        onClick = { showLeaveConfirmDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("community_leave_button")
                    ) {
                        Text("Leave", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Feed") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Events") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Members") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }

            if (selectedTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { showCreatePostDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("community_new_post_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Post")
                    }
                }
            } else if (selectedTab == 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { showCreateEventDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("community_new_event_button")
                    ) {
                        Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Event")
                    }
                }
            }

            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                errorText != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(
                                onClick = { refreshKey++ },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
                selectedTab == 0 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "challenges_section") {
                            ChallengesSection(
                                communityId = community.id,
                                isMember = true,
                                myRole = community.myRole,
                                onEnterWithPost = { challenge ->
                                    activeChallengeForPost = challenge
                                    showCreatePostDialog = true
                                }
                            )
                        }
                        if (posts.isEmpty()) {
                            item(key = "empty_posts_hint") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No posts yet. Start the conversation with a post, photo, or poll.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(posts, key = { it.id }) { post ->
                                CommunityPostCard(
                                    post = post,
                                    canReport = post.authorId != currentUserId,
                                    onVotePoll = { pollId, optionId ->
                                        scope.launch {
                                            repository.votePoll(pollId, optionId)
                                                .onSuccess { refreshKey++ }
                                                .onFailure { err ->
                                                    snackbarHostState.showSnackbar(err.message ?: "Could not vote.")
                                                }
                                        }
                                    },
                                    onOpenComments = { activeCommentsPost = post },
                                    onReport = {
                                        reportTarget = CommunityReportTarget(
                                            subjectUserId = post.authorId,
                                            itemRef = "community_post:${post.id}",
                                            previewText = post.body.ifBlank { post.poll?.question ?: "Community post" },
                                            title = "Report post"
                                        )
                                    },
                                    isAuthorBlocked = appSettings.blockedUsers.contains(post.authorId),
                                    onBlockAuthor = {
                                        blockTarget = post.authorId to post.authorName
                                    }
                                )
                            }
                        }
                    }
                }
                selectedTab == 1 -> {
                    if (events.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No upcoming events yet.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(events, key = { it.id }) { event ->
                                CommunityEventCard(
                                    event = event,
                                    onRsvp = { status ->
                                        scope.launch {
                                            repository.setRsvp(event.id, status)
                                                .onSuccess { refreshKey++ }
                                                .onFailure { err ->
                                                    snackbarHostState.showSnackbar(err.message ?: "Could not update RSVP.")
                                                }
                                        }
                                    },
                                    onSaveEvent = { saveEventTarget = event }
                                )
                            }
                        }
                    }
                }
                else -> {
                    val pendingMembers = members.filter { it.status == "pending" }
                    val activeMembers = members.filter { it.status == "active" }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (canModerate && pendingMembers.isNotEmpty()) {
                            item(key = "pending_header") {
                                Text(
                                    text = "Pending requests (${pendingMembers.size})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            items(pendingMembers, key = { "pending_${it.userId}" }) { member ->
                                PendingMemberRow(
                                    member = member,
                                    onApprove = { approve ->
                                        scope.launch {
                                            repository.approveMember(community.id, member.userId, approve)
                                                .onSuccess {
                                                    refreshKey++
                                                    onMembershipChanged()
                                                }
                                                .onFailure { err ->
                                                    snackbarHostState.showSnackbar(err.message ?: "Could not update request.")
                                                }
                                        }
                                    }
                                )
                            }
                        }

                        item(key = "active_header") {
                            Text(
                                text = "Members (${activeMembers.size})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(activeMembers, key = { "active_${it.userId}" }) { member ->
                            ActiveMemberRow(
                                member = member,
                                showTransferOwnership = isOwner && member.userId != currentUserId,
                                onTransferClick = { pendingOwnershipTransferTarget = member }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePostDialog) {
        val targetChallenge = activeChallengeForPost
        CreateCommunityPostDialog(
            activeChallenge = targetChallenge,
            onDismiss = {
                showCreatePostDialog = false
                activeChallengeForPost = null
            },
            onSubmit = { body, imageUri, pollQuestion, pollOptions, onDone ->
                scope.launch {
                    val uploadedPath = if (imageUri != null) {
                        repository.uploadCommunityMedia(context, community.id, imageUri)
                            .getOrElse { err ->
                                onDone(err.message ?: "Could not upload selected photo.")
                                return@launch
                            }
                    } else null

                    repository.createPost(
                        communityId = community.id,
                        body = body,
                        mediaPath = uploadedPath,
                        pollQuestion = pollQuestion,
                        pollOptions = pollOptions
                    ).onSuccess { postId ->
                        if (targetChallenge != null && postId.isNotBlank()) {
                            ChallengesRepository.getInstance()
                                .challengeEnter(targetChallenge.id, postId)
                            DraftsRepository.getInstance().delete(DraftRules.challengeKey(targetChallenge.id))
                        }
                        onDone(null)
                        showCreatePostDialog = false
                        activeChallengeForPost = null
                        refreshKey++
                        if (targetChallenge != null) {
                            snackbarHostState.showSnackbar("Entered ${targetChallenge.title}")
                        }
                    }.onFailure { err ->
                        onDone(err.message ?: "Could not publish post.")
                    }
                }
            }
        )
    }

    if (showCreateEventDialog) {
        CreateCommunityEventDialog(
            onDismiss = { showCreateEventDialog = false },
            onSubmit = { title, description, startsAtIso, timezoneId, locationText, onDone ->
                scope.launch {
                    repository.createEvent(
                        communityId = community.id,
                        title = title,
                        description = description,
                        startsAtIso = startsAtIso,
                        eventTimezone = timezoneId,
                        locationText = locationText
                    ).onSuccess {
                        onDone(null)
                        showCreateEventDialog = false
                        refreshKey++
                    }.onFailure { err ->
                        onDone(err.message ?: "Could not create event.")
                    }
                }
            }
        )
    }

    activeCommentsPost?.let { post ->
        CommunityCommentsDialog(
            post = post,
            currentUserId = currentUserId,
            repository = repository,
            onDismiss = {
                activeCommentsPost = null
                refreshKey++
            },
            onReportComment = { comment ->
                reportTarget = CommunityReportTarget(
                    subjectUserId = comment.authorId,
                    itemRef = "community_comment:${comment.id}",
                    previewText = comment.body,
                    title = "Report comment"
                )
            },
            blockedUsers = appSettings.blockedUsers,
            onBlockCommentAuthor = { comment ->
                blockTarget = comment.authorId to comment.authorName
            }
        )
    }

    reportTarget?.let { target ->
        var isSubmittingReport by remember { mutableStateOf(false) }
        var reportError by remember { mutableStateOf<String?>(null) }

        SafetyReportDialog(
            title = target.title,
            subtitle = "Select a safety reason to send this to our review team:",
            isSubmitting = isSubmittingReport,
            errorMessage = reportError,
            submitButtonTestTag = "community_report_submit_button",
            onDismiss = { reportTarget = null },
            onSubmit = { reasonCode, note ->
                isSubmittingReport = true
                reportError = null
                scope.launch {
                    val combinedText = if (note.isNotBlank()) "$note\n---\n${target.previewText}" else target.previewText
                    repository.reportCommunityContent(
                        subjectUserId = target.subjectUserId,
                        reasonCode = reasonCode,
                        itemRef = target.itemRef,
                        itemText = combinedText.take(1000)
                    ).onSuccess {
                        isSubmittingReport = false
                        reportTarget = null
                        val res = snackbarHostState.showSnackbar(
                            message = VaultReasonCodes.REPORT_CONFIRMATION_MESSAGE,
                            actionLabel = if (onOpenSafetyCenter != null) "See your reports" else null
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            onOpenSafetyCenter?.invoke()
                        }
                    }.onFailure { err ->
                        isSubmittingReport = false
                        reportError = err.message ?: "Could not submit report."
                    }
                }
            }
        )
    }

    blockTarget?.let { (targetUserId, targetName) ->
        val alreadyBlocked = appSettings.blockedUsers.contains(targetUserId)
        val displayName = targetName.ifBlank { "user" }
        AlertDialog(
            onDismissRequest = { blockTarget = null },
            title = { Text(if (alreadyBlocked) "Unblock $displayName?" else "Block $displayName?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (alreadyBlocked) "They will be able to message and call you again."
                    else "They won't be able to send you messages or calls."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        blockTarget = null
                        if (alreadyBlocked) {
                            appRepo.unblockUser(targetUserId)
                            scope.launch {
                                showUndoWithCommit(
                                    hostState = snackbarHostState,
                                    message = "$displayName unblocked.",
                                    onRestore = { appRepo.blockUser(targetUserId) },
                                    onCommit = {}
                                )
                            }
                        } else {
                            appRepo.blockUser(targetUserId)
                            scope.launch {
                                showUndoWithCommit(
                                    hostState = snackbarHostState,
                                    message = "$displayName blocked.",
                                    onRestore = { appRepo.unblockUser(targetUserId) },
                                    onCommit = {}
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (alreadyBlocked) "Unblock" else "Block")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { blockTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showLeaveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirmDialog = false },
            title = { Text("Leave ${community.name}?", fontWeight = FontWeight.Bold) },
            text = { Text("You can request to join again later.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveConfirmDialog = false
                        scope.launch {
                            repository.leaveCommunity(community.id)
                                .onSuccess {
                                    onMembershipChanged()
                                    if (onLeftCommunity != null) {
                                        onLeftCommunity(community)
                                    } else {
                                        co.znxdnd.echotalk.ui.components.showUndo(
                                            hostState = snackbarHostState,
                                            message = "Left ${community.name}.",
                                            onUndo = {
                                                scope.launch {
                                                    repository.requestJoin(community.id)
                                                    onMembershipChanged()
                                                }
                                            }
                                        )
                                        onBack()
                                    }
                                }
                                .onFailure { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Could not leave community.")
                                }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Leave")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showLeaveConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingOwnershipTransferTarget?.let { targetMember ->
        AlertDialog(
            onDismissRequest = { pendingOwnershipTransferTarget = null },
            title = { Text("Transfer Ownership?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Make ${targetMember.displayName} the owner of ${community.name}? You will become a regular member.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingOwnershipTransferTarget = null
                        scope.launch {
                            repository.transferOwnership(community.id, targetMember.userId)
                                .onSuccess {
                                    refreshKey++
                                    onMembershipChanged()
                                    snackbarHostState.showSnackbar("Ownership transferred to ${targetMember.displayName}.")
                                }
                                .onFailure { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Could not transfer ownership.")
                                }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Transfer")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { pendingOwnershipTransferTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSaveCommunitySheet) {
        AddToCollectionSheet(
            kind = "community",
            refId = community.id,
            itemTitle = community.name,
            onDismiss = { showSaveCommunitySheet = false }
        )
    }

    saveEventTarget?.let { targetEvent ->
        AddToCollectionSheet(
            kind = "event",
            refId = targetEvent.id,
            itemTitle = targetEvent.title,
            onDismiss = { saveEventTarget = null }
        )
    }
}

@Composable
private fun CommunityPostCard(
    post: CommunityPost,
    canReport: Boolean,
    onVotePoll: (pollId: String, optionId: String) -> Unit,
    onOpenComments: () -> Unit,
    onReport: () -> Unit,
    isAuthorBlocked: Boolean = false,
    onBlockAuthor: () -> Unit = {}
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.authorName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    if (post.authorHandle.isNotBlank()) {
                        Text(
                            text = post.authorHandle,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (canReport) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onReport,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("community_post_report_${post.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = "Report post",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Report", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = onBlockAuthor,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("community_post_block_${post.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = if (isAuthorBlocked) "Unblock user" else "Block user",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (isAuthorBlocked) "Unblock" else "Block",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            if (post.body.isNotBlank()) {
                Text(
                    text = post.body,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (!post.mediaPath.isNullOrBlank()) {
                if (!post.signedMediaUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = post.signedMediaUrl,
                        contentDescription = "Post photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(96.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.BrokenImage,
                                contentDescription = "Photo unavailable",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Photo unavailable",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            post.poll?.let { poll ->
                CommunityPollBlock(
                    poll = poll,
                    onVoteOption = { optionId -> onVotePoll(poll.id, optionId) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                TextButton(
                    onClick = onOpenComments,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("community_post_comments_${post.id}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Comment, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${post.commentCount} ${if (post.commentCount == 1) "comment" else "comments"}")
                }
            }
        }
    }
}

@Composable
private fun CommunityPollBlock(
    poll: CommunityPoll,
    onVoteOption: (optionId: String) -> Unit
) {
    val totalVotes = remember(poll.options) { poll.options.sumOf { it.voteCount } }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Poll,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = poll.question,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
            poll.options.forEach { option ->
                val selected = poll.mySelectedOptionId == option.id
                val percent = CommunityMath.pollOptionPercent(option.voteCount, totalVotes)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onVoteOption(option.id) }
                        .testTag("poll_option_${option.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = option.label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$percent% (${option.voteCount})",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { percent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
            Text(
                text = "$totalVotes total ${if (totalVotes == 1) "vote" else "votes"}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommunityEventCard(
    event: CommunityEvent,
    onRsvp: (String) -> Unit,
    onSaveEvent: () -> Unit = {}
) {
    val formatted = remember(event.startsAt, event.eventTimezone) {
        CommunityMath.formatEventTimes(event.startsAt, event.eventTimezone)
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = event.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onSaveEvent,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.BookmarkBorder, contentDescription = "Save event")
                }
            }
            if (event.description.isNotBlank()) {
                Text(
                    text = event.description,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (formatted != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(text = "Event time: ${formatted.eventZoneLabel}", fontSize = 12.sp)
                        if (!formatted.isSameZone) {
                            Text(
                                text = "Your time: ${formatted.deviceZoneLabel}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
            if (event.locationText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(text = event.locationText, fontSize = 12.sp)
                }
            }
            Text(
                text = "${event.goingCount} going • ${event.interestedCount} interested",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val statuses = listOf(
                    "going" to "Going",
                    "interested" to "Interested",
                    "not_going" to "Can't go"
                )
                statuses.forEach { (code, label) ->
                    FilterChip(
                        selected = event.myRsvp == code,
                        onClick = { onRsvp(code) },
                        label = { Text(label) },
                        leadingIcon = if (event.myRsvp == code) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingMemberRow(
    member: CommunityMember,
    onApprove: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(member.displayName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                if (member.handle.isNotBlank()) {
                    Text(member.handle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            OutlinedButton(
                onClick = { onApprove(false) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Decline")
            }
            Button(
                onClick = { onApprove(true) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Approve")
            }
        }
    }
}

@Composable
private fun ActiveMemberRow(
    member: CommunityMember,
    showTransferOwnership: Boolean,
    onTransferClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(member.displayName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    text = buildString {
                        if (member.handle.isNotBlank()) {
                            append(member.handle)
                            append(" • ")
                        }
                        append(member.role.replaceFirstChar { it.uppercase() })
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (showTransferOwnership) {
                OutlinedButton(
                    onClick = onTransferClick,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Transfer ownership", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun CreateCommunityPostDialog(
    activeChallenge: CommunityChallenge? = null,
    onDismiss: () -> Unit,
    onSubmit: (
        body: String,
        imageUri: Uri?,
        pollQuestion: String?,
        pollOptions: List<String>?,
        onDone: (String?) -> Unit
    ) -> Unit
) {
    val draftsRepo = remember { DraftsRepository.getInstance() }
    val challengeDraftKey = remember(activeChallenge?.id) {
        activeChallenge?.let { DraftRules.challengeKey(it.id) }
    }
    val scope = rememberCoroutineScope()
    var body by remember { mutableStateOf("") }
    var pendingRestoreDraft by remember(challengeDraftKey) { mutableStateOf<DraftContent?>(null) }
    var draftPromptDismissed by remember(challengeDraftKey) { mutableStateOf(false) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var includePoll by remember { mutableStateOf(false) }
    var pollQuestion by remember { mutableStateOf("") }
    val pollOptions = remember { mutableStateListOf("", "") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(challengeDraftKey) {
        if (challengeDraftKey != null) {
            val saved = draftsRepo.get(challengeDraftKey).getOrNull()
            if (saved != null && saved.body.isNotBlank()) {
                pendingRestoreDraft = saved
            }
        }
    }

    LaunchedEffect(body, challengeDraftKey) {
        if (challengeDraftKey == null) return@LaunchedEffect
        if (pendingRestoreDraft != null && !draftPromptDismissed && body.isBlank()) return@LaunchedEffect
        delay(DraftRules.AUTOSAVE_DELAY_MS)
        draftsRepo.save(challengeDraftKey, activeChallenge?.title, body)
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedImageUri = uri
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                if (activeChallenge != null) "Enter Challenge" else "New Post",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeChallenge != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ) {
                        Text(
                            text = "Challenge: ${activeChallenge.title}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    pendingRestoreDraft?.takeIf { !draftPromptDismissed }?.let { draft ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Saved draft found", fontSize = 12.sp, modifier = Modifier.weight(1f))
                                TextButton(
                                    onClick = {
                                        body = draft.body.take(4000)
                                        draftPromptDismissed = true
                                        pendingRestoreDraft = null
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Restore") }
                                TextButton(
                                    onClick = {
                                        draftPromptDismissed = true
                                        pendingRestoreDraft = null
                                        challengeDraftKey?.let { key -> scope.launch { draftsRepo.delete(key) } }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Dismiss") }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = body,
                    onValueChange = { if (it.length <= 4000) body = it },
                    label = { Text("Share something with the community") },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("community_post_body_input")
                )

                OutlinedButton(
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (selectedImageUri != null) "Photo selected (tap to change)" else "Add Photo")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include a poll", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Switch(
                        checked = includePoll,
                        onCheckedChange = { if (!isSubmitting) includePoll = it }
                    )
                }

                if (includePoll) {
                    OutlinedTextField(
                        value = pollQuestion,
                        onValueChange = { if (it.length <= 240) pollQuestion = it },
                        label = { Text("Poll question") },
                        singleLine = true,
                        enabled = !isSubmitting,
                        modifier = Modifier.fillMaxWidth()
                    )
                    pollOptions.forEachIndexed { index, opt ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = opt,
                                onValueChange = {
                                    if (it.length <= 100) pollOptions[index] = it
                                },
                                label = { Text("Option ${index + 1}") },
                                singleLine = true,
                                enabled = !isSubmitting,
                                modifier = Modifier.weight(1f)
                            )
                            if (pollOptions.size > CommunityMath.MIN_POLL_OPTIONS) {
                                TextButton(
                                    onClick = { pollOptions.removeAt(index) },
                                    enabled = !isSubmitting,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                    if (pollOptions.size < CommunityMath.MAX_POLL_OPTIONS) {
                        TextButton(
                            onClick = { pollOptions.add("") },
                            enabled = !isSubmitting,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("+ Add Option")
                        }
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanBody = body.trim()
                    if (includePoll && !CommunityMath.isValidPollDraft(pollQuestion, pollOptions)) {
                        errorText = "Enter a poll question and 2 to 6 unique options."
                        return@Button
                    }
                    if (cleanBody.isEmpty() && selectedImageUri == null && !includePoll) {
                        errorText = "Add text, a photo, or a poll."
                        return@Button
                    }
                    isSubmitting = true
                    errorText = null
                    onSubmit(
                        cleanBody,
                        selectedImageUri,
                        if (includePoll) pollQuestion.trim() else null,
                        if (includePoll) pollOptions.toList() else null
                    ) { err ->
                        isSubmitting = false
                        errorText = err
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("community_post_publish_button")
            ) {
                Text(if (isSubmitting) "Publishing..." else "Publish")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCommunityEventDialog(
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        description: String,
        startsAtIso: String,
        timezoneId: String,
        locationText: String,
        onDone: (String?) -> Unit
    ) -> Unit
) {
    val defaultZone = remember { TimeZone.getDefault().id.ifBlank { "UTC" } }
    val zoneOptions = remember(defaultZone) {
        listOf(defaultZone, "UTC", "America/New_York", "Europe/London", "Asia/Tokyo").distinct()
    }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var locationText by remember { mutableStateOf("") }
    var hoursFromNow by remember { mutableIntStateOf(24) }
    var selectedTimezone by remember { mutableStateOf(defaultZone) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val previewIso = remember(hoursFromNow) {
        Instant.now().plus(hoursFromNow.toLong(), ChronoUnit.HOURS).toString()
    }
    val previewFormatted = remember(previewIso, selectedTimezone) {
        CommunityMath.formatEventTimes(previewIso, selectedTimezone)
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("New Community Event", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 140) title = it },
                    label = { Text("Event title") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 1000) description = it },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = locationText,
                    onValueChange = { if (it.length <= 200) locationText = it },
                    label = { Text("Location or meetup link (text only)") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("When", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(2 to "In 2 hours", 24 to "Tomorrow", 72 to "In 3 days", 168 to "Next week").forEach { (hrs, lbl) ->
                        FilterChip(
                            selected = hoursFromNow == hrs,
                            onClick = { if (!isSubmitting) hoursFromNow = hrs },
                            label = { Text(lbl, fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Text("Event Timezone", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    zoneOptions.forEach { zone ->
                        FilterChip(
                            selected = selectedTimezone == zone,
                            onClick = { if (!isSubmitting) selectedTimezone = zone },
                            label = { Text(zone, fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                if (previewFormatted != null) {
                    Text(
                        text = "Starts: ${previewFormatted.eventZoneLabel}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (!errorText.isNullOrBlank()) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        errorText = "Event title is required."
                        return@Button
                    }
                    val validTz = runCatching { ZoneId.of(selectedTimezone).id }.getOrDefault("UTC")
                    isSubmitting = true
                    errorText = null
                    onSubmit(
                        cleanTitle,
                        description.trim(),
                        Instant.now().plus(hoursFromNow.toLong(), ChronoUnit.HOURS).toString(),
                        validTz,
                        locationText.trim()
                    ) { err ->
                        isSubmitting = false
                        errorText = err
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isSubmitting) "Creating..." else "Create Event")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CommunityCommentsDialog(
    post: CommunityPost,
    currentUserId: String,
    repository: CommunityRepository,
    onDismiss: () -> Unit,
    onReportComment: (CommunityComment) -> Unit,
    blockedUsers: Set<String> = emptySet(),
    onBlockCommentAuthor: (CommunityComment) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var comments by remember { mutableStateOf<List<CommunityComment>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var draftComment by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(post.id, refreshTrigger) {
        isLoading = true
        repository.loadComments(post.id)
            .onSuccess { comments = it; isLoading = false }
            .onFailure { errorText = it.message ?: "Could not load comments."; isLoading = false }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Comments", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isLoading) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (comments.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("No comments yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(comments, key = { it.id }) { comment ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(comment.authorName, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        Text(comment.body, fontSize = 13.sp)
                                    }
                                    if (comment.authorId != currentUserId) {
                                        val isCommentAuthorBlocked = blockedUsers.contains(comment.authorId)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onReportComment(comment) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Flag,
                                                    contentDescription = "Report comment",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onBlockCommentAuthor(comment) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("community_comment_block_${comment.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Block,
                                                    contentDescription = if (isCommentAuthorBlocked) "Unblock user" else "Block user",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = draftComment,
                        onValueChange = { if (it.length <= 2000) draftComment = it },
                        placeholder = { Text("Write a comment") },
                        singleLine = true,
                        enabled = !isSending,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = draftComment.trim()
                            if (clean.isEmpty()) return@Button
                            isSending = true
                            errorText = null
                            scope.launch {
                                repository.addComment(post.id, clean)
                                    .onSuccess {
                                        draftComment = ""
                                        isSending = false
                                        refreshTrigger++
                                    }
                                    .onFailure { err ->
                                        isSending = false
                                        errorText = err.message ?: "Could not add comment."
                                    }
                            }
                        },
                        enabled = !isSending && draftComment.trim().isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Post")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close")
            }
        }
    )
}
