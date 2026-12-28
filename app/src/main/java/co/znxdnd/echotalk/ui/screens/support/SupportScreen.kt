package co.znxdnd.echotalk.ui.screens.support

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.feedback.FeedbackItem
import co.znxdnd.echotalk.data.feedback.FeedbackRepository
import co.znxdnd.echotalk.data.feedback.FeedbackRules
import co.znxdnd.echotalk.ui.screens.settings.SettingsCenteredTopAppBar
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupedNavRow
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionTitle
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.SpecialArtworkBackground
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportScreen(
    onBack: () -> Unit,
    onOpenGuideHub: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val repo = remember { FeedbackRepository.getInstance() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // 0 = Report a problem, 1 = Suggest a feature, 2 = My reports and ideas
    var selectedTab by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var lastReferenceCode by remember { mutableStateOf<String?>(null) }
    var includeDiagnostics by remember { mutableStateOf(false) }
    val recentCrashCount = remember { co.znxdnd.echotalk.core.debug.LocalCrashLog.listLogs(context).size }

    var loadingList by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<FeedbackItem>>(emptyList()) }

    suspend fun loadItems() {
        loadingList = true
        listError = null
        val res = repo.list(kind = null, mineOnly = false, limit = 50)
        loadingList = false
        res.onSuccess { items = it }
            .onFailure { listError = it.message ?: "Could not load reports and ideas." }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 2) {
            loadItems()
        }
    }

    val themeColors = ThemeManager.colors
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    Box(modifier = Modifier.fillMaxSize()) {
        themeColors.artworkResId?.let { artworkRes ->
            SpecialArtworkBackground(
                artworkResId = artworkRes,
                veilTop = themeColors.artworkVeilTop,
                veilBottom = themeColors.artworkVeilBottom,
                modifier = Modifier.matchParentSize()
            )
        }
        if (themeColors.isAuroraPulse) {
            AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
        }

        Scaffold(
            containerColor = echoScaffoldContainerColor(),
            topBar = {
                SettingsCenteredTopAppBar(
                    title = "Help and support",
                    onNavigateBack = onBack
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                item(key = "tabs") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf("Report a problem", "Suggest a feature", "My reports and ideas").forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = selectedTab == idx,
                                onClick = {
                                    selectedTab = idx
                                    formError = null
                                    lastReferenceCode = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                if (selectedTab == 0 || selectedTab == 1) {
                    val kind = if (selectedTab == 0) "bug" else "feature"
                    item(key = "composer") {
                        SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (kind == "bug") Icons.Filled.BugReport else Icons.Filled.Lightbulb,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = if (kind == "bug") "Report a problem" else "Suggest a feature",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryInk
                                    )
                                }

                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { if (it.length <= FeedbackRules.MAX_TITLE_LENGTH) title = it },
                                    label = { Text("Title") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    supportingText = { Text("${title.length}/${FeedbackRules.MAX_TITLE_LENGTH}") },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { if (it.length <= FeedbackRules.MAX_DESCRIPTION_LENGTH) description = it },
                                    label = { Text("Description") },
                                    minLines = 4,
                                    maxLines = 7,
                                    shape = RoundedCornerShape(14.dp),
                                    supportingText = { Text("${description.length}/${FeedbackRules.MAX_DESCRIPTION_LENGTH}") },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (kind == "bug") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.diagnostics_include_label),
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                color = primaryInk
                                            )
                                            Text(
                                                text = if (recentCrashCount > 0) {
                                                    androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.diagnostics_recent_crash)
                                                } else {
                                                    androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.diagnostics_none_recorded)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = secondaryInk
                                            )
                                        }
                                        Switch(
                                            checked = includeDiagnostics,
                                            onCheckedChange = { includeDiagnostics = it },
                                            modifier = Modifier.testTag("support_diagnostics_switch")
                                        )
                                    }
                                }

                                formError?.let { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (submitting) return@Button
                                        submitting = true
                                        formError = null
                                        val finalDesc = if (kind == "bug" && includeDiagnostics) {
                                            val summary = co.znxdnd.echotalk.core.debug.LocalCrashLog.buildSanitizedBundleSummary(context)
                                            "${description.trim()}\n\n$summary".take(FeedbackRules.MAX_DESCRIPTION_LENGTH)
                                        } else {
                                            description
                                        }
                                        scope.launch {
                                            val res = repo.submit(context, kind, title, finalDesc)
                                            submitting = false
                                            res.onSuccess { refCode ->
                                                lastReferenceCode = refCode
                                                title = ""
                                                description = ""
                                                includeDiagnostics = false
                                            }.onFailure { err ->
                                                formError = err.message ?: "Could not submit."
                                            }
                                        }
                                    },
                                    enabled = FeedbackRules.isValidTitle(title) &&
                                        FeedbackRules.isValidDescription(description) && !submitting,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    if (submitting) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Submit")
                                    }
                                }
                            }
                        }
                    }

                    lastReferenceCode?.let { code ->
                        item(key = "ref_code") {
                            SettingsGroupCard(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = code,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Keep this code to follow your report.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    TextButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(code))
                                            scope.launch { snackbarHostState.showSnackbar("Copied $code") }
                                        },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text("Copy code", modifier = Modifier.padding(start = 8.dp))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    when {
                        loadingList -> {
                            item(key = "loading") {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        listError != null -> {
                            item(key = "list_error") {
                                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(listError.orEmpty(), color = primaryInk, modifier = Modifier.weight(1f))
                                        TextButton(
                                            onClick = { scope.launch { loadItems() } },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text("Retry")
                                        }
                                    }
                                }
                            }
                        }
                        items.isEmpty() -> {
                            item(key = "list_empty") {
                                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                                    Text(
                                        text = "No reports or feature ideas yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = secondaryInk,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }
                        else -> {
                            items(items, key = { it.referenceCode }) { item ->
                                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.referenceCode,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            ) {
                                                Text(
                                                    text = FeedbackRules.statusLabel(item.status),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = primaryInk
                                        )
                                        Text(
                                            text = item.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = secondaryInk
                                        )
                                        if (!item.statusNote.isNullOrBlank()) {
                                            Text(
                                                text = item.statusNote,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = primaryInk
                                            )
                                        }
                                        if (item.kind == "feature") {
                                            TextButton(
                                                onClick = {
                                                    scope.launch {
                                                        repo.toggleVote(item.referenceCode).onSuccess {
                                                            items = items.map { existing ->
                                                                if (existing.referenceCode == item.referenceCode) {
                                                                    val nextVoted = !existing.myVote
                                                                    val nextVotes = (existing.votes + if (nextVoted) 1 else -1).coerceAtLeast(0)
                                                                    existing.copy(myVote = nextVoted, votes = nextVotes)
                                                                } else existing
                                                            }
                                                        }.onFailure { err ->
                                                            snackbarHostState.showSnackbar(err.message ?: "Could not update vote.")
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ThumbUp,
                                                    contentDescription = if (item.myVote) "Remove vote" else "Vote",
                                                    tint = if (item.myVote) MaterialTheme.colorScheme.primary else secondaryInk,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "${item.votes}",
                                                    modifier = Modifier.padding(start = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "help_guide_hub") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSectionTitle(title = "Guides")
                        SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                            SettingsGroupedNavRow(
                                icon = Icons.AutoMirrored.Filled.HelpOutline,
                                iconTint = MaterialTheme.colorScheme.primary,
                                title = "Help",
                                subtitle = "Open the EchoTalk Guide hub and how-to articles",
                                onClick = onOpenGuideHub
                            )
                        }
                    }
                }
            }
        }
    }
}
