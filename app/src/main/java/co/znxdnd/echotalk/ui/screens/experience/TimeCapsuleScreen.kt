package co.znxdnd.echotalk.ui.screens.experience

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository
import co.znxdnd.echotalk.data.experience.SentTimeCapsule
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.specialCardTint
import co.znxdnd.echotalk.ui.theme.specialScreenBackground
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeCapsuleScreen(
    friends: List<User>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val repo = remember { ExperienceFeaturesRepository.getInstance() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Write, 1 = Sent
    var visible by remember { mutableStateOf(false) }

    // Write tab state
    var selectedFriend by remember { mutableStateOf(friends.firstOrNull()) }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    val defaultTomorrowMs = remember { System.currentTimeMillis() + 2 * 86_400_000L }
    var openAtMs by remember { mutableLongStateOf(defaultTomorrowMs) }
    var showDatePicker by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    // Sent tab state
    var sentCapsules by remember { mutableStateOf<List<SentTimeCapsule>>(emptyList()) }
    var isLoadingSent by remember { mutableStateOf(false) }
    var pendingCancelJob by remember { mutableStateOf<Job?>(null) }
    var pendingCancelId by remember { mutableStateOf<String?>(null) }

    fun commitPendingCancel() {
        val id = pendingCancelId ?: return
        pendingCancelJob?.cancel()
        pendingCancelJob = null
        pendingCancelId = null
        scope.launch { repo.cancelTimeCapsule(id) }
    }

    fun loadSent() {
        scope.launch {
            isLoadingSent = true
            repo.listSentTimeCapsules()
                .onSuccess { sentCapsules = it }
                .onFailure { snackbarHostState.showSnackbar(it.message ?: "Could not load sent capsules.") }
            isLoadingSent = false
        }
    }

    LaunchedEffect(Unit) {
        visible = true
        loadSent()
    }

    DisposableEffect(Unit) {
        onDispose { commitPendingCancel() }
    }

    val dateFormatter = remember {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }
    val isoFormatter = remember {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    val screenBg = specialScreenBackground(MaterialTheme.colorScheme.background)
    val isSpecial = activeSpecialPalette() != null
    val cardColor = if (isSpecial) specialCardTint() else MaterialTheme.colorScheme.surfaceVariant
    val primaryText = activeSpecialTextPrimary()
    val secondaryText = activeSpecialTextSecondary()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("time_capsule_screen"),
        containerColor = screenBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Time capsules",
                        color = primaryText,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("time_capsule_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = primaryText
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = screenBg)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = screenBg,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Write") },
                    modifier = Modifier.testTag("time_capsule_tab_write")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        loadSent()
                    },
                    text = { Text("Sent") },
                    modifier = Modifier.testTag("time_capsule_tab_sent")
                )
            }

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 12 }
            ) {
                if (selectedTab == 0) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = cardColor,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "To a friend",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryText
                                    )
                                    if (friends.isEmpty()) {
                                        Text(
                                            text = "Add a friend before sealing a time capsule.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = secondaryText
                                        )
                                    } else {
                                        friends.forEach { friend ->
                                            val chosen = selectedFriend?.id == friend.id
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .clickable { selectedFriend = friend }
                                            ) {
                                                Text(
                                                    text = friend.name,
                                                    color = if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = cardColor,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = subject,
                                        onValueChange = {
                                            if (it.length <= ExperienceFeatureRules.TIME_CAPSULE_MAX_SUBJECT) subject = it
                                        },
                                        label = { Text("Subject") },
                                        supportingText = { Text("${subject.length} / ${ExperienceFeatureRules.TIME_CAPSULE_MAX_SUBJECT}") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = body,
                                        onValueChange = {
                                            if (it.length <= ExperienceFeatureRules.TIME_CAPSULE_MAX_BODY) body = it
                                        },
                                        label = { Text("Your message") },
                                        supportingText = { Text("${body.length} / ${ExperienceFeatureRules.TIME_CAPSULE_MAX_BODY}") },
                                        minLines = 5,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedButton(
                                        onClick = { showDatePicker = true },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("time_capsule_date_btn")
                                    ) {
                                        Text("Opens on ${dateFormatter.format(Date(openAtMs))}")
                                    }
                                    Text(
                                        text = "They'll get this as a letter on that day. You can cancel it until then.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = secondaryText
                                    )
                                    if (formError != null) {
                                        Text(
                                            text = formError ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val recipient = selectedFriend
                                            if (recipient == null) {
                                                formError = "Choose a friend first."
                                                return@Button
                                            }
                                            val waitingCount = sentCapsules.count { it.status == "waiting" }
                                            val validation = ExperienceFeatureRules.validateTimeCapsule(
                                                subject = subject,
                                                body = body,
                                                openAtEpochMs = openAtMs,
                                                nowEpochMs = System.currentTimeMillis(),
                                                waitingCount = waitingCount
                                            )
                                            if (validation != null) {
                                                formError = validation
                                                return@Button
                                            }
                                            formError = null
                                            isSaving = true
                                            scope.launch {
                                                repo.createTimeCapsule(
                                                    friendId = recipient.id,
                                                    subject = subject,
                                                    body = body,
                                                    openAtIso = isoFormatter.format(Date(openAtMs))
                                                ).onSuccess {
                                                    subject = ""
                                                    body = ""
                                                    snackbarHostState.showSnackbar("Time capsule sealed.")
                                                    selectedTab = 1
                                                    loadSent()
                                                }.onFailure { err ->
                                                    formError = err.message ?: "Could not save time capsule."
                                                }
                                                isSaving = false
                                            }
                                        },
                                        enabled = !isSaving && friends.isNotEmpty(),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("time_capsule_save_btn")
                                    ) {
                                        Text(if (isSaving) "Sealing..." else "Seal time capsule")
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                } else {
                    if (isLoadingSent) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (sentCapsules.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(shape = RoundedCornerShape(20.dp), color = cardColor) {
                                Text(
                                    text = "No time capsules sent yet.",
                                    color = primaryText,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(sentCapsules, key = { it.id }) { capsule ->
                                val statusLabel = when (capsule.status.lowercase()) {
                                    "delivered" -> "Delivered"
                                    "cancelled" -> "Cancelled"
                                    else -> "Waiting"
                                }
                                val statusIcon = when (capsule.status.lowercase()) {
                                    "delivered" -> Icons.Default.CheckCircle
                                    "cancelled" -> Icons.Default.Cancel
                                    else -> Icons.Default.HourglassTop
                                }
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = cardColor,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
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
                                                text = capsule.recipientName.ifBlank { "Friend" },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = primaryText
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = statusIcon,
                                                    contentDescription = statusLabel,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = statusLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = secondaryText
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Opens ${capsule.openAt.take(10)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = secondaryText
                                        )
                                        if (capsule.status.equals("waiting", ignoreCase = true)) {
                                            OutlinedButton(
                                                onClick = {
                                                    commitPendingCancel()
                                                    val snapshot = sentCapsules
                                                    sentCapsules = sentCapsules.map {
                                                        if (it.id == capsule.id) it.copy(status = "cancelled") else it
                                                    }
                                                    pendingCancelId = capsule.id
                                                    pendingCancelJob = scope.launch {
                                                        delay(ExperienceFeatureRules.UNDO_WINDOW_MS)
                                                        commitPendingCancel()
                                                    }
                                                    scope.launch {
                                                        val res = snackbarHostState.showSnackbar(
                                                            message = "Time capsule cancelled.",
                                                            actionLabel = "Undo",
                                                            duration = SnackbarDuration.Short
                                                        )
                                                        if (res == SnackbarResult.ActionPerformed) {
                                                            pendingCancelJob?.cancel()
                                                            pendingCancelJob = null
                                                            pendingCancelId = null
                                                            sentCapsules = snapshot
                                                        }
                                                    }
                                                },
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("time_capsule_cancel_btn_${capsule.id}")
                                            ) {
                                                Text("Cancel")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = openAtMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { openAtMs = it }
                        showDatePicker = false
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
