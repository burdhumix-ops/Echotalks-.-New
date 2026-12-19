package co.znxdnd.echotalk.ui.components

import android.content.Context
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import co.znxdnd.echotalk.audio.SoundEffectManager
import co.znxdnd.echotalk.data.personalization.*
import co.znxdnd.echotalk.data.personalization.SemanticColorRoles.Companion.toHex
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.ThemeGroup
import co.znxdnd.echotalk.data.repository.isVisibleInPicker
import co.znxdnd.echotalk.data.repository.themeCredit
import co.znxdnd.echotalk.data.repository.themeGroup
import co.znxdnd.echotalk.data.chat.BubbleStyle
import co.znxdnd.echotalk.data.chat.ChatAppearanceConfig
import co.znxdnd.echotalk.data.chat.ChatAppearanceStore
import co.znxdnd.echotalk.data.chat.ChatDensity
import co.znxdnd.echotalk.data.chat.ChatTextSizeOption
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.quickreplies.QuickRepliesStore
import co.znxdnd.echotalk.data.quickreplies.QuickReplyItem
import co.znxdnd.echotalk.data.remote.SupabaseSocialRepository
import co.znxdnd.echotalk.data.theme.ThemeScheduleRules
import co.znxdnd.echotalk.data.theme.ThemeScheduleState
import co.znxdnd.echotalk.data.theme.ThemeScheduleStore
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.PoliteSoundSynthesizer
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

