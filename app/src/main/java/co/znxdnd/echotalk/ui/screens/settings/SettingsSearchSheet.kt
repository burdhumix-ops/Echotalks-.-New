package co.znxdnd.echotalk.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import co.znxdnd.echotalk.ui.components.EchoGlassSearchField
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary

@Composable
fun SettingsSearchSheet(
    onSelectEntry: (SettingsSearchEntry) -> Unit,
    modifier: Modifier = Modifier,
    queryOverride: String? = null,
    onQueryOverrideChange: ((String) -> Unit)? = null,
    isAdmin: Boolean = false,
    onSelectRegistryEntry: ((SettingsRegistryEntry) -> Unit)? = null
) {
    var localQuery by remember { mutableStateOf("") }
    val query = queryOverride ?: localQuery
    val updateQuery: (String) -> Unit = { newValue ->
        if (onQueryOverrideChange != null) {
            onQueryOverrideChange(newValue)
        } else {
            localQuery = newValue
        }
    }
    val registryResults = remember(query, isAdmin, onSelectRegistryEntry) {
        if (onSelectRegistryEntry != null) SettingsRegistry.search(query, isAdmin) else emptyList()
    }
    val legacyResults = remember(query, onSelectRegistryEntry) {
        if (onSelectRegistryEntry == null) SettingsSearchIndex.search(query) else emptyList()
    }
    val surfaceColor = settingsGroupSurfaceColor(AuroraGlassTint.CYAN)
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EchoGlassSearchField(
            query = query,
            onQueryChange = updateQuery,
            placeholder = "Search settings",
            containerColor = surfaceColor,
            textColor = primaryInk,
            placeholderColor = secondaryInk,
            testTag = "settings_search_input"
        )

        if (query.trim().isNotEmpty()) {
            val hasResults = if (onSelectRegistryEntry != null) registryResults.isNotEmpty() else legacyResults.isNotEmpty()
            if (!hasResults) {
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    Text(
                        text = "No matching setting found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryInk,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else if (onSelectRegistryEntry != null) {
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    registryResults.forEachIndexed { index, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable {
                                    updateQuery("")
                                    onSelectRegistryEntry(entry)
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = entry.section.title,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.title,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = primaryInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.description,
                                    fontSize = 12.sp,
                                    color = secondaryInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = secondaryInk.copy(alpha = 0.65f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (index < registryResults.lastIndex) {
                            SettingsRowDivider(hasLeadingIcon = true)
                        }
                    }
                }
            } else {
                SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                    legacyResults.forEachIndexed { index, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clickable {
                                    updateQuery("")
                                    onSelectEntry(entry)
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = entry.sectionName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = entry.title,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = primaryInk
                                )
                                Text(
                                    text = entry.explanation,
                                    fontSize = 12.sp,
                                    color = secondaryInk
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = secondaryInk.copy(alpha = 0.65f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (index < legacyResults.lastIndex) {
                            SettingsRowDivider(hasLeadingIcon = false)
                        }
                    }
                }
            }
        }
    }
}
