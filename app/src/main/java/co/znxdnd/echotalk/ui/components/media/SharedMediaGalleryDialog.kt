package co.znxdnd.echotalk.ui.components.media

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import co.znxdnd.echotalk.audio.AudioTranscriptionEngine
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.components.AudioWaveformBar
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics

enum class GalleryTab(val title: String) {
    MEDIA("Media"),
    VOICE("Voice Notes"),
    SAVED("Pinned & Saved")
}

@Composable
fun SharedMediaGalleryDialog(
    partner: User,
    messages: List<ChatMessage>,
    pinnedMessageIds: Set<String>,
    bookmarkedMessageIds: Set<String>,
    initialTab: GalleryTab = GalleryTab.MEDIA,
    onDismiss: () -> Unit,
    onJumpToMessage: (String) -> Unit,
    onDeleteMessages: (List<String>) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticManager = remember { EchoHapticManager.getInstance(context) }

    var selectedTab by remember { mutableStateOf(initialTab) }
    var isSelectMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }

    val mediaMessages = remember(messages) {
        messages.filter { !it.mediaUrl.isNullOrBlank() || it.isDoodle }
    }
    val voiceMessages = remember(messages) {
        messages.filter { it.isAudio }
    }
    val savedMessages = remember(messages, pinnedMessageIds, bookmarkedMessageIds) {
        messages.filter { pinnedMessageIds.contains(it.id) || bookmarkedMessageIds.contains(it.id) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 28.dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .testTag("shared_media_gallery_dialog"),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            EchoHaptics.tick(view, hapticManager.isVibrationEnabled)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("gallery_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close shared media")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Shared Content",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "with ${partner.name}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            hapticManager.performPixelTick(view)
                            isSelectMode = !isSelectMode
                            if (!isSelectMode) selectedIds.clear()
                        },
                        modifier = Modifier.testTag("gallery_select_mode_toggle")
                    ) {
                        Text(
                            text = if (isSelectMode) "Done" else "Select",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Tab Selector
                TabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    GalleryTab.entries.forEach { tab ->
                        val count = when (tab) {
                            GalleryTab.MEDIA -> mediaMessages.size
                            GalleryTab.VOICE -> voiceMessages.size
                            GalleryTab.SAVED -> savedMessages.size
                        }
                        Tab(
                            selected = selectedTab == tab,
                            onClick = {
                                EchoHaptics.tick(view, hapticManager.isVibrationEnabled)
                                selectedTab = tab
                            },
                            text = { Text("${tab.title} ($count)", fontSize = 12.5.sp, maxLines = 1) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                // Tab Content
                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        GalleryTab.MEDIA -> {
                            if (mediaMessages.isEmpty()) {
                                EmptyGalleryState("No photos or videos shared yet")
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    contentPadding = PaddingValues(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(mediaMessages, key = { it.id }) { msg ->
                                        val isSelected = selectedIds.contains(msg.id)
                                        Box(
                                            modifier = Modifier
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable {
                                                    if (isSelectMode) {
                                                        if (isSelected) selectedIds.remove(msg.id)
                                                        else selectedIds.add(msg.id)
                                                        EchoHaptics.tick(view, hapticManager.isVibrationEnabled)
                                                    } else {
                                                        onJumpToMessage(msg.id)
                                                        onDismiss()
                                                    }
                                                }
                                        ) {
                                            AsyncImage(
                                                model = msg.mediaUrl,
                                                contentDescription = "Media item",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (isSelectMode) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .padding(4.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.4f))
                                                        .border(1.dp, Color.White, CircleShape)
                                                        .align(Alignment.TopEnd),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isSelected) {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        GalleryTab.VOICE -> {
                            if (voiceMessages.isEmpty()) {
                                EmptyGalleryState("No voice notes in this conversation")
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(voiceMessages, key = { it.id }) { msg ->
                                        val isSelected = selectedIds.contains(msg.id)
                                        val transcript = AudioTranscriptionEngine.getTranscript(msg)
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (isSelectMode) {
                                                        if (isSelected) selectedIds.remove(msg.id) else selectedIds.add(msg.id)
                                                        EchoHaptics.tick(view, hapticManager.isVibrationEnabled)
                                                    } else {
                                                        onJumpToMessage(msg.id)
                                                        onDismiss()
                                                    }
                                                }
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    AudioWaveformBar(
                                                        duration = msg.audioDuration ?: "0:05",
                                                        waveform = msg.audioWaveform,
                                                        isSentByMe = false,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Text(msg.timestamp, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                if (transcript.isNotBlank()) {
                                                    Text(
                                                        text = "\"$transcript\"",
                                                        fontSize = 11.5.sp,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(top = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        GalleryTab.SAVED -> {
                            if (savedMessages.isEmpty()) {
                                EmptyGalleryState("No pinned or bookmarked messages")
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(savedMessages, key = { it.id }) { msg ->
                                        val isPinned = pinnedMessageIds.contains(msg.id)
                                        val isBookmarked = bookmarkedMessageIds.contains(msg.id)
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onJumpToMessage(msg.id)
                                                    onDismiss()
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isPinned) Icons.Default.PushPin else Icons.Default.Bookmark,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(msg.sender, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                        Text(msg.timestamp, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    Text(
                                                        text = msg.text.ifBlank { if (msg.isAudio) "[Voice Note]" else "[Media]" },
                                                        fontSize = 12.sp,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(top = 2.dp)
                                                    )
                                                }
                                                Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = "Jump", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Batch Actions Bottom Strip
                AnimatedVisibility(visible = isSelectMode && selectedIds.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
                        tonalElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${selectedIds.size} selected",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        EchoHaptics.tick(view, hapticManager.isVibrationEnabled)
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val texts = messages.filter { selectedIds.contains(it.id) }.joinToString("\n") { it.text }
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Exported Messages", texts))
                                        Toast.makeText(context, "${selectedIds.size} items copied", Toast.LENGTH_SHORT).show()
                                        isSelectMode = false
                                        selectedIds.clear()
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Export")
                                }
                                Button(
                                    onClick = {
                                        EchoHaptics.confirm(view, hapticManager.isVibrationEnabled)
                                        onDeleteMessages(selectedIds.toList())
                                        isSelectMode = false
                                        selectedIds.clear()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete")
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
private fun EmptyGalleryState(message: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.FolderOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = message,
                fontSize = 13.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
