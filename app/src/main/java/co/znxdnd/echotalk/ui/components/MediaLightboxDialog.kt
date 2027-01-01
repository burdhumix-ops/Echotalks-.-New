package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.layout.onSizeChanged
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.SubcomposeAsyncImage
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.media.MediaImportFormatting
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.image.ProImageEngine
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * Full-screen pinch-to-zoom & double-tap zoom lightbox for photos and studio artworks in chat,
 * with direct Re-Edit in Pro Studio support.
 */
@Composable
fun MediaLightboxDialog(
    message: ChatMessage,
    onDismiss: () -> Unit,
    onEditInStudio: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = remember(context) { EchoHapticManager.getInstance(context) }
    val scope = rememberCoroutineScope()
    var isSaving by remember { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
        scale = nextScale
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

    val mediaUrl = message.mediaUrl
    val hasDisplayableUrl = !mediaUrl.isNullOrBlank() &&
        (mediaUrl.startsWith("/") || mediaUrl.startsWith("http") || mediaUrl.startsWith("content://") || mediaUrl.startsWith("file://"))
    val isVideo = remember(mediaUrl) { MediaImportFormatting.isVideoReference(mediaUrl) }

    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    val colorScheme = MaterialTheme.colorScheme
    val frostedDarkBg = Color(0xFF0A1020).copy(alpha = 0.78f)
    val frostedDarkBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = if (isAuroraPulse) Color.Transparent else Color(0xF7030712)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isAuroraPulse) {
                    AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
                }
                // Zoomable Media Viewport (or interactive VideoView for videos)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 76.dp, horizontal = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .onSizeChanged { viewportSize = it }
                        .then(
                            if (!isVideo) {
                                Modifier
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onDoubleTap = {
                                                haptic.performPixelClick(view)
                                                if (scale > 1.2f) {
                                                    scale = 1f
                                                    offset = Offset.Zero
                                                } else {
                                                    scale = 2.2f
                                                }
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
                    val mediaModifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                    val safeMediaUrl = mediaUrl?.takeIf { hasDisplayableUrl }
                    if (safeMediaUrl != null && isVideo) {
                        var videoReady by remember(safeMediaUrl) { mutableStateOf(false) }
                        var videoFailed by remember(safeMediaUrl) { mutableStateOf(false) }
                        val resolvedUri = remember(safeMediaUrl) {
                            if (safeMediaUrl.startsWith("/")) Uri.fromFile(File(safeMediaUrl)) else Uri.parse(safeMediaUrl)
                        }
                        val videoViewRef = remember(resolvedUri) { mutableStateOf<VideoView?>(null) }
                        DisposableEffect(resolvedUri) {
                            onDispose {
                                runCatching {
                                    videoViewRef.value?.setMediaController(null)
                                    videoViewRef.value?.setOnPreparedListener(null)
                                    videoViewRef.value?.setOnErrorListener(null)
                                    videoViewRef.value?.stopPlayback()
                                }
                                videoViewRef.value = null
                            }
                        }
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        val mc = MediaController(ctx)
                                        mc.setAnchorView(this)
                                        setMediaController(mc)
                                        setOnPreparedListener { mp ->
                                            videoReady = true
                                            mp.isLooping = true
                                            start()
                                        }
                                        setOnErrorListener { _, _, _ ->
                                            videoFailed = true
                                            true
                                        }
                                        runCatching { setVideoURI(resolvedUri) }.onFailure { videoFailed = true }
                                        videoViewRef.value = this
                                    }
                                },
                                onRelease = { viewToRelease ->
                                    runCatching {
                                        viewToRelease.setMediaController(null)
                                        viewToRelease.setOnPreparedListener(null)
                                        viewToRelease.setOnErrorListener(null)
                                        viewToRelease.stopPlayback()
                                    }
                                    if (videoViewRef.value === viewToRelease) {
                                        videoViewRef.value = null
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (!videoReady && !videoFailed) {
                                CircularProgressIndicator(color = colorScheme.primary)
                            }
                            if (videoFailed) {
                                Text(
                                    text = "Unable to play video",
                                    color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    } else if (safeMediaUrl != null) {
                        SubcomposeAsyncImage(
                            model = if (safeMediaUrl.startsWith("/")) File(safeMediaUrl) else safeMediaUrl,
                            contentDescription = message.text,
                            contentScale = ContentScale.Fit,
                            modifier = mediaModifier,
                            loading = {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(
                                        progress = { 0.65f },
                                        color = colorScheme.primary
                                    )
                                }
                            },
                            error = {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_echotalk_logo_1792796066052),
                                    contentDescription = message.text,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.ic_echotalk_logo_1792796066052),
                            contentDescription = message.text,
                            contentScale = ContentScale.Fit,
                            modifier = mediaModifier
                        )
                    }
                }

                // Top Metadata + Close Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else frostedDarkBg,
                        border = if (isAuroraPulse) auroraGlassBorder(0.75f, AuroraGlassTint.DIALOG) else frostedDarkBorder
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = message.sender,
                                color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isVideo) "${message.timestamp} • Video Playback"
                                else "${message.timestamp} • Pinch or double-tap to zoom (${String.format(Locale.US, "%.1fx", scale)})",
                                color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp
                            )
                        }
                    }
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else frostedDarkBg,
                        border = if (isAuroraPulse) auroraGlassBorder(0.75f, AuroraGlassTint.DIALOG) else frostedDarkBorder
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("media_lightbox_close")
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close Viewer",
                                tint = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                            )
                        }
                    }
                }

                // Bottom Studio Actions Dock
                val dockTextColor = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                val dockOutlineColor = if (isAuroraPulse) AuroraPulseRoyalBlue.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.22f)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else frostedDarkBg,
                    border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.DIALOG) else frostedDarkBorder
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!isVideo) {
                                OutlinedButton(
                                    onClick = {
                                        haptic.performPixelTick(view)
                                        scale = if (scale > 1.2f) 1f else 2f
                                        if (scale == 1f) offset = Offset.Zero
                                    },
                                    border = null,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = dockOutlineColor.copy(alpha = 0.16f),
                                        contentColor = dockTextColor
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (scale > 1.2f) Icons.Default.ZoomOutMap else Icons.Default.ZoomIn,
                                        contentDescription = null,
                                        tint = dockTextColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (scale > 1.2f) "Reset" else "2x Zoom", color = dockTextColor, fontSize = 11.sp)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            val safeActionUrl = mediaUrl?.takeIf { hasDisplayableUrl }
                            if (safeActionUrl != null) {
                                OutlinedButton(
                                    onClick = {
                                        if (isSaving) return@OutlinedButton
                                        isSaving = true
                                        scope.launch {
                                            val res = ProImageEngine.saveMediaUrlToGallery(context, safeActionUrl)
                                            isSaving = false
                                            res.onSuccess { savedLabel ->
                                                haptic.performPixelConfirm(view)
                                                Toast.makeText(context, "Saved to $savedLabel!", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    enabled = !isSaving,
                                    border = null,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = dockOutlineColor.copy(alpha = 0.16f),
                                        contentColor = dockTextColor
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("media_lightbox_save")
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = dockTextColor)
                                    } else {
                                        Icon(
                                            Icons.Default.Download,
                                            contentDescription = null,
                                            tint = if (isAuroraPulse) Color(0xFF047857) else Color(0xFF34D399),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Save", color = dockTextColor, fontSize = 11.sp)
                                    }
                                }
                            }

                            if (safeActionUrl != null && !isVideo && onEditInStudio != null) {
                                Button(
                                    onClick = {
                                        haptic.performPixelClick(view)
                                        onEditInStudio(safeActionUrl)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isAuroraPulse) AuroraPulseRoyalBlue else colorScheme.primary,
                                        contentColor = if (isAuroraPulse) Color.White else colorScheme.onPrimary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("media_lightbox_edit_studio")
                                ) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Edit in Studio", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
