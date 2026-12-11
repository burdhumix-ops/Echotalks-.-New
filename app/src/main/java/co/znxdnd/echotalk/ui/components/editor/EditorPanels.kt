package co.znxdnd.echotalk.ui.components.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.image.AspectPreset
import co.znxdnd.echotalk.image.ColorAdjustments
import co.znxdnd.echotalk.image.EditorBrushStyle
import co.znxdnd.echotalk.image.EditorTextOverlay
import co.znxdnd.echotalk.image.FilterPreset
import co.znxdnd.echotalk.image.TextOverlayStyle
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.theme.EchoElevation
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.utils.EchoHapticManager
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun rememberEditorInkPalette(): List<Color> {
    val cs = MaterialTheme.colorScheme
    val tokens = ThemeManager.tokens
    return remember(cs, tokens) {
        listOf(
            Color.White,
            cs.primary,
            cs.secondary,
            cs.tertiary,
            tokens.info,
            tokens.success,
            tokens.warning,
            tokens.error
        ).distinct()
    }
}

@Composable
fun EditorTopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    isComparing: Boolean,
    showHistogram: Boolean,
    isExporting: Boolean,
    hasSource: Boolean,
    onClose: () -> Unit,
    onComparePressChanged: (Boolean) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetAll: () -> Unit,
    onToggleHistogram: () -> Unit,
    onSaveToGallery: () -> Unit,
    onPickPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val view = LocalView.current
    val haptic = remember(context) { EchoHapticManager.getInstance(context) }
    var showMenu by remember { mutableStateOf(false) }

    val cs = MaterialTheme.colorScheme
    val tokens = ThemeManager.tokens

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = EchoRadius.cardShape,
        color = cs.surfaceVariant.copy(alpha = 0.72f),
        tonalElevation = EchoElevation.subtle,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EchoSpacing.xs, vertical = EchoSpacing.xxs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { if (!isExporting) onClose() },
                modifier = Modifier
                    .size(EchoSpacing.minTouchTarget)
                    .testTag("photo_editor_close")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close editor",
                    tint = cs.onSurface
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(EchoSpacing.xxs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(EchoSpacing.minTouchTarget)
                        .clip(CircleShape)
                        .background(
                            if (isComparing) tokens.success.copy(alpha = 0.22f)
                            else Color.Transparent
                        )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    onComparePressChanged(true)
                                    haptic.performPixelLowTick(view)
                                    tryAwaitRelease()
                                    onComparePressChanged(false)
                                }
                            )
                        }
                        .testTag("photo_editor_compare"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Compare,
                        contentDescription = "Hold to compare",
                        tint = if (isComparing) tokens.success else cs.onSurface
                    )
                }

                IconButton(
                    onClick = onUndo,
                    enabled = canUndo && !isExporting,
                    modifier = Modifier
                        .size(EchoSpacing.minTouchTarget)
                        .testTag("photo_editor_undo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (canUndo) cs.onSurface else cs.onSurface.copy(alpha = 0.32f)
                    )
                }

                IconButton(
                    onClick = onRedo,
                    enabled = canRedo && !isExporting,
                    modifier = Modifier
                        .size(EchoSpacing.minTouchTarget)
                        .testTag("photo_editor_redo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (canRedo) cs.onSurface else cs.onSurface.copy(alpha = 0.32f)
                    )
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        enabled = !isExporting,
                        modifier = Modifier
                            .size(EchoSpacing.minTouchTarget)
                            .testTag("photo_editor_more_menu")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More editor options",
                            tint = cs.onSurface
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Reset All") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = null,
                                    tint = tokens.error
                                )
                            },
                            onClick = {
                                showMenu = false
                                onResetAll()
                            },
                            modifier = Modifier.testTag("photo_editor_reset")
                        )
                        DropdownMenuItem(
                            text = { Text("Histogram") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Equalizer,
                                    contentDescription = null,
                                    tint = if (showHistogram) cs.primary else cs.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                if (showHistogram) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Enabled",
                                        tint = cs.primary
                                    )
                                }
                            },
                            onClick = {
                                showMenu = false
                                onToggleHistogram()
                            },
                            modifier = Modifier.testTag("photo_editor_histogram_toggle")
                        )
                        DropdownMenuItem(
                            text = { Text("Save copy to gallery") },
                            enabled = hasSource && !isExporting,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    tint = tokens.success
                                )
                            },
                            onClick = {
                                showMenu = false
                                onSaveToGallery()
                            },
                            modifier = Modifier.testTag("photo_editor_save_gallery")
                        )
                        DropdownMenuItem(
                            text = { Text("Pick another photo") },
                            enabled = !isExporting,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    tint = cs.primary
                                )
                            },
                            onClick = {
                                showMenu = false
                                onPickPhoto()
                            },
                            modifier = Modifier.testTag("photo_editor_pick_photo")
                        )
                    }
                }
            }
        }
    }
}

