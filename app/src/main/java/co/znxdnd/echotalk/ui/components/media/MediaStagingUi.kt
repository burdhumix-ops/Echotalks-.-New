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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaImportFormatting
import co.znxdnd.echotalk.data.media.MediaKind
import co.znxdnd.echotalk.data.media.MediaPrepStatus
import co.znxdnd.echotalk.data.media.MediaStagingPresentation
import co.znxdnd.echotalk.data.media.MediaStagingUiState
import co.znxdnd.echotalk.data.media.StagedMediaItem
import co.znxdnd.echotalk.data.stories.StoryQuality
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseCyan
import co.znxdnd.echotalk.ui.theme.AuroraPulseElectricBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaStagingSheet(
    state: MediaStagingUiState,
    config: MediaImportConfig,
    primaryActionLabel: String = "Send",
    showCaptionField: Boolean = true,
    captionPlaceholder: String = "Add a caption...",
    onSelectIndex: (Int) -> Unit,
    onAddMore: () -> Unit,
    onMinimizeToStrip: () -> Unit,
    onOpenFullScreenStudio: (Int) -> Unit,
    onEditInProStudio: ((StagedMediaItem) -> Unit)? = null,
    onToggleStripLocation: (String) -> Unit,
    onToggleViewOnce: (String) -> Unit,
    onUpdateQuality: ((String, StoryQuality) -> Unit)? = null,
    onCaptionChange: (String) -> Unit,
    onRetryItem: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearAll: () -> Unit,
    onPrimarySend: () -> Unit
) {
    val items = state.items
    if (items.isEmpty()) return

    val context = LocalContext.current
    val view = LocalView.current
    val haptic = remember(context) { EchoHapticManager.getInstance(context) }
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pagerState = rememberPagerState(
        initialPage = state.activeIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size }
    )

    LaunchedEffect(state.activeIndex, items.size) {
        val target = state.activeIndex.coerceIn(0, items.lastIndex)
        if (pagerState.currentPage != target) {
            pagerState.animateScrollToPage(target)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page -> onSelectIndex(page) }
    }

    val activeItem = items.getOrNull(pagerState.currentPage) ?: items.first()
    val inkPrimary = if (isAuroraPulse) AuroraPulseInkPrimary else MaterialTheme.colorScheme.onSurface
    val inkSecondary = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant

    ModalBottomSheet(
        onDismissRequest = {
            if (config.allowInlineStripMinimize) onMinimizeToStrip() else onClearAll()
        },
        sheetState = sheetState,
        containerColor = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else MaterialTheme.colorScheme.surface,
        contentColor = inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("media_staging_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (items.size == 1) "1 item ready" else "${items.size} items selected",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary
                    )
                    val summary = when {
                        state.preparingCount > 0 -> "Optimizing ${state.preparingCount} in background..."
                        state.totalOriginalBytes > state.totalPreparedBytes && state.totalPreparedBytes > 0 ->
                            "Optimized ${MediaImportFormatting.formatBytes(state.totalOriginalBytes)} -> ${MediaImportFormatting.formatBytes(state.totalPreparedBytes)}"
                        state.totalPreparedBytes > 0 ->
                            "Total ${MediaImportFormatting.formatBytes(state.totalPreparedBytes)}"
                        else -> "Swipe to review or tap preview for Studio"
                    }
                    Text(
                        text = summary,
                        fontSize = 12.sp,
                        color = inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (config.allowInlineStripMinimize) {
                        IconButton(
                            onClick = {
                                haptic.performPixelClick(view)
                                onMinimizeToStrip()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("media_staging_minimize")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = "Minimize to composer strip",
                                tint = inkPrimary
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            haptic.performPixelClick(view)
                            onClearAll()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("media_staging_clear")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear selected media",
                            tint = inkSecondary
                        )
                    }
                }
            }

            // 2. Hero Swipeable Carousel Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(236.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF0B1120))
                    .border(
                        width = 1.dp,
                        color = if (isAuroraPulse) AuroraPulseCyan.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(22.dp)
                    )
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val item = items[page]
                    val previewModel: Any? = if (item.kind == MediaKind.VIDEO) {
                        item.previewThumbnailFile ?: (item.status as? MediaPrepStatus.Ready)?.thumbnailFile ?: item.activeUri
                    } else {
                        (item.status as? MediaPrepStatus.Ready)?.preparedFile ?: item.activeUri
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(role = Role.Button) {
                                haptic.performPixelClick(view)
                                onOpenFullScreenStudio(page)
                            }
                    ) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = if (item.kind == MediaKind.VIDEO) "Video preview" else "Photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Bottom scrim for legible badges
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                    )
                                )
                        )

                        if (item.kind == MediaKind.VIDEO) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .align(Alignment.Center)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.58f))
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play video in studio",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        // Top-left status chip
                        val st = item.status
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when (st) {
                                is MediaPrepStatus.Failed -> Color(0xCC991B1B)
                                is MediaPrepStatus.Ready -> Color(0xB30F172A)
                                else -> Color(0xCC0F172A)
                            },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when (st) {
                                    is MediaPrepStatus.Preparing, MediaPrepStatus.Queued -> {
                                        CircularProgressIndicator(
                                            progress = { (st as? MediaPrepStatus.Preparing)?.progress ?: 0.25f },
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 2.dp,
                                            color = AuroraPulseCyan
                                        )
                                        Text(
                                            text = (st as? MediaPrepStatus.Preparing)?.stageLabel ?: "Queued",
                                            color = Color.White,
                                            fontSize = 11.sp
                                        )
                                    }
                                    is MediaPrepStatus.Ready -> {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF34D399),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = buildString {
                                                append(MediaImportFormatting.formatBytes(st.sizeBytes))
                                                if (item.kind == MediaKind.VIDEO && st.durationMs > 0) {
                                                    append(" • ")
                                                    append(MediaImportFormatting.formatDuration(st.durationMs))
                                                }
                                            },
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    is MediaPrepStatus.Failed -> {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = Color(0xFFFCA5A5),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = st.message,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Top-right Fullscreen expand affordance
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.56f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clickable {
                                    haptic.performPixelClick(view)
                                    onOpenFullScreenStudio(page)
                                }
                                .testTag("media_staging_fullscreen_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = "Open full-screen review",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (st is MediaPrepStatus.Failed && st.recoverable) {
                            TextButton(
                                onClick = { onRetryItem(item.id) },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 3. Filmstrip Rail + Add More
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                    val isSelected = index == pagerState.currentPage
                    val thumbModel: Any? = if (item.kind == MediaKind.VIDEO) {
                        item.previewThumbnailFile ?: (item.status as? MediaPrepStatus.Ready)?.thumbnailFile
                    } else {
                        (item.status as? MediaPrepStatus.Ready)?.preparedFile ?: item.activeUri
                    }

                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) (if (isAuroraPulse) AuroraPulseElectricBlue else MaterialTheme.colorScheme.primary)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .background(Color(0xFF0F172A))
                            .clickable {
                                haptic.performPixelTick(view)
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                    ) {
                        AsyncImage(
                            model = thumbModel,
                            contentDescription = "Item ${index + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        if (item.kind == MediaKind.VIDEO) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = MediaImportFormatting.formatDuration(item.durationMs),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (item.isPreparing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            }
                        }

                        // Remove badge
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .minimumInteractiveComponentSize()
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.7f))
                                .clickable {
                                    haptic.performPixelClick(view)
                                    onRemoveItem(item.id)
                                }
                                .semantics { contentDescription = "Remove item ${index + 1}" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                if (items.size < config.maxItems) {
                    item(key = "add_more_btn") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.CYAN)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(
                                1.dp,
                                if (isAuroraPulse) AuroraPulseCyan.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !state.isSendingBatch) {
                                    haptic.performPixelClick(view)
                                    onAddMore()
                                }
                                .testTag("media_staging_add_more")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add more photos or videos",
                                    tint = inkPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text("Add", fontSize = 10.sp, color = inkSecondary, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            // 4. Per-item Tool Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeItem.kind == MediaKind.IMAGE && onEditInProStudio != null) {
                    FilterChip(
                        selected = activeItem.editedUri != null,
                        onClick = {
                            haptic.performPixelClick(view)
                            onEditInProStudio(activeItem)
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(if (activeItem.editedUri != null) "Edited in Studio" else "Edit in Studio")
                        },
                        modifier = Modifier.testTag("media_staging_edit_studio")
                    )
                }

                if (activeItem.hasLocationMetadata) {
                    FilterChip(
                        selected = activeItem.stripLocation,
                        onClick = {
                            haptic.performPixelClick(view)
                            onToggleStripLocation(activeItem.id)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (activeItem.stripLocation) Icons.Rounded.LocationOff else Icons.Rounded.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(if (activeItem.stripLocation) "Location stripped" else "Location kept")
                        },
                        modifier = Modifier.testTag("media_staging_location_chip")
                    )
                }

                if (config.allowViewOnce) {
                    FilterChip(
                        selected = activeItem.isViewOnce,
                        onClick = {
                            haptic.performPixelClick(view)
                            onToggleViewOnce(activeItem.id)
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("View-Once") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0x28EF4444),
                            selectedLabelColor = Color(0xFFDC2626)
                        ),
                        modifier = Modifier.testTag("media_staging_view_once_chip")
                    )
                }

                if (config.allowQualitySelection && onUpdateQuality != null) {
                    StoryQuality.entries.forEach { q ->
                        FilterChip(
                            selected = activeItem.quality == q,
                            onClick = {
                                haptic.performPixelClick(view)
                                onUpdateQuality(activeItem.id, q)
                            },
                            label = { Text(q.label) }
                        )
                    }
                }
            }

            // 5. Optional Caption Input
            if (showCaptionField) {
                OutlinedTextField(
                    value = state.batchCaption,
                    onValueChange = onCaptionChange,
                    placeholder = { Text(captionPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = false,
                    maxLines = 3,
                    enabled = !state.isSendingBatch,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("media_staging_caption_input")
                )
            }

            if (state.sendError != null) {
                Text(
                    text = state.sendError,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
            }

            if (state.isSendingBatch) {
                LinearProgressIndicator(
                    progress = { state.batchProgress.coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                )
            }

            // 6. Primary Send / Post CTA
            val canPrimarySend = !state.isSendingBatch && state.readyCount > 0 && state.preparingCount == 0
            Button(
                onClick = {
                    haptic.performMessageSent(view)
                    onPrimarySend()
                },
                enabled = canPrimarySend,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isAuroraPulse) AuroraPulseRoyalBlue else MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("media_staging_send_btn")
            ) {
                if (state.isSendingBatch) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Sending...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    val countSuffix = if (items.size > 1) " (${items.size})" else ""
                    Text(
                        text = if (state.preparingCount > 0) "Preparing media..." else "$primaryActionLabel$countSuffix",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
