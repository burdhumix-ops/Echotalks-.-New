package co.znxdnd.echotalk.ui.components

import android.content.Intent
import android.net.Uri
import android.view.HapticFeedbackConstants
import co.znxdnd.echotalk.utils.EchoHaptics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.model.MusicTrack
import co.znxdnd.echotalk.data.remote.MusicSearchResult
import co.znxdnd.echotalk.data.remote.YouTubeMusicService
import co.znxdnd.echotalk.media.MusicPlaybackManager
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseElectricBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.delay

/**
 * Expandable YouTube Music picker sheet for Direct Messages and Private Chats.
 *
 * - Opens at ~54% viewport height.
 * - Expands smoothly to full screen (~94% viewport height) when the user intentionally drags/scrolls
 *   upward from the top of the list (firstVisibleItemIndex == 0 && scrollOffset == 0) or taps expand.
 * - Searches live YouTube Music catalog (plus YouTube/YTM links) with inline preview playback
 *   and explicit 48dp Send targets.
 */
@Composable
fun MusicPickerSheet(
    onDismiss: () -> Unit,
    onTrackSelected: (MusicTrack) -> Unit,
    musicService: YouTubeMusicService = remember { YouTubeMusicService.getInstance() },
    playbackManager: MusicPlaybackManager = remember { MusicPlaybackManager.getInstance() }
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticManager = remember(context) { EchoHapticManager.getInstance(context) }
    val reduceMotion = EchoAnimations.isMotionReduced()
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    val inkPrimary = if (isAuroraPulse) AuroraPulseInkPrimary else MaterialTheme.colorScheme.onSurface
    val inkSecondary = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf(YouTubeMusicService.quickCategories.first().id) }
    var isExpandedFullPage by remember { mutableStateOf(false) }
    var tracks by remember { mutableStateOf(YouTubeMusicService.curatedTracks) }
    var isLoading by remember { mutableStateOf(true) }
    var isFallbackNotice by remember { mutableStateOf(false) }
    var errorNotice by remember { mutableStateOf<String?>(null) }
    var retryToken by remember { mutableIntStateOf(0) }

    val playbackState by playbackManager.playbackState.collectAsState()
    val listState = rememberLazyListState()

    // Clean up preview audio if user closes picker without sending
    DisposableEffect(Unit) {
        onDispose {
            playbackManager.pausePreviewIfActive()
        }
    }

    // Debounced live YouTube Music catalog search / category load
    LaunchedEffect(searchQuery, selectedCategoryId, retryToken) {
        isLoading = true
        errorNotice = null
        val trimmed = searchQuery.trim()
        if (trimmed.isNotEmpty()) {
            delay(350L)
        }
        val result = if (trimmed.isNotEmpty()) {
            musicService.searchTracks(trimmed)
        } else {
            musicService.getTrendingTracks(selectedCategoryId)
        }
        when (result) {
            is MusicSearchResult.Success -> {
                tracks = result.tracks
                isFallbackNotice = result.isFallback
                errorNotice = null
            }
            is MusicSearchResult.Error -> {
                tracks = result.fallbackTracks
                isFallbackNotice = true
                errorNotice = result.message
            }
        }
        isLoading = false
    }

    var upwardOverscrollPx by remember { mutableFloatStateOf(0f) }
    var downwardOverscrollPx by remember { mutableFloatStateOf(0f) }

    val nestedScrollConnection = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val atVeryTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (!isExpandedFullPage && atVeryTop && available.y < 0f) {
                    upwardOverscrollPx += -available.y
                    if (upwardOverscrollPx >= 28f) {
                        upwardOverscrollPx = 0f
                        isExpandedFullPage = true
                        EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    }
                    return Offset(0f, available.y)
                }
                if (available.y >= 0f) upwardOverscrollPx = 0f
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val atVeryTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (isExpandedFullPage && atVeryTop && available.y > 0f) {
                    downwardOverscrollPx += available.y
                    if (downwardOverscrollPx >= 56f) {
                        downwardOverscrollPx = 0f
                        isExpandedFullPage = false
                        EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    }
                    return Offset(0f, available.y)
                }
                if (available.y <= 0f) downwardOverscrollPx = 0f
                return Offset.Zero
            }
        }
    }

    Dialog(
        onDismissRequest = {
            playbackManager.pausePreviewIfActive()
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.50f))
                .clickable {
                    playbackManager.pausePreviewIfActive()
                    onDismiss()
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            val targetSheetHeight = if (isExpandedFullPage) {
                (maxHeight * 0.94f).coerceAtLeast(360.dp)
            } else {
                (maxHeight * 0.54f).coerceIn(320.dp, 540.dp)
            }

            val animatedSheetHeight by animateDpAsState(
                targetValue = targetSheetHeight,
                animationSpec = if (reduceMotion) snap() else spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "MusicSheetHeight"
            )

            Surface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .height(animatedSheetHeight)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .clickable(enabled = false) {}
                    .semantics {
                        stateDescription = if (isExpandedFullPage) "Expanded" else "Half screen"
                    }
                    .testTag("music_picker_sheet"),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.DIALOG, MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Drag handle + header (supports intentional vertical drag to expand/collapse/dismiss)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(isExpandedFullPage) {
                                var totalDrag = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { totalDrag = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        totalDrag += dragAmount
                                        if (totalDrag < -28f && !isExpandedFullPage) {
                                            isExpandedFullPage = true
                                            totalDrag = 0f
                                            EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                        } else if (totalDrag > 44f) {
                                            totalDrag = 0f
                                            if (isExpandedFullPage) {
                                                isExpandedFullPage = false
                                            } else {
                                                playbackManager.pausePreviewIfActive()
                                                onDismiss()
                                            }
                                            EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                                        }
                                    }
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(inkSecondary.copy(alpha = 0.45f))
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = "YouTube Music",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "YouTube Music",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isExpandedFullPage) {
                                            "Full browser • Preview or send to chat"
                                        } else {
                                            "Scroll up at top to expand full screen"
                                        },
                                        fontSize = 11.sp,
                                        color = inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        isExpandedFullPage = !isExpandedFullPage
                                        hapticManager.performPixelClick(view)
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("music_picker_expand_button")
                                ) {
                                    Icon(
                                        imageVector = if (isExpandedFullPage) {
                                            Icons.Rounded.CloseFullscreen
                                        } else {
                                            Icons.Rounded.OpenInFull
                                        },
                                        contentDescription = if (isExpandedFullPage) "Collapse sheet" else "Expand full screen",
                                        tint = inkSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        playbackManager.pausePreviewIfActive()
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("music_picker_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close music picker",
                                        tint = inkSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Search Bar
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search songs, artists, or paste YouTube link...",
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = inkSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                            cursorColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("music_search_input")
                    )

                    // Quick mood / genre chips when not actively searching a text query
                    AnimatedVisibility(visible = searchQuery.isBlank()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(YouTubeMusicService.quickCategories, key = { it.id }) { cat ->
                                val selected = selectedCategoryId == cat.id
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            selectedCategoryId = cat.id
                                            hapticManager.performPixelClick(view)
                                        }
                                        .testTag("music_category_${cat.id}"),
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = cat.label,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                inkPrimary
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Active inline preview strip
                    val previewTrack = playbackState.activeTrack?.takeIf { playbackState.isPreviewMode }
                    AnimatedVisibility(
                        visible = previewTrack != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        if (previewTrack != null) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isAuroraPulse) {
                                    AuroraPulseElectricBlue.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("music_preview_bar")
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                hapticManager.performPixelClick(view)
                                                if (playbackState.isPlaying || playbackState.isBuffering) {
                                                    playbackManager.pause()
                                                } else {
                                                    playbackManager.resume()
                                                }
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("music_preview_bar_play_pause")
                                        ) {
                                            if (playbackState.isBuffering) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = if (playbackState.isPlaying) "Pause preview" else "Play preview",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (playbackState.isBuffering) {
                                                    "Loading • ${previewTrack.title}"
                                                } else {
                                                    "Previewing • ${previewTrack.title}"
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = previewTrack.artist,
                                                fontSize = 11.sp,
                                                color = inkSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                hapticManager.performMessageSent(view)
                                                playbackManager.pausePreviewIfActive()
                                                onTrackSelected(previewTrack)
                                                onDismiss()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Send", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (!playbackState.errorMessage.isNullOrBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 6.dp, bottom = 4.dp)
                                                .testTag("music_preview_error_banner"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = playbackState.errorMessage.orEmpty(),
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.error,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = {
                                                    hapticManager.performPixelClick(view)
                                                    playbackManager.playTrack(
                                                        track = previewTrack,
                                                        isPreviewMode = true
                                                    )
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Retry", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            if (playbackState.canOpenExternalFallback) {
                                                TextButton(
                                                    onClick = {
                                                        hapticManager.performPixelClick(view)
                                                        runCatching {
                                                            context.startActivity(
                                                                Intent(Intent.ACTION_VIEW, Uri.parse(previewTrack.youtubeWatchUrl()))
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Text("YouTube", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                    if (playbackState.isBuffering) {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(2.5.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = Color.Transparent
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            progress = { playbackState.progressFraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(2.5.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = Color.Transparent
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Non-blocking error/fallback strip
                    if (!errorNotice.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = errorNotice.orEmpty(),
                                    fontSize = 11.sp,
                                    color = inkSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { retryToken++ },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "YouTube Music Results"
                                isFallbackNotice -> "Curated Tracks"
                                else -> "Trending on YouTube Music"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!isLoading && tracks.isNotEmpty()) {
                            Text(
                                text = "${tracks.size} tracks",
                                fontSize = 11.sp,
                                color = inkSecondary
                            )
                        }
                    }

                    // Results List
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .nestedScroll(nestedScrollConnection)
                    ) {
                        when {
                            isLoading -> {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("music_picker_loading")
                                ) {
                                    repeat(4) {
                                        SkeletonTrackRow()
                                    }
                                }
                            }
                            tracks.isEmpty() -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(20.dp)
                                        .testTag("music_picker_empty"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = inkSecondary.copy(alpha = 0.6f),
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "No tracks found",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = inkPrimary
                                    )
                                    Text(
                                        text = "Try another song title, artist, or YouTube Music URL.",
                                        fontSize = 12.sp,
                                        color = inkSecondary
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Browse Trending")
                                    }
                                }
                            }
                            else -> {
                                LazyColumn(
                                    state = listState,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 8.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("music_picker_track_list")
                                ) {
                                    items(tracks, key = { it.videoId }) { track ->
                                        val isPreviewingThis = playbackState.isPreviewMode &&
                                            playbackState.activeTrack?.videoId == track.videoId
                                        val isPreviewPlaying = isPreviewingThis && playbackState.isPlaying

                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable {
                                                    hapticManager.performPixelClick(view)
                                                    playbackManager.toggleTrackPlayback(
                                                        track = track,
                                                        isPreviewMode = true
                                                    )
                                                }
                                                .testTag("music_track_item_${track.videoId}"),
                                            shape = RoundedCornerShape(18.dp),
                                            color = if (isPreviewingThis) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(56.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                ) {
                                                    AsyncImage(
                                                        model = rememberBoundedImageRequest(
                                                            data = track.thumbnailUrl,
                                                            width = 56.dp
                                                        ),
                                                        contentDescription = "${track.title} artwork",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                    if (isPreviewPlaying) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .background(Color.Black.copy(alpha = 0.45f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Equalizer,
                                                                contentDescription = "Playing preview",
                                                                tint = Color.White,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = track.title,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = inkPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val subtitle = buildString {
                                                        append(track.artist)
                                                        if (!track.album.isNullOrBlank()) {
                                                            append(" • ")
                                                            append(track.album)
                                                        }
                                                        append(" • ")
                                                        append(track.formattedDuration())
                                                    }
                                                    Text(
                                                        text = subtitle,
                                                        fontSize = 12.5.sp,
                                                        color = inkSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = track.sourceBadgeLabel,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (track.isOnlineOnly) inkSecondary else MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.testTag("music_picker_badge_${track.videoId}")
                                                    )
                                                }

                                                val isPreviewBuffering = isPreviewingThis && playbackState.isBuffering
                                                // Inline Preview Play/Pause (48dp touch target)
                                                IconButton(
                                                    onClick = {
                                                        hapticManager.performPixelClick(view)
                                                        playbackManager.toggleTrackPlayback(
                                                            track = track,
                                                            isPreviewMode = true
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("music_preview_button_${track.videoId}")
                                                ) {
                                                    if (isPreviewBuffering) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(18.dp),
                                                            strokeWidth = 2.dp,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = if (isPreviewPlaying) {
                                                                Icons.Rounded.Pause
                                                            } else {
                                                                Icons.Rounded.PlayArrow
                                                            },
                                                            contentDescription = if (isPreviewPlaying) {
                                                                "Pause ${track.title}"
                                                            } else {
                                                                "Preview ${track.title}"
                                                            },
                                                            tint = if (isPreviewingThis) {
                                                                MaterialTheme.colorScheme.primary
                                                            } else {
                                                                inkPrimary
                                                            }
                                                        )
                                                    }
                                                }

                                                // Send to chat button (48dp touch target)
                                                FilledTonalIconButton(
                                                    onClick = {
                                                        hapticManager.performMessageSent(view)
                                                        playbackManager.pausePreviewIfActive()
                                                        onTrackSelected(track)
                                                        onDismiss()
                                                    },
                                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                                    ),
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("music_send_button_${track.videoId}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                                        contentDescription = "Send ${track.title}",
                                                        modifier = Modifier.size(18.dp)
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
        }
    }
}

@Composable
private fun SkeletonTrackRow() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.48f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.11f))
                )
            }
        }
    }
}
