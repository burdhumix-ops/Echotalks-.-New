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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.components.design.ESecondaryButton
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionTitle
import co.znxdnd.echotalk.ui.screens.settings.settingsDividerColor
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor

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
    val secondaryInk = activeSpecialTextSecondary()

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("nav_editor_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "nav_preview") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionTitle(title = "Live preview")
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
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nav_editor_message")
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

            item(key = "nav_appearance_group") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionTitle(title = "Appearance")
                    SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Bar size",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = secondaryInk
                                )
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

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Bar style",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = secondaryInk
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    NavBarStyle.entries.forEachIndexed { index, styleOption ->
                                        SegmentedButton(
                                            selected = draft.navBarStyle() == styleOption,
                                            onClick = {
                                                onDraftChange(NavRules.setStyle(draft, styleOption))
                                                onMessage(null)
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = NavBarStyle.entries.size
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = EchoSpacing.minTouchTarget)
                                                .testTag("nav_style_${styleOption.name.lowercase()}")
                                        ) {
                                            Text(styleOption.label)
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Tab labels",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = secondaryInk
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    NavLabelMode.entries.forEachIndexed { index, modeOption ->
                                        SegmentedButton(
                                            selected = draft.navLabelMode() == modeOption,
                                            onClick = {
                                                onDraftChange(NavRules.setLabelMode(draft, modeOption))
                                                onMessage(null)
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = NavLabelMode.entries.size
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = EchoSpacing.minTouchTarget)
                                                .testTag("nav_label_mode_${modeOption.name.lowercase()}")
                                        ) {
                                            Text(modeOption.label, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "nav_items_header") {
                SettingsSectionTitle(title = "Destinations")
            }

            itemsIndexed(draft.items, key = { _, item -> item.id }) { index, item ->
                val spec = specs[item.id] ?: return@itemsIndexed
                SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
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
                        onClick = {
                            onResetDraft()
                            onMessage(null)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("nav_editor_reset_button")
                    )
                    EPrimaryButton(
                        text = "Apply",
                        onClick = onApply,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("nav_editor_apply_button")
                    )
                }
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
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.DragHandle,
                contentDescription = "Drag to reorder ${spec.label}",
                tint = secondaryInk,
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
            Spacer(Modifier.width(10.dp))
            Text(
                text = spec.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = primaryInk,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onMoveUp,
                enabled = index > 0,
                modifier = Modifier
                    .size(EchoSpacing.minTouchTarget)
                    .testTag("nav_move_up_${item.id}")
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move ${spec.label} up")
            }
            IconButton(
                onClick = onMoveDown,
                enabled = index < count - 1,
                modifier = Modifier
                    .size(EchoSpacing.minTouchTarget)
                    .testTag("nav_move_down_${item.id}")
            ) {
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
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            spec.variants.forEach { variant ->
                val isSelected = item.iconKey == variant.key ||
                    (spec.variants.none { it.key == item.iconKey } && variant == spec.variants.first())
                Surface(
                    onClick = { onIconChange(variant.key) },
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .size(EchoSpacing.minTouchTarget)
                        .testTag("nav_icon_${item.id}_${variant.key}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = variant.selected,
                            contentDescription = "${spec.label} ${variant.label} icon",
                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else primaryInk,
                            modifier = Modifier.size(20.dp)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .size(12.dp)
                            )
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
