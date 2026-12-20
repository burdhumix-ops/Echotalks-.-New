package co.znxdnd.echotalk.ui.components

import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import coil.compose.SubcomposeAsyncImage
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.ui.components.viewonce.ViewOnceTimer
import co.znxdnd.echotalk.ui.components.viewonce.ViewOnceTimerSaver
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.utils.EchoHapticManager
import kotlinx.coroutines.delay
import java.io.File

const val VIEW_ONCE_DURATION_MS = ViewOnceTimer.DEFAULT_DURATION_MS

/**
 * Computes remaining countdown milliseconds from an absolute wall-clock [deadlineEpochMs]
 * so recompositions or configuration changes never reset an active View-Once timer.
 */
fun computeViewOnceRemainingMs(
    deadlineEpochMs: Long,
    nowMs: Long = System.currentTimeMillis()
): Long = (deadlineEpochMs - nowMs).coerceIn(0L, VIEW_ONCE_DURATION_MS)

@Composable
fun ViewOnceViewerDialog(
    senderName: String,
    mediaUrl: String? = null,
    onBurned: () -> Unit,
    onDismiss: () -> Unit,
    durationMs: Long = VIEW_ONCE_DURATION_MS
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = remember(context) { EchoHapticManager.getInstance(context) }

    val safeDurationMs = durationMs.coerceAtLeast(1_000L)
    val messageKey = remember(senderName, mediaUrl, safeDurationMs) {
        "${senderName}_${mediaUrl.orEmpty()}_$safeDurationMs"
    }
    val timer = rememberSaveable(messageKey, saver = ViewOnceTimerSaver) {
        ViewOnceTimer(messageKey = messageKey, durationMs = safeDurationMs)
    }

    var secondsLeft by remember(timer) {
        mutableIntStateOf(timer.apply { startIfNeeded() }.secondsLeft())
    }
    var targetFraction by remember(timer) {
        mutableFloatStateOf(timer.fractionRemaining())
    }
    var isPhotoFadingOut by remember { mutableStateOf(false) }
    var showDeletedLine by remember { mutableStateOf(false) }

    fun triggerBurnOnce() {
        if (timer.consumeBurn()) {
            haptic.performTelegramMediaDelete(view)
            onBurned()
        }
    }

    fun closeImmediately() {
        triggerBurnOnce()
        onDismiss()
    }

    val reducedMotion = EchoAnimations.isMotionReduced() || EchoAnimations.liteModeGlobal || MotionTestHooks.isMotionPaused
    val entranceProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        haptic.performTelegramMediaOpen(view)
        if (!reducedMotion) {
            entranceProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = EchoAnimations.SmoothEaseOut)
            )
        }
    }

    val isRobolectric = remember { android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }
    LaunchedEffect(timer, isRobolectric, MotionTestHooks.isMotionPaused) {
        timer.startIfNeeded()
        if (isRobolectric || MotionTestHooks.isMotionPaused) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            val sec = timer.secondsLeft(now)
            val frac = timer.fractionRemaining(now)
            if (sec != secondsLeft) {
                secondsLeft = sec
            }
            targetFraction = frac
            if (timer.isExpired(now)) {
                isPhotoFadingOut = true
                delay(450L)
                triggerBurnOnce()
                showDeletedLine = true
                delay(800L)
                onDismiss()
                break
            }
            delay(50L)
        }
    }

    val animatedRingProgress = targetFraction
    val photoAlpha by animateFloatAsState(
        targetValue = if (isPhotoFadingOut) 0f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 320),
        label = "view_once_photo_fade"
    )

    Dialog(
        onDismissRequest = { closeImmediately() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow) {
            dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            onDispose {
                dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }

        val isAuroraPulse = ThemeManager.colors.isAuroraPulse
        val cs = MaterialTheme.colorScheme
        val ringAnnouncement = "View-once photo from $senderName, $secondsLeft seconds left."

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF05070C))
                .graphicsLayer {
                    val t = entranceProgress.value
                    alpha = t
                    if (!reducedMotion) {
                        val s = 0.97f + 0.03f * t
                        scaleX = s
                        scaleY = s
                    }
                }
        ) {
            if (isAuroraPulse) {
                AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color(0xB805070C))
                )
            }

            // Centered borderless full-screen media (always Fit, never cropped, no swipe/tap close)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = 68.dp, bottom = 128.dp)
                    .graphicsLayer { alpha = photoAlpha },
                contentAlignment = Alignment.Center
            ) {
                val hasRealMedia = !mediaUrl.isNullOrBlank() &&
                    (mediaUrl.startsWith("/") ||
                        mediaUrl.startsWith("http") ||
                        mediaUrl.startsWith("content://") ||
                        mediaUrl.startsWith("file://"))
                val isVideoMedia = remember(mediaUrl) {
                    co.znxdnd.echotalk.data.media.MediaImportFormatting.isVideoReference(mediaUrl)
                }

                if (hasRealMedia && isVideoMedia) {
                    var videoFailed by remember(mediaUrl) { mutableStateOf(false) }
                    val resolvedUri = remember(mediaUrl) {
                        if (mediaUrl!!.startsWith("/")) android.net.Uri.fromFile(File(mediaUrl))
                        else android.net.Uri.parse(mediaUrl)
                    }
                    if (videoFailed) {
                        ViewOnceErrorState(onDone = { closeImmediately() })
                    } else {
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { ctx ->
                                android.widget.VideoView(ctx).apply {
                                    setVideoURI(resolvedUri)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        start()
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        videoFailed = true
                                        true
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else if (hasRealMedia) {
                    SubcomposeAsyncImage(
                        model = if (mediaUrl!!.startsWith("/")) File(mediaUrl) else mediaUrl,
                        contentDescription = "View-once photo from $senderName",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        loading = {
                            ViewOnceBlurredPlaceholder()
                        },
                        error = {
                            ViewOnceErrorState(
                                onDone = { closeImmediately() }
                            )
                        }
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.ic_echotalk_logo_1792796066052),
                        contentDescription = "View-once photo from $senderName",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(48.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            }

            // Expired confirmation state
            AnimatedVisibility(
                visible = showDeletedLine,
                enter = fadeIn(tween(if (reducedMotion) 0 else 180)),
                exit = fadeOut(tween(if (reducedMotion) 0 else 180)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = EchoRadius.pillShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                ) {
                    Text(
                        text = "Photo deleted",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(horizontal = EchoSpacing.xl, vertical = EchoSpacing.md)
                            .testTag("view_once_deleted_label")
                    )
                }
            }

            // Calm Top Bar in status bar inset: Close left, "Photo from {name}" center, Ring right
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = EchoSpacing.md, vertical = EchoSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { closeImmediately() },
                    modifier = Modifier
                        .size(EchoSpacing.minTouchTarget)
                        .testTag("view_once_close_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close view-once photo",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Text(
                    text = "Photo from $senderName",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = EchoSpacing.sm)
                )

                Box(
                    modifier = Modifier
                        .size(EchoSpacing.minTouchTarget)
                        .semantics {
                            contentDescription = ringAnnouncement
                            liveRegion = LiveRegionMode.Polite
                        }
                        .testTag("view_once_timer_label"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(38.dp)) {
                        val strokePx = 3.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.24f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = Color.White,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedRingProgress.coerceIn(0f, 1f),
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = secondsLeft.toString(),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Quiet Bottom Bar + Done button
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = EchoSpacing.lg, vertical = EchoSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
            ) {
                Text(
                    text = "Disappears when you close or when the timer ends.",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.58f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Screenshots are blocked",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.58f),
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(EchoSpacing.xxs))
                Button(
                    onClick = { closeImmediately() },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 132.dp, minHeight = EchoSpacing.minTouchTarget)
                        .testTag("view_once_done_button"),
                    shape = EchoRadius.pillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.35f)),
                    contentPadding = PaddingValues(horizontal = EchoSpacing.xl, vertical = EchoSpacing.sm)
                ) {
                    Text(
                        text = "Done",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewOnceBlurredPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = EchoSpacing.xl, vertical = EchoSpacing.xxl),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(EchoRadius.cardShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.04f)
                        )
                    )
                )
                .blur(20.dp)
        )
        Icon(
            imageVector = Icons.Default.Photo,
            contentDescription = "Loading view-once photo",
            tint = Color.White.copy(alpha = 0.42f),
            modifier = Modifier.size(44.dp)
        )
    }
}

@Composable
private fun ViewOnceErrorState(
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(EchoSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EchoSpacing.md)
    ) {
        Icon(
            imageVector = Icons.Default.BrokenImage,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.size(40.dp)
        )
        Text(
            text = "Couldn't load this photo",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onDone,
            modifier = Modifier.defaultMinSize(minHeight = EchoSpacing.minTouchTarget),
            shape = EchoRadius.pillShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White.copy(alpha = 0.16f),
                contentColor = Color.White
            )
        ) {
            Text("Done")
        }
    }
}
