package co.znxdnd.echotalk.ui.components.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.editor.AiFilterSuggestion
import co.znxdnd.echotalk.ui.screens.editor.AiSuggestUiState

/**
 * On-demand AI caption & filter suggestion panel powered by Firebase AI Logic.
 * Only calls Gemini when the user explicitly taps "Get AI Ideas".
 */
@Composable
fun EditorAiSuggestPanel(
    aiState: AiSuggestUiState,
    onRequestSuggestions: (String) -> Unit,
    onApplyCaption: (String) -> Unit,
    onApplyFilter: (AiFilterSuggestion) -> Unit,
    modifier: Modifier = Modifier
) {
    var hint by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("editor_ai_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = hint,
                onValueChange = { hint = it.take(120) },
                placeholder = { Text("Optional mood or vibe…") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("editor_ai_hint_input")
            )
            Button(
                onClick = { onRequestSuggestions(hint) },
                enabled = aiState !is AiSuggestUiState.Loading,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_ai_fetch_btn")
            ) {
                if (aiState is AiSuggestUiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Text(" Ideas")
            }
        }

        when (aiState) {
            AiSuggestUiState.Idle -> {
                Text(
                    text = "Tap Ideas to get caption and filter suggestions for this edit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AiSuggestUiState.Loading -> {
                Text(
                    text = "Thinking of caption and filter ideas…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            is AiSuggestUiState.Error -> {
                Text(
                    text = aiState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("editor_ai_error")
                )
            }
            is AiSuggestUiState.Success -> {
                if (aiState.data.captions.isNotEmpty()) {
                    Text("Captions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(aiState.data.captions) { cap ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onApplyCaption(cap) }
                                    .testTag("editor_ai_caption_chip")
                            ) {
                                Text(
                                    text = cap,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
                if (aiState.data.filters.isNotEmpty()) {
                    Text("Filters", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(aiState.data.filters, key = { it.filterId }) { filter ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onApplyFilter(filter) }
                                    .testTag("editor_ai_filter_chip_${filter.filterId}")
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "${filter.label} (${filter.intensity}%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (filter.reason.isNotBlank()) {
                                        Text(
                                            text = filter.reason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
