package co.znxdnd.echotalk.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import co.znxdnd.echotalk.calling.CallType
import co.znxdnd.echotalk.calling.IncomingCallInvite
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.auroraGlassColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.getCountryFlag

@Composable
fun IncomingCallOverlay(
    invite: IncomingCallInvite,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = remember(context) { EchoHapticManager.getInstance(context) }
    val caller = invite.caller
    val colorScheme = MaterialTheme.colorScheme
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    val animatePulse = EchoAnimations.isAmbientAnimationAllowed()

    val ringPulseScale: Float
    val ringPulseAlpha: Float
    if (animatePulse) {
        val infiniteTransition = rememberInfiniteTransition(label = "incoming_call_pulse")
        val animatedScale by infiniteTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.38f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "incoming_pulse_scale"
        )
        val animatedAlpha by infiniteTransition.animateFloat(
            initialValue = 0.52f,
            targetValue = 0.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "incoming_pulse_alpha"
        )
        ringPulseScale = animatedScale
        ringPulseAlpha = animatedAlpha
    } else {
        ringPulseScale = 1.12f
        ringPulseAlpha = 0.24f
    }

    val acceptGreen = Color(0xFF10B981)
    val declineRed = colorScheme.error.takeUnless { isAuroraPulse } ?: Color(0xFFE11D48)

    Dialog(
        onDismissRequest = onReject,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("incoming_call_overlay"),
            color = if (isAuroraPulse) Color.Transparent else colorScheme.scrim.copy(alpha = 0.96f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isAuroraPulse) {
                    AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isAuroraPulse) Modifier
                            else Modifier.background(
                                Brush.verticalGradient(
                                    listOf(
                                        colorScheme.surfaceContainerHigh.copy(alpha = 0.42f),
                                        Color(0xFF060B18),
                                        Color(0xFF020617)
                                    )
                                )
                            )
                        )
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 28.dp, vertical = 28.dp)
                ) {
                    // Top Call Type Pill
                    Column(
                        modifier = Modifier.align(Alignment.TopCenter),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.CYAN)
                            else colorScheme.primaryContainer.copy(alpha = 0.28f),
                            border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.CYAN)
                            else BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (invite.callType == CallType.VIDEO) Icons.Default.Videocam else Icons.Default.Call,
                                    contentDescription = null,
                                    tint = if (isAuroraPulse) AuroraPulseRoyalBlue else colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Incoming ${invite.callType.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = acceptGreen,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Encrypted WebRTC Call",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAuroraPulse) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    // Caller Identity with subtle pulsing halo
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(156.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(132.dp)
                                    .graphicsLayer {
                                        scaleX = ringPulseScale
                                        scaleY = ringPulseScale
                                        alpha = ringPulseAlpha
                                    }
                                    .border(2.5.dp, acceptGreen, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(128.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primary)
                                    .border(3.dp, acceptGreen.copy(alpha = 0.78f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (caller.avatarUrl.isNotBlank()) {
                                    SubcomposeAsyncImage(
                                        model = rememberBoundedImageRequest(
                                            data = caller.avatarUrl,
                                            width = 128.dp
                                        ),
                                        contentDescription = caller.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                        error = {
                                            Text(
                                                text = caller.name.take(1).uppercase(),
                                                fontSize = 48.sp,
                                                fontWeight = FontWeight.Black,
                                                color = colorScheme.onPrimary
                                            )
                                        }
                                    )
                                } else {
                                    Text(
                                        text = caller.name.take(1).uppercase(),
                                        fontSize = 48.sp,
                                        fontWeight = FontWeight.Black,
                                        color = colorScheme.onPrimary
                                    )
                                }
                            }
                        }

                        Text(
                            text = caller.name,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isAuroraPulse) auroraGlassColor(AuroraGlassTint.DIALOG)
                            else Color.White.copy(alpha = 0.1f),
                            border = if (isAuroraPulse) auroraGlassBorder(0.75f, AuroraGlassTint.DIALOG)
                            else BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                        ) {
                            Text(
                                text = "${caller.handle} • ${getCountryFlag(caller.countryCode)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Accept / Decline Controls (68dp tactile targets)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = declineRed.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, declineRed.copy(alpha = 0.4f))
                            ) {
                                IconButton(
                                    onClick = {
                                        haptic.performPixelHeavyClick(view)
                                        onReject()
                                    },
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(declineRed)
                                        .testTag("incoming_call_reject_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CallEnd,
                                        contentDescription = "Decline Call",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Decline",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isAuroraPulse) Color.White else Color(0xFFFECDD3)
                            )
                        }

                        Spacer(modifier = Modifier.height(1.dp))

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = acceptGreen.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, acceptGreen.copy(alpha = 0.45f))
                            ) {
                                IconButton(
                                    onClick = {
                                        haptic.performPixelConfirm(view)
                                        onAccept()
                                    },
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(acceptGreen)
                                        .testTag("incoming_call_accept_button")
                                ) {
                                    Icon(
                                        imageVector = if (invite.callType == CallType.VIDEO) Icons.Default.Videocam else Icons.Default.Call,
                                        contentDescription = "Accept Call",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Accept",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isAuroraPulse) Color.White else Color(0xFFA7F3D0)
                            )
                        }
                    }
                }
            }
        }
    }
}

