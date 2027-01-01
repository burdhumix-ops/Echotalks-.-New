package co.znxdnd.echotalk.ui.components

import android.content.Context
import android.view.HapticFeedbackConstants
import co.znxdnd.echotalk.utils.EchoHaptics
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import co.znxdnd.echotalk.premium.LimitReachedDialog
import co.znxdnd.echotalk.ui.screens.settings.SettingsCardShape
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsRowDivider
import co.znxdnd.echotalk.ui.screens.settings.settingsDividerColor
import co.znxdnd.echotalk.ui.screens.settings.settingsGroupBorder
import co.znxdnd.echotalk.ui.screens.settings.settingsGroupSurfaceColor
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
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
    initialSection: String = "themes",
    onOpenPremium: (() -> Unit)? = null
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

    val customThemeStore = remember(context) { CustomThemeStore.getInstance(context) }
    val premiumRepo = co.znxdnd.echotalk.premium.PremiumRepository.peek()
    val entitlements by (premiumRepo?.state
        ?: remember { kotlinx.coroutines.flow.MutableStateFlow(co.znxdnd.echotalk.premium.Entitlements.FREE) }).collectAsState()
    val currentThemeLimit = entitlements.limits.customThemes
        .coerceIn(1, PersonalizationManager.MAX_CUSTOM_THEMES)
    val maxThemeLimit = personalizationManager.premiumCustomThemeLimit()
        .coerceAtLeast(currentThemeLimit)
        .coerceAtMost(PersonalizationManager.MAX_CUSTOM_THEMES)

    var activeSubSection by remember(initialSection) { mutableStateOf(initialSection.ifBlank { "themes" }) }
    var editingTheme by remember { mutableStateOf<CustomTheme?>(null) }
    var showCreateThemeDialog by remember { mutableStateOf(false) }
    var themeLimitDialogBounds by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pendingDeleteTheme by remember { mutableStateOf<CustomTheme?>(null) }
    var showRenameDialogForTheme by remember { mutableStateOf<CustomTheme?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var showImportFontDialog by remember { mutableStateOf<Int?>(null) } // slotIndex: 1 or 2
    var fontNameInput by remember { mutableStateOf("") }
    var fontFileNameInput by remember { mutableStateOf("") }

    fun syncCustomThemes(updatedThemes: List<CustomTheme>, activeId: String?) {
        coroutineScope.launch {
            customThemeStore.saveLocal(updatedThemes, activeId)
            val socialRepo = SupabaseSocialRepository.getInstance()
            val existingExtra = socialRepo.fetchUserPreferences().getOrNull()?.extraJson
            val mergedExtra = CustomThemeStore.mergeIntoExtraJson(existingExtra, updatedThemes, activeId)
            socialRepo.syncPreferences(repoSettings, extraJsonOverride = mergedExtra)
        }
    }

    LaunchedEffect(Unit) {
        customThemeStore.getPayload()?.let { localPayload ->
            if (localPayload.themes.isNotEmpty()) {
                personalizationManager.applySyncedCustomThemes(
                    themes = localPayload.themes.map { it.toCustomTheme() },
                    activeCustomThemeId = localPayload.activeCustomThemeId
                )
            }
        }
        SupabaseSocialRepository.getInstance().fetchUserPreferences().getOrNull()?.extraJson?.let { extra ->
            ChatAppearanceStore.fromExtraJson(extra)?.let { remoteCfg ->
                chatAppearanceStore.saveLocal(remoteCfg)
            }
            CustomThemeStore.fromExtraJson(extra)?.let { remoteThemes ->
                val domainThemes = remoteThemes.themes.map { it.toCustomTheme() }
                if (domainThemes.isNotEmpty()) {
                    customThemeStore.saveLocal(domainThemes, remoteThemes.activeCustomThemeId)
                    personalizationManager.applySyncedCustomThemes(domainThemes, remoteThemes.activeCustomThemeId)
                }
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

    val snackbarHostState = remember { SnackbarHostState() }

    Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontal Sub-section Tabs
        val scrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sections.forEach { (id, label) ->
                val isSelected = activeSubSection == id
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                            activeSubSection = id
                        }
                        .testTag("personalization_tab_$id"),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else settingsGroupSurfaceColor(),
                    border = if (isSelected) null else settingsGroupBorder(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else activeSpecialTextSecondary(),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = settingsDividerColor())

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
                    currentThemeLimit = currentThemeLimit,
                    maxThemeLimit = maxThemeLimit,
                    onUpdateSchedule = { enabled, darkMin, lightMin ->
                        coroutineScope.launch {
                            themeScheduleStore.setSchedule(enabled, darkMin, lightMin)
                        }
                    },
                    onSelectBuiltInTheme = { theme ->
                        coroutineScope.launch { themeScheduleStore.suppressForToday() }
                        personalizationManager.setActiveCustomTheme(null)
                        repository.updateTheme(theme)
                        syncCustomThemes(personalizationManager.config.value.customThemes, null)
                    },
                    onSelectCustomTheme = { customTheme ->
                        coroutineScope.launch { themeScheduleStore.suppressForToday() }
                        personalizationManager.setActiveCustomTheme(customTheme.id)
                        syncCustomThemes(personalizationManager.config.value.customThemes, customTheme.id)
                    },
                    onCreateTheme = {
                        val currentLimit = personalizationManager.currentCustomThemeLimit()
                        if (config.customThemes.size >= currentLimit) {
                            themeLimitDialogBounds = currentLimit to personalizationManager.premiumCustomThemeLimit()
                        } else {
                            showCreateThemeDialog = true
                        }
                    },
                    onDuplicateTheme = { theme ->
                        val success = personalizationManager.duplicateCustomTheme(theme.id)
                        if (!success) {
                            themeLimitDialogBounds = personalizationManager.currentCustomThemeLimit() to
                                personalizationManager.premiumCustomThemeLimit()
                        } else {
                            val updated = personalizationManager.config.value
                            syncCustomThemes(updated.customThemes, updated.activeCustomThemeId)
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
                        pendingDeleteTheme = theme
                    },
                    onRestoreDefaults = {
                        personalizationManager.restoreDefaultCustomThemes()
                        val updated = personalizationManager.config.value
                        syncCustomThemes(updated.customThemes, updated.activeCustomThemeId)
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
                    quickReplyLimit = quickRepliesStore.currentLimit(),
                    onQuickReplyLimitReached = {
                        themeLimitDialogBounds = quickRepliesStore.currentLimit() to quickRepliesStore.premiumLimit()
                    },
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
                            val limit = quickRepliesStore.currentLimit()
                            quickRepliesStore.addReply(text, maxAllowed = limit).onFailure { err ->
                                if (err.message?.startsWith("LIMIT_REACHED:") == true) {
                                    themeLimitDialogBounds = limit to quickRepliesStore.premiumLimit()
                                } else {
                                    Toast.makeText(context, err.message ?: "Could not add quick reply", Toast.LENGTH_SHORT).show()
                                }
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
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 8.dp)
    )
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

        CustomThemeEditorDialog(
            theme = targetTheme,
            onDismiss = {
                showCreateThemeDialog = false
                editingTheme = null
            },
            onSave = { updatedTheme ->
                val saved = personalizationManager.saveCustomTheme(updatedTheme)
                if (saved) {
                    personalizationManager.setActiveCustomTheme(updatedTheme.id)
                    val updated = personalizationManager.config.value
                    syncCustomThemes(updated.customThemes, updated.activeCustomThemeId)
                    Toast.makeText(context, "Saved theme: ${updatedTheme.name}", Toast.LENGTH_SHORT).show()
                } else {
                    themeLimitDialogBounds = personalizationManager.currentCustomThemeLimit() to
                        personalizationManager.premiumCustomThemeLimit()
                }
                showCreateThemeDialog = false
                editingTheme = null
            }
        )
    }

    themeLimitDialogBounds?.let { (currentLimit, premiumLimit) ->
        LimitReachedDialog(
            currentLimit = currentLimit,
            premiumLimit = premiumLimit,
            onSeePremium = {
                themeLimitDialogBounds = null
                if (onOpenPremium != null) {
                    onOpenPremium()
                } else {
                    Toast.makeText(
                        context,
                        "Open Settings → Premium to unlock up to $premiumLimit.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = { themeLimitDialogBounds = null }
        )
    }

    pendingDeleteTheme?.let { themeToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTheme = null },
            title = { Text("Delete Custom Theme", fontWeight = FontWeight.Bold) },
            text = { Text("Delete \"${themeToDelete.name}\"? This removes it from your saved custom themes.") },
            confirmButton = {
                Button(
                    onClick = {
                        val wasActiveId = config.activeCustomThemeId
                        personalizationManager.deleteCustomTheme(themeToDelete.id)
                        val updated = personalizationManager.config.value
                        syncCustomThemes(updated.customThemes, updated.activeCustomThemeId)
                        pendingDeleteTheme = null
                        coroutineScope.launch {
                            showUndo(
                                hostState = snackbarHostState,
                                message = "Deleted ${themeToDelete.name}",
                                onUndo = {
                                    personalizationManager.saveCustomTheme(themeToDelete)
                                    if (wasActiveId == themeToDelete.id) {
                                        personalizationManager.setActiveCustomTheme(themeToDelete.id)
                                    }
                                    val restoredCfg = personalizationManager.config.value
                                    syncCustomThemes(restoredCfg.customThemes, restoredCfg.activeCustomThemeId)
                                }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("confirm_delete_custom_theme_btn")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteTheme = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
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
                            val updated = personalizationManager.config.value
                            syncCustomThemes(updated.customThemes, updated.activeCustomThemeId)
                        }
                        showRenameDialogForTheme = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRenameDialogForTheme = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Import Custom Font (Max 2 Slots, TTF/OTF only)
    val fontSlot = showImportFontDialog
    if (fontSlot != null) {
        val slot = fontSlot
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
    currentThemeLimit: Int,
    maxThemeLimit: Int,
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

    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = floatingBottomClearance + 20.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "accessibility_contrast_card") {
            val part4Ctx = LocalContext.current
            val part4Store = remember(part4Ctx) {
                co.znxdnd.echotalk.data.experience.ExperiencePart4Store.getInstance(part4Ctx)
            }
            val part4Toggles by part4Store.toggleStates.collectAsState()
            val hcOn = part4Toggles[co.znxdnd.echotalk.data.experience.Part4ToggleKeys.HIGH_CONTRAST_ACCESSIBILITY] == true
            val ltOn = part4Toggles[co.znxdnd.echotalk.data.experience.Part4ToggleKeys.LARGE_TEXT_ACCESSIBILITY] == true
            SettingsGroupCard(
                modifier = Modifier.testTag("accessibility_contrast_card"),
                tint = AuroraGlassTint.CYAN
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("High contrast mode", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                            Text("Boost text and surface contrast (WCAG AAA)", fontSize = 12.5.sp, color = secondaryInk)
                        }
                        Switch(
                            checked = hcOn,
                            onCheckedChange = {
                                part4Store.setEnabled(co.znxdnd.echotalk.data.experience.Part4ToggleKeys.HIGH_CONTRAST_ACCESSIBILITY, it)
                            },
                            modifier = Modifier.testTag("high_contrast_switch")
                        )
                    }
                    SettingsRowDivider(hasLeadingIcon = false)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Larger accessible text", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                            Text("Increase interface font scale to 1.25x", fontSize = 12.5.sp, color = secondaryInk)
                        }
                        Switch(
                            checked = ltOn,
                            onCheckedChange = {
                                part4Store.setEnabled(co.znxdnd.echotalk.data.experience.Part4ToggleKeys.LARGE_TEXT_ACCESSIBILITY, it)
                            },
                            modifier = Modifier.testTag("large_text_accessibility_switch")
                        )
                    }
                }
            }
        }

        // Light & Dark Schedule Card
        item(key = "theme_schedule_card") {
            SettingsGroupCard(
                modifier = Modifier.testTag("theme_schedule_card"),
                tint = AuroraGlassTint.BLUE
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
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Light & dark schedule",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = primaryInk
                            )
                            Text(
                                text = "Switches between light and dark mode automatically",
                                fontSize = 12.5.sp,
                                color = secondaryInk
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
                                    fontSize = 11.5.sp,
                                    color = secondaryInk,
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
            items(
                items = AppTheme.entries.filter { it.themeGroup() == group && it.isVisibleInPicker() },
                key = { it.name },
                contentType = { "builtin_theme_card" }
            ) { theme ->
                BuiltInThemePreviewCard(
                    theme = theme,
                    isSelected = !isCustomActive && activeTheme == theme,
                    onSelect = { onSelectBuiltInTheme(theme) }
                )
            }
        }

        // Custom Themes Header with reactive Free/Premium tier limits
        item {
            Spacer(modifier = Modifier.height(6.dp))
            val atLimit = config.customThemes.size >= currentThemeLimit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Custom Saved Themes",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (currentThemeLimit < maxThemeLimit) {
                            "${config.customThemes.size} of $currentThemeLimit saved ($maxThemeLimit with Premium)"
                        } else {
                            "${config.customThemes.size} of $currentThemeLimit maximum saved"
                        },
                        fontSize = 10.5.sp,
                        color = if (atLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onRestoreDefaults,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Restore Default", fontSize = 10.5.sp)
                    }

                    Button(
                        onClick = onCreateTheme,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("create_custom_theme_btn")
                    ) {
                        Icon(
                            imageVector = if (atLimit) Icons.Default.Lock else Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (atLimit) "Limit ($currentThemeLimit)" else "New Theme",
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Custom Themes List
        items(config.customThemes, key = { it.id }, contentType = { "custom_theme_card" }) { customTheme ->
            CustomThemePreviewCard(
                customTheme = customTheme,
                isSelected = isCustomActive && config.activeCustomThemeId == customTheme.id,
                onSelect = { onSelectCustomTheme(customTheme) },
                onEdit = { onEditTheme(customTheme) },
                onDuplicate = { onDuplicateTheme(customTheme) },
                onRename = { onRenameTheme(customTheme) },
                onRequestDelete = { onDeleteTheme(customTheme) }
            )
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
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = floatingBottomClearance + 20.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Curated Built-in Fonts (8)",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = secondaryInk
            )
        }

        // 8 Curated Fonts Grid
        items(CuratedFont.entries.toList(), key = { it.name }, contentType = { "curated_font_row" }) { font ->
            val isSelected = config.activeCuratedFont == font
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectCuratedFont(font) },
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else settingsGroupSurfaceColor(),
                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else settingsGroupBorder()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = font.displayName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = font.fontFamily,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else primaryInk
                        )
                        Text(
                            text = "The quick brown fox jumps over the lazy dog",
                            fontSize = 11.5.sp,
                            fontFamily = font.fontFamily,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else secondaryInk
                        )
                    }
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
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
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = secondaryInk
                )
                Text(
                    text = "${config.customFontSlots.size}/2 Imported",
                    fontSize = 11.sp,
                    color = secondaryInk
                )
            }
        }

        listOf(1, 2).forEach { slotIndex ->
            item {
                val slot = config.customFontSlots.find { it.slotIndex == slotIndex }
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (slot != null) "Slot $slotIndex: ${slot.name}" else "Slot $slotIndex: [Empty Slot]",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (slot != null) primaryInk else secondaryInk
                            )
                            Text(
                                text = if (slot != null) slot.filePath else "Supports TTF and OTF files only",
                                fontSize = 11.5.sp,
                                color = secondaryInk
                            )
                        }

                        if (slot != null) {
                            IconButton(onClick = { onRemoveImportedFont(slotIndex) }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove font", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onOpenImportFont(slotIndex) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Import", fontSize = 12.sp)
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
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = secondaryInk
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("85%" to 0.85f, "100%" to 1.0f, "115%" to 1.15f, "125%" to 1.25f).forEach { (label, scale) ->
                    val isSelected = (config.interfaceTextScale - scale).let { it >= -0.01f && it <= 0.01f }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSetTextScale(scale) },
                        color = if (isSelected) MaterialTheme.colorScheme.primary else settingsGroupSurfaceColor(),
                        border = if (isSelected) null else settingsGroupBorder(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else primaryInk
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
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = secondaryInk
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Small (13sp)" to 13f, "Normal (14sp)" to 14f, "Large (16sp)" to 16f, "XL (18sp)" to 18f).forEach { (label, size) ->
                    val isSelected = config.messageTextSizeSp == size
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSetMessageTextSize(size) },
                        color = if (isSelected) MaterialTheme.colorScheme.primary else settingsGroupSurfaceColor(),
                        border = if (isSelected) null else settingsGroupBorder(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)) {
                            Text(
                                text = label,
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else primaryInk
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
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = floatingBottomClearance + 20.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Density Presets
        item {
            Text("Layout Density", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = secondaryInk)
            Text("Adjusts padding and spacing density across lists and cards", fontSize = 11.5.sp, color = secondaryInk)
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
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSetDensity(density) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else settingsGroupSurfaceColor(),
                        border = if (isSelected) null else settingsGroupBorder()
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = density.displayName,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else primaryInk
                            )
                            Text(
                                text = "${(density.paddingMultiplier * 100).toInt()}% padding",
                                fontSize = 9.5.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else secondaryInk
                            )
                        }
                    }
                }
            }
        }

        // Corner Radius Presets
        item {
            Text("Corner Radius", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = secondaryInk)
            Text("Select edge curve radius applied across cards, buttons, and bubbles", fontSize = 11.5.sp, color = secondaryInk)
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
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(corner.radiusDp))
                            .clickable { onSetCornerRadius(corner) },
                        shape = RoundedCornerShape(corner.radiusDp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else settingsGroupSurfaceColor(),
                        border = if (isSelected) null else settingsGroupBorder()
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = corner.displayName,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else primaryInk
                            )
                        }
                    }
                }
            }
        }

        // Animation Levels
        item {
            Text("Motion & Animation Levels", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = secondaryInk)
            Text("Controls transition durations and spring physics", fontSize = 11.5.sp, color = secondaryInk)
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
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSetAnimationLevel(anim) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else settingsGroupSurfaceColor(),
                        border = if (isSelected) null else settingsGroupBorder()
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = anim.displayName,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else primaryInk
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
    quickReplyLimit: Int = QuickRepliesStore.MAX_QUICK_REPLIES,
    onQuickReplyLimitReached: (() -> Unit)? = null,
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

    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = floatingBottomClearance + 20.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Strict Separation Notice Banner
        item(key = "chat_notice_banner") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Public room messages maintain neutral theme styling. Custom DM bubble colors apply strictly to your personal direct messages.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Live Preview Built From Real TelegramChatBubble
        item(key = "chat_live_preview") {
            SettingsGroupCard(
                modifier = Modifier.testTag("chat_appearance_live_preview"),
                tint = AuroraGlassTint.CYAN
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Live preview",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = secondaryInk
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
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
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
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSetDmBubbleColor(color) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(if (isSelected) 2.5.dp else 0.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = "Selected bubble color", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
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
                        text = "Quick replies (${quickReplies.size}/$quickReplyLimit)",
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
                        if (quickReplies.size >= quickReplyLimit) {
                            onQuickReplyLimitReached?.invoke()
                        } else {
                            editingQuickReply = null
                            quickReplyInput = ""
                            showQuickReplyDialog = true
                        }
                    },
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
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    Text(
                        text = "No quick replies yet. Add one to insert it in one tap.",
                        fontSize = 13.sp,
                        color = activeSpecialTextSecondary(),
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(quickReplies, key = { it.id }) { reply ->
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = reply.text,
                            fontSize = 14.sp,
                            color = activeSpecialTextPrimary(),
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

    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = floatingBottomClearance + 20.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // UI Sound Effects Master Switch
        item {
            SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("UI Sound Effects", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                        Text("Enable acoustic feedback for taps, sends, and moves", fontSize = 12.sp, color = secondaryInk)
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
            Text("Sound Profile (4)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = secondaryInk)
        }

        items(SoundProfile.entries.toList(), key = { it.name }, contentType = { "sound_profile_row" }) { profile ->
            val isSelected = config.soundProfile == profile
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        onSetSoundProfile(profile)
                        PoliteSoundSynthesizer.playPopSound()
                    },
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else settingsGroupSurfaceColor(),
                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else settingsGroupBorder()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else primaryInk
                        )
                        Text(
                            text = profile.description,
                            fontSize = 11.5.sp,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else secondaryInk
                        )
                    }
                    IconButton(
                        onClick = {
                            onSetSoundProfile(profile)
                            PoliteSoundSynthesizer.playPoliteSendSound()
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Preview Tone", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Haptic Feedback Master Switch
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Haptic Feedback", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = primaryInk)
                        Text("Vibrational haptic motor responses on gestures", fontSize = 12.sp, color = secondaryInk)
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
            Text("Haptic Intensity", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = secondaryInk)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HapticIntensity.entries.forEach { intensity ->
                    val isSelected = config.hapticIntensity == intensity
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSetHapticIntensity(intensity)
                                if (intensity == HapticIntensity.CRISP_GENTLE) {
                                    EchoHapticManager.getInstance(context).performPixelTick(view)
                                } else {
                                    EchoHapticManager.getInstance(context).performPixelHeavyClick(view)
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else settingsGroupSurfaceColor(),
                        border = if (isSelected) null else settingsGroupBorder()
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
                            Text(
                                text = intensity.displayName,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else primaryInk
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
    val floatingBottomClearance = LocalFloatingBottomBarClearance.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = floatingBottomClearance + 20.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Performance Profiles (3)",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = secondaryInk
            )
            Text(
                text = "Optimizes frame rates, wave visualizers, and battery usage",
                fontSize = 11.5.sp,
                color = secondaryInk
            )
        }

        items(PerformanceMode.entries.toList(), key = { it.name }, contentType = { "perf_mode_row" }) { mode ->
            val isSelected = config.performanceMode == mode
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clip(SettingsCardShape)
                    .clickable { onSetMode(mode) },
                shape = SettingsCardShape,
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else settingsGroupSurfaceColor(),
                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else settingsGroupBorder()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = mode.displayName,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else primaryInk
                        )
                        Text(
                            text = mode.description,
                            fontSize = 12.sp,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else secondaryInk
                        )
                    }
                    if (isSelected) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
