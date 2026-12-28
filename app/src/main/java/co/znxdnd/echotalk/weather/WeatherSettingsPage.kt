package co.znxdnd.echotalk.weather

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.companion.identity.CompanionIdentity
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.components.design.ESecondaryButton
import co.znxdnd.echotalk.ui.motion.EchoMotion
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion
import co.znxdnd.echotalk.ui.screens.settings.SettingsCardShape
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupedSwitchRow
import co.znxdnd.echotalk.ui.screens.settings.SettingsRowDivider
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionTitle
import co.znxdnd.echotalk.ui.screens.settings.settingsDividerColor
import co.znxdnd.echotalk.ui.screens.settings.settingsGroupBorder
import co.znxdnd.echotalk.ui.screens.settings.settingsGroupSurfaceColor
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable
data class WeatherPrefs(
    val enabled: Set<String> = WeatherKind.entries.map { it.name }.toSet(),
    val intensity: String = "NORMAL",
    val companionReacts: Boolean = true,
    val pauseInBatterySaver: Boolean = true
) {
    fun enabledKinds(): Set<WeatherKind> =
        enabled.mapNotNull { name -> runCatching { WeatherKind.valueOf(name) }.getOrNull() }.toSet()

    fun intensityValue(): EffectIntensity =
        runCatching { EffectIntensity.valueOf(intensity) }.getOrDefault(EffectIntensity.NORMAL)

    fun withKindEnabled(kind: WeatherKind, isEnabled: Boolean): WeatherPrefs =
        copy(enabled = if (isEnabled) enabled + kind.name else enabled - kind.name)

    fun withIntensity(value: EffectIntensity): WeatherPrefs =
        copy(intensity = value.name)
}

data class WeatherEditorState(
    val saved: WeatherPrefs,
    val draft: WeatherPrefs
) {
    val isDirty: Boolean get() = saved != draft
    fun withDraft(next: WeatherPrefs): WeatherEditorState = copy(draft = next)
    fun applied(): WeatherEditorState = copy(saved = draft)
}

