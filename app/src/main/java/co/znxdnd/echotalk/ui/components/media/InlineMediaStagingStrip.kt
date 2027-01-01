package co.znxdnd.echotalk.ui.components.media

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaImportCoordinator
import co.znxdnd.echotalk.data.media.MediaKind
import co.znxdnd.echotalk.data.media.MediaPrepStatus
import co.znxdnd.echotalk.data.media.MediaStagingPresentation
import co.znxdnd.echotalk.data.media.MediaStagingUiState
import co.znxdnd.echotalk.ui.components.PhotoEditorDialog
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseElectricBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.utils.EchoHapticManager

@Composable
fun InlineMediaStagingStrip(
    state: MediaStagingUiState,
    config: MediaImportConfig,
    onOpenStagingSheet: () -> Unit,
    onOpenFullScreenStudio: (Int) -> Unit,
    onAddMore: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = state.items.isNotEmpty() && state.presentation == MediaStagingPresentation.INLINE_STRIP
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val context = LocalContext.current
        val view = LocalView.current
        val haptic = remember(context) { EchoHapticManager.getInstance(context) }
        val isAuroraPulse = ThemeManager.colors.isAuroraPulse
        val inkPrimary = if (isAuroraPulse) AuroraPulseInkPrimary else MaterialTheme.colorScheme.onSurface
        val inkSecondary = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
            border = if (isAuroraPulse) auroraGlassBorder(0.9f, AuroraGlassTint.CYAN)
            else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            shadowElevation = if (isAuroraPulse) 4.dp else 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("inline_media_staging_strip")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.preparingCount > 0) {
                            "Preparing ${state.preparingCount} of ${state.items.size}..."
                        } else {
                            "${state.items.size} media staged" + if (state.anyViewOnce) " • View-Once" else ""
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .testTag("inline_strip_review_btn")
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.performPixelClick(view)
                                    onOpenStagingSheet()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = (if (isAuroraPulse) AuroraPulseElectricBlue else MaterialTheme.colorScheme.primary).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Review",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAuroraPulse) AuroraPulseElectricBlue else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .semantics { contentDescription = "Clear staged media" }
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptic.performPixelClick(view)
                                    onClearAll()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = inkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                        val model: Any? = if (item.kind == MediaKind.VIDEO) {
                            item.previewThumbnailFile ?: (item.status as? MediaPrepStatus.Ready)?.thumbnailFile
                        } else {
                            (item.status as? MediaPrepStatus.Ready)?.preparedFile ?: item.activeUri
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0F172A))
                                .border(
                                    width = 1.dp,
                                    color = if (item.isViewOnce) Color(0xFFEF4444) else Color.White.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    haptic.performPixelClick(view)
                                    onOpenFullScreenStudio(index)
                                }
                        ) {
                            AsyncImage(
                                model = model,
                                contentDescription = "Staged item ${index + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (item.kind == MediaKind.VIDEO) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .align(Alignment.Center)
                                )
                            }
                            if (item.isPreparing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.42f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .semantics { contentDescription = "Remove staged item ${index + 1}" }
                                    .minimumInteractiveComponentSize()
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.7f))
                                    .clickable { onRemoveItem(item.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                            }
                        }
                    }

                    if (state.items.size < config.maxItems) {
                        item(key = "strip_add") {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                    .clickable(onClick = onAddMore)
                                    .semantics { contentDescription = "Add more media" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = inkPrimary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MediaStagingOverlayHost(
    coordinator: MediaImportCoordinator,
    primaryActionLabel: String = "Send",
    showCaptionField: Boolean = true,
    captionPlaceholder: String = "Add a caption...",
    onAddMore: () -> Unit,
    onPrimarySend: () -> Unit
) {
    val state by coordinator.state.collectAsStateWithLifecycle()
    var editingItemId by remember { mutableStateOf<String?>(null) }
    val editingItem = state.items.firstOrNull { it.id == editingItemId }

    if (editingItem != null) {
        val kind = if (editingItem.kind == MediaKind.VIDEO) {
            co.znxdnd.echotalk.data.editor.EditorMediaKind.VIDEO
        } else {
            co.znxdnd.echotalk.data.editor.EditorMediaKind.PHOTO
        }
        co.znxdnd.echotalk.ui.screens.editor.EditorScreenDialog(
            initialUri = editingItem.activeUri,
            mediaKind = kind,
            purpose = "chat",
            primaryActionLabel = "Apply",
            onExportComplete = { renderedPath, _, _ ->
                coordinator.applyEditedImage(editingItem.id, renderedPath)
                editingItemId = null
            },
            onDismiss = { editingItemId = null }
        )
        return
    }

    when (state.presentation) {
        MediaStagingPresentation.SHEET -> {
            MediaStagingSheet(
                state = state,
                config = coordinator.config,
                primaryActionLabel = primaryActionLabel,
                showCaptionField = showCaptionField,
                captionPlaceholder = captionPlaceholder,
                onSelectIndex = coordinator::selectIndex,
                onAddMore = onAddMore,
                onMinimizeToStrip = {
                    coordinator.setPresentation(MediaStagingPresentation.INLINE_STRIP)
                },
                onOpenFullScreenStudio = { index ->
                    coordinator.selectIndex(index)
                    coordinator.setPresentation(MediaStagingPresentation.FULLSCREEN_STUDIO)
                },
                onEditInProStudio = { item ->
                    if (item.kind == MediaKind.IMAGE) {
                        editingItemId = item.id
                    }
                },
                onToggleStripLocation = coordinator::toggleStripLocation,
                onToggleViewOnce = coordinator::toggleViewOnce,
                onUpdateQuality = if (coordinator.config.allowQualitySelection) coordinator::updateQuality else null,
                onCaptionChange = coordinator::setBatchCaption,
                onRetryItem = coordinator::retryItem,
                onRemoveItem = coordinator::removeItem,
                onClearAll = coordinator::clearAll,
                onPrimarySend = onPrimarySend
            )
        }
        MediaStagingPresentation.FULLSCREEN_STUDIO -> {
            FullScreenMediaReviewStudio(
                items = state.items,
                initialIndex = state.activeIndex,
                config = coordinator.config,
                onSelectIndex = coordinator::selectIndex,
                onEditInProStudio = { item ->
                    if (item.kind == MediaKind.IMAGE) {
                        editingItemId = item.id
                    }
                },
                onToggleStripLocation = coordinator::toggleStripLocation,
                onToggleViewOnce = coordinator::toggleViewOnce,
                onRetryItem = coordinator::retryItem,
                onRemoveItem = coordinator::removeItem,
                onDismissToSheet = {
                    coordinator.setPresentation(MediaStagingPresentation.SHEET)
                }
            )
        }
        else -> Unit
    }
}
