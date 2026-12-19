package co.znxdnd.echotalk.ui.screens.forums

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.drafts.DraftContent
import co.znxdnd.echotalk.data.drafts.DraftRules
import co.znxdnd.echotalk.data.drafts.DraftsRepository
import co.znxdnd.echotalk.data.forums.ForumReply
import co.znxdnd.echotalk.data.forums.ForumRepository
import co.znxdnd.echotalk.data.forums.ForumRules
import co.znxdnd.echotalk.data.forums.ForumTopic
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.collections.AddToCollectionSheet
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class ForumReportTarget(
    val subjectUserId: String,
    val targetKind: String,
    val targetId: String,
    val previewText: String,
    val title: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumTopicScreen(
    topic: ForumTopic,
    currentUserId: String,
    repository: ForumRepository,
    onBack: () -> Unit,
    onTopicUpdated: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSafetyCenter: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val draftsRepo = remember { DraftsRepository.getInstance() }
    val replyDraftKey = remember(topic.id) { DraftRules.forumReplyKey(topic.id) }

    var replies by remember { mutableStateOf<List<ForumReply>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var replyDraft by remember { mutableStateOf("") }
    var pendingRestoreDraft by remember(topic.id) { mutableStateOf<DraftContent?>(null) }
    var draftPromptDismissed by remember(topic.id) { mutableStateOf(false) }
    var isSendingReply by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<ForumReportTarget?>(null) }
    var blockTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showSaveToCollection by remember { mutableStateOf(false) }
    val appRepo = remember { EchoTalkRepository.getInstance() }
    val appSettings by appRepo.settings.collectAsState()

    BackHandler {
        if (reportTarget == null && blockTarget == null && !showSaveToCollection && !isSendingReply) {
            onBack()
        }
    }

    LaunchedEffect(replyDraftKey) {
        val saved = draftsRepo.get(replyDraftKey).getOrNull()
        if (saved != null && saved.body.isNotBlank() && replyDraft.isBlank()) {
            pendingRestoreDraft = saved
        }
    }

    LaunchedEffect(replyDraft, replyDraftKey) {
        if (pendingRestoreDraft != null && !draftPromptDismissed && replyDraft.isBlank()) return@LaunchedEffect
        delay(DraftRules.AUTOSAVE_DELAY_MS)
        if (replyDraft.isBlank()) {
            draftsRepo.delete(replyDraftKey)
        } else {
            draftsRepo.save(replyDraftKey, topic.title, replyDraft)
        }
    }

    LaunchedEffect(topic.id, refreshKey) {
        isLoading = true
        errorMessage = null
        repository.loadReplies(topic.id)
            .onSuccess { replies = it; isLoading = false }
            .onFailure { err -> errorMessage = err.message ?: "Could not load replies."; isLoading = false }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .echoScreenBackground(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = ForumRules.categoryLabel(topic.category),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("forum_topic_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showSaveToCollection = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("forum_topic_bookmark_button")
                    ) {
                        Icon(Icons.Filled.BookmarkBorder, contentDescription = "Save topic")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "topic_header") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = topic.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = if (topic.authorHandle.isNotBlank()) {
                                    "${topic.authorName} (${topic.authorHandle})"
                                } else {
                                    topic.authorName
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = topic.body,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            repository.toggleTopicVote(topic.id)
                                                .onSuccess { onTopicUpdated() }
                                                .onFailure { err ->
                                                    snackbarHostState.showSnackbar(err.message ?: "Could not vote.")
                                                }
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.ThumbUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("${topic.upvoteCount}")
                                }

                                if (topic.authorId != currentUserId) {
                                    val isTopicAuthorBlocked = appSettings.blockedUsers.contains(topic.authorId)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(
                                            onClick = {
                                                reportTarget = ForumReportTarget(
                                                    subjectUserId = topic.authorId,
                                                    targetKind = "topic",
                                                    targetId = topic.id,
                                                    previewText = "${topic.title}\n${topic.body}",
                                                    title = "Report topic"
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("forum_topic_report_button")
                                        ) {
                                            Icon(
                                                Icons.Default.Flag,
                                                contentDescription = "Report topic",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Report", color = MaterialTheme.colorScheme.error)
                                        }
                                        TextButton(
                                            onClick = { blockTarget = topic.authorId to topic.authorName },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("forum_topic_block_button")
                                        ) {
                                            Icon(
                                                Icons.Default.Block,
                                                contentDescription = if (isTopicAuthorBlocked) "Unblock user" else "Block user",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (isTopicAuthorBlocked) "Unblock" else "Block")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "replies_title") {
                    Text(
                        text = "Replies (${replies.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                when {
                    isLoading -> {
                        item(key = "replies_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    errorMessage != null -> {
                        item(key = "replies_error") {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                                Button(
                                    onClick = { refreshKey++ },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    replies.isEmpty() -> {
                        item(key = "replies_empty") {
                            Text(
                                text = "No replies yet. Share the first response below.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        items(replies, key = { it.id }) { reply ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (reply.authorHandle.isNotBlank()) {
                                                "${reply.authorName} (${reply.authorHandle})"
                                            } else {
                                                reply.authorName
                                            },
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = reply.body,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        co.znxdnd.echotalk.ui.components.experience.ThankButton(
                                            kind = "forum_reply",
                                            refId = reply.id,
                                            isAuthor = reply.authorId == currentUserId
                                        )
                                        if (reply.authorId != currentUserId) {
                                            val isReplyAuthorBlocked = appSettings.blockedUsers.contains(reply.authorId)
                                            IconButton(
                                                onClick = {
                                                    reportTarget = ForumReportTarget(
                                                        subjectUserId = reply.authorId,
                                                        targetKind = "reply",
                                                        targetId = reply.id,
                                                        previewText = reply.body,
                                                        title = "Report reply"
                                                    )
                                                },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("forum_reply_report_${reply.id}")
                                            ) {
                                                Icon(
                                                    Icons.Default.Flag,
                                                    contentDescription = "Report reply",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { blockTarget = reply.authorId to reply.authorName },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("forum_reply_block_${reply.id}")
                                            ) {
                                                Icon(
                                                    Icons.Default.Block,
                                                    contentDescription = if (isReplyAuthorBlocked) "Unblock user" else "Block user",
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
            }

            if (pendingRestoreDraft != null && !draftPromptDismissed && !topic.isLocked) {
                pendingRestoreDraft?.let { draft ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Saved reply draft available",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    replyDraft = draft.body
                                    draftPromptDismissed = true
                                    pendingRestoreDraft = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Restore draft")
                            }
                            TextButton(
                                onClick = {
                                    draftPromptDismissed = true
                                    pendingRestoreDraft = null
                                    scope.launch { draftsRepo.delete(replyDraftKey) }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }

            Surface(
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (topic.isLocked) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("This topic is locked.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = replyDraft,
                            onValueChange = { if (it.length <= ForumRules.MAX_REPLY_LENGTH) replyDraft = it },
                            placeholder = { Text("Write a reply...") },
                            singleLine = false,
                            maxLines = 3,
                            enabled = !isSendingReply,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("forum_reply_input")
                        )
                        Button(
                            onClick = {
                                val clean = replyDraft.trim()
                                if (!ForumRules.isValidReply(clean)) return@Button
                                isSendingReply = true
                                scope.launch {
                                    repository.addReply(topic.id, clean)
                                        .onSuccess {
                                            replyDraft = ""
                                            pendingRestoreDraft = null
                                            draftsRepo.delete(replyDraftKey)
                                            isSendingReply = false
                                            refreshKey++
                                            onTopicUpdated()
                                        }
                                        .onFailure { err ->
                                            isSendingReply = false
                                            snackbarHostState.showSnackbar(err.message ?: "Could not post reply.")
                                        }
                                }
                            },
                            enabled = !isSendingReply && ForumRules.isValidReply(replyDraft),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("forum_reply_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post reply", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    reportTarget?.let { target ->
        var isSubmittingReport by remember { mutableStateOf(false) }
        var reportError by remember { mutableStateOf<String?>(null) }

        ForumReportSheet(
            title = target.title,
            subtitle = "Choose why you are reporting this content:",
            isSubmitting = isSubmittingReport,
            errorMessage = reportError,
            onDismiss = { reportTarget = null },
            onSubmit = { reasonCode, note ->
                isSubmittingReport = true
                reportError = null
                scope.launch {
                    repository.reportForumContent(
                        subjectUserId = target.subjectUserId,
                        reasonCode = reasonCode,
                        targetKind = target.targetKind,
                        targetId = target.targetId,
                        previewText = target.previewText,
                        note = note
                    ).onSuccess {
                        isSubmittingReport = false
                        reportTarget = null
                        val res = snackbarHostState.showSnackbar(
                            message = ForumRules.REPORT_CONFIRMATION_MESSAGE,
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
                                snackbarHostState.showSnackbar("$displayName blocked.")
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

    if (showSaveToCollection) {
        AddToCollectionSheet(
            kind = "forum_topic",
            refId = topic.id,
            itemTitle = topic.title,
            onDismiss = { showSaveToCollection = false }
        )
    }
}