@Composable
fun WeatherSettingsContent(
    prefs: WeatherPrefs,
    onPrefsChange: (WeatherPrefs) -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    onResetDraft: (() -> Unit)? = null,
    onApply: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    val reduceMotion = rememberReduceMotion()
    val tier = remember(context) { deviceTier(context) }
    var previewKind by remember {
        mutableStateOf(prefs.enabledKinds().firstOrNull() ?: WeatherKind.SNOW)
    }
    var previewBurstKey by remember { mutableIntStateOf(0) }
    var isTestingPreview by remember { mutableStateOf(false) }

    LaunchedEffect(previewBurstKey) {
        if (previewBurstKey > 0) {
            isTestingPreview = true
            delay(3200L)
            isTestingPreview = false
        }
    }

    val pulseAlpha = rememberPulseAlpha(active = isTestingPreview && !reduceMotion)

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("weather_settings_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "weather_preview") {
                Surface(
                    shape = SettingsCardShape,
                    color = settingsGroupSurfaceColor(AuroraGlassTint.BLUE),
                    border = settingsGroupBorder(AuroraGlassTint.BLUE),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .testTag("weather_preview_card")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Crossfade(
                            targetState = previewKind to previewBurstKey,
                            animationSpec = tween(EchoMotion.BASE_MS),
                            label = "weatherPreview"
                        ) { (kind, _) ->
                            WeatherOverlay(
                                kind = kind,
                                intensity = prefs.intensityValue(),
                                reduceMotion = reduceMotion,
                                batterySaver = false,
                                tier = tier,
                                overrideParticleCount = if (isTestingPreview) 32 else 20
                            )
                        }
                        Surface(
                            shape = EchoRadius.chipShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                                .graphicsLayer {
                                    alpha = if (isTestingPreview && !reduceMotion) pulseAlpha else 1f
                                }
                        ) {
                            Text(
                                text = if (isTestingPreview) {
                                    "${previewKind.emoji} Playing ${previewKind.displayName} preview…"
                                } else {
                                    "${previewKind.emoji} ${previewKind.displayName} preview"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            item(key = "weather_test_button_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ESecondaryButton(
                        text = if (isTestingPreview) "Replay ${previewKind.displayName}" else "Test weather",
                        onClick = { previewBurstKey++ },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weather_test_button")
                    )
                    AnimatedVisibility(visible = isTestingPreview) {
                        Surface(
                            shape = EchoRadius.chipShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .graphicsLayer {
                                    alpha = if (!reduceMotion) pulseAlpha else 1f
                                }
                                .testTag("weather_testing_chip")
                        ) {
                            Text(
                                text = "Live",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (!message.isNullOrBlank()) {
                item(key = "weather_editor_message") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weather_editor_message")
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            item(key = "weather_intensity") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionTitle(title = "Effect intensity")
                    SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                        Box(modifier = Modifier.padding(14.dp)) {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                EffectIntensity.entries.forEachIndexed { index, option ->
                                    val isSelected = prefs.intensityValue() == option
                                    SegmentedButton(
                                        selected = isSelected,
                                        onClick = { onPrefsChange(prefs.withIntensity(option)) },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = EffectIntensity.entries.size
                                        ),
                                        border = if (isSelected) {
                                            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                        } else {
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        },
                                        modifier = Modifier
                                            .heightIn(min = EchoSpacing.minTouchTarget)
                                            .semantics {
                                                stateDescription = if (isSelected) "Selected" else "Not selected"
                                            }
                                            .testTag("weather_intensity_${option.name.lowercase()}")
                                    ) {
                                        Text(option.label)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "weather_toggles_header") {
                SettingsSectionTitle(title = "Effects")
            }

            items(WeatherKind.entries, key = { it.name }) { kind ->
                val checked = kind in prefs.enabledKinds()
                SettingsGroupCard(
                    modifier = Modifier
                        .clickable { previewKind = kind }
                        .testTag("weather_row_${kind.name.lowercase()}"),
                    tint = AuroraGlassTint.CYAN
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(kind.emoji, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = kind.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = primaryInk
                            )
                            Text(
                                text = kind.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryInk
                            )
                        }
                        Switch(
                            checked = checked,
                            onCheckedChange = { enabled ->
                                previewKind = kind
                                onPrefsChange(prefs.withKindEnabled(kind, enabled))
                            },
                            modifier = Modifier
                                .heightIn(min = EchoSpacing.minTouchTarget)
                                .semantics { contentDescription = "Toggle ${kind.displayName} effect" }
                                .testTag("weather_switch_${kind.name.lowercase()}")
                        )
                    }
                }
            }

            item(key = "weather_behavior_group") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionTitle(title = "Reactions & Power")
                    SettingsGroupCard(tint = AuroraGlassTint.VIOLET) {
                        SettingsGroupedSwitchRow(
                            title = "${CompanionIdentity.DISPLAY_NAME} reacts to weather",
                            subtitle = "Play expressive weather reactions inside empty space",
                            checked = prefs.companionReacts,
                            onCheckedChange = { onPrefsChange(prefs.copy(companionReacts = it)) },
                            switchTestTag = "weather_aiden_reacts_switch"
                        )
                        SettingsRowDivider(hasLeadingIcon = false)
                        SettingsGroupedSwitchRow(
                            title = "Pause in battery saver",
                            subtitle = "Pause weather effects while battery saver is active",
                            checked = prefs.pauseInBatterySaver,
                            onCheckedChange = { onPrefsChange(prefs.copy(pauseInBatterySaver = it)) },
                            switchTestTag = "weather_pause_battery_saver_switch"
                        )
                    }
                }
            }
        }

        if (onResetDraft != null && onApply != null) {
            Surface(
                color = echoScaffoldContainerColor(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 0.5.dp, color = settingsDividerColor())
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ESecondaryButton(
                            text = "Reset",
                            onClick = onResetDraft,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("weather_editor_reset_button")
                        )
                        EPrimaryButton(
                            text = "Apply",
                            onClick = onApply,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("weather_editor_apply_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberPulseAlpha(active: Boolean): Float {
    if (!active) return 1f
    val pulseTransition = rememberInfiniteTransition(label = "weatherPulse")
    val alpha by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    return alpha
}

@Composable
fun DiscardWeatherChangesDialog(
    onDiscard: () -> Unit,
    onKeepEditing: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = { Text("Discard your changes?") },
        text = { Text("Your weather effect edits haven't been applied yet.") },
        confirmButton = {
            TextButton(onClick = onDiscard, modifier = Modifier.testTag("weather_discard_confirm")) {
                Text("Discard")
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing, modifier = Modifier.testTag("weather_keep_editing")) {
                Text("Keep editing")
            }
        }
    )
}
