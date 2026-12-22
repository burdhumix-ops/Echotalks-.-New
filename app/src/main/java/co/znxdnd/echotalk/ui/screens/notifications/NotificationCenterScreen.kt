package co.znxdnd.echotalk.ui.screens.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationPermission
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.ui.components.notifications.NotificationCard
import co.znxdnd.echotalk.ui.components.showUndo
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.specialScreenBackground
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class CenterFilter(val label: String) {
    ALL("All"),
    MESSAGES("Messages"),
    CALLS("Calls"),
    REQUESTS("Requests"),
    VERIFICATION("Verification"),
    ACTIVITY("Activity");

    fun matches(category: NotificationCategory): Boolean = when (this) {
        ALL -> true
        MESSAGES -> category == NotificationCategory.MESSAGE
        CALLS -> category == NotificationCategory.CALL
        REQUESTS -> category == NotificationCategory.MESSAGE_REQUEST || category == NotificationCategory.FRIEND
        VERIFICATION -> category == NotificationCategory.VERIFICATION
        ACTIVITY -> category == NotificationCategory.FORUM ||
            category == NotificationCategory.LETTER ||
            category == NotificationCategory.COMMUNITY ||
            category == NotificationCategory.SYSTEM
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    onBack: () -> Unit,
    onOpenTarget: (NotificationRow) -> Unit,
    onOpenSettings: () -> Unit = {},
    onAcceptRequest: suspend (NotificationRow) -> Result<Unit> = { Result.success(Unit) },
    onDeclineRequest: suspend (NotificationRow) -> Result<Unit> = { Result.success(Unit) },
    onCallBack: (NotificationRow) -> Unit = {},
    onDismissCall: (NotificationRow) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { NotificationRepository.getInstance() }
    val permHelper = remember { NotificationPermission.getInstance(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notifications by repository.notifications.collectAsState()
    val unreadTotal by repository.unreadTotal.collectAsState()
    val muteUntilMillis by repository.muteUntilMillis.collectAsState()

    var activeFilter by remember { mutableStateOf(CenterFilter.ALL) }
    var isLoading by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showFocusSheet by remember { mutableStateOf(false) }
    var processingNotificationIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    BackHandler {
        onBack()
    }

    fun loadData(isPull: Boolean = false) {
        scope.launch {
            if (isPull) isRefreshing = true else isLoading = true
            errorMessage = null
            repository.unreadTotal()
            repository.list(limit = 60).onFailure { err ->
                errorMessage = err.message ?: "Could not load notifications."
            }
            repository.getPreferences()
            if (isPull) isRefreshing = false else isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        permHelper.onNotificationCenterOpened()
        loadData(isPull = false)
    }

    val nowMillis = remember { System.currentTimeMillis() }
    val filteredNotifications = remember(notifications, activeFilter) {
        notifications.filter { activeFilter.matches(it.categoryEnum) }
    }

    val groupedSections = remember(filteredNotifications, nowMillis) {
        val today = mutableListOf<NotificationRow>()
        val yesterday = mutableListOf<NotificationRow>()
        val earlier = mutableListOf<NotificationRow>()

        val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowDay = calNow.get(Calendar.DAY_OF_YEAR)
        val nowYear = calNow.get(Calendar.YEAR)

        filteredNotifications.forEach { row ->
            val rowMs = SupabaseMappers.parseIsoMillis(row.updatedAt ?: row.createdAt) ?: nowMillis
            val calRow = Calendar.getInstance().apply { timeInMillis = rowMs }
            val rowDay = calRow.get(Calendar.DAY_OF_YEAR)
            val rowYear = calRow.get(Calendar.YEAR)

            val isToday = (nowYear == rowYear && nowDay == rowDay)
            val isYesterday = (nowYear == rowYear && (nowDay - rowDay) == 1) ||
                (nowYear - rowYear == 1 && rowDay == calRow.getActualMaximum(Calendar.DAY_OF_YEAR) && nowDay == 1)

            when {
                isToday -> today += row
                isYesterday -> yesterday += row
                else -> earlier += row
            }
        }

        buildList {
            if (today.isNotEmpty()) add("Today" to today)
            if (yesterday.isNotEmpty()) add("Yesterday" to yesterday)
            if (earlier.isNotEmpty()) add("Earlier" to earlier)
        }
    }

    val screenBg = specialScreenBackground(MaterialTheme.colorScheme.background)

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg),
        containerColor = screenBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Notifications",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        if (unreadTotal > 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("notification_center_unread_pill")
                            ) {
                                Text(
                                    text = if (unreadTotal > 99) "99+" else "$unreadTotal",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("notification_center_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showFocusSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("notification_center_focus_button")
                    ) {
                        val isFocusActive = muteUntilMillis != null && muteUntilMillis!! > System.currentTimeMillis()
                        Icon(
                            imageVector = Icons.Default.Bedtime,
                            contentDescription = "Focus mode",
                            tint = if (isFocusActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                repository.markAllRead(
                                    category = if (activeFilter == CenterFilter.ALL) null else {
                                        when (activeFilter) {
                                            CenterFilter.MESSAGES -> NotificationCategory.MESSAGE.key
                                            CenterFilter.CALLS -> NotificationCategory.CALL.key
                                            CenterFilter.VERIFICATION -> NotificationCategory.VERIFICATION.key
                                            else -> null
                                        }
                                    }
                                )
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("notification_center_mark_all_read_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = "Mark all read",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { loadData(isPull = true) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("notification_center_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh notifications",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("notification_center_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Notification settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { loadData(isPull = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CenterFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label, fontSize = 12.sp) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("notification_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                // Calm rationale card when notifications permission reached max refusals
                if (permHelper.hasReachedMaxRefusals()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("notification_permission_calm_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Notifications are paused",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Enable system notifications in Settings anytime to receive incoming alerts.",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { permHelper.openSystemNotificationSettings(context) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("open_system_notif_settings_button")
                            ) {
                                Text("Settings", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                when {
                    isLoading && notifications.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    errorMessage != null && notifications.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = errorMessage ?: "Could not load notifications.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { loadData(isPull = false) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("notifications_retry_button")
                            ) {
                                Text("Retry")
                            }
                        }
                    }

                    filteredNotifications.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Nothing new right now. Messages, calls and updates will appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("notification_empty_state_text")
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 32.dp, top = 6.dp)
                        ) {
                            groupedSections.forEach { (sectionTitle, sectionRows) ->
                                item(key = "section_$sectionTitle") {
                                    Text(
                                        text = sectionTitle,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                    )
                                }

                                items(
                                    items = sectionRows,
                                    key = { it.id }
                                ) { row ->
                                    val dismissState = rememberSwipeToDismissBoxState(
                                        confirmValueChange = { value ->
                                            when (value) {
                                                SwipeToDismissBoxValue.EndToStart -> {
                                                    // Swipe left -> archive with undo snackbar
                                                    repository.scheduleArchiveWithUndoWindow(
                                                        row = row,
                                                        delayMs = 5_000L,
                                                        onError = { err ->
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar(err)
                                                            }
                                                        }
                                                    )
                                                    scope.launch {
                                                        showUndo(
                                                            hostState = snackbarHostState,
                                                            message = "Notification archived",
                                                            actionLabel = "Undo",
                                                            durationMs = 5_000L,
                                                            onUndo = {
                                                                repository.cancelPendingArchive(row)
                                                            }
                                                        )
                                                    }
                                                    true
                                                }
                                                SwipeToDismissBoxValue.StartToEnd -> {
                                                    // Swipe right -> mark read
                                                    scope.launch {
                                                        repository.markRead(row.id)
                                                    }
                                                    true
                                                }
                                                SwipeToDismissBoxValue.Settled -> false
                                            }
                                        }
                                    )

                                    SwipeToDismissBox(
                                        state = dismissState,
                                        enableDismissFromStartToEnd = row.isUnread,
                                        enableDismissFromEndToStart = true,
                                        backgroundContent = {
                                            val color by animateColorAsState(
                                                targetValue = when (dismissState.targetValue) {
                                                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                                                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                                                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                                                },
                                                label = "dismissBg"
                                            )
                                            val alignment = when (dismissState.targetValue) {
                                                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                                                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                                                SwipeToDismissBoxValue.Settled -> Alignment.Center
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(color)
                                                    .padding(horizontal = 20.dp),
                                                contentAlignment = alignment
                                            ) {
                                                if (dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "Mark read",
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                } else if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                                                    Icon(
                                                        imageVector = Icons.Default.Archive,
                                                        contentDescription = "Archive",
                                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                                    )
                                                }
                                            }
                                        },
                                        content = {
                                            NotificationCard(
                                                row = row,
                                                isProcessing = processingNotificationIds.contains(row.id),
                                                onOpenTarget = { clickedRow ->
                                                    scope.launch {
                                                        repository.markRead(clickedRow.id)
                                                    }
                                                    onOpenTarget(clickedRow)
                                                },
                                                onAcceptRequest = { reqRow ->
                                                    if (!processingNotificationIds.contains(reqRow.id)) {
                                                        processingNotificationIds = processingNotificationIds + reqRow.id
                                                        scope.launch {
                                                            try {
                                                                onAcceptRequest(reqRow)
                                                                    .onSuccess {
                                                                        repository.markRequestHandledLocally(reqRow.id, accepted = true)
                                                                        repository.markRead(reqRow.id)
                                                                    }
                                                                    .onFailure { err ->
                                                                        snackbarHostState.showSnackbar(
                                                                            err.message ?: "Could not accept request right now."
                                                                        )
                                                                    }
                                                            } finally {
                                                                processingNotificationIds = processingNotificationIds - reqRow.id
                                                            }
                                                        }
                                                    }
                                                },
                                                onDeclineRequest = { reqRow ->
                                                    if (!processingNotificationIds.contains(reqRow.id)) {
                                                        processingNotificationIds = processingNotificationIds + reqRow.id
                                                        scope.launch {
                                                            try {
                                                                onDeclineRequest(reqRow)
                                                                    .onSuccess {
                                                                        repository.markRequestHandledLocally(reqRow.id, accepted = false)
                                                                        repository.markRead(reqRow.id)
                                                                    }
                                                                    .onFailure { err ->
                                                                        snackbarHostState.showSnackbar(
                                                                            err.message ?: "Could not decline request right now."
                                                                        )
                                                                    }
                                                            } finally {
                                                                processingNotificationIds = processingNotificationIds - reqRow.id
                                                            }
                                                        }
                                                    }
                                                },
                                                onCallBack = { callRow ->
                                                    scope.launch {
                                                        repository.markRead(callRow.id)
                                                    }
                                                    onCallBack(callRow)
                                                },
                                                onDismissCall = { callRow ->
                                                    scope.launch {
                                                        repository.markRead(callRow.id)
                                                        repository.archive(callRow.id)
                                                    }
                                                    onDismissCall(callRow)
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFocusSheet) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { showFocusSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Focus Mode",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Silence sounds, vibration and banners temporarily. Calls will still ring.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val focusMinutesOptions = listOf(
                    "1 hour" to 60,
                    "8 hours" to 480,
                    "Until tomorrow morning" to minutesUntilTomorrowMorning(),
                    "Off" to 0
                )

                focusMinutesOptions.forEach { (label, minutes) ->
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                repository.muteFor(minutes)
                                showFocusSheet = false
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("focus_option_${minutes}")
                    ) {
                        Text(label, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

private fun minutesUntilTomorrowMorning(nowMillis: Long = System.currentTimeMillis()): Int {
    val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val calTarget = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 8)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val diff = ((calTarget.timeInMillis - calNow.timeInMillis) / 60_000L).toInt()
    return diff.coerceIn(60, 1440)
}
