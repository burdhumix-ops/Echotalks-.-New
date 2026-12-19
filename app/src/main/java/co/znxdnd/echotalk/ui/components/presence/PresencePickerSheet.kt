package co.znxdnd.echotalk.ui.components.presence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.presence.PresenceRules
import co.znxdnd.echotalk.data.presence.PresenceState
import co.znxdnd.echotalk.data.presence.PresenceVisibility
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

private data class StatusOption(val value: String, val label: String, val color: Color)
private data class DurationOption(val key: String, val label: String, val minutesProvider: () -> Int?)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PresencePickerSheet(
    initialState: PresenceState,
    onDismiss: () -> Unit,
    onSaved: (PresenceState) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val repo = remember { PresenceRepository.getInstance() }

    var selectedStatus by remember { mutableStateOf(initialState.status.ifBlank { "available" }) }
    var customText by remember { mutableStateOf(initialState.text) }
    var selectedDurationKey by remember { mutableStateOf("until_changed") }
    var selectedVisibility by remember { mutableStateOf(initialState.visibility.ifBlank { "everyone" }) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val statusOptions = remember {
        listOf(
            StatusOption("available", "Available", Color(0xFF22C55E)),
            StatusOption("away", "Away", Color(0xFFF59E0B)),
            StatusOption("busy", "Busy", Color(0xFFEF4444)),
            StatusOption("do_not_disturb", "Do not disturb", Color(0xFF9CA3AF))
        )
    }

    val durationOptions = remember {
        listOf(
            DurationOption("until_changed", "Until I change it") { null },
            DurationOption("1h", "1 hour") { 60 },
            DurationOption("4h", "4 hours") { 240 },
            DurationOption("today", "Today") {
                val now = LocalDateTime.now()
                val endOfDay = now.toLocalDate().plusDays(1).atStartOfDay()
                ChronoUnit.MINUTES.between(now, endOfDay).toInt().coerceIn(1, 1440)
            },
            DurationOption("1w", "1 week") { 10080 }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Set your status",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            statusOptions.forEach { option ->
                val isSelected = selectedStatus == option.value
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { selectedStatus = option.value }
                        .testTag("presence_option_${option.value}")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(option.color.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (option.value == "do_not_disturb") {
                                Icon(
                                    imageVector = Icons.Filled.DarkMode,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(option.color)
                                )
                            }
                        }
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = customText,
                onValueChange = { if (it.length <= PresenceRules.MAX_TEXT_LENGTH) customText = it },
                label = { Text("Status note (optional)") },
                singleLine = true,
                supportingText = {
                    Text("${customText.length}/${PresenceRules.MAX_TEXT_LENGTH}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("presence_custom_text_field")
            )

            Text(
                text = "Clear after",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                durationOptions.forEach { d ->
                    FilterChip(
                        selected = selectedDurationKey == d.key,
                        onClick = { selectedDurationKey = d.key },
                        label = { Text(d.label) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }
            }

            Text(
                text = "Who can see this",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PresenceVisibility.entries.forEach { vis ->
                    FilterChip(
                        selected = selectedVisibility == vis.storedValue,
                        onClick = { selectedVisibility = vis.storedValue },
                        label = { Text(vis.label) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }
            }

            errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    if (saving) return@Button
                    saving = true
                    errorMessage = null
                    val minutes = durationOptions.firstOrNull { it.key == selectedDurationKey }?.minutesProvider?.invoke()
                    scope.launch {
                        val res = repo.presenceSet(
                            status = selectedStatus,
                            text = customText,
                            minutes = minutes,
                            visibility = selectedVisibility
                        )
                        saving = false
                        res.onSuccess {
                            onSaved(
                                PresenceState(
                                    status = selectedStatus,
                                    text = PresenceRules.sanitizeCustomText(customText),
                                    online = true,
                                    visibility = selectedVisibility
                                )
                            )
                            onDismiss()
                        }.onFailure { err ->
                            errorMessage = err.message ?: "Could not update status."
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("presence_save_button")
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Save")
                }
            }
        }
    }
}
