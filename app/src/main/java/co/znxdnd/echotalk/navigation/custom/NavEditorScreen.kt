package co.znxdnd.echotalk.navigation.custom

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.design.ECardSurface
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.components.design.ESecondaryButton
import co.znxdnd.echotalk.ui.components.design.ESectionHeader
import co.znxdnd.echotalk.ui.theme.EchoSpacing

data class NavEditorState(
    val saved: NavLayoutPref,
    val draft: NavLayoutPref
) {
    val isDirty: Boolean get() = saved != draft

    fun withDraft(next: NavLayoutPref): NavEditorState = copy(draft = next)
    fun applied(): NavEditorState = copy(saved = draft)
}

@Composable
fun NavEditorContent(
    state: NavEditorState,
    specs: Map<String, NavTabSpec>,
    message: String?,
    onDraftChange: (NavLayoutPref) -> Unit,
    onMessage: (String?) -> Unit,
    onResetDraft: () -> Unit,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draft = state.draft
    val selectedPreviewId = draft.items.firstOrNull { it.visible }?.id ?: NavRules.SETTINGS_ID

    Column(modifier = modifier.fillMaxSize().testTag("nav_editor_screen")) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(EchoSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(EchoSpacing.md)
        ) {
            item(key = "nav_preview") {
                Column(verticalArrangement = Arrangement.spacedBy(EchoSpacing.xs)) {
                    ESectionHeader(title = "Live preview")
                    EchoNavBar(
                        layout = draft,
                        specs = specs,
                        selectedId = selectedPreviewId,
                        onSelect = {},
                        onMore = {}
                    )
                }
            }

            if (!message.isNullOrBlank()) {
                item(key = "nav_editor_message") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth().testTag("nav_editor_message")
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(EchoSpacing.md)
                        )
                    }
                }
            }

            item(key = "nav_size_selector") {
                Column(verticalArrangement = Arrangement.spacedBy(EchoSpacing.xs)) {
                    ESectionHeader(title = "Bar size")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        NavSize.entries.forEachIndexed { index, sizeOption ->
                            SegmentedButton(
                                selected = draft.navSize() == sizeOption,
                                onClick = {
                                    onDraftChange(draft.copy(size = sizeOption.name))
                                    onMessage(null)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = NavSize.entries.size
                                ),
                                modifier = Modifier
                                    .heightIn(min = EchoSpacing.minTouchTarget)
                                    .testTag("nav_size_${sizeOption.name.lowercase()}")
                            ) {
                                Text(sizeOption.label)
                            }
                        }
                    }
                }
            }

            item(key = "nav_items_header") {
                ESectionHeader(title = "Destinations")
            }

            itemsIndexed(draft.items, key = { _, item -> item.id }) { index, item ->
                val spec = specs[item.id] ?: return@itemsIndexed
                ECardSurface(modifier = Modifier.fillMaxWidth()) {
                    NavItemEditorRow(
                        index = index,
                        count = draft.items.size,
                        item = item,
                        spec = spec,
                        onVisibleChange = { nextVisible ->
                            val updated = NavRules.setVisible(draft, item.id, nextVisible)
                            if (updated == draft && !nextVisible && item.id != NavRules.SETTINGS_ID) {
                                onMessage(NavRules.MIN_VISIBLE_MESSAGE)
                            } else {
                                onMessage(null)
                                onDraftChange(updated)
                            }
                        },
                        onIconChange = { key ->
                            onMessage(null)
                            onDraftChange(NavRules.setIcon(draft, item.id, key))
                        },
                        onMoveUp = {
                            onMessage(null)
                            onDraftChange(NavRules.move(draft, index, index - 1))
                        },
                        onMoveDown = {
                            onMessage(null)
                            onDraftChange(NavRules.move(draft, index, index + 1))
                        },
                        onDragStep = { delta ->
                            onMessage(null)
                            onDraftChange(NavRules.move(draft, index, index + delta))
                        }
                    )
                }
            }
        }

        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = EchoSpacing.lg, vertical = EchoSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
            ) {
                ESecondaryButton(
                    text = "Reset",
                    onClick = {
                        onResetDraft()
                        onMessage(null)
                    },
                    modifier = Modifier.weight(1f).testTag("nav_editor_reset_button")
                )
                EPrimaryButton(
                    text = "Apply",
                    onClick = onApply,
                    modifier = Modifier.weight(1f).testTag("nav_editor_apply_button")
                )
            }
        }
    }
}

@Composable
fun NavItemEditorRow(
    index: Int,
    count: Int,
    item: NavItemPref,
    spec: NavTabSpec,
    onVisibleChange: (Boolean) -> Unit,
    onIconChange: (String) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragStep: (Int) -> Unit
) {
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 64.dp.toPx() }
    var dragged by remember { mutableFloatStateOf(0f) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = EchoSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.DragHandle,
                contentDescription = "Drag to reorder ${spec.label}",
                modifier = Modifier
                    .size(EchoSpacing.minTouchTarget)
                    .padding(12.dp)
                    .pointerInput(index, count) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragged = 0f },
                            onDrag = { change, amount ->
                                change.consume()
                                dragged += amount.y
                                if (dragged > rowHeightPx * 0.6f && index < count - 1) {
                                    onDragStep(+1)
                                    dragged -= rowHeightPx
                                } else if (dragged < -rowHeightPx * 0.6f && index > 0) {
                                    onDragStep(-1)
                                    dragged += rowHeightPx
                                }
                            }
                        )
                    }
            )
            Icon(
                imageVector = spec.iconFor(item.iconKey, selected = true),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(EchoSpacing.sm))
            Text(spec.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            IconButton(onClick = onMoveUp, enabled = index > 0, modifier = Modifier.size(EchoSpacing.minTouchTarget).testTag("nav_move_up_${item.id}")) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move ${spec.label} up")
            }
            IconButton(onClick = onMoveDown, enabled = index < count - 1, modifier = Modifier.size(EchoSpacing.minTouchTarget).testTag("nav_move_down_${item.id}")) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move ${spec.label} down")
            }
            Switch(
                checked = item.visible,
                onCheckedChange = onVisibleChange,
                enabled = item.id != NavRules.SETTINGS_ID,
                modifier = Modifier
                    .semantics { contentDescription = "Show ${spec.label}" }
                    .testTag("nav_visible_switch_${item.id}")
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = EchoSpacing.lg, end = EchoSpacing.lg, bottom = EchoSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
        ) {
            spec.variants.forEach { variant ->
                val isSelected = item.iconKey == variant.key ||
                    (spec.variants.none { it.key == item.iconKey } && variant == spec.variants.first())
                Surface(
                    onClick = { onIconChange(variant.key) },
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .size(EchoSpacing.minTouchTarget)
                        .testTag("nav_icon_${item.id}_${variant.key}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(variant.selected, contentDescription = "${spec.label} ${variant.label} icon", modifier = Modifier.size(20.dp))
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).size(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DiscardNavChangesDialog(
    onDiscard: () -> Unit,
    onKeepEditing: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = { Text("Discard your changes?") },
        text = { Text("Your navigation bar edits haven't been applied yet.") },
        confirmButton = {
            TextButton(onClick = onDiscard, modifier = Modifier.testTag("nav_discard_confirm")) {
                Text("Discard")
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing, modifier = Modifier.testTag("nav_keep_editing")) {
                Text("Keep editing")
            }
        }
    )
}
