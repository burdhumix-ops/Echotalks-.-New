package co.znxdnd.echotalk.ui.components.profile

import android.app.Activity
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import co.znxdnd.echotalk.EchoTalkApplication
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.repository.SavedStoriesRepository
import co.znxdnd.echotalk.data.storage.GoogleDriveConfig
import co.znxdnd.echotalk.data.stories.DriveResult
import co.znxdnd.echotalk.data.stories.DriveService
import co.znxdnd.echotalk.data.stories.SavedStoryResult
import co.znxdnd.echotalk.data.stories.SavedStoryRow
import co.znxdnd.echotalk.data.stories.StoryVisibility
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SavedStoryViewer(
    row: SavedStoryRow,
    isCurrentUser: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity ?: EchoTalkApplication.currentActivity
    val scope = rememberCoroutineScope()

    var token by remember { mutableStateOf<String?>(null) }
    var authResolved by remember { mutableStateOf(false) }
    var localVideoFile by remember { mutableStateOf<File?>(null) }
    var isLoadingMedia by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<String?>(null) }

    var showReportDialog by remember { mutableStateOf(false) }
    var isSubmittingReport by remember { mutableStateOf(false) }
    var reportFeedback by remember { mutableStateOf<String?>(null) }
    var showBlockDialog by remember { mutableStateOf(false) }

    val isVideo = row.mediaType.equals("video", ignoreCase = true)
    val isOnlyMe = row.storyVisibility == StoryVisibility.ONLY_ME

    LaunchedEffect(row.id) {
        if (activity != null) {
            when (val auth = DriveService.authorize(activity)) {
                is DriveService.Auth.Token -> token = auth.value
                else -> {}
            }
        }
        authResolved = true

        if (isVideo && isOnlyMe) {
            val tok = token
            if (tok == null) {
                mediaError = "Sign in to Google Drive to view this private story."
                return@LaunchedEffect
            }
            isLoadingMedia = true
            val tempTarget = File(context.cacheDir, "saved_vid_${row.id}.mp4")
            val dlRes = withContext(Dispatchers.IO) {
                DriveService.downloadToFile(tok, row.driveFileId, tempTarget)
            }
            isLoadingMedia = false
            if (dlRes is DriveResult.Ok) {
                localVideoFile = tempTarget
            } else {
                mediaError = "Could not load video from Google Drive."
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            localVideoFile?.delete()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("saved_story_viewer")
        ) {
            // Media Display
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoadingMedia -> {
                        CircularProgressIndicator(color = Color.White)
                    }
                    mediaError != null -> {
                        Text(
                            text = mediaError.orEmpty(),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                    isVideo -> {
                        val apiKey = GoogleDriveConfig.apiKey
                        val useBearerForPublic = !isOnlyMe && apiKey.isBlank() && isCurrentUser && token != null
                        val videoUri = when {
                            isOnlyMe -> localVideoFile?.let { Uri.fromFile(it) }
                            apiKey.isNotBlank() -> Uri.parse(DriveService.viewAddress(row.driveFileId, apiKey))
                            useBearerForPublic -> Uri.parse("https://www.googleapis.com/drive/v3/files/${row.driveFileId}?alt=media")
                            else -> Uri.parse(GoogleDriveConfig.buildDriveMediaUrl(row.driveFileId, usePublicExportFallback = true))
                        }

                        if (videoUri != null) {
                            val headers = if (useBearerForPublic && token != null) {
                                mapOf("Authorization" to "Bearer $token")
                            } else {
                                emptyMap()
                            }
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        val mc = MediaController(ctx)
                                        mc.setAnchorView(this)
                                        setMediaController(mc)
                                        if (headers.isNotEmpty()) {
                                            setVideoURI(videoUri, headers)
                                        } else {
                                            setVideoURI(videoUri)
                                        }
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            start()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                    else -> {
                        // Image
                        val apiKey = GoogleDriveConfig.apiKey
                        val imageModel = when {
                            isOnlyMe || (apiKey.isBlank() && isCurrentUser && token != null) -> {
                                token?.let { tok ->
                                    ImageRequest.Builder(context)
                                        .data("https://www.googleapis.com/drive/v3/files/${row.driveFileId}?alt=media")
                                        .addHeader("Authorization", "Bearer $tok")
                                        .crossfade(true)
                                        .build()
                                }
                            }
                            apiKey.isNotBlank() -> {
                                ImageRequest.Builder(context)
                                    .data(DriveService.viewAddress(row.driveFileId, apiKey))
                                    .crossfade(true)
                                    .build()
                            }
                            else -> {
                                ImageRequest.Builder(context)
                                    .data(GoogleDriveConfig.buildDriveMediaUrl(row.driveFileId, usePublicExportFallback = true))
                                    .crossfade(true)
                                    .build()
                            }
                        }

                        if (imageModel != null) {
                            AsyncImage(
                                model = imageModel,
                                contentDescription = "Saved story image",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (isOnlyMe && authResolved) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Private story",
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Connect Google Drive to view this private story.",
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                }
            }

            // Top Header: Close + Report
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close viewer", tint = Color.White)
                }

                if (!isCurrentUser) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showReportDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("saved_story_viewer_report_button")
                        ) {
                            Icon(Icons.Default.Flag, contentDescription = "Report story", tint = Color.White)
                        }
                        IconButton(
                            onClick = { showBlockDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("saved_story_viewer_block_button")
                        ) {
                            Icon(Icons.Default.Block, contentDescription = "Block user", tint = Color.White)
                        }
                    }
                }
            }

            // Bottom Caption & Feedback
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!row.caption.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = row.caption,
                            color = Color.White,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                reportFeedback?.let { msg ->
                    Text(
                        text = msg,
                        color = Color.White,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(6.dp)
                    )
                }
            }
        }
    }

    // Report Dialog
    if (showReportDialog) {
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
            onDismissRequest = { if (!isSubmittingReport) showReportDialog = false },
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
                                subjectUserId = row.posterId,
                                reasonCode = selectedReasonCode,
                                mediaType = row.mediaType,
                                driveFileId = row.driveFileId,
                                caption = row.caption
                            )
                            isSubmittingReport = false
                            showReportDialog = false
                            reportFeedback = when (res) {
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
                    onClick = { showReportDialog = false },
                    enabled = !isSubmittingReport
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBlockDialog) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text("Block User?", fontWeight = FontWeight.Bold) },
            text = {
                Text("They won't be able to see your stories, message you, or call you.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        EchoTalkRepository.getInstance().blockUser(row.posterId)
                        showBlockDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
