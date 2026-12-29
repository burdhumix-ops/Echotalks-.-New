package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.Instant

/** Pure filtering, sorting, and density rules for shared media tools (Sections 14.6, 14.7 & 19). */
object SharedMediaToolRules {
    val DENSITY_CHOICES = listOf(2, 3, 4)

    fun nextDensity(current: Int): Int = when (current) {
        2 -> 3
        3 -> 4
        else -> 2
    }

    fun filterByQuery(items: List<SharedMediaItem>, query: String): List<SharedMediaItem> {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return items
        return items.filter { item ->
            item.title.lowercase().contains(clean) || item.url.lowercase().contains(clean)
        }
    }

    fun toIsoBefore(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).toString()

    /** Photo history newest-first ordering (Section 14.6). */
    fun newestFirst(urls: List<String>): List<String> = urls.asReversed()

    /** Owner-only media stats line under tabs (Section 14.7). */
    fun formatOwnerMediaStats(photoCount: Int, songCount: Int, momentCount: Int): String =
        "$photoCount photos · $songCount songs · $momentCount moments"
}

/** Compact toolbar for shared media tabs: search, Jump-to-date calendar, and 2/3/4 grid density toggle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedMediaToolbar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    gridColumns: Int,
    onCycleGridColumns: () -> Unit,
    onJumpToDateIso: (String) -> Unit,
    showDatePickerButton: Boolean,
    showDensityToggle: Boolean,
    modifier: Modifier = Modifier
) {
    var showDatePicker by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ProfileUiTokens.PageMargin)
            .testTag("shared_media_toolbar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space4)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = if (searchQuery.isNotBlank()) {
                {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(ProfileUiTokens.TabPillRadius),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("shared_media_search_input")
        )
        if (showDatePickerButton) {
            IconButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("shared_media_date_btn")
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = "Jump to date")
            }
        }
        if (showDensityToggle) {
            IconButton(
                onClick = onCycleGridColumns,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("shared_media_density_btn")
            ) {
                Icon(Icons.Default.GridView, contentDescription = "Switch grid to ${SharedMediaToolRules.nextDensity(gridColumns)} columns")
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onJumpToDateIso(SharedMediaToolRules.toIsoBefore(it)) }
                        showDatePicker = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("shared_media_date_confirm")
                ) {
                    Text("Go")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

/** Owner-only compact media counts line under the tabs (Section 14.7). */
@Composable
fun OwnerMediaStatsLine(
    photoCount: Int,
    songCount: Int,
    momentCount: Int,
    modifier: Modifier = Modifier
) {
    Text(
        text = SharedMediaToolRules.formatOwnerMediaStats(photoCount, songCount, momentCount),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ProfileUiTokens.PageMargin)
            .testTag("owner_media_stats_line")
    )
}

/** Context menu for long-pressed shared media items (Sections 14.6, 14.10 & 19.4). */
@Composable
fun SharedMediaItemMenu(
    expanded: Boolean,
    isOwnPhoto: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onForward: () -> Unit,
    onOpenInChat: (() -> Unit)? = null,
    onSetAsMainPhoto: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    Box {
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            if (isOwnPhoto && onSetAsMainPhoto != null) {
                DropdownMenuItem(
                    text = { Text("Set as main photo") },
                    onClick = { onDismiss(); onSetAsMainPhoto() },
                    modifier = Modifier.testTag("shared_item_set_main_photo")
                )
            }
            DropdownMenuItem(
                text = { Text(if (isOwnPhoto) "Save" else "Save to Saved messages") },
                onClick = { onDismiss(); onSave() },
                modifier = Modifier.testTag("shared_item_save")
            )
            DropdownMenuItem(
                text = { Text("Forward") },
                onClick = { onDismiss(); onForward() },
                modifier = Modifier.testTag("shared_item_forward")
            )
            if (!isOwnPhoto && onOpenInChat != null) {
                DropdownMenuItem(
                    text = { Text("Open in chat") },
                    onClick = { onDismiss(); onOpenInChat() },
                    modifier = Modifier.testTag("shared_item_open_in_chat")
                )
            }
            if (isOwnPhoto && onDelete != null) {
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    onClick = { onDismiss(); onDelete() },
                    modifier = Modifier.testTag("shared_item_delete")
                )
            }
        }
    }
}
