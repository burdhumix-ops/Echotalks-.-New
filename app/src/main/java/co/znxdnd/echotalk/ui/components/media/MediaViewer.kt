package co.znxdnd.echotalk.ui.components.media

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.ui.components.collections.AddToCollectionSheet
import coil.compose.SubcomposeAsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import java.util.Locale

data class MediaViewerItem(
    val id: String,
    val imageUrl: String,
    val caption: String? = null,
    val collectionKind: String = "moment",
    val collectionRefId: String = id
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaViewer(
    items: List<MediaViewerItem>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit,
    onReport: ((MediaViewerItem) -> Unit)? = null
) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    val safeInitial = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial) { items.size }
    var saveTarget by remember { mutableStateOf<MediaViewerItem?>(null) }
    var activeScale by remember { mutableFloatStateOf(1f) }
    var resetSignal by remember { mutableIntStateOf(0) }
    val colorScheme = MaterialTheme.colorScheme

    LaunchedEffect(pagerState.currentPage) {
        activeScale = 1f
    }

    // Preload adjacent items cleanly for smooth paging without excessive memory use
    LaunchedEffect(pagerState.currentPage, items) {
        listOf(pagerState.currentPage + 1, pagerState.currentPage - 1).forEach { idx ->
            if (idx in items.indices) {
                val neighborUrl = items[idx].imageUrl
                if (neighborUrl.isNotBlank()) {
                    val request = ImageRequest.Builder(context)
                        .data(neighborUrl)
                        .build()
                    context.imageLoader.enqueue(request)
                }
            }
        }
    }

    val frostedBg = Color(0xFF0A1020).copy(alpha = 0.72f)
    val frostedBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF030712))
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                userScrollEnabled = activeScale <= 1.05f,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val item = items[page]
                var scale by remember(page) { mutableFloatStateOf(1f) }
                var offset by remember(page) { mutableStateOf(Offset.Zero) }
                var viewportSize by remember(page) { mutableStateOf(IntSize.Zero) }
                var retryToken by remember(page) { mutableIntStateOf(0) }

                LaunchedEffect(resetSignal, pagerState.currentPage) {
                    if (page == pagerState.currentPage && scale != 1f && activeScale <= 1.01f) {
                        scale = 1f
                        offset = Offset.Zero
                    }
                    if (page != pagerState.currentPage && (scale != 1f || offset != Offset.Zero)) {
                        scale = 1f
                        offset = Offset.Zero
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { viewportSize = it }
                        .pointerInput(page) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.1f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                    if (page == pagerState.currentPage) {
                                        activeScale = scale
                                    }
                                }
                            )
                        }
                        .pointerInput(page) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = newScale
                                if (page == pagerState.currentPage) {
                                    activeScale = newScale
                                }
                                offset = if (newScale > 1.01f) {
                                    val maxPanX = ((viewportSize.width * (newScale - 1f)) * 0.5f).coerceAtLeast(180f)
                                    val maxPanY = ((viewportSize.height * (newScale - 1f)) * 0.5f).coerceAtLeast(180f)
                                    Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                        y = (offset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                                    )
                                } else {
                                    Offset.Zero
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(item.imageUrl)
                            .setParameter("retry_token", retryToken, memoryCacheKey = null)
                            .crossfade(true)
                            .build(),
                        contentDescription = item.caption ?: "Photo",
                        contentScale = ContentScale.Fit,
                        loading = {
                            CircularProgressIndicator(color = colorScheme.primary)
                        },
                        error = {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BrokenImage,
                                    contentDescription = "Image failed to load",
                                    tint = Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Could not load photo",
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                OutlinedButton(
                                    onClick = { retryToken++ },
                                    border = frostedBorder,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = frostedBg,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }
            }

            // Subtle top gradient scrim for readable controls on bright photos
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.56f), Color.Transparent)
                        )
                    )
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Top bar: 48dp close at top start, counter badge, Save / Share / Report at top end
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = frostedBg,
                            border = frostedBorder
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("media_viewer_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close viewer",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        if (items.size > 1) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = frostedBg,
                                border = frostedBorder
                            ) {
                                Text(
                                    text = "${pagerState.currentPage + 1} / ${items.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    val activeItem = items.getOrNull(pagerState.currentPage)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (activeItem != null) {
                            Surface(shape = CircleShape, color = frostedBg, border = frostedBorder) {
                                IconButton(
                                    onClick = { saveTarget = activeItem },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.BookmarkBorder,
                                        contentDescription = "Save to collection",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Surface(shape = CircleShape, color = frostedBg, border = frostedBorder) {
                                IconButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, activeItem.imageUrl)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share photo"))
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = "Share",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (onReport != null) {
                                Surface(shape = CircleShape, color = frostedBg, border = frostedBorder) {
                                    IconButton(
                                        onClick = { onReport(activeItem) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Flag,
                                            contentDescription = "Report",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom area: optional reset-zoom pill + frosted caption card
            val currentItem = items.getOrNull(pagerState.currentPage)
            val caption = currentItem?.caption?.trim()
            val showResetZoom = activeScale > 1.05f
            if (showResetZoom || !caption.isNullOrEmpty() || items.size > 1) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showResetZoom) {
                        OutlinedButton(
                            onClick = {
                                activeScale = 1f
                                resetSignal++
                            },
                            shape = RoundedCornerShape(999.dp),
                            border = frostedBorder,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = frostedBg,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("media_viewer_reset_zoom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ZoomOutMap,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Reset zoom (${String.format(Locale.US, "%.1fx", activeScale)})",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (!caption.isNullOrEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = frostedBg,
                            border = frostedBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = caption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (items.size > 1) {
                                    Text(
                                        text = "${pagerState.currentPage + 1}/${items.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.padding(start = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    saveTarget?.let { target ->
        AddToCollectionSheet(
            kind = target.collectionKind,
            refId = target.collectionRefId,
            itemTitle = target.caption ?: "Photo",
            onDismiss = { saveTarget = null }
        )
    }
}

