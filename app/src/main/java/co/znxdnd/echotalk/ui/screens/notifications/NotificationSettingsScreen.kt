package co.znxdnd.echotalk.ui.screens.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.data.notifications.LocalCategorySettings
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationDailySummaryWorker
import co.znxdnd.echotalk.data.notifications.NotificationLocalSettings
import co.znxdnd.echotalk.data.notifications.NotificationPermission
import co.znxdnd.echotalk.data.notifications.NotificationPreferencesRow
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.notifications.NotificationRules
import co.znxdnd.echotalk.ui.components.notifications.NotificationCard
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.specialScreenBackground
import co.znxdnd.echotalk.ui.theme.springPress
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { NotificationRepository.getInstance() }
    val localSettings = remember { NotificationLocalSettings.getInstance(context) }
    val permHelper = remember { NotificationPermission.getInstance(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val prefs by repository.preferences.collectAsState()
    val muteUntilMillis by repository.muteUntilMillis.collectAsState()
    val localCategorySettings by localSettings.categorySettings.collectAsState()
    val snoozedList by localSettings.snoozedConversations.collectAsState()

    var isSaving by remember { mutableStateOf(false) }
    var expandedCategory by remember { mutableStateOf<NotificationCategory?>(null) }

    BackHandler {
        onBack()
    }

    LaunchedEffect(Unit) {
        repository.getPreferences()
    }

    fun updatePreferences(transform: (NotificationPreferencesRow) -> NotificationPreferencesRow) {
        val next = transform(prefs)
        scope.launch {
            isSaving = true
            repository.savePreferences(
                categories = next.categories,
                quietEnabled = next.quietEnabled,
                quietStart = next.quietStart,
                quietEnd = next.quietEnd,
                previewsEnabled = next.previewsEnabled,
                soundProfile = next.soundProfile,
                vibrationProfile = next.vibrationProfile,
                digestEnabled = next.digestEnabled,
                digestTime = next.digestTime
            ).onSuccess {
                repository.syncPushPreferences(next.categories)
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.message ?: "Could not save preferences.")
            }
            if (next.digestEnabled) {
                NotificationDailySummaryWorker.scheduleNext(context, enabled = true, digestTimeMinutes = next.digestTime)
            } else {
                NotificationDailySummaryWorker.cancel(context)
            }
            isSaving = false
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
                title = { Text("Notification Settings", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("notification_settings_back_button")
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)
        ) {
            // Live Preview Card
            item {
                Text(
                    text = "Live preview",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                val sampleRow = remember(prefs.previewsEnabled, prefs.soundProfile) {
                    NotificationRow(
                        id = "preview_sample",
                        category = NotificationCategory.MESSAGE.key,
                        actorId = "preview_actor",
                        actorName = if (prefs.previewsEnabled) "Sara" else null,
                        unreadCount = 1,
                        createdAt = SupabaseMappers.formatIsoTimestamp(System.currentTimeMillis())
                    )
                }
                NotificationCard(
                    row = sampleRow,
                    onOpenTarget = { /* Preview only */ },
                    modifier = Modifier.testTag("notification_preview_card")
                )
            }

            // Categories Section
            item {
                Text(
                    text = "Categories",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Choose which categories notify you, with local banner and sound overrides.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(NotificationCategory.entries, key = { it.key }) { cat ->
                val isEnabled = prefs.categories[cat.key] ?: true
                val localSettingsForCat = localCategorySettings[cat] ?: NotificationLocalSettings.defaultFor(cat)
                val isExpanded = expandedCategory == cat

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat.label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = categoryDescription(cat),
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = isEnabled,
                                    onCheckedChange = { checked ->
                                        val updatedCategories = prefs.categories + (cat.key to checked)
                                        updatePreferences { it.copy(categories = updatedCategories) }
                                    },
                                    modifier = Modifier.testTag("switch_cat_${cat.key}")
                                )
                                IconButton(
                                    onClick = {
                                        expandedCategory = if (isExpanded) null else cat
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = "Expand category options"
                                    )
                                }
                            }
                        }

                        if (isExpanded) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("In-app banner", fontSize = 12.sp)
                                    Switch(
                                        checked = localSettingsForCat.banner,
                                        onCheckedChange = { checked ->
                                            localSettings.updateCategorySettings(
                                                cat,
                                                localSettingsForCat.copy(banner = checked)
                                            )
                                        },
                                        modifier = Modifier.testTag("switch_cat_${cat.key}_banner")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Play sound", fontSize = 12.sp)
                                    Switch(
                                        checked = localSettingsForCat.sound,
                                        onCheckedChange = { checked ->
                                            localSettings.updateCategorySettings(
                                                cat,
                                                localSettingsForCat.copy(sound = checked)
                                            )
                                        },
                                        modifier = Modifier.testTag("switch_cat_${cat.key}_sound")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Show on lock screen", fontSize = 12.sp)
                                    Switch(
                                        checked = localSettingsForCat.showOnLockScreen,
                                        onCheckedChange = { checked ->
                                            localSettings.updateCategorySettings(
                                                cat,
                                                localSettingsForCat.copy(showOnLockScreen = checked)
                                            )
                                        },
                                        modifier = Modifier.testTag("switch_cat_${cat.key}_lock")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sound and Vibration Section
            item {
                Text(
                    text = "Sound and vibration",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Sound profile", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Soft", "Classic", "Silent").forEach { profile ->
                                val selected = prefs.soundProfile.equals(profile, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        updatePreferences { it.copy(soundProfile = profile.lowercase()) }
                                    },
                                    label = { Text(profile, fontSize = 12.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("sound_profile_${profile.lowercase()}")
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    when (prefs.soundProfile.lowercase()) {
                                        "soft" -> SoundEffectManager.getInstance(context).playReceiveMessage()
                                        "classic" -> SoundEffectManager.getInstance(context).playSendMessage()
                                        else -> Unit
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("sound_preview_button")
                            ) {
                                Text("Preview", fontSize = 11.5.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text("Vibration profile", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Off", "Short", "Long").forEach { profile ->
                                val selected = prefs.vibrationProfile.equals(profile, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        updatePreferences { it.copy(vibrationProfile = profile.lowercase()) }
                                    },
                                    label = { Text(profile, fontSize = 12.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("vibration_profile_${profile.lowercase()}")
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val spec = NotificationRules.vibrationFor(
                                        profile = prefs.vibrationProfile,
                                        quietNow = false,
                                        focusActive = false
                                    )
                                    if (spec.pulseCount > 0) {
                                        EchoHapticManager.getInstance(context).vibratePattern(
                                            spec.toWaveformTimings()
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("vibration_preview_button")
                            ) {
                                Text("Preview", fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }

            // Previews Section
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Show message previews", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "When this is off, notifications only say that there is something new.",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.previewsEnabled,
                                onCheckedChange = { checked ->
                                    updatePreferences { it.copy(previewsEnabled = checked) }
                                },
                                modifier = Modifier.testTag("switch_previews_enabled")
                            )
                        }
                    }
                }
            }

            // Quiet Hours Section
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Quiet hours", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Silence sounds and banners during your set hours. Calls will still ring.",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.quietEnabled,
                                onCheckedChange = { checked ->
                                    updatePreferences { it.copy(quietEnabled = checked) }
                                },
                                modifier = Modifier.testTag("switch_quiet_hours")
                            )
                        }

                        if (prefs.quietEnabled) {
                            TimeStepperRow(
                                label = "Start time",
                                minutes = prefs.quietStart,
                                onMinutesChanged = { m ->
                                    updatePreferences { it.copy(quietStart = m) }
                                }
                            )
                            TimeStepperRow(
                                label = "End time",
                                minutes = prefs.quietEnd,
                                onMinutesChanged = { m ->
                                    updatePreferences { it.copy(quietEnd = m) }
                                }
                            )
                        }
                    }
                }
            }

            // Focus Mode Section
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Focus mode", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Mute notifications temporarily. Calls will still ring.",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val options = listOf(
                                "1 hour" to 60,
                                "8 hours" to 480,
                                "Tomorrow" to minutesUntilTomorrow(),
                                "Off" to 0
                            )
                            options.forEach { (lbl, mins) ->
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            repository.muteFor(mins)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("focus_btn_${mins}")
                                ) {
                                    Text(lbl, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Daily Summary Section
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Daily summary", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Send one local notification a day summarising unread items at your chosen time.",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.digestEnabled,
                                onCheckedChange = { checked ->
                                    updatePreferences { it.copy(digestEnabled = checked) }
                                },
                                modifier = Modifier.testTag("switch_daily_summary")
                            )
                        }

                        if (prefs.digestEnabled) {
                            TimeStepperRow(
                                label = "Summary time",
                                minutes = prefs.digestTime,
                                onMinutesChanged = { m ->
                                    updatePreferences { it.copy(digestTime = m) }
                                }
                            )
                        }
                    }
                }
            }

            // Snoozed Conversations Section
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Snoozed conversations", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        if (snoozedList.isEmpty()) {
                            Text(
                                text = "No snoozed conversations.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            snoozedList.forEach { snoozed ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(snoozed.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "Snoozed until ${NotificationRules.relativeTime(System.currentTimeMillis(), snoozed.snoozeUntilMillis)}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { localSettings.removeSnooze(snoozed.conversationId) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("remove_snooze_${snoozed.conversationId}")
                                    ) {
                                        Text("Remove", fontSize = 11.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Open System Notification Settings Button
            item {
                OutlinedButton(
                    onClick = { permHelper.openSystemNotificationSettings(context) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_system_notification_settings_button")
                ) {
                    Icon(imageVector = Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open system notification settings", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TimeStepperRow(
    label: String,
    minutes: Int,
    onMinutesChanged: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = NotificationRules.formatMinutesOfDay(minutes),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = {
                    val next = ((minutes - 30) % 1440).let { if (it < 0) it + 1440 else it }
                    onMinutesChanged(next)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stepper_minus_${label.replace(" ", "_").lowercase()}")
            ) {
                Text("-30m", fontSize = 11.5.sp)
            }
            OutlinedButton(
                onClick = {
                    val next = ((minutes + 30) % 1440)
                    onMinutesChanged(next)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stepper_plus_${label.replace(" ", "_").lowercase()}")
            ) {
                Text("+30m", fontSize = 11.5.sp)
            }
        }
    }
}

private fun categoryDescription(category: NotificationCategory): String = when (category) {
    NotificationCategory.MESSAGE -> "Direct chat messages from friends"
    NotificationCategory.MESSAGE_REQUEST -> "Messages from people who aren't friends yet"
    NotificationCategory.CALL -> "Incoming and missed voice & video calls"
    NotificationCategory.FRIEND -> "Friend requests and accepted connections"
    NotificationCategory.VERIFICATION -> "Status updates about your blue tick"
    NotificationCategory.FORUM -> "Replies to discussions you follow"
    NotificationCategory.LETTER -> "Slow letter arrivals from friends"
    NotificationCategory.COMMUNITY -> "Events and updates in your joined communities"
    NotificationCategory.SYSTEM -> "Service updates and announcements"
}

private fun minutesUntilTomorrow(nowMillis: Long = System.currentTimeMillis()): Int {
    val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val calTomorrow = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 8)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val diff = ((calTomorrow.timeInMillis - calNow.timeInMillis) / 60_000L).toInt()
    return diff.coerceIn(60, 1440)
}
