package co.znxdnd.echotalk.ui.screens.experience

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperiencePart4Store
import co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository
import co.znxdnd.echotalk.data.experience.ExperienceToggleGroup
import co.znxdnd.echotalk.data.experience.Part4ToggleKeys
import co.znxdnd.echotalk.ui.components.part4.Part4LittleThingsToggleRow
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.specialCardTint
import co.znxdnd.echotalk.ui.theme.specialScreenBackground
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

    val screenBg = specialScreenBackground(MaterialTheme.colorScheme.background)
    val isSpecial = activeSpecialPalette() != null
    val cardColor = if (isSpecial) specialCardTint() else MaterialTheme.colorScheme.surfaceVariant
    val primaryText = activeSpecialTextPrimary()
    val secondaryText = activeSpecialTextSecondary()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("little_things_screen"),
        containerColor = screenBg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Little things",
                        color = primaryText,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("little_things_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = primaryText
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = screenBg,
                    titleContentColor = primaryText
                )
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = "Choose which quiet touches appear for you. Turning a switch off hides it here and asks the server to decline matching requests.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryText,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }

                ExperienceToggleGroup.entries.forEach { group ->
                    val rows = ExperienceFeatureRules.togglesByGroup(group)
                    item(key = "group_${group.name}") {
                        Text(
                            text = group.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                        )
                    }
                    rows.forEach { meta ->
                        item(key = meta.key) {
                            val checked = ExperienceFeatureRules.isEnabled(toggles, meta.key)
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = cardColor,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("little_things_row_${meta.key}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = meta.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = primaryText
                                        )
                                        Text(
                                            text = meta.explanation,
                                            style = MaterialTheme.typography.bodySmall,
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
                            }
                        }
                    }
                }

                item(key = "group_part4_optional") {
                    Text(
                        text = "Calm reflections & accessibility (Off by default)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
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

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}