private fun StudioEditorTab.icon(): ImageVector = when (this) {
    StudioEditorTab.FILTERS -> Icons.Default.FilterVintage
    StudioEditorTab.ADJUST -> Icons.Default.Tune
    StudioEditorTab.CROP -> Icons.Default.Crop
    StudioEditorTab.DRAW -> Icons.Default.Edit
    StudioEditorTab.TEXT -> Icons.Default.Title
}

@Composable
fun EditorTabDock(
    activeTab: StudioEditorTab,
    onSelectTab: (StudioEditorTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val reducedMotion = EchoAnimations.isMotionReduced() || EchoAnimations.liteModeGlobal
    val tabs = StudioEditorTab.entries
    val selectedIndex = tabs.indexOf(activeTab).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(EchoRadius.cardShape)
            .background(cs.surfaceVariant.copy(alpha = 0.55f))
            .padding(EchoSpacing.xs)
    ) {
        val compactTabLayout = maxWidth < 240.dp || fontScale >= 1.4f
        if (compactTabLayout) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(EchoSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab == activeTab
                    Surface(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 64.dp, minHeight = EchoSpacing.minTouchTarget)
                            .clip(EchoRadius.chipShape)
                            .clickable { onSelectTab(tab) }
                            .testTag("photo_editor_tab_${tab.name.lowercase()}"),
                        shape = EchoRadius.chipShape,
                        color = if (selected) cs.primary else Color.Transparent
                    ) {
                        TabItemContent(tab = tab, selected = selected)
                    }
                }
            }
        } else {
            val slotWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = if (reducedMotion) {
                    tween(0)
                } else {
                    spring(dampingRatio = 0.85f, stiffness = 420f)
                },
                label = "editor_tab_pill"
            )
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .height(EchoSpacing.minTouchTarget)
                        .clip(EchoRadius.chipShape)
                        .background(cs.primary)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val selected = tab == activeTab
                        Box(
                            modifier = Modifier
                                .width(slotWidth)
                                .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                                .clip(EchoRadius.chipShape)
                                .clickable { onSelectTab(tab) }
                                .testTag("photo_editor_tab_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            TabItemContent(tab = tab, selected = selected)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabItemContent(
    tab: StudioEditorTab,
    selected: Boolean
) {
    val cs = MaterialTheme.colorScheme
    val fg = if (selected) cs.onPrimary else cs.onSurfaceVariant
    Column(
        modifier = Modifier.padding(horizontal = 2.dp, vertical = EchoSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = tab.icon(),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tab.label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FiltersPanel(
    selectedPreset: FilterPreset,
    filterIntensity: Float,
    thumbnails: Map<FilterPreset, ImageBitmap>,
    onSelectPreset: (FilterPreset) -> Unit,
    onPreviewIntensity: (Float) -> Unit,
    onCommitIntensity: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val reducedMotion = EchoAnimations.isMotionReduced() || EchoAnimations.liteModeGlobal

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(EchoSpacing.sm),
            contentPadding = PaddingValues(horizontal = EchoSpacing.xxs)
        ) {
            items(FilterPreset.entries, key = { it.name }) { preset ->
                val selected = selectedPreset == preset
                val thumb = thumbnails[preset]
                Surface(
                    modifier = Modifier
                        .width(74.dp)
                        .defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
                    shape = EchoRadius.chipShape,
                    color = if (selected) cs.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)) else null
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(EchoRadius.chipShape)
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(EchoRadius.sm))
                                .background(cs.surfaceVariant)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) cs.primary else cs.outlineVariant.copy(alpha = 0.4f),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(EchoRadius.sm)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb,
                                    contentDescription = preset.label,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.FilterVintage,
                                    contentDescription = preset.label,
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preset.label,
                            color = if (selected) cs.primary else cs.onSurface,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = selectedPreset != FilterPreset.ORIGINAL,
            enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(150)) + shrinkVertically(tween(180))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
            ) {
                Text(
                    text = "Strength",
                    color = cs.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Slider(
                    value = filterIntensity,
                    onValueChange = onPreviewIntensity,
                    onValueChangeFinished = onCommitIntensity,
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = cs.primary,
                        activeTrackColor = cs.primary
                    )
                )
                Text(
                    text = "${(filterIntensity * 100).roundToInt()}%",
                    color = cs.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AdjustPanel(
    adjustments: ColorAdjustments,
    activeParam: AdjustParam,
    autoEnhanceActive: Boolean,
    autoEnhanceStrength: Float,
    onSelectParam: (AdjustParam) -> Unit,
    onAutoEnhanceTap: () -> Unit,
    onAutoEnhanceStrengthChange: (Float) -> Unit,
    onAutoEnhanceStrengthCommit: () -> Unit,
    onPreviewValue: (AdjustParam, Float) -> Unit,
    onCommitValue: () -> Unit,
    onResetParam: (AdjustParam) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val view = LocalView.current
    val haptic = remember(context) { EchoHapticManager.getInstance(context) }
    val cs = MaterialTheme.colorScheme
    val reducedMotion = EchoAnimations.isMotionReduced() || EchoAnimations.liteModeGlobal

    var isDraggingSlider by remember { mutableStateOf(false) }
    var lastSnappedDefault by remember(activeParam) { mutableStateOf(false) }

    val badgeAlpha by animateFloatAsState(
        targetValue = if (isDraggingSlider) 1f else 0.72f,
        animationSpec = tween(if (reducedMotion) 0 else 180),
        label = "adjust_value_fade"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
        ) {
            OutlinedButton(
                onClick = onAutoEnhanceTap,
                modifier = Modifier
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                    .testTag("photo_editor_auto_enhance"),
                shape = EchoRadius.chipShape,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (autoEnhanceActive) cs.primary else cs.outlineVariant
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (autoEnhanceActive) cs.primaryContainer else Color.Transparent,
                    contentColor = if (autoEnhanceActive) cs.onPrimaryContainer else cs.onSurface
                ),
                contentPadding = PaddingValues(horizontal = EchoSpacing.md, vertical = EchoSpacing.xs)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoFixHigh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Auto enhance",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            if (autoEnhanceActive) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
                ) {
                    Slider(
                        value = autoEnhanceStrength,
                        onValueChange = onAutoEnhanceStrengthChange,
                        onValueChangeFinished = onAutoEnhanceStrengthCommit,
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(autoEnhanceStrength * 100).roundToInt()}%",
                        color = cs.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Double-tap value to reset",
                    color = cs.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        LazyRow(
            modifier = Modifier.testTag("photo_editor_adjust_chips"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = EchoSpacing.xxs)
        ) {
            items(AdjustParam.entries, key = { it.name }) { param ->
                val selected = activeParam == param
                val modified = param.isModified(adjustments)
                FilterChip(
                    selected = selected,
                    onClick = { onSelectParam(param) },
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(param.label, fontSize = 12.sp, maxLines = 1)
                            if (modified) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) cs.onPrimary else cs.primary)
                                )
                            }
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = cs.primary,
                        selectedLabelColor = cs.onPrimary,
                        containerColor = cs.surfaceVariant,
                        labelColor = cs.onSurface
                    )
                )
            }
        }

        val currentVal = activeParam.read(adjustments)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
        ) {
            Text(
                text = activeParam.label,
                color = cs.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.pointerInput(activeParam) {
                    detectTapGestures(onDoubleTap = {
                        haptic.performPixelClick(view)
                        onResetParam(activeParam)
                    })
                }
            )
            Slider(
                value = currentVal,
                onValueChange = { raw ->
                    isDraggingSlider = true
                    val snapped = EditorHistoryState.snapAdjustValue(activeParam, raw)
                    val isAtDefault = abs(snapped - activeParam.default) < 0.001f
                    if (isAtDefault && !lastSnappedDefault) {
                        haptic.performPixelLowTick(view)
                    }
                    lastSnappedDefault = isAtDefault
                    onPreviewValue(activeParam, snapped)
                },
                onValueChangeFinished = {
                    isDraggingSlider = false
                    onCommitValue()
                },
                valueRange = activeParam.min..activeParam.max,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = cs.primary,
                    activeTrackColor = cs.primary
                )
            )
            Surface(
                shape = EchoRadius.chipShape,
                color = if (isDraggingSlider) cs.primaryContainer else cs.surfaceVariant,
                modifier = Modifier
                    .alpha(badgeAlpha)
                    .pointerInput(activeParam) {
                        detectTapGestures(onDoubleTap = {
                            haptic.performPixelClick(view)
                            onResetParam(activeParam)
                        })
                    }
            ) {
                Text(
                    text = String.format(Locale.US, "%.2f", currentVal),
                    color = if (isDraggingSlider) cs.onPrimaryContainer else cs.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun CropPanel(
    currentPreset: AspectPreset,
    onSelectAspect: (AspectPreset) -> Unit,
    onRotate90: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onResetCrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tokens = ThemeManager.tokens

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EchoSpacing.sm)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(AspectPreset.entries, key = { it.name }) { preset ->
                FilterChip(
                    selected = currentPreset == preset,
                    onClick = { onSelectAspect(preset) },
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                    label = { Text(preset.label, fontSize = 12.sp, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = cs.primary,
                        selectedLabelColor = cs.onPrimary,
                        containerColor = cs.surfaceVariant,
                        labelColor = cs.onSurface
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onRotate90,
                modifier = Modifier
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                    .testTag("photo_editor_rotate_90"),
                border = BorderStroke(1.dp, cs.outlineVariant),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.RotateRight,
                    contentDescription = "Rotate 90 degrees",
                    modifier = Modifier.size(18.dp),
                    tint = cs.onSurface
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Rotate 90°", color = cs.onSurface, fontSize = 12.sp, maxLines = 1)
            }

            OutlinedButton(
                onClick = onFlipHorizontal,
                modifier = Modifier
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                    .testTag("photo_editor_flip_h"),
                border = BorderStroke(1.dp, cs.outlineVariant),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Flip,
                    contentDescription = "Flip horizontally",
                    modifier = Modifier.size(18.dp),
                    tint = cs.onSurface
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Flip H", color = cs.onSurface, fontSize = 12.sp, maxLines = 1)
            }

            TextButton(
                onClick = onResetCrop,
                modifier = Modifier
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                    .testTag("photo_editor_reset_crop")
            ) {
                Text(
                    text = "Reset Crop",
                    color = tokens.error,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun DrawPanel(
    activeBrushStyle: EditorBrushStyle,
    brushColor: Color,
    brushSizePx: Float,
    onSelectBrushStyle: (EditorBrushStyle) -> Unit,
    onSelectColor: (Color) -> Unit,
    onBrushSizeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tokens = ThemeManager.tokens
    val semantic = ThemeManager.semanticColors
    val palette = rememberEditorInkPalette()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(EditorBrushStyle.entries, key = { it.name }) { style ->
                val isMosaic = style == EditorBrushStyle.REDACT_MOSAIC
                FilterChip(
                    selected = activeBrushStyle == style,
                    onClick = { onSelectBrushStyle(style) },
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                    label = { Text(style.label, fontSize = 12.sp, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (isMosaic) tokens.warning else cs.primary,
                        selectedLabelColor = if (isMosaic) semantic.onWarning else cs.onPrimary,
                        containerColor = cs.surfaceVariant,
                        labelColor = cs.onSurface
                    )
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(palette, key = { it.value.toLong() }) { color ->
                    Box(
                        modifier = Modifier
                            .size(EchoSpacing.minTouchTarget)
                            .clip(CircleShape)
                            .clickable { onSelectColor(color) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (brushColor == color) 2.5.dp else 1.dp,
                                    color = if (brushColor == color) cs.primary else cs.outlineVariant,
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
            Text(
                text = "${brushSizePx.roundToInt()}px",
                color = cs.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Slider(
                value = brushSizePx,
                onValueChange = onBrushSizeChange,
                valueRange = 4f..32f,
                modifier = Modifier.width(96.dp)
            )
        }
    }
}

@Composable
fun TextPanel(
    selectedOverlay: EditorTextOverlay?,
    onAddText: () -> Unit,
    onEditText: (EditorTextOverlay) -> Unit,
    onStyleChange: (EditorTextOverlay, TextOverlayStyle) -> Unit,
    onColorChange: (EditorTextOverlay, Color) -> Unit,
    onScalePreview: (EditorTextOverlay, Float) -> Unit,
    onScaleCommit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val palette = rememberEditorInkPalette().take(6)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EchoSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onAddText,
                modifier = Modifier
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                    .testTag("photo_editor_add_text"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary
                ),
                shape = EchoRadius.chipShape,
                contentPadding = PaddingValues(horizontal = EchoSpacing.md, vertical = EchoSpacing.xs)
            ) {
                Icon(Icons.Default.Title, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Text", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }

            if (selectedOverlay != null) {
                OutlinedButton(
                    onClick = { onEditText(selectedOverlay) },
                    modifier = Modifier.defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    shape = EchoRadius.chipShape,
                    contentPadding = PaddingValues(horizontal = EchoSpacing.md, vertical = EchoSpacing.xs)
                ) {
                    Text("Edit", fontSize = 12.sp, color = cs.onSurface, maxLines = 1)
                }
            }
        }

        if (selectedOverlay != null) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TextOverlayStyle.entries, key = { it.name }) { style ->
                    FilterChip(
                        selected = selectedOverlay.style == style,
                        onClick = { onStyleChange(selectedOverlay, style) },
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                        label = { Text(style.label, fontSize = 12.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cs.primary,
                            selectedLabelColor = cs.onPrimary,
                            containerColor = cs.surfaceVariant,
                            labelColor = cs.onSurface
                        )
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
            ) {
                palette.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(EchoSpacing.minTouchTarget)
                            .clip(CircleShape)
                            .clickable { onColorChange(selectedOverlay, color) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selectedOverlay.color == color) 2.5.dp else 1.dp,
                                    color = if (selectedOverlay.color == color) cs.primary else cs.outlineVariant,
                                    shape = CircleShape
                                )
                        )
                    }
                }
                Slider(
                    value = selectedOverlay.scale,
                    onValueChange = { onScalePreview(selectedOverlay, it) },
                    onValueChangeFinished = onScaleCommit,
                    valueRange = 0.6f..2.0f,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(selectedOverlay.scale * 100).roundToInt()}%",
                    color = cs.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun EditorFooterBar(
    allowViewOnceToggle: Boolean,
    isViewOnce: Boolean,
    onToggleViewOnce: (Boolean) -> Unit,
    primaryActionLabel: String,
    isExporting: Boolean,
    canExport: Boolean,
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tokens = ThemeManager.tokens
    val semantic = ThemeManager.semanticColors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = EchoSpacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (allowViewOnceToggle) {
            Surface(
                modifier = Modifier
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                    .clip(EchoRadius.pillShape)
                    .clickable(enabled = !isExporting) { onToggleViewOnce(!isViewOnce) }
                    .testTag("photo_editor_view_once"),
                shape = EchoRadius.pillShape,
                color = if (isViewOnce) semantic.warningContainer else cs.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (isViewOnce) tokens.warning else cs.outlineVariant.copy(alpha = 0.4f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = EchoSpacing.md, vertical = EchoSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (isViewOnce) tokens.warning else cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isViewOnce) "Once" else "Keep",
                        color = if (isViewOnce) semantic.onWarning else cs.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Switch(
                        checked = isViewOnce,
                        onCheckedChange = { if (!isExporting) onToggleViewOnce(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = semantic.onWarning,
                            checkedTrackColor = tokens.warning
                        )
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.width(1.dp))
        }

        Button(
            onClick = onSendClick,
            enabled = !isExporting && canExport,
            modifier = Modifier
                .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                .testTag("photo_editor_send_button"),
            shape = EchoRadius.pillShape,
            elevation = ButtonDefaults.buttonElevation(defaultElevation = EchoElevation.subtle),
            colors = ButtonDefaults.buttonColors(
                containerColor = cs.primary,
                contentColor = cs.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = EchoSpacing.lg, vertical = EchoSpacing.sm)
        ) {
            if (isExporting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = cs.onPrimary
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = primaryActionLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun DiscardEditsDialog(
    onDiscard: () -> Unit,
    onKeepEditing: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = ThemeManager.tokens
    AlertDialog(
        onDismissRequest = onKeepEditing,
        containerColor = cs.surface,
        titleContentColor = cs.onSurface,
        textContentColor = cs.onSurfaceVariant,
        title = {
            Text(
                text = "Discard changes?",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Text(
                text = "Your edits haven't been sent yet.",
                fontSize = 14.sp
            )
        },
        confirmButton = {
            TextButton(
                onClick = onDiscard,
                modifier = Modifier
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                    .testTag("photo_editor_discard_confirm")
            ) {
                Text("Discard", color = tokens.error, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Button(
                onClick = onKeepEditing,
                modifier = Modifier
                    .defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                    .testTag("photo_editor_keep_editing")
            ) {
                Text("Keep editing", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun ExportStatusOverlay(
    isExporting: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onCancelError: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isExporting && errorMessage == null) return
    val cs = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(cs.scrim.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = EchoRadius.cardShape,
            color = cs.surface,
            tonalElevation = EchoElevation.modal,
            modifier = Modifier
                .padding(EchoSpacing.xl)
                .defaultMinSize(minWidth = 220.dp)
        ) {
            if (isExporting) {
                Row(
                    modifier = Modifier.padding(horizontal = EchoSpacing.xl, vertical = EchoSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(EchoSpacing.md)
                ) {
                    CircularProgressIndicator(
                        color = cs.primary,
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp
                    )
                    Text(
                        text = "Preparing your photo",
                        color = cs.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2
                    )
                }
            } else if (errorMessage != null) {
                Column(
                    modifier = Modifier.padding(EchoSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(EchoSpacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Couldn't prepare photo",
                        color = cs.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = errorMessage,
                        color = cs.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(EchoSpacing.sm)) {
                        TextButton(
                            onClick = onCancelError,
                            modifier = Modifier.defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.defaultMinSize(minHeight = EchoSpacing.minTouchTarget)
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
        }
    }
}
