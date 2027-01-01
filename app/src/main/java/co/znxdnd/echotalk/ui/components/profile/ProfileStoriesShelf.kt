package co.znxdnd.echotalk.ui.components.profile

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import co.znxdnd.echotalk.ui.components.showUndoWithCommit
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import co.znxdnd.echotalk.EchoTalkApplication
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.SavedStoriesRepository
import co.znxdnd.echotalk.data.storage.GoogleDriveConfig
import co.znxdnd.echotalk.data.stories.DriveService
import co.znxdnd.echotalk.data.stories.SavedStoryResult
import co.znxdnd.echotalk.data.stories.SavedStoryRow
import co.znxdnd.echotalk.data.stories.SavedStoryRules
import co.znxdnd.echotalk.data.stories.StoryQuality
import co.znxdnd.echotalk.data.stories.StoryRules
import co.znxdnd.echotalk.data.stories.StoryVisibility
import kotlinx.coroutines.launch

@Composable
fun ProfileStoriesShelf(
    posterId: String,
    isCurrentUser: Boolean,
    onStoryClick: (SavedStoryRow) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity ?: EchoTalkApplication.currentActivity
    val scope = rememberCoroutineScope()

    var savedRows by remember { mutableStateOf<List<SavedStoryRow>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var userToken by remember { mutableStateOf<String?>(null) }

    // Dialog state
    var selectedRowForVisibility by remember { mutableStateOf<SavedStoryRow?>(null) }
    var chosenVisibility by remember { mutableStateOf(StoryVisibility.FRIENDS) }
    var isChangingVisibility by remember { mutableStateOf(false) }

    var selectedRowForReport by remember { mutableStateOf<SavedStoryRow?>(null) }
    var isSubmittingReport by remember { mutableStateOf(false) }
    var showBlockUserDialog by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    fun refresh() {
        scope.launch {
            isLoading = true
            when (val res = SavedStoriesRepository.load(posterId)) {
                is SavedStoryResult.Success -> savedRows = res.data
                is SavedStoryResult.Failure -> {}
            }
            isLoading = false
        }
    }

    val changeVersion by SavedStoriesRepository.changeVersion.collectAsState()

    LaunchedEffect(posterId, changeVersion) {
        if (isCurrentUser && activity != null) {
            when (val auth = DriveService.authorize(activity)) {
                is DriveService.Auth.Token -> userToken = auth.value
                else -> {}
            }
        }
        refresh()
    }

    // Hide the whole section when empty for other people
    if (!isLoading && savedRows.isEmpty() && !isCurrentUser) {
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .testTag("profile_stories_shelf"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Stories",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (savedRows.isNotEmpty()) {
                Text(
                    text = "${savedRows.size} saved",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (isLoading && savedRows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        } else if (savedRows.isEmpty() && isCurrentUser) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Text(
                    text = "Save a story from your stories to show it here.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(savedRows, key = { it.id }) { row ->
                    SavedStoryTile(
                        row = row,
                        isCurrentUser = isCurrentUser,
                        token = userToken,
                        onClick = { onStoryClick(row) },
                        onChangeVisibility = {
                            chosenVisibility = row.storyVisibility
                            selectedRowForVisibility = row
                        },
                        onRemove = {
                            val previousRows = savedRows
                            savedRows = savedRows.filterNot { it.id == row.id }
                            scope.launch {
                                showUndoWithCommit(
                                    hostState = snackbarHostState,
                                    message = "Removed from profile",
                                    onRestore = { savedRows = previousRows },
                                    onCommit = {
                                        when (val res = SavedStoriesRepository.remove(row)) {
                                            is SavedStoryResult.Success -> refresh()
                                            is SavedStoryResult.Failure -> throw IllegalStateException(res.message)
                                        }
                                    },
                                    onError = { msg -> statusMessage = msg }
                                )
                            }
                        },
                        onReport = {
                            selectedRowForReport = row
                        },
                        onBlock = {
                            showBlockUserDialog = true
                        }
                    )
                }
            }
        }

        // Status message
        statusMessage?.let { msg ->
            Text(
                text = msg,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }

    // Change Visibility Dialog
    val visibilityRow = selectedRowForVisibility
    if (visibilityRow != null) {
        val row = visibilityRow
        AlertDialog(
            onDismissRequest = { if (!isChangingVisibility) selectedRowForVisibility = null },
            title = { Text("Change Visibility", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Select visibility on your profile:")
                    StoryVisibility.entries.forEach { vis ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { chosenVisibility = vis }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = chosenVisibility == vis,
                                onClick = { chosenVisibility = vis }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(vis.label, fontWeight = if (chosenVisibility == vis) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val act = activity ?: return@Button
                        isChangingVisibility = true
                        scope.launch {
                            val res = SavedStoriesRepository.changeVisibility(act, row, chosenVisibility)
                            isChangingVisibility = false
                            selectedRowForVisibility = null
                            if (res is SavedStoryResult.Success) {
                                statusMessage = "Visibility updated."
                                refresh()
                            } else if (res is SavedStoryResult.Failure) {
                                statusMessage = res.message
                            }
                        }
                    },
                    enabled = !isChangingVisibility
                ) {
                    Text(if (isChangingVisibility) "Updating..." else "Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { selectedRowForVisibility = null },
                    enabled = !isChangingVisibility
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Report Dialog for Other People's Saved Stories
    val reportRow = selectedRowForReport
    if (reportRow != null) {
        val row = reportRow
        val reportReasons = remember {
            listOf(
                "Harassment" to "harassment",
                "Hate speech" to "hate_speech",
                "Threats or violence" to "threats_violence",
                "Sexual content" to "sexual_explicit",
                "Graphic violence" to "graphic_violence",
                "Self-harm" to "self_harm",
                "Scam or impersonation" to "scam_impersonation",
                "Spam or abuse" to "spam_abuse",
                "Child sexual abuse material" to "csam"
            )
        }
        var selectedReasonCode by remember { mutableStateOf("harassment") }

        AlertDialog(
            onDismissRequest = { if (!isSubmittingReport) selectedRowForReport = null },
            title = { Text("Report Story", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Select a reason for reporting this story:", fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    reportReasons.forEach { (label, code) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedReasonCode = code }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = selectedReasonCode == code,
                                onClick = { selectedReasonCode = code }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = if (selectedReasonCode == code) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isSubmittingReport = true
                        scope.launch {
                            val res = SavedStoriesRepository.submitStoryReport(
                                subjectUserId = posterId,
                                reasonCode = selectedReasonCode,
                                mediaType = row.mediaType,
                                driveFileId = row.driveFileId,
                                caption = row.caption
                            )
                            isSubmittingReport = false
                            selectedRowForReport = null
                            statusMessage = when (res) {
                                is SavedStoryResult.Success -> "Thank you. Our team will review it."
                                is SavedStoryResult.Failure -> res.message
                            }
                        }
                    },
                    enabled = !isSubmittingReport
                ) {
                    Text(if (isSubmittingReport) "Submitting..." else "Submit Report")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { selectedRowForReport = null },
                    enabled = !isSubmittingReport
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBlockUserDialog) {
        AlertDialog(
            onDismissRequest = { showBlockUserDialog = false },
            title = { Text("Block User?", fontWeight = FontWeight.Bold) },
            text = {
                Text("They won't be able to see your stories, message you, or call you.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        EchoTalkRepository.getInstance().blockUser(posterId)
                        showBlockUserDialog = false
                        savedRows = emptyList()
                        statusMessage = "User blocked."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockUserDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SavedStoryTile(
    row: SavedStoryRow,
    isCurrentUser: Boolean,
    token: String?,
    onClick: () -> Unit,
    onChangeVisibility: () -> Unit,
    onRemove: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    val isVideo = row.mediaType.equals("video", ignoreCase = true)

    Box(
        modifier = Modifier
            .width(96.dp)
            .height(150.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF141824))
            .clickable { onClick() }
            .testTag("saved_story_tile_${row.id}")
    ) {
        // Tile media content
        if (isVideo) {
            // Video tile: dark tile with play icon and duration label
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                val label = SavedStoryRules.durationLabel(row.durationMs)
                if (label.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        } else {
            // Image tile
            val isOnlyMe = row.storyVisibility == StoryVisibility.ONLY_ME
            if (isOnlyMe) {
                if (token != null) {
                    val request = remember(row.driveFileId, token) {
                        ImageRequest.Builder(context)
                            .data("https://www.googleapis.com/drive/v3/files/${row.driveFileId}?alt=media")
                            .addHeader("Authorization", "Bearer $token")
                            .size(240)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = "Saved story image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Lock, contentDescription = "Only me story", tint = Color.White.copy(alpha = 0.6f))
                    }
                }
            } else {
                val apiKey = GoogleDriveConfig.apiKey
                if (apiKey.isBlank() && isCurrentUser && token != null) {
                    val request = remember(row.driveFileId, token) {
                        ImageRequest.Builder(context)
                            .data("https://www.googleapis.com/drive/v3/files/${row.driveFileId}?alt=media")
                            .addHeader("Authorization", "Bearer $token")
                            .size(240)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = "Saved story image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val url = if (apiKey.isNotBlank()) {
                        DriveService.viewAddress(row.driveFileId, apiKey)
                    } else {
                        GoogleDriveConfig.buildDriveMediaUrl(row.driveFileId, usePublicExportFallback = true)
                    }
                    val request = remember(url) {
                        ImageRequest.Builder(context)
                            .data(url)
                            .size(240)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = "Saved story image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Dark gradient overlay for pill/icons visibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.35f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.65f)
                        )
                    )
                )
        )

        // Top Row: Quality pill and Menu button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Quality pill
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.6f)
            ) {
                Text(
                    text = row.storyQuality.label,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            // Menu button (48 dp area)
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("saved_story_menu_${row.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Story options",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    if (isCurrentUser) {
                        DropdownMenuItem(
                            text = { Text("Change visibility") },
                            onClick = {
                                showMenu = false
                                onChangeVisibility()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove from profile", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                showMenu = false
                                onRemove()
                            }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Report") },
                            onClick = {
                                showMenu = false
                                onReport()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Block user", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                showMenu = false
                                onBlock()
                            }
                        )
                    }
                }
            }
        }

        // Bottom: Visibility Icon
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
        ) {
            val icon = when (row.storyVisibility) {
                StoryVisibility.PUBLIC -> Icons.Default.Public
                StoryVisibility.FRIENDS -> Icons.Default.Group
                StoryVisibility.ONLY_ME -> Icons.Default.Lock
            }
            Icon(
                imageVector = icon,
                contentDescription = row.storyVisibility.label,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
