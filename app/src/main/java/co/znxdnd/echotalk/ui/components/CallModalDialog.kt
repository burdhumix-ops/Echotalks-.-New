package co.znxdnd.echotalk.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalWifiStatusbarConnectedNoInternet4
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import co.znxdnd.echotalk.calling.AudioOutputRoute
import co.znxdnd.echotalk.calling.CallState
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.calling.CallUiState
import co.znxdnd.echotalk.calling.NetworkQualityLevel
import co.znxdnd.echotalk.calling.PermissionNeed
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.track.VideoTrack

@Composable
fun CallModalDialog(
    uiState: CallUiState,
    remoteVideoTrack: VideoTrack?,
    localVideoTrack: VideoTrack?,
    onInitRenderer: (TextureViewRenderer) -> Unit,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onSelectAudioRoute: (AudioOutputRoute) -> Unit,
    onRetryPermission: () -> Unit,
    onDismissPermissionRationale: () -> Unit,
    onEndCall: () -> Unit,
    onDismissTerminal: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = remember(context) { EchoHapticManager.getInstance(context) }
    val partner = uiState.partner ?: return

    val adaptiveLayout = co.znxdnd.echotalk.ui.layout.LocalAdaptiveLayout.current
    val isCover = adaptiveLayout.isShortAndNarrow
    val isTabletopMode = adaptiveLayout.isTabletop && adaptiveLayout.hinge.hasHinge

    var showAudioMenu by remember { mutableStateOf(false) }

    val statusDotColor = when (uiState.state) {
        CallState.CONNECTED -> Color(0xFF10B981)
        CallState.RECONNECTING, CallState.CONNECTING, CallState.OUTGOING_RINGING -> Color(0xFFF59E0B)
        CallState.ENDED -> Color(0xFF94A3B8)
        else -> Color(0xFFE11D48)
    }

    val headerStatusText = remember(uiState.state, uiState.statusMessage, uiState.durationSeconds) {
        when (uiState.state) {
            CallState.CONNECTED -> "Connected • ${uiState.formattedDuration}"
            CallState.RECONNECTING -> "Reconnecting • ${uiState.formattedDuration}"
            else -> uiState.statusMessage.ifBlank { uiState.callType.label }
        }
    }

    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    val colorScheme = MaterialTheme.colorScheme
    val isRingingOrConnecting = uiState.state == CallState.OUTGOING_RINGING || uiState.state == CallState.CONNECTING
    val animatePulse = isRingingOrConnecting && EchoAnimations.isAmbientAnimationAllowed()
    val ringPulseScale: Float
    val ringPulseAlpha: Float
    if (animatePulse) {
        val infiniteTransition = rememberInfiniteTransition(label = "outgoing_call_pulse")
        val animatedScale by infiniteTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.36f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "outgoing_pulse_scale"
        )
        val animatedAlpha by infiniteTransition.animateFloat(
            initialValue = 0.48f,
            targetValue = 0.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "outgoing_pulse_alpha"
        )
        ringPulseScale = animatedScale
        ringPulseAlpha = animatedAlpha
    } else {
        ringPulseScale = 1.1f
        ringPulseAlpha = if (isRingingOrConnecting) 0.22f else 0f
    }

    Dialog(
        onDismissRequest = {
            if (uiState.state.isTerminal) onDismissTerminal() else onEndCall()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("call_modal_dialog"),
            color = if (isAuroraPulse) Color.Transparent else Color(0xFF020617)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isAuroraPulse) Modifier
                        else Modifier.background(
                            Brush.verticalGradient(
                                listOf(
                                    colorScheme.surfaceContainerHigh.copy(alpha = 0.36f),
                                    Color(0xFF050B18),
                                    Color(0xFF020617)
                                )
                            )
                        )
                    )
            ) {
                if (isAuroraPulse) {
                    AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
                }
                // Top Call Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(
                            horizontal = if (isCover) 10.dp else 20.dp,
                            vertical = if (isCover) 4.dp else 12.dp
                        )
                        .align(Alignment.TopCenter),
                    verticalArrangement = Arrangement.spacedBy(if (isCover) 4.dp else 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isCover) 5.dp else 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isCover) 8.dp else 10.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                            Text(
                                text = headerStatusText,
                                fontSize = if (isCover) 11.5.sp else 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("call_header_status")
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.CYAN) else Color(0x336366F1),
                            border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.CYAN)
                            else null
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = if (isCover) 6.dp else 8.dp, vertical = if (isCover) 2.dp else 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Security,
                                    contentDescription = null,
                                    tint = if (uiState.isPoorConnection) Color(0xFFF59E0B) else Color(0xFF10B981),
                                    modifier = Modifier.size(if (isCover) 10.dp else 12.dp)
                                )
                                Text(
                                    text = if (uiState.state == CallState.CONNECTED) uiState.networkQuality.label else "LiveKit WebRTC",
                                    fontSize = if (isCover) 9.sp else 10.sp,
                                    color = if (isAuroraPulse) AuroraPulseInkPrimary else Color(0xFF818CF8),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Poor connectivity / Reconnecting banner
                    if (uiState.isPoorConnection || uiState.state == CallState.RECONNECTING) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("call_poor_network_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0x3DF59E0B)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SignalWifiStatusbarConnectedNoInternet4,
                                    contentDescription = "Poor internet connectivity",
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (uiState.state == CallState.RECONNECTING) {
                                        "Connection interrupted. Attempting automatic recovery..."
                                    } else {
                                        "Poor internet connection — adapting video/audio quality"
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFFEF3C7)
                                )
                            }
                        }
                    }
                }

                // Center Stage: Error / Permission Card / Video Stream / Voice Stage
                val centerTopPadding = if (isCover) 44.dp else 84.dp
                val centerBottomPadding = if (isTabletopMode) {
                    (adaptiveLayout.bottomPaneHeightDp + 16.dp).coerceAtLeast(110.dp)
                } else if (isCover) {
                    68.dp
                } else {
                    128.dp
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = centerTopPadding, bottom = centerBottomPadding),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        uiState.state.isTerminal && uiState.state != CallState.ENDED -> {
                            TerminalCallStatusCard(
                                title = uiState.errorTitle ?: uiState.statusMessage,
                                detail = uiState.errorDetail ?: "The call could not continue.",
                                isLimitReached = uiState.state == CallState.LIMIT_REACHED,
                                onClose = onDismissTerminal
                            )
                        }
                        uiState.state == CallState.REQUESTING_PERMISSIONS || uiState.permissionRationaleVisible -> {
                            PermissionRationaleCard(
                                need = uiState.pendingPermissionNeed,
                                permanentlyDenied = uiState.permissionPermanentlyDenied,
                                isCallAlreadyActive = uiState.state == CallState.CONNECTED || uiState.state == CallState.CONNECTING,
                                onGrantClick = onRetryPermission,
                                onOpenSettingsClick = {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                                onCancel = {
                                    if (uiState.state == CallState.CONNECTED || uiState.state == CallState.CONNECTING) {
                                        onDismissPermissionRationale()
                                    } else {
                                        onEndCall()
                                    }
                                }
                            )
                        }
                        uiState.hasRemoteVideo && remoteVideoTrack != null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (isCover) 0.98f else 0.94f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(if (isCover) 18.dp else 32.dp))
                                    .background(if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.BLUE) else Color(0xFF0F172A))
                                    .border(2.dp, Color(0xFF818CF8).copy(alpha = 0.4f), RoundedCornerShape(if (isCover) 18.dp else 32.dp))
                            ) {
                                LiveKitVideoView(
                                    track = remoteVideoTrack,
                                    mirror = false,
                                    onInitRenderer = onInitRenderer,
                                    modifier = Modifier.fillMaxSize()
                                )

                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(if (isCover) 8.dp else 16.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = partner.name,
                                        fontSize = if (isCover) 11.sp else 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        else -> {
                            // Voice Call or Camera-off Stage
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(if (isCover) 8.dp else 16.dp),
                                modifier = Modifier.padding(horizontal = if (isCover) 12.dp else 24.dp)
                            ) {
                                val avatarSize = if (isCover) 68.dp else 128.dp
                                val haloSize = if (isCover) 82.dp else 156.dp
                                Box(
                                    modifier = Modifier.size(haloSize),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (ringPulseAlpha > 0.01f) {
                                        Box(
                                            modifier = Modifier
                                                .size(avatarSize)
                                                .graphicsLayer {
                                                    scaleX = ringPulseScale
                                                    scaleY = ringPulseScale
                                                    alpha = ringPulseAlpha
                                                }
                                                .border(2.5.dp, statusDotColor, CircleShape)
                                        )
                                    }
                                    Box(modifier = Modifier.size(avatarSize)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                                .background(colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (partner.avatarUrl.isNotBlank()) {
                                                SubcomposeAsyncImage(
                                                    model = rememberBoundedImageRequest(
                                                        data = partner.avatarUrl,
                                                        width = avatarSize
                                                    ),
                                                    contentDescription = partner.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                    error = {
                                                        Text(
                                                            text = partner.name.take(1).uppercase(),
                                                            fontSize = if (isCover) 26.sp else 48.sp,
                                                            fontWeight = FontWeight.Black,
                                                            color = colorScheme.onPrimary
                                                        )
                                                    }
                                                )
                                            } else {
                                                Text(
                                                    text = partner.name.take(1).uppercase(),
                                                    fontSize = if (isCover) 26.sp else 48.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = colorScheme.onPrimary
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                                .border(
                                                    3.dp,
                                                    (if (isAuroraPulse) AuroraPulseRoyalBlue else colorScheme.primary).copy(alpha = 0.65f),
                                                    CircleShape
                                                )
                                        )
                                    }
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = partner.name,
                                        fontSize = if (isCover) 17.sp else 25.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subCaption = when {
                                        uiState.state == CallState.OUTGOING_RINGING -> uiState.statusMessage
                                        uiState.state == CallState.CONNECTING -> uiState.statusMessage
                                        uiState.state == CallState.ENDED -> uiState.statusMessage
                                        uiState.isMuted -> "Microphone Muted"
                                        else -> "${uiState.activeAudioRoute.label} Active • LiveKit Audio"
                                    }
                                    Text(
                                        text = subCaption,
                                        fontSize = if (isCover) 10.5.sp else 12.sp,
                                        color = if (uiState.isMuted) (if (isAuroraPulse) Color(0xFFFECDD3) else Color(0xFFFB7185))
                                        else Color.White.copy(alpha = 0.88f),
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Floating Self-View PiP
                    if (uiState.isCameraEnabled && uiState.hasLocalVideo && localVideoTrack != null) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(end = if (isCover) 10.dp else 24.dp, top = if (isCover) 6.dp else 16.dp)
                                .size(
                                    width = if (isCover) 64.dp else 100.dp,
                                    height = if (isCover) 88.dp else 142.dp
                                )
                                .clip(RoundedCornerShape(if (isCover) 14.dp else 20.dp))
                                .border(2.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(if (isCover) 14.dp else 20.dp))
                                .testTag("call_local_pip_preview"),
                            color = Color(0xFF0F172A),
                            tonalElevation = 8.dp
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                LiveKitVideoView(
                                    track = localVideoTrack,
                                    mirror = uiState.isFrontCamera,
                                    onInitRenderer = onInitRenderer,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(4.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.Black.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = if (uiState.isFrontCamera) "You" else "Back",
                                        fontSize = 8.sp,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Call Controls Dock (shown during active/ringing/connecting states)
                if (!uiState.state.isTerminal) {
                    val inactiveDockBtnBg = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.CYAN) else Color.White.copy(alpha = 0.14f)
                    val inactiveDockIconTint = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                    val dockLabelColor = if (isAuroraPulse) AuroraPulseInkPrimary.copy(alpha = 0.86f) else Color.White.copy(alpha = 0.78f)
                    // Always reserve at least 48dp touch targets even on compact/cover screens
                    val btnTouchSize = 48.dp
                    val endBtnTouchSize = if (isCover) 48.dp else 54.dp
                    val endColor = colorScheme.error.takeUnless { isAuroraPulse } ?: Color(0xFFE11D48)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .align(Alignment.BottomCenter)
                            .padding(
                                bottom = if (isCover) 8.dp else 24.dp,
                                start = if (isCover) 8.dp else 18.dp,
                                end = if (isCover) 8.dp else 18.dp
                            )
                            .testTag("call_controls_dock"),
                        shape = RoundedCornerShape(if (isCover) 24.dp else 32.dp),
                        color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else Color(0xFF0B1329).copy(alpha = 0.92f),
                        border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.DIALOG)
                        else BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        tonalElevation = if (isAuroraPulse) 0.dp else 8.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (isCover) 6.dp else 12.dp,
                                    vertical = if (isCover) 6.dp else 12.dp
                                ),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 1. Mic Mute
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        haptic.performPixelClick(view)
                                        onToggleMute()
                                    },
                                    modifier = Modifier
                                        .size(btnTouchSize)
                                        .clip(CircleShape)
                                        .background(if (uiState.isMuted) endColor else inactiveDockBtnBg)
                                        .testTag("call_mute_button")
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                        contentDescription = if (uiState.isMuted) "Unmute Microphone" else "Mute Microphone",
                                        tint = if (uiState.isMuted) Color.White else inactiveDockIconTint
                                    )
                                }
                                if (!isCover) {
                                    Text(
                                        text = if (uiState.isMuted) "Muted" else "Mute",
                                        fontSize = 10.sp,
                                        color = dockLabelColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            // 2. Audio Output Route (Earpiece / Speaker / Bluetooth / Headset)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box {
                                    val audioIcon = when (uiState.activeAudioRoute) {
                                        AudioOutputRoute.SPEAKERPHONE -> Icons.AutoMirrored.Filled.VolumeUp
                                        AudioOutputRoute.BLUETOOTH -> Icons.Default.BluetoothAudio
                                        AudioOutputRoute.WIRED_HEADSET -> Icons.Default.Headset
                                        AudioOutputRoute.EARPIECE -> Icons.Default.Hearing
                                    }
                                    val isBoostedRoute = uiState.activeAudioRoute != AudioOutputRoute.EARPIECE
                                    IconButton(
                                        onClick = {
                                            haptic.performPixelClick(view)
                                            showAudioMenu = true
                                        },
                                        modifier = Modifier
                                            .size(btnTouchSize)
                                            .clip(CircleShape)
                                            .background(if (isBoostedRoute) Color(0xFF10B981) else inactiveDockBtnBg)
                                            .testTag("call_audio_route_button")
                                    ) {
                                        Icon(
                                            imageVector = audioIcon,
                                            contentDescription = "Select Audio Output (${uiState.activeAudioRoute.label})",
                                            tint = if (isBoostedRoute) Color.White else inactiveDockIconTint
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = showAudioMenu,
                                        onDismissRequest = { showAudioMenu = false },
                                        modifier = Modifier.testTag("call_audio_route_menu")
                                    ) {
                                        uiState.availableAudioRoutes.forEach { route ->
                                            DropdownMenuItem(
                                                text = { Text(route.label, fontWeight = FontWeight.SemiBold) },
                                                trailingIcon = if (route == uiState.activeAudioRoute) {
                                                    { Icon(Icons.Default.Check, contentDescription = "Selected") }
                                                } else null,
                                                onClick = {
                                                    showAudioMenu = false
                                                    onSelectAudioRoute(route)
                                                }
                                            )
                                        }
                                    }
                                }
                                if (!isCover) {
                                    Text(
                                        text = when (uiState.activeAudioRoute) {
                                            AudioOutputRoute.SPEAKERPHONE -> "Speaker"
                                            AudioOutputRoute.BLUETOOTH -> "BT"
                                            AudioOutputRoute.WIRED_HEADSET -> "Headset"
                                            AudioOutputRoute.EARPIECE -> "Audio"
                                        },
                                        fontSize = 10.sp,
                                        color = dockLabelColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            // 3. Camera Toggle
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        haptic.performPixelClick(view)
                                        onToggleCamera()
                                    },
                                    modifier = Modifier
                                        .size(btnTouchSize)
                                        .clip(CircleShape)
                                        .background(
                                            if (uiState.isCameraEnabled) {
                                                if (isAuroraPulse) AuroraPulseRoyalBlue else colorScheme.primary
                                            } else {
                                                inactiveDockBtnBg
                                            }
                                        )
                                        .testTag("call_camera_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isCameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                        contentDescription = if (uiState.isCameraEnabled) "Turn Camera Off" else "Turn Camera On",
                                        tint = if (uiState.isCameraEnabled) Color.White else inactiveDockIconTint
                                    )
                                }
                                if (!isCover) {
                                    Text(
                                        text = if (uiState.isCameraEnabled) "Video" else "Cam",
                                        fontSize = 10.sp,
                                        color = dockLabelColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            // 4. Flip Camera (when local camera enabled)
                            if (uiState.isCameraEnabled) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            haptic.performPixelTick(view)
                                            onFlipCamera()
                                        },
                                        modifier = Modifier
                                            .size(btnTouchSize)
                                            .clip(CircleShape)
                                            .background(inactiveDockBtnBg)
                                            .testTag("call_flip_camera_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FlipCameraAndroid,
                                            contentDescription = "Switch Front/Back Camera",
                                            tint = inactiveDockIconTint
                                        )
                                    }
                                    if (!isCover) {
                                        Text(
                                            text = "Flip",
                                            fontSize = 10.sp,
                                            color = dockLabelColor,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            // 5. End Call
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        haptic.performPixelHeavyClick(view)
                                        onEndCall()
                                    },
                                    modifier = Modifier
                                        .size(endBtnTouchSize)
                                        .clip(CircleShape)
                                        .background(endColor)
                                        .testTag("call_end_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CallEnd,
                                        contentDescription = "End Call",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                if (!isCover) {
                                    Text(
                                        text = "End",
                                        fontSize = 10.sp,
                                        color = if (isAuroraPulse) Color(0xFFFECDD3) else Color(0xFFFDA4AF),
                                        fontWeight = FontWeight.SemiBold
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

@Composable
private fun LiveKitVideoView(
    track: VideoTrack,
    mirror: Boolean,
    onInitRenderer: (TextureViewRenderer) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(context) {
        TextureViewRenderer(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            onInitRenderer(this)
        }
    }

    DisposableEffect(track, mirror, renderer) {
        runCatching { renderer.setMirror(mirror) }
        runCatching { track.addRenderer(renderer) }
        onDispose {
            runCatching { track.removeRenderer(renderer) }
        }
    }

    DisposableEffect(renderer) {
        onDispose {
            runCatching { renderer.release() }
        }
    }

    AndroidView(
        factory = { renderer },
        modifier = modifier
    )
}

@Composable
private fun PermissionRationaleCard(
    need: PermissionNeed,
    permanentlyDenied: Boolean,
    isCallAlreadyActive: Boolean,
    onGrantClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onCancel: () -> Unit
) {
    val message = when (need) {
        PermissionNeed.MICROPHONE -> "EchoTalks needs microphone access so the other person can hear you on this call."
        PermissionNeed.CAMERA -> "EchoTalks needs camera access to share your video on this call."
        PermissionNeed.MICROPHONE_AND_CAMERA -> "EchoTalks needs microphone and camera permissions for this video call."
        PermissionNeed.NONE -> "Grant audio/video permissions to continue."
    }

    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    Surface(
        modifier = Modifier
            .fillMaxWidth(0.88f)
            .testTag("call_permission_rationale_card"),
        shape = RoundedCornerShape(24.dp),
        color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else Color(0xFF0F172A),
        border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.DIALOG)
        else null
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (need == PermissionNeed.CAMERA) Icons.Default.Videocam else Icons.Default.Mic,
                contentDescription = null,
                tint = if (isAuroraPulse) AuroraPulseViolet else Color(0xFF818CF8),
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = if (permanentlyDenied) "Permission Disabled in Settings" else "Permission Required",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (permanentlyDenied) {
                    "$message Open App Settings -> Permissions and enable access to restore calling."
                } else {
                    message
                },
                fontSize = 13.sp,
                color = if (isAuroraPulse) AuroraPulseInkSecondary else Color(0xFFCBD5E1),
                textAlign = TextAlign.Center
            )

            if (permanentlyDenied) {
                Button(
                    onClick = onOpenSettingsClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("call_open_settings_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = if (isAuroraPulse) AuroraPulseRoyalBlue else Color(0xFF6366F1))
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Open App Settings", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onGrantClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("call_grant_permission_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981),
                        contentColor = if (isAuroraPulse) Color.White else Color.Black
                    )
                ) {
                    Text("Grant Permission", fontWeight = FontWeight.Bold)
                }
            }

            TextButton(
                onClick = onCancel,
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = if (isCallAlreadyActive) "Continue Audio Only" else "Cancel Call",
                    color = if (isAuroraPulse) AuroraPulseInkSecondary else Color(0xFF94A3B8)
                )
            }
        }
    }
}

@Composable
private fun TerminalCallStatusCard(
    title: String,
    detail: String,
    isLimitReached: Boolean,
    onClose: () -> Unit
) {
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    Surface(
        modifier = Modifier
            .fillMaxWidth(0.88f)
            .testTag("call_terminal_status_card"),
        shape = RoundedCornerShape(24.dp),
        color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG) else Color(0xFF0F172A),
        border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.DIALOG)
        else null
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = if (isLimitReached) (if (isAuroraPulse) Color(0xFFD97706) else Color(0xFFFBBF24)) else Color(0xFFE11D48),
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = detail,
                fontSize = 13.sp,
                color = if (isAuroraPulse) AuroraPulseInkSecondary else Color(0xFFCBD5E1),
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            OutlinedButton(
                onClick = onClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("call_error_close_button"),
                border = null,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isAuroraPulse) AuroraPulseRoyalBlue.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.14f),
                    contentColor = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                )
            ) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        }
    }
}
