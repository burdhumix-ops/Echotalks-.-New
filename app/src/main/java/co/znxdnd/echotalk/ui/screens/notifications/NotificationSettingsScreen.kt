package co.znxdnd.echotalk.ui.screens.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.data.notifications.NotificationCategory
import co.znxdnd.echotalk.data.notifications.NotificationDailySummaryWorker
import co.znxdnd.echotalk.data.notifications.NotificationLocalSettings
import co.znxdnd.echotalk.data.notifications.NotificationPermission
import co.znxdnd.echotalk.data.notifications.NotificationPreferencesRow
import co.znxdnd.echotalk.data.notifications.NotificationRepository
import co.znxdnd.echotalk.data.notifications.NotificationRow
import co.znxdnd.echotalk.data.notifications.NotificationRules
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.ui.components.notifications.NotificationCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsCenteredTopAppBar
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupedActionCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupedSwitchRow
import co.znxdnd.echotalk.ui.screens.settings.SettingsRowDivider
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionCaption
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionTitle
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.SpecialArtworkBackground
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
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

    val themeColors = ThemeManager.colors
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    Box(modifier = modifier.fillMaxSize()) {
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
            modifier = Modifier.fillMaxSize(),
            containerColor = echoScaffoldContainerColor(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                SettingsCenteredTopAppBar(
                    title = "Notification Settings",
                    onNavigateBack = onBack,
                    backContentDescription = "Back",
                    backButtonTestTag = "notification_settings_back_button"
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp)
            ) {
                // Live Preview Card
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSectionTitle(title = "Live preview")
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
                }

                // Categories Section
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSectionTitle(title = "Categories")
                        SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                            NotificationCategory.entries.forEachIndexed { index, cat ->
                                val isEnabled = prefs.categories[cat.key] ?: true
                                val localSettingsForCat = localCategorySettings[cat] ?: NotificationLocalSettings.defaultFor(cat)
                                val isExpanded = expandedCategory == cat

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = cat.label,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = primaryInk
                                            )
                                            Text(
                                                text = categoryDescription(cat),
                                                fontSize = 12.sp,
                                                color = secondaryInk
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
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                    contentDescription = "Expand category options",
                                                    tint = secondaryInk
                                                )
                                            }
                                        }
                                    }

                                    if (isExpanded) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 8.dp, bottom = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("In-app banner", fontSize = 13.sp, color = primaryInk)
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
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("Play sound", fontSize = 13.sp, color = primaryInk)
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
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("Show on lock screen", fontSize = 13.sp, color = primaryInk)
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

                                if (index < NotificationCategory.entries.lastIndex) {
                                    SettingsRowDivider(hasLeadingIcon = false)
                                }
                            }
                        }
                        SettingsSectionCaption(
                            text = "Choose which categories notify you, with local banner and sound overrides."
                        )
                    }
                }

                // Sound and Vibration Section
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSectionTitle(title = "Sound and vibration")
                        SettingsGroupCard(tint = AuroraGlassTint.VIOLET) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Sound profile", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = primaryInk)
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
                            }

                            SettingsRowDivider(hasLeadingIcon = false)

                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Vibration profile", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = primaryInk)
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
                }

                // Previews, Quiet Hours & Daily Summary
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSectionTitle(title = "Privacy & Schedule")
                        SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                            SettingsGroupedSwitchRow(
                                title = "Show message previews",
                                subtitle = "When this is off, notifications only say that there is something new.",
                                checked = prefs.previewsEnabled,
                                switchTestTag = "switch_previews_enabled",
                                onCheckedChange = { checked ->
                                    updatePreferences { it.copy(previewsEnabled = checked) }
                                }
                            )

                            SettingsRowDivider(hasLeadingIcon = false)

                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text("Quiet hours", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                                        Text(
                                            text = "Silence sounds and banners during your set hours. Calls will still ring.",
                                            fontSize = 12.sp,
                                            color = secondaryInk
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

                            SettingsRowDivider(hasLeadingIcon = false)

                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text("Daily summary", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                                        Text(
                                            text = "Send one local notification a day summarising unread items at your chosen time.",
                                            fontSize = 12.sp,
                                            color = secondaryInk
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
                }

                // Focus Mode Section
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSectionTitle(title = "Focus mode")
                        SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Mute notifications temporarily. Calls will still ring.",
                                    fontSize = 12.5.sp,
                                    color = secondaryInk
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
                }

                // Snoozed Conversations Section
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSectionTitle(title = "Snoozed conversations")
                        SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (snoozedList.isEmpty()) {
                                    Text(
                                        text = "No snoozed conversations.",
                                        fontSize = 13.sp,
                                        color = secondaryInk
                                    )
                                } else {
                                    snoozedList.forEach { snoozed ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(snoozed.label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                                                Text(
                                                    text = "Snoozed until ${NotificationRules.relativeTime(System.currentTimeMillis(), snoozed.snoozeUntilMillis)}",
                                                    fontSize = 12.sp,
                                                    color = secondaryInk
                                                )
                                            }
                                            Button(
                                                onClick = { localSettings.removeSnooze(snoozed.conversationId) },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("remove_snooze_${snoozed.conversationId}")
                                            ) {
                                                Text("Remove", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Open System Notification Settings Action Card
                item {
                    SettingsGroupedActionCard(
                        label = "Open system notification settings",
                        icon = Icons.Default.Notifications,
                        testTagName = "open_system_notification_settings_button",
                        onClick = { permHelper.openSystemNotificationSettings(context) },
                        tint = AuroraGlassTint.CYAN
                    )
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
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(label, fontSize = 12.sp, color = secondaryInk)
            Text(
                text = NotificationRules.formatMinutesOfDay(minutes),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = primaryInk
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val next = ((minutes - 30) % 1440).let { if (it < 0) it + 1440 else it }
                    onMinutesChanged(next)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stepper_minus_${label.replace(" ", "_").lowercase()}")
            ) {
                Text("-30m", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    val next = ((minutes + 30) % 1440)
                    onMinutesChanged(next)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stepper_plus_${label.replace(" ", "_").lowercase()}")
            ) {
                Text("+30m", fontSize = 12.sp)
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