/**
 * Controlled Personalization Screen View.
 * Implements strict customization boundaries, max 10 custom themes,
 * 8 curated fonts + 2 custom fonts, WCAG contrast protection,
 * 3 densities, 3 corner radii, 3 animation levels, 5 chat presets,
 * 4 sound profiles, 2 haptic levels, and 3 performance modes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalizationSettingsView(
    repository: EchoTalkRepository,
    modifier: Modifier = Modifier,
    initialSection: String = "themes"
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val personalizationManager = remember { PersonalizationManager.getInstance(context) }
    val config by personalizationManager.config.collectAsState()
    val activeTheme by repository.theme.collectAsState()
    val repoSettings by repository.settings.collectAsState()

    val themeScheduleStore = remember(context) { ThemeScheduleStore.getInstance(context) }
    val scheduleState by themeScheduleStore.stateFlow.collectAsState(initial = ThemeScheduleState())
    val chatAppearanceStore = remember(context) { ChatAppearanceStore.getInstance(context) }
    val chatAppearance by chatAppearanceStore.configFlow.collectAsState(initial = ChatAppearanceConfig())
    val quickRepliesStore = remember(context) { QuickRepliesStore.getInstance(context) }
    val quickReplies by quickRepliesStore.repliesFlow.collectAsState(initial = emptyList())

    var activeSubSection by remember(initialSection) { mutableStateOf(initialSection.ifBlank { "themes" }) }
    var editingTheme by remember { mutableStateOf<CustomTheme?>(null) }
    var showCreateThemeDialog by remember { mutableStateOf(false) }
    var showRenameDialogForTheme by remember { mutableStateOf<CustomTheme?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var showImportFontDialog by remember { mutableStateOf<Int?>(null) } // slotIndex: 1 or 2
    var fontNameInput by remember { mutableStateOf("") }
    var fontFileNameInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        SupabaseSocialRepository.getInstance().fetchUserPreferences().getOrNull()?.extraJson?.let { extra ->
            ChatAppearanceStore.fromExtraJson(extra)?.let { remoteCfg ->
                chatAppearanceStore.saveLocal(remoteCfg)
            }
        }
    }

    fun persistChatAppearance(updated: ChatAppearanceConfig) {
        coroutineScope.launch {
            chatAppearanceStore.saveLocal(updated)
            val socialRepo = SupabaseSocialRepository.getInstance()
            val existingExtra = socialRepo.fetchUserPreferences().getOrNull()?.extraJson
            val mergedExtra = ChatAppearanceStore.mergeIntoExtraJson(existingExtra, updated)
            socialRepo.syncPreferences(repoSettings, extraJsonOverride = mergedExtra)
        }
    }

    val sections = listOf(
        "themes" to "Themes & Colors",
        "typography" to "Typography",
        "display" to "Display & Motion",
        "chat" to "Chat Appearance",
        "audio" to "Sound & Haptics",
        "performance" to "Performance"
    )

    Column(modifier = modifier.fillMaxSize()) {
        // Horizontal Sub-section Tabs
        val scrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sections.forEach { (id, label) ->
                val isSelected = activeSubSection == id
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            activeSubSection = id
                        }
                        .testTag("personalization_tab_$id"),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
                ) {
                    Text(
                        text = label,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

        // Content Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            when (activeSubSection) {
                "themes" -> ThemesAndColorsSection(
                    config = config,
                    activeTheme = activeTheme,
                    scheduleState = scheduleState,
                    onUpdateSchedule = { enabled, darkMin, lightMin ->
                        coroutineScope.launch {
                            themeScheduleStore.setSchedule(enabled, darkMin, lightMin)
                        }
                    },
                    onSelectBuiltInTheme = { theme ->
                        coroutineScope.launch { themeScheduleStore.suppressForToday() }
                        personalizationManager.setActiveCustomTheme(null)
                        repository.updateTheme(theme)
                    },
                    onSelectCustomTheme = { customTheme ->
                        coroutineScope.launch { themeScheduleStore.suppressForToday() }
                        personalizationManager.setActiveCustomTheme(customTheme.id)
                    },
                    onCreateTheme = {
                        if (config.customThemes.size >= PersonalizationManager.MAX_CUSTOM_THEMES) {
                            Toast.makeText(context, "Maximum 10 custom themes limit reached", Toast.LENGTH_SHORT).show()
                        } else {
                            showCreateThemeDialog = true
                        }
                    },
                    onDuplicateTheme = { theme ->
                        val success = personalizationManager.duplicateCustomTheme(theme.id)
                        if (!success) {
                            Toast.makeText(context, "Cannot duplicate: 10 theme limit reached", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Duplicated ${theme.name}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRenameTheme = { theme ->
                        showRenameDialogForTheme = theme
                        renameInput = theme.name
                    },
                    onEditTheme = { theme ->
                        editingTheme = theme
                    },
                    onDeleteTheme = { theme ->
                        personalizationManager.deleteCustomTheme(theme.id)
                        Toast.makeText(context, "Deleted ${theme.name}", Toast.LENGTH_SHORT).show()
                    },
                    onRestoreDefaults = {
                        personalizationManager.restoreDefaultCustomThemes()
                        Toast.makeText(context, "Restored default custom themes", Toast.LENGTH_SHORT).show()
                    }
                )

                "typography" -> TypographySection(
                    config = config,
                    onSelectCuratedFont = { font ->
                        personalizationManager.setCuratedFont(font)
                    },
                    onOpenImportFont = { slot ->
                        showImportFontDialog = slot
                        fontNameInput = ""
                        fontFileNameInput = ""
                    },
                    onRemoveImportedFont = { slot ->
                        personalizationManager.removeImportedFont(slot)
                    },
                    onSetTextScale = { scale ->
                        personalizationManager.setInterfaceTextScale(scale)
                    },
                    onSetMessageTextSize = { sizeSp ->
                        personalizationManager.setMessageTextSizeSp(sizeSp)
                    }
                )

                "display" -> DisplayAndMotionSection(
                    config = config,
                    onSetDensity = { density ->
                        personalizationManager.setDensity(density)
                    },
                    onSetCornerRadius = { radius ->
                        personalizationManager.setCornerRadius(radius)
                    },
                    onSetAnimationLevel = { level ->
                        personalizationManager.setAnimationLevel(level)
                    }
                )

                "chat" -> ChatAppearanceSection(
                    config = config,
                    chatAppearance = chatAppearance,
                    quickReplies = quickReplies,
                    onSelectPreset = { preset ->
                        personalizationManager.setChatAppearancePreset(preset)
                    },
                    onSetDmBubbleColor = { color ->
                        personalizationManager.setPersonalDmBubbleColor(color)
                    },
                    onUpdateChatAppearance = { updated ->
                        persistChatAppearance(updated)
                    },
                    onAddQuickReply = { text ->
                        coroutineScope.launch {
                            quickRepliesStore.addReply(text).onFailure { err ->
                                Toast.makeText(context, err.message ?: "Could not add quick reply", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onUpdateQuickReply = { id, text ->
                        coroutineScope.launch {
                            quickRepliesStore.updateReply(id, text).onFailure { err ->
                                Toast.makeText(context, err.message ?: "Could not update quick reply", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onDeleteQuickReply = { id ->
                        coroutineScope.launch {
                            quickRepliesStore.deleteReply(id)
                        }
                    }
                )

                "audio" -> AudioAndHapticsSection(
                    config = config,
                    onToggleSound = { personalizationManager.setSoundEffectsEnabled(it) },
                    onSetSoundProfile = { personalizationManager.setSoundProfile(it) },
                    onToggleHaptics = { personalizationManager.setHapticFeedbackEnabled(it) },
                    onSetHapticIntensity = { personalizationManager.setHapticIntensity(it) }
                )

                "performance" -> PerformanceSection(
                    config = config,
                    onSetMode = { personalizationManager.setPerformanceMode(it) }
                )
            }
        }
    }

    // Dialog: Create or Edit Custom Theme
    if (showCreateThemeDialog || editingTheme != null) {
        val targetTheme = editingTheme ?: CustomTheme(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = "My Theme ${config.customThemes.size + 1}",
            colors = ContrastProtector.protectPalette(SemanticColorRoles.defaultPalette()),
            isBuiltIn = false,
            isDark = true
        )

        ThemeEditorDialog(
            theme = targetTheme,
            onDismiss = {
                showCreateThemeDialog = false
                editingTheme = null
            },
            onSave = { updatedTheme ->
                val saved = personalizationManager.saveCustomTheme(updatedTheme)
                if (saved) {
                    personalizationManager.setActiveCustomTheme(updatedTheme.id)
                    Toast.makeText(context, "Saved theme: ${updatedTheme.name}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Could not save: 10 theme limit reached", Toast.LENGTH_SHORT).show()
                }
                showCreateThemeDialog = false
                editingTheme = null
            }
        )
    }

    // Dialog: Rename Custom Theme
    if (showRenameDialogForTheme != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialogForTheme = null },
            title = { Text("Rename Theme", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Theme Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val current = showRenameDialogForTheme
                        if (current != null && renameInput.isNotBlank()) {
                            personalizationManager.renameCustomTheme(current.id, renameInput)
                        }
                        showRenameDialogForTheme = null
                    }
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialogForTheme = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Import Custom Font (Max 2 Slots, TTF/OTF only)
    if (showImportFontDialog != null) {
        val slot = showImportFontDialog!!
        AlertDialog(
            onDismissRequest = { showImportFontDialog = null },
            title = { Text("Import Font (Slot $slot/2)", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Import a local custom typeface. Only valid .ttf and .otf font files are supported to prevent layout distortion.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = fontNameInput,
                        onValueChange = { fontNameInput = it },
                        label = { Text("Font Family Name") },
                        placeholder = { Text("e.g. SF Pro Display") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fontFileNameInput,
                        onValueChange = { fontFileNameInput = it },
                        label = { Text("File Name / Path (.ttf or .otf)") },
                        placeholder = { Text("font_custom.ttf") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = fontNameInput.trim()
                        val file = fontFileNameInput.trim()
                        if (name.isBlank() || file.isBlank()) {
                            Toast.makeText(context, "Please enter both font name and file", Toast.LENGTH_SHORT).show()
                        } else if (!file.endsWith(".ttf", ignoreCase = true) && !file.endsWith(".otf", ignoreCase = true)) {
                            Toast.makeText(context, "Only .ttf and .otf font formats are supported", Toast.LENGTH_SHORT).show()
                        } else {
                            personalizationManager.importCustomFont(slot, name, file)
                            Toast.makeText(context, "Font imported into Slot $slot", Toast.LENGTH_SHORT).show()
                            showImportFontDialog = null
                        }
                    }
                ) {
                    Text("Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportFontDialog = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Themes & Colors Section: Built-in Themes + Max 10 Custom Themes with CRUD & Live Preview.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemesAndColorsSection(
    config: PersonalizationConfig,
    activeTheme: AppTheme,
    scheduleState: ThemeScheduleState,
    onUpdateSchedule: (Boolean, Int, Int) -> Unit,
    onSelectBuiltInTheme: (AppTheme) -> Unit,
    onSelectCustomTheme: (CustomTheme) -> Unit,
    onCreateTheme: () -> Unit,
    onDuplicateTheme: (CustomTheme) -> Unit,
    onRenameTheme: (CustomTheme) -> Unit,
    onEditTheme: (CustomTheme) -> Unit,
    onDeleteTheme: (CustomTheme) -> Unit,
    onRestoreDefaults: () -> Unit
) {
    val isCustomActive = config.activeCustomThemeId != null
    var editingTimeFor by remember { mutableStateOf<String?>(null) } // "dark" or "light"
    val todayIso = remember { LocalDate.now().toString() }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Light & Dark Schedule Card
        item(key = "theme_schedule_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_schedule_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Light & dark schedule",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Switches between light and dark mode automatically",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = scheduleState.enabled,
                            onCheckedChange = { enabled ->
                                onUpdateSchedule(
                                    enabled,
                                    scheduleState.darkStartMinutes,
                                    scheduleState.lightStartMinutes
                                )
                            },
                            modifier = Modifier.testTag("theme_schedule_switch")
                        )
                    }
                    if (scheduleState.enabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { editingTimeFor = "dark" },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("theme_schedule_dark_time_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Dark: ${ThemeScheduleRules.formatMinutes(scheduleState.darkStartMinutes)}", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { editingTimeFor = "light" },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("theme_schedule_light_time_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Light: ${ThemeScheduleRules.formatMinutes(scheduleState.lightStartMinutes)}", fontSize = 12.sp)
                            }
                        }
                        if (scheduleState.suppressedOnDate == todayIso) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Paused for today after manual switch",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        onUpdateSchedule(
                                            true,
                                            scheduleState.darkStartMinutes,
                                            scheduleState.lightStartMinutes
                                        )
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Resume")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Built-in Themes Gallery
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Built-in Presets (${AppTheme.entries.count { it.isVisibleInPicker() }})",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Permanent • Untouchable",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        ThemeGroup.entries.forEach { group ->
            item(key = "theme_group_${group.name}") {
                ThemeGroupHeader(
                    group = group,
                    count = AppTheme.entries.count { it.themeGroup() == group && it.isVisibleInPicker() },
                    showTiltToggle = group == ThemeGroup.SPECIAL,
                    activeTheme = activeTheme,
                    onPickSpecial = { onSelectBuiltInTheme(it) }
                )
            }
            items(AppTheme.entries.filter { it.themeGroup() == group && it.isVisibleInPicker() }, key = { it.name }) { theme ->
            val isSelected = !isCustomActive && activeTheme == theme
            val previewColors = remember(theme) { co.znxdnd.echotalk.ui.theme.ThemeManager.getCustomColors(theme) }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectBuiltInTheme(theme) }
                    .testTag("builtin_theme_${theme.name}"),
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(previewColors.bgGradient ?: previewColors.gradientBrush)
                                .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = theme.displayName,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = theme.description + (theme.themeCredit()?.let { "\n" + it } ?: ""),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        }

        // Custom Themes Header with 10 themes count constraint
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Custom Saved Themes",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${config.customThemes.size} of ${PersonalizationManager.MAX_CUSTOM_THEMES} maximum saved",
                        fontSize = 10.5.sp,
                        color = if (config.customThemes.size >= PersonalizationManager.MAX_CUSTOM_THEMES) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = onRestoreDefaults,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("Restore Default", fontSize = 10.5.sp)
                    }

                    Button(
                        onClick = onCreateTheme,
                        enabled = config.customThemes.size < PersonalizationManager.MAX_CUSTOM_THEMES,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("create_custom_theme_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (config.customThemes.size >= PersonalizationManager.MAX_CUSTOM_THEMES) "Limit Reached" else "New Theme",
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Custom Themes List
        items(config.customThemes, key = { it.id }, contentType = { "custom_theme_card" }) { customTheme ->
            val isSelected = isCustomActive && config.activeCustomThemeId == customTheme.id
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectCustomTheme(customTheme) }
                    .testTag("custom_theme_${customTheme.id}"),
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Palette preview dots (Primary, Secondary, Accent, Background)
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(customTheme.colors.primary))
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(customTheme.colors.secondary))
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(customTheme.colors.accent))
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(customTheme.colors.mainBackground).border(0.5.dp, Color.White, CircleShape))
                            }
                            Text(
                                text = customTheme.name,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (isSelected) {
                                Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.primary) {
                                    Text("ACTIVE", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            }
                        }

                        // Contrast Protection Badge
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.15f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Default.Verified, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(12.dp))
                                Text("Contrast Pass", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Action Controls: Edit, Duplicate, Rename, Delete
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onEditTheme(customTheme) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Palette, contentDescription = "Edit Palette", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onDuplicateTheme(customTheme) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onRenameTheme(customTheme) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onDeleteTheme(customTheme) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFF43F5E), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    val timeTarget = editingTimeFor
    if (timeTarget != null) {
        val currentMinutes = if (timeTarget == "dark") scheduleState.darkStartMinutes else scheduleState.lightStartMinutes
        val pickerState = rememberTimePickerState(
            initialHour = (currentMinutes / 60).coerceIn(0, 23),
            initialMinute = (currentMinutes % 60).coerceIn(0, 59),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { editingTimeFor = null },
            title = {
                Text(if (timeTarget == "dark") "Start dark mode at" else "Start light mode at")
            },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nextMin = ThemeScheduleRules.toMinutes(pickerState.hour, pickerState.minute)
                        if (timeTarget == "dark") {
                            onUpdateSchedule(true, nextMin, scheduleState.lightStartMinutes)
                        } else {
                            onUpdateSchedule(true, scheduleState.darkStartMinutes, nextMin)
                        }
                        editingTimeFor = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingTimeFor = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Typography Section: 8 Curated Fonts + Max 2 Imported Custom Fonts + Separate Scaling.
 */
