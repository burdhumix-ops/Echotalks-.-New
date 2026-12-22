package co.znxdnd.echotalk.ui.screens.letters

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MailOutline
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
import co.znxdnd.echotalk.data.letters.LetterRules
import co.znxdnd.echotalk.data.letters.LettersRepository
import co.znxdnd.echotalk.data.letters.SlowLetter
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.ui.components.collections.AddToCollectionSheet
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LetterThreadScreen(
    partnerId: String,
    partnerName: String,
    currentUserId: String,
    repository: LettersRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSafetyCenter: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var letters by remember { mutableStateOf<List<SlowLetter>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingOlder by remember { mutableStateOf(false) }
    var hasMoreOlder by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    var subjectDraft by remember { mutableStateOf("") }
    var bodyDraft by remember { mutableStateOf("") }
    var stationeryDraft by remember { mutableStateOf(LetterRules.STATIONERY_OPTIONS.first().first) }
    var draftLoaded by remember { mutableStateOf(false) }
    var draftStatusLabel by remember { mutableStateOf("") }
    var showPromptsStrip by remember { mutableStateOf(false) }
    var showSendConfirmDialog by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var reportTargetLetter by remember { mutableStateOf<SlowLetter?>(null) }
    var collectionTargetLetter by remember { mutableStateOf<SlowLetter?>(null) }
    var showBlockDialog by remember { mutableStateOf(false) }
    val appRepo = remember { EchoTalkRepository.getInstance() }
    val appSettings by appRepo.settings.collectAsState()
    val isPartnerBlocked = appSettings.blockedUsers.contains(partnerId)

    BackHandler {
        if (!isSending && !showSendConfirmDialog && reportTargetLetter == null && collectionTargetLetter == null && !showBlockDialog) {
            onBack()
        }
    }

    LaunchedEffect(partnerId) {
        repository.loadDraft(partnerId).onSuccess { existing ->
            if (existing != null) {
                subjectDraft = existing.subject
                bodyDraft = existing.body
                stationeryDraft = existing.stationery.ifBlank { "classic" }
            }
            draftLoaded = true
        }
    }

    LaunchedEffect(partnerId, refreshKey) {
        isLoading = true
        errorMessage = null
        repository.loadThreadLetters(partnerId = partnerId, beforeCreatedAt = null, limit = LetterRules.PAGE_SIZE)
            .onSuccess { loaded ->
                letters = loaded
                hasMoreOlder = loaded.size >= LetterRules.PAGE_SIZE
                isLoading = false
            }
            .onFailure { err ->
                errorMessage = err.message ?: "Could not load letters."
                isLoading = false
            }
    }

    // Debounced 2000ms autosave draft
    LaunchedEffect(partnerId, subjectDraft, bodyDraft, stationeryDraft, draftLoaded) {
        if (!draftLoaded) return@LaunchedEffect
        if (subjectDraft.isBlank() && bodyDraft.isBlank()) return@LaunchedEffect
        draftStatusLabel = "Saving draft..."
        delay(LetterRules.DRAFT_DELAY_MS)
        repository.saveDraft(partnerId, subjectDraft, bodyDraft, stationeryDraft)
            .onSuccess { draftStatusLabel = "Draft saved" }
            .onFailure { draftStatusLabel = "" }
    }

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
                            text = "Letters with $partnerName",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (draftStatusLabel.isNotBlank()) {
                            Text(
                                text = draftStatusLabel,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("letter_thread_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (partnerId != currentUserId) {
                        IconButton(
                            onClick = { showBlockDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("letter_block_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = if (isPartnerBlocked) "Unblock user" else "Block user",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                if (hasMoreOlder && letters.isNotEmpty()) {
                    item(key = "load_older") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val oldestCursor = letters.lastOrNull()?.createdAt ?: return@OutlinedButton
                                    isLoadingOlder = true
                                    scope.launch {
                                        repository.loadThreadLetters(
                                            partnerId = partnerId,
                                            beforeCreatedAt = oldestCursor,
                                            limit = LetterRules.PAGE_SIZE
                                        ).onSuccess { older ->
                                            val existingIds = letters.map { it.id }.toSet()
                                            val appended = older.filter { it.id !in existingIds }
                                            letters = letters + appended
                                            hasMoreOlder = older.size >= LetterRules.PAGE_SIZE
                                            isLoadingOlder = false
                                        }.onFailure { err ->
                                            isLoadingOlder = false
                                            snackbarHostState.showSnackbar(err.message ?: "Could not load older letters.")
                                        }
                                    }
                                },
                                enabled = !isLoadingOlder,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("letter_load_older_button")
                            ) {
                                Text(if (isLoadingOlder) "Loading..." else "Load older letters")
                            }
                        }
                    }
                }

                when {
                    isLoading -> {
                        item(key = "loading") {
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
                        item(key = "error") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    letters.isEmpty() -> {
                        item(key = "empty") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MailOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text("Write your first slow letter", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Slow letters take time to arrive. Take a moment, pick a prompt, and write thoughtfully.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        items(letters, key = { it.id }) { letter ->
                            LetterCard(
                                letter = letter,
                                canReport = letter.senderId != currentUserId,
                                onToggleSave = {
                                    scope.launch {
                                        repository.setLetterSaved(letter.id, !letter.isSaved)
                                            .onSuccess { refreshKey++ }
                                            .onFailure { err ->
                                                snackbarHostState.showSnackbar(err.message ?: "Could not update bookmark.")
                                            }
                                    }
                                },
                                onReport = { reportTargetLetter = letter },
                                onAddToCollection = { collectionTargetLetter = letter },
                                isBlocked = isPartnerBlocked,
                                onBlock = { showBlockDialog = true }
                            )
                        }
                    }
                }
            }

            // Composer
            Surface(
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showPromptsStrip = !showPromptsStrip },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("letter_prompts_toggle_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (showPromptsStrip) "Hide Prompts" else "Prompts (${LetterRules.PROMPTS.size})")
                        }

                        LetterRules.STATIONERY_OPTIONS.forEach { (id, label) ->
                            FilterChip(
                                selected = stationeryDraft == id,
                                onClick = { stationeryDraft = id },
                                label = { Text(label, fontSize = 11.sp) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showPromptsStrip) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(LetterRules.PROMPTS, key = { it }) { prompt ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .width(240.dp)
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            val prefix = if (bodyDraft.isBlank()) "" else "${bodyDraft.trimEnd()}\n\n"
                                            bodyDraft = LetterRules.clampBody("$prefix$prompt\n")
                                            showPromptsStrip = false
                                        }
                                ) {
                                    Text(
                                        text = prompt,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(10.dp),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = subjectDraft,
                        onValueChange = { subjectDraft = LetterRules.clampSubject(it) },
                        label = { Text("Subject (optional)") },
                        singleLine = true,
                        enabled = !isSending,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("letter_subject_input")
                    )

                    OutlinedTextField(
                        value = bodyDraft,
                        onValueChange = { bodyDraft = LetterRules.clampBody(it) },
                        label = { Text("Your letter") },
                        supportingText = { Text("${bodyDraft.length}/${LetterRules.MAX_BODY}") },
                        minLines = 3,
                        maxLines = 6,
                        enabled = !isSending,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("letter_body_input")
                    )

                    Button(
                        onClick = { showSendConfirmDialog = true },
                        enabled = !isSending && LetterRules.isValidBody(bodyDraft),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("letter_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSending) "Sending..." else "Send Letter")
                    }
                }
            }
        }
    }

    if (showSendConfirmDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSending) showSendConfirmDialog = false },
            title = { Text("Send Slow Letter?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Once sent, this letter travels slowly to $partnerName and cannot be edited.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        isSending = true
                        scope.launch {
                            repository.sendLetter(
                                partnerId = partnerId,
                                subject = subjectDraft,
                                body = bodyDraft,
                                stationery = stationeryDraft
                            ).onSuccess {
                                isSending = false
                                showSendConfirmDialog = false
                                subjectDraft = ""
                                bodyDraft = ""
                                draftStatusLabel = ""
                                refreshKey++
                                snackbarHostState.showSnackbar("Letter sent!")
                            }.onFailure { err ->
                                isSending = false
                                showSendConfirmDialog = false
                                snackbarHostState.showSnackbar(err.message ?: "Could not send letter.")
                            }
                        }
                    },
                    enabled = !isSending,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("letter_confirm_send_button")
                ) {
                    Text(if (isSending) "Sending..." else "Confirm Send")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showSendConfirmDialog = false },
                    enabled = !isSending,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Keep Writing")
                }
            }
        )
    }

    reportTargetLetter?.let { target ->
        var isSubmittingReport by remember { mutableStateOf(false) }
        var reportError by remember { mutableStateOf<String?>(null) }

        LetterReportSheet(
            title = "Report letter",
            subtitle = "Choose why you are reporting this letter:",
            isSubmitting = isSubmittingReport,
            errorMessage = reportError,
            onDismiss = { reportTargetLetter = null },
            onSubmit = { reasonCode, note ->
                isSubmittingReport = true
                reportError = null
                scope.launch {
                    repository.reportLetter(
                        subjectUserId = target.senderId,
                        reasonCode = reasonCode,
                        letterId = target.id,
                        previewText = "${target.subject}\n${target.body}",
                        note = note
                    ).onSuccess {
                        isSubmittingReport = false
                        reportTargetLetter = null
                        val res = snackbarHostState.showSnackbar(
                            message = LetterRules.REPORT_CONFIRMATION_MESSAGE,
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

    if (showBlockDialog) {
        val displayName = partnerName.ifBlank { "user" }
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text(if (isPartnerBlocked) "Unblock $displayName?" else "Block $displayName?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isPartnerBlocked) "They will be able to message and call you again."
                    else "They won't be able to send you messages, letters, or calls."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockDialog = false
                        if (isPartnerBlocked) {
                            appRepo.unblockUser(partnerId)
                            scope.launch {
                                showUndoWithCommit(
                                    hostState = snackbarHostState,
                                    message = "$displayName unblocked.",
                                    onRestore = { appRepo.blockUser(partnerId) },
                                    onCommit = {}
                                )
                            }
                        } else {
                            appRepo.blockUser(partnerId)
                            scope.launch {
                                snackbarHostState.showSnackbar("$displayName blocked.")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (isPartnerBlocked) "Unblock" else "Block")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showBlockDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    collectionTargetLetter?.let { target ->
        AddToCollectionSheet(
            kind = "letter",
            refId = target.id,
            itemTitle = target.subject.ifBlank { "Letter from ${target.senderName}" },
            onDismiss = { collectionTargetLetter = null }
        )
    }
}

@Composable
private fun LetterCard(
    letter: SlowLetter,
    canReport: Boolean,
    onToggleSave: () -> Unit,
    onReport: () -> Unit,
    onAddToCollection: () -> Unit = {},
    isBlocked: Boolean = false,
    onBlock: () -> Unit = {}
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        )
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = letter.subject.ifBlank { "Slow Letter" },
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "From ${letter.senderName}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (letter.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (letter.isSaved) "Remove bookmark" else "Save letter",
                            tint = if (letter.isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onAddToCollection,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("letter_collection_${letter.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CollectionsBookmark,
                            contentDescription = "Save to collection",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canReport) {
                        IconButton(
                            onClick = onReport,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("letter_report_${letter.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = "Report letter",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        IconButton(
                            onClick = onBlock,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("letter_block_${letter.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = if (isBlocked) "Unblock user" else "Block user",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (letter.isInTransit) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("On its way...", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            } else {
                Text(
                    text = letter.body,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                co.znxdnd.echotalk.ui.components.experience.ThankButton(
                    kind = "letter",
                    refId = letter.id,
                    isAuthor = !canReport
                )
            }
        }
    }
}
