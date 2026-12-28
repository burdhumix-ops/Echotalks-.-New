package co.znxdnd.echotalk.ui.screens.experience

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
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
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperiencePart4Store
import co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository
import co.znxdnd.echotalk.data.experience.ExperienceToggleGroup
import co.znxdnd.echotalk.data.experience.Part4ToggleKeys
import co.znxdnd.echotalk.ui.components.part4.Part4LittleThingsToggleRow
import co.znxdnd.echotalk.ui.screens.settings.SettingsCenteredTopAppBar
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsRowDivider
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionCaption
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionTitle
import co.znxdnd.echotalk.ui.screens.settings.settingsGroupSurfaceColor
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.SpecialArtworkBackground
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import kotlinx.coroutines.launch

/**
 * "Little things" personal experience switches screen.
 * Grouped under Connections, Conversations, Appreciation, Discover, and Look.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperienceSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repo = remember(context) { ExperienceSettingsRepository.getInstance(context) }
    val toggles by repo.toggles.collectAsState()
    val part4Store = remember(context) { ExperiencePart4Store.getInstance(context) }
    val part4Toggles by part4Store.toggleStates.collectAsState()
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
        repo.load()
    }

    val themeColors = ThemeManager.colors
    val cardColor = settingsGroupSurfaceColor(AuroraGlassTint.CYAN)
    val primaryText = activeSpecialTextPrimary()
    val secondaryText = activeSpecialTextSecondary()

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
            modifier = Modifier
                .fillMaxSize()
                .testTag("little_things_screen"),
            containerColor = echoScaffoldContainerColor(),
            topBar = {
                SettingsCenteredTopAppBar(
                    title = "Little things",
                    onNavigateBack = onBack,
                    backContentDescription = "Back",
                    backButtonTestTag = "little_things_back_btn"
                )
            }
        ) { padding ->
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 12 }
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SettingsSectionCaption(
                            text = "Choose which quiet touches appear for you. Turning a switch off hides it here and asks the server to decline matching requests."
                        )
                    }

                    ExperienceToggleGroup.entries.forEach { group ->
                        val rows = ExperienceFeatureRules.togglesByGroup(group)
                        item(key = "group_${group.name}") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SettingsSectionTitle(title = group.title)
                                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                                    rows.forEachIndexed { index, meta ->
                                        val checked = ExperienceFeatureRules.isEnabled(toggles, meta.key)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 56.dp)
                                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                                .testTag("little_things_row_${meta.key}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = meta.label,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = primaryText
                                                )
                                                Text(
                                                    text = meta.explanation,
                                                    fontSize = 12.sp,
                                                    lineHeight = 16.sp,
                                                    color = secondaryText
                                                )
                                            }
                                            Switch(
                                                checked = checked,
                                                onCheckedChange = { next ->
                                                    scope.launch {
                                                        repo.save(mapOf(meta.key to next))
                                                    }
                                                },
                                                modifier = Modifier.testTag("little_things_switch_${meta.key}")
                                            )
                                        }
                                        if (index < rows.lastIndex) {
                                            SettingsRowDivider(hasLeadingIcon = false)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "group_part4_optional") {
                        SettingsSectionTitle(
                            title = "Calm reflections & accessibility (Off by default)",
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Part4ToggleKeys.allMeta.forEach { meta ->
                        item(key = "part4_${meta.key}") {
                            Part4LittleThingsToggleRow(
                                key = meta.key,
                                checked = part4Toggles[meta.key] ?: false,
                                cardColor = cardColor,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                onCheckedChange = { next ->
                                    part4Store.setEnabled(meta.key, next)
                                }
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}