@Composable
private fun TypographySection(
    config: PersonalizationConfig,
    onSelectCuratedFont: (CuratedFont) -> Unit,
    onOpenImportFont: (Int) -> Unit,
    onRemoveImportedFont: (Int) -> Unit,
    onSetTextScale: (Float) -> Unit,
    onSetMessageTextSize: (Float) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Curated Built-in Fonts (8)",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // 8 Curated Fonts Grid
        items(CuratedFont.entries.toList(), key = { it.name }, contentType = { "curated_font_row" }) { font ->
            val isSelected = config.activeCuratedFont == font
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectCuratedFont(font) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = font.displayName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = font.fontFamily,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "The quick brown fox jumps over the lazy dog",
                            fontSize = 10.5.sp,
                            fontFamily = font.fontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Imported Fonts Slots (Max 2)
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Imported Custom Fonts (Max 2)",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${config.customFontSlots.size}/2 Imported",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        listOf(1, 2).forEach { slotIndex ->
            item {
                val slot = config.customFontSlots.find { it.slotIndex == slotIndex }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = if (slot != null) "Slot $slotIndex: ${slot.name}" else "Slot $slotIndex: [Empty Slot]",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (slot != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (slot != null) slot.filePath else "Supports TTF and OTF files only",
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (slot != null) {
                            IconButton(onClick = { onRemoveImportedFont(slotIndex) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color(0xFFF43F5E), modifier = Modifier.size(16.dp))
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onOpenImportFont(slotIndex) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Import", fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }

        // Interface Text Scale Controls (0.85x to 1.25x)
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "General Interface Text Scaling (${(config.interfaceTextScale * 100).toInt()}%)",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("85%" to 0.85f, "100%" to 1.0f, "115%" to 1.15f, "125%" to 1.25f).forEach { (label, scale) ->
                    val isSelected = (config.interfaceTextScale - scale).let { it >= -0.01f && it <= 0.01f }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSetTextScale(scale) },
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Message Text Size Controls (Separate from General UI)
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Message Bubble Text Size (${config.messageTextSizeSp.toInt()}sp)",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Small (13sp)" to 13f, "Normal (14sp)" to 14f, "Large (16sp)" to 16f, "XL (18sp)" to 18f).forEach { (label, size) ->
                    val isSelected = config.messageTextSizeSp == size
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSetMessageTextSize(size) },
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = label,
                                fontSize = 9.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Display & Motion Section: Density, Corner Radius, and Animation Levels.
 */
@Composable
private fun DisplayAndMotionSection(
    config: PersonalizationConfig,
    onSetDensity: (UiDensity) -> Unit,
    onSetCornerRadius: (CornerRadiusPreset) -> Unit,
    onSetAnimationLevel: (AnimationLevel) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Density Presets
        item {
            Text("Layout Density", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Adjusts padding and spacing density across lists and cards", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UiDensity.entries.forEach { density ->
                    val isSelected = config.density == density
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSetDensity(density) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = density.displayName,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${(density.paddingMultiplier * 100).toInt()}% padding",
                                fontSize = 9.sp,
                                color = if (isSelected) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Corner Radius Presets
        item {
            Text("Corner Radius", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Select edge curve radius applied across cards, buttons, and bubbles", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CornerRadiusPreset.entries.forEach { corner ->
                    val isSelected = config.cornerRadius == corner
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(corner.radiusDp))
                            .clickable { onSetCornerRadius(corner) },
                        shape = RoundedCornerShape(corner.radiusDp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = corner.displayName,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Animation Levels
        item {
            Text("Motion & Animation Levels", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Controls transition durations and spring physics", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimationLevel.entries.forEach { anim ->
                    val isSelected = config.animationLevel == anim
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSetAnimationLevel(anim) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = anim.displayName,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Chat Appearance Section: 5 Presets, Personal DM Bubble, Strict Separation from Public Rooms.
 */
@Composable
private fun ChatAppearanceSection(
    config: PersonalizationConfig,
    chatAppearance: ChatAppearanceConfig,
    quickReplies: List<QuickReplyItem>,
    onSelectPreset: (ChatAppearancePreset) -> Unit,
    onSetDmBubbleColor: (Color) -> Unit,
    onUpdateChatAppearance: (ChatAppearanceConfig) -> Unit,
    onAddQuickReply: (String) -> Unit,
    onUpdateQuickReply: (String, String) -> Unit,
    onDeleteQuickReply: (String) -> Unit
) {
    var showQuickReplyDialog by remember { mutableStateOf(false) }
    var editingQuickReply by remember { mutableStateOf<QuickReplyItem?>(null) }
    var quickReplyInput by remember { mutableStateOf("") }

    val previewIncomingMsg = remember {
        ChatMessage(
            id = "preview_in",
            sender = "Friend",
            text = "How does this bubble style look?",
            timestamp = "10:41 AM",
            status = "seen"
        )
    }
    val previewOutgoingMsg = remember {
        ChatMessage(
            id = "preview_out",
            sender = "Me",
            text = "Clean and easy to read!",
            timestamp = "10:42 AM",
            status = "seen"
        )
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Strict Separation Notice Banner
        item(key = "chat_notice_banner") {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Public room messages maintain neutral theme styling. Custom DM bubble colors apply strictly to your personal direct messages.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Live Preview Built From Real TelegramChatBubble
        item(key = "chat_live_preview") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_appearance_live_preview")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Live preview",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TelegramChatBubble(
                        message = previewIncomingMsg,
                        isMe = false,
                        bubbleColor = config.personalDmBubbleColor,
                        displayedText = previewIncomingMsg.text,
                        onLongPress = {},
                        onTap = {},
                        onViewOnceClick = {},
                        onLaunchGame = { _, _ -> },
                        messageTextSizeSp = chatAppearance.resolvedTextSize.sp,
                        bubbleStyle = chatAppearance.resolvedBubbleStyle,
                        chatDensity = chatAppearance.resolvedDensity
                    )
                    TelegramChatBubble(
                        message = previewOutgoingMsg,
                        isMe = true,
                        bubbleColor = config.personalDmBubbleColor,
                        displayedText = previewOutgoingMsg.text,
                        onLongPress = {},
                        onTap = {},
                        onViewOnceClick = {},
                        onLaunchGame = { _, _ -> },
                        messageTextSizeSp = chatAppearance.resolvedTextSize.sp,
                        bubbleStyle = chatAppearance.resolvedBubbleStyle,
                        chatDensity = chatAppearance.resolvedDensity
                    )
                }
            }
        }

        // Bubble Style Selector
        item(key = "bubble_style_selector") {
            Text("Bubble style", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BubbleStyle.entries.forEach { style ->
                    val isSelected = chatAppearance.resolvedBubbleStyle == style
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(style.cornerDp.dp))
                            .clickable {
                                onUpdateChatAppearance(chatAppearance.copy(bubbleStyle = style.wire))
                            }
                            .testTag("bubble_style_${style.wire}"),
                        shape = RoundedCornerShape(style.cornerDp.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = style.label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Chat Density Selector
        item(key = "chat_density_selector") {
            Text("Chat density", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChatDensity.entries.forEach { density ->
                    val isSelected = chatAppearance.resolvedDensity == density
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onUpdateChatAppearance(chatAppearance.copy(density = density.wire))
                            }
                            .testTag("chat_density_${density.wire}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = density.label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Chat Text Size Selector (Applies only inside chat)
        item(key = "chat_text_size_selector") {
            Text("Chat text size", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Changes only message text inside chats", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChatTextSizeOption.entries.forEach { option ->
                    val isSelected = chatAppearance.resolvedTextSize == option
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onUpdateChatAppearance(chatAppearance.copy(textSize = option.wire))
                            }
                            .testTag("chat_text_size_${option.wire}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)) {
                            Text(
                                text = option.label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 5 Ready-made Chat Appearance Presets
        item(key = "chat_presets_header") {
            Text("Chat Appearance Presets (5)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }

        items(ChatAppearancePreset.entries.toList(), key = { it.name }, contentType = { "chat_preset_row" }) { preset ->
            val isSelected = config.chatAppearancePreset == preset
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectPreset(preset) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(preset.dmBubbleColor))
                        Text(
                            text = preset.displayName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Custom Personal DM Bubble Color Picker
        item(key = "dm_bubble_color_picker") {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Personal DM Bubble Color", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Choose outgoing message bubble color for private 1-on-1 chats", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))

            val curatedBubbleColors = listOf(
                Color(0xFF6366F1), // Indigo
                Color(0xFF2AABEE), // Telegram Sky
                Color(0xFF10B981), // Emerald
                Color(0xFFE85D9E), // Rose Blush
                Color(0xFF8B5CF6), // Purple Obsidian
                Color(0xFFF97316), // Warm Orange
                Color(0xFF14B8A6), // Teal
                Color(0xFFE11D48)  // Crimson
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                curatedBubbleColors.forEach { color ->
                    val isSelected = config.personalDmBubbleColor == color
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(if (isSelected) 2.5.dp else 0.dp, Color.White, CircleShape)
                            .clickable { onSetDmBubbleColor(color) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Quick Replies Management
        item(key = "quick_replies_header") {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Quick replies (${quickReplies.size}/${QuickRepliesStore.MAX_QUICK_REPLIES})",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Short saved replies shown above your chat box",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        editingQuickReply = null
                        quickReplyInput = ""
                        showQuickReplyDialog = true
                    },
                    enabled = quickReplies.size < QuickRepliesStore.MAX_QUICK_REPLIES,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("add_quick_reply_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }

        if (quickReplies.isEmpty()) {
            item(key = "quick_replies_empty") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No quick replies yet. Add one to insert it in one tap.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(quickReplies, key = { it.id }) { reply ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = reply.text,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = {
                                editingQuickReply = reply
                                quickReplyInput = reply.text
                                showQuickReplyDialog = true
                            }
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit quick reply")
                        }
                        IconButton(
                            onClick = { onDeleteQuickReply(reply.id) }
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete quick reply", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showQuickReplyDialog) {
        val editing = editingQuickReply
        AlertDialog(
            onDismissRequest = { showQuickReplyDialog = false },
            title = { Text(if (editing == null) "New quick reply" else "Edit quick reply") },
            text = {
                OutlinedTextField(
                    value = quickReplyInput,
                    onValueChange = { if (it.length <= QuickRepliesStore.MAX_TEXT_LENGTH) quickReplyInput = it },
                    label = { Text("Reply text") },
                    supportingText = { Text("${quickReplyInput.trim().length}/${QuickRepliesStore.MAX_TEXT_LENGTH}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = quickReplyInput.trim()
                        if (trimmed.isNotEmpty()) {
                            if (editing == null) {
                                onAddQuickReply(trimmed)
                            } else {
                                onUpdateQuickReply(editing.id, trimmed)
                            }
                            showQuickReplyDialog = false
                        }
                    },
                    enabled = quickReplyInput.trim().isNotEmpty(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showQuickReplyDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Sound & Haptics Section: 4 Sound Profiles + 2 Haptic Intensity Levels.
 */
@Composable
private fun AudioAndHapticsSection(
    config: PersonalizationConfig,
    onToggleSound: (Boolean) -> Unit,
    onSetSoundProfile: (SoundProfile) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onSetHapticIntensity: (HapticIntensity) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // UI Sound Effects Master Switch
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("UI Sound Effects", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text("Enable acoustic feedback for taps, sends, and moves", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = config.soundEffectsEnabled,
                        onCheckedChange = onToggleSound
                    )
                }
            }
        }

        // 4 Sound Profiles
        item {
            Text("Sound Profile (4)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }

        items(SoundProfile.entries.toList(), key = { it.name }, contentType = { "sound_profile_row" }) { profile ->
            val isSelected = config.soundProfile == profile
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        onSetSoundProfile(profile)
                        PoliteSoundSynthesizer.playPopSound()
                    },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(text = profile.description, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = {
                            onSetSoundProfile(profile)
                            PoliteSoundSynthesizer.playPoliteSendSound()
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = "Preview Tone", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Haptic Feedback Master Switch
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Haptic Feedback", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text("Vibrational haptic motor responses on gestures", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = config.hapticFeedbackEnabled,
                        onCheckedChange = onToggleHaptics
                    )
                }
            }
        }

        // 2 Haptic Intensity Levels
        item {
            Text("Haptic Intensity", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HapticIntensity.entries.forEach { intensity ->
                    val isSelected = config.hapticIntensity == intensity
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onSetHapticIntensity(intensity)
                                if (intensity == HapticIntensity.CRISP_GENTLE) {
                                    EchoHapticManager.getInstance(context).performPixelTick(view)
                                } else {
                                    EchoHapticManager.getInstance(context).performPixelHeavyClick(view)
                                }
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = intensity.displayName,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Performance Modes Section: Automatic, Balanced, and Battery Saver.
 */
@Composable
private fun PerformanceSection(
    config: PersonalizationConfig,
    onSetMode: (PerformanceMode) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Performance Profiles (3)",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Optimizes frame rates, wave visualizers, and battery usage",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(PerformanceMode.entries.toList(), key = { it.name }, contentType = { "perf_mode_row" }) { mode ->
            val isSelected = config.performanceMode == mode
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSetMode(mode) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.displayName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = mode.description,
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelected) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/**
 * Comprehensive Custom Theme Editor Dialog.
 * Allows editing the 12 permitted semantic color roles with real-time WCAG contrast validation.
 */
@Composable
fun ThemeEditorDialog(
    theme: CustomTheme,
    onDismiss: () -> Unit,
    onSave: (CustomTheme) -> Unit
) {
    var name by remember { mutableStateOf(theme.name) }
    var primary by remember { mutableStateOf(theme.colors.primary) }
    var secondary by remember { mutableStateOf(theme.colors.secondary) }
    var accent by remember { mutableStateOf(theme.colors.accent) }
    var mainBg by remember { mutableStateOf(theme.colors.mainBackground) }
    var secBg by remember { mutableStateOf(theme.colors.secondaryBackground) }
    var cardSurface by remember { mutableStateOf(theme.colors.cardSurface) }
    var primaryText by remember { mutableStateOf(theme.colors.primaryText) }
    var secondaryText by remember { mutableStateOf(theme.colors.secondaryText) }
    var borders by remember { mutableStateOf(theme.colors.bordersDividers) }
    var highlight by remember { mutableStateOf(theme.colors.selectionHighlight) }
    var dmBubble by remember { mutableStateOf(theme.colors.personalDmBubble) }
    var publicAccent by remember { mutableStateOf(theme.colors.publicRoomAccent) }
    var isDark by remember { mutableStateOf(theme.isDark) }

    // Live contrast calculation
    val textContrastRatio = remember(primaryText, mainBg) {
        ContrastProtector.getContrastRatio(primaryText, mainBg)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Custom Theme Editor", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("12 Semantic Color Roles • Contrast Protected", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                    }
                }

                // Theme Name Input
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Theme Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Live Preview & Contrast Status Box
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = mainBg,
                    border = BorderStroke(1.dp, borders),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Preview: $name",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (textContrastRatio >= 4.0f) Color(0xFF10B981) else Color(0xFFF59E0B)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "WCAG: %.1f:1 %s", textContrastRatio, if (textContrastRatio >= 4.0f) "✓ PASS" else "AUTO-SAFE"),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // Sample Surface Card with DM bubble and Public Room Accent
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = cardSurface,
                            border = BorderStroke(0.5.dp, borders),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Card Surface", fontSize = 10.sp, color = secondaryText)
                                Surface(shape = RoundedCornerShape(6.dp), color = dmBubble) {
                                    Text("DM Bubble", fontSize = 9.sp, color = Color.White, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Surface(shape = RoundedCornerShape(6.dp), color = publicAccent.copy(alpha = 0.2f)) {
                                    Text("Public Accent", fontSize = 9.sp, color = publicAccent, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }

                // 12 Semantic Color Roles Grid
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val colorRoles = listOf(
                        "1. Primary Accent" to primary,
                        "2. Secondary Color" to secondary,
                        "3. Vibrant Accent" to accent,
                        "4. Main Background" to mainBg,
                        "5. Secondary Background" to secBg,
                        "6. Card / Surface" to cardSurface,
                        "7. Primary Text" to primaryText,
                        "8. Secondary Text" to secondaryText,
                        "9. Borders / Dividers" to borders,
                        "10. Selection / Highlight" to highlight,
                        "11. Personal DM Bubble" to dmBubble,
                        "12. Public Room Accent" to publicAccent
                    )

                    colorRoles.forEachIndexed { index, (roleName, currentColor) ->
                        item {
                            ColorRoleRow(
                                roleName = roleName,
                                currentColor = currentColor,
                                onColorSelected = { newColor ->
                                    when (index) {
                                        0 -> primary = newColor
                                        1 -> secondary = newColor
                                        2 -> accent = newColor
                                        3 -> mainBg = newColor
                                        4 -> secBg = newColor
                                        5 -> cardSurface = newColor
                                        6 -> primaryText = newColor
                                        7 -> secondaryText = newColor
                                        8 -> borders = newColor
                                        9 -> highlight = newColor
                                        10 -> dmBubble = newColor
                                        11 -> publicAccent = newColor
                                    }
                                }
                            )
                        }
                    }
                }

                // Save Action Button
                Button(
                    onClick = {
                        val rawColors = SemanticColorRoles(
                            primary = primary,
                            secondary = secondary,
                            accent = accent,
                            mainBackground = mainBg,
                            secondaryBackground = secBg,
                            cardSurface = cardSurface,
                            primaryText = primaryText,
                            secondaryText = secondaryText,
                            bordersDividers = borders,
                            selectionHighlight = highlight,
                            personalDmBubble = dmBubble,
                            publicRoomAccent = publicAccent
                        )
                        val protectedColors = ContrastProtector.protectPalette(rawColors)
                        onSave(
                            theme.copy(
                                name = name.trim().ifBlank { "Custom Theme" },
                                colors = protectedColors,
                                isDark = isDark
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("save_custom_theme_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Custom Theme", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

/**
 * Compact row to choose from curated harmonious swatches for each semantic role.
 */
@Composable
private fun ColorRoleRow(
    roleName: String,
    currentColor: Color,
    onColorSelected: (Color) -> Unit
) {
    val swatches = listOf(
        Color(0xFF6366F1), // Indigo
        Color(0xFF38BDF8), // Sky Blue
        Color(0xFF10B981), // Emerald
        Color(0xFFE85D9E), // Rose
        Color(0xFFF59E0B), // Amber
        Color(0xFF8B5CF6), // Violet
        Color(0xFF0F172A), // Slate 900
        Color(0xFF1E293B), // Slate 800
        Color(0xFFF8FAFC), // Slate 50
        Color(0xFF94A3B8)  // Slate 400
    )

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = roleName, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(currentColor).border(0.5.dp, Color.White, CircleShape))
                    Text(text = with(SemanticColorRoles) { currentColor.toHex() }, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Quick swatch palette
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                swatches.forEach { color ->
                    val isSelected = currentColor == color
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(if (isSelected) 2.dp else 0.5.dp, if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f), CircleShape)
                            .clickable { onColorSelected(color) }
                    )
                }
            }
        }
    }
}
