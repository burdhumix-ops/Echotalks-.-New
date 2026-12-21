package co.znxdnd.echotalk.ui.components.media

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.media.MediaImportConfig
import co.znxdnd.echotalk.data.media.MediaImportFormatting
import co.znxdnd.echotalk.data.media.MediaKind
import co.znxdnd.echotalk.data.media.MediaPrepStatus
import co.znxdnd.echotalk.data.media.StagedMediaItem
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseCyan
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun FullScreenMediaReviewStudio(
    items: List<StagedMediaItem>,
    initialIndex: Int,
    config: MediaImportConfig,
    onSelectIndex: (Int) -> Unit,
    onEditInProStudio: ((StagedMediaItem) -> Unit)? = null,
    onToggleStripLocation: (String) -> Unit,
    onToggleViewOnce: (String) -> Unit,
    onRetryItem: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onDismissToSheet: () -> Unit
) {
    if (items.isEmpty()) {
        onDismissToSheet()
        return
    }

    val context = LocalContext.current
    val view = LocalView.current
    val haptic = remember(context) { EchoHapticManager.getInstance(context) }
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse

    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size }
    )

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page -> onSelectIndex(page) }
    }

    val activeItem = items.getOrNull(pagerState.currentPage) ?: items.first()
    var activeScale by remember(activeItem.id) { mutableFloatStateOf(1f) }
    var activeResetSignal by remember(activeItem.id) { mutableStateOf(0) }

    Dialog(
        onDismissRequest = onDismissToSheet,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("fullscreen_review_studio"),
            color = if (isAuroraPulse) Color.Transparent else Color(0xFA030712)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isAuroraPulse) {
                    AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 82.dp, bottom = 148.dp, start = 8.dp, end = 8.dp),
                    userScrollEnabled = activeScale <= 1.05f
                ) { page ->
                    val item = items[page]
                    StudioPageContent(
                        item = item,
                        isActivePage = pagerState.currentPage == page,
                        resetSignal = if (pagerState.currentPage == page) activeResetSignal else 0,
                        onScaleChanged = { s ->
                            if (pagerState.currentPage == page) {
                                activeScale = s
                            }
                        },
                        onRetry = { onRetryItem(item.id) }
                    )
                }

                // Top Metadata + Close Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val ready = activeItem.status as? MediaPrepStatus.Ready
                    val subtitle = when (val st = activeItem.status) {
                        is MediaPrepStatus.Preparing -> st.stageLabel
                        is MediaPrepStatus.Queued -> "Queued..."
                        is MediaPrepStatus.Ready -> {
                            val sizeText = MediaImportFormatting.formatBytes(st.sizeBytes)
                            val dimText = if (st.width > 0 && st.height > 0) "${st.width}×${st.height} • " else ""
                            if (st.note.isNotBlank()) "$dimText$sizeText • ${st.note}" else "$dimText$sizeText"
                        }
                        is MediaPrepStatus.Failed -> st.message
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else Color(0xCC0F172A),
                        border = if (isAuroraPulse) auroraGlassBorder(0.8f, AuroraGlassTint.CYAN)
                        else null,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Text(
                                text = "${pagerState.currentPage + 1} of ${items.size} • " +
                                    if (activeItem.kind == MediaKind.VIDEO) "Video Preview" else "Photo Preview",
                                color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.72f),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    Surface(
                        shape = CircleShape,
                        color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else Color(0xCC0F172A),
                        border = if (isAuroraPulse) auroraGlassBorder(0.8f, AuroraGlassTint.DIALOG)
                        else null
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performPixelClick(view)
                                onDismissToSheet()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("fullscreen_studio_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close full-screen review",
                                tint = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                            )
                        }
                    }
                }

                // Bottom Glass Actions Bar
                val dockTextColor = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .navigationBarsPadding()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else Color(0xE60F172A),
                    border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.DIALOG)
                    else null
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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
                                        Icon(
                                            imageVector = Icons.Rounded.AutoFixHigh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (activeItem.editedUri != null) "Edited" else "Pro Studio",
                                            fontSize = 12.sp
                                        )
                                    },
                                    modifier = Modifier.testTag("studio_edit_photo_btn")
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
                                        Text(
                                            text = if (activeItem.stripLocation) "Location Removed" else "Keep Location",
                                            fontSize = 12.sp
                                        )
                                    },
                                    modifier = Modifier.testTag("studio_location_chip")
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
                                        Icon(
                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("View-Once", fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0x33EF4444),
                                        selectedLabelColor = if (isAuroraPulse) Color(0xFFB91C1C) else Color(0xFFFCA5A5)
                                    ),
                                    modifier = Modifier.testTag("studio_view_once_chip")
                                )
                            }

                            if (activeItem.kind == MediaKind.IMAGE && activeScale > 1.05f) {
                                FilterChip(
                                    selected = false,
                                    onClick = { activeResetSignal++ },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.ZoomOutMap,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Reset Zoom", fontSize = 12.sp) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    haptic.performPixelClick(view)
                                    onRemoveItem(activeItem.id)
                                },
                                border = null,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color(0xFFEF4444).copy(alpha = 0.16f),
                                    contentColor = Color(0xFFEF4444)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("studio_remove_item_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Remove", color = Color(0xFFEF4444), fontSize = 13.sp)
                            }

                            Button(
                                onClick = {
                                    haptic.performPixelConfirm(view)
                                    onDismissToSheet()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isAuroraPulse) AuroraPulseRoyalBlue else MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("studio_done_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Done,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Done", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioPageContent(
    item: StagedMediaItem,
    isActivePage: Boolean,
    resetSignal: Int,
    onScaleChanged: (Float) -> Unit,
    onRetry: () -> Unit
) {
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(resetSignal) {
        if (resetSignal > 0) {
            scale = 1f
            offset = Offset.Zero
            onScaleChanged(1f)
        }
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        if (item.kind != MediaKind.IMAGE) return@rememberTransformableState
        val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
        scale = nextScale
        onScaleChanged(nextScale)
        offset = if (nextScale > 1.01f) {
            val maxPanX = ((viewportSize.width * (nextScale - 1f)) * 0.5f).coerceAtLeast(220f)
            val maxPanY = ((viewportSize.height * (nextScale - 1f)) * 0.5f).coerceAtLeast(220f)
            Offset(
                x = (offset.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                y = (offset.y + panChange.y).coerceIn(-maxPanY, maxPanY)
            )
        } else {
            Offset.Zero
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .onSizeChanged { viewportSize = it }
            .then(
                if (item.kind == MediaKind.IMAGE) {
                    Modifier
                        .pointerInput(item.id) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.2f
                                    }
                                    onScaleChanged(scale)
                                }
                            )
                        }
                        .transformable(state = transformState)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (item.kind == MediaKind.VIDEO) {
            val videoUri: Uri = (item.status as? MediaPrepStatus.Ready)?.preparedFile?.let { Uri.fromFile(it) }
                ?: item.activeUri
            if (isActivePage) {
                var isPrepared by remember(videoUri) { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(videoUri)
                                setOnPreparedListener { mp ->
                                    isPrepared = true
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                        update = { view ->
                            view.tag = videoUri
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    AnimatedVisibility(visible = !isPrepared, enter = fadeIn(), exit = fadeOut()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.previewThumbnailFile != null) {
                                AsyncImage(
                                    model = item.previewThumbnailFile,
                                    contentDescription = "Video frame preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            CircularProgressIndicator(color = AuroraPulseCyan)
                        }
                    }
                }
            } else {
                AsyncImage(
                    model = item.previewThumbnailFile ?: item.activeUri,
                    contentDescription = "Video thumbnail",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            val model: Any = (item.status as? MediaPrepStatus.Ready)?.preparedFile ?: item.activeUri
            AsyncImage(
                model = model,
                contentDescription = "Staged photo preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
        }

        when (val st = item.status) {
            is MediaPrepStatus.Preparing -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            progress = { st.progress.coerceIn(0.1f, 0.99f) },
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = AuroraPulseCyan
                        )
                        Text(st.stageLabel, color = Color.White, fontSize = 12.sp)
                    }
                }
            }
            is MediaPrepStatus.Failed -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xE67F1D1D),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(st.message, color = Color.White, fontSize = 13.sp)
                        if (st.recoverable) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .clickable(onClick = onRetry)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .semantics { contentDescription = "Retry media preparation" },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("Retry", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}
