package co.znxdnd.echotalk.ui.screens.profile

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.ui.components.EchoGlassBottomSheet
import coil.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch

/** Parses and builds canonical `echotalk://user/<username>` profile links. */
object ProfileLinkHelper {
    const val SCHEME = "echotalk"
    const val HOST = "user"

    fun buildProfileLink(username: String): String {
        val clean = UsernameRules.normalize(username)
        return "$SCHEME://$HOST/$clean"
    }

    fun parseUsername(rawLink: String?): String? {
        if (rawLink.isNullOrBlank()) return null
        val uri = runCatching { Uri.parse(rawLink.trim()) }.getOrNull() ?: return null
        if (!uri.scheme.equals(SCHEME, ignoreCase = true)) return null
        if (!uri.host.equals(HOST, ignoreCase = true)) return null
        val segment = uri.pathSegments.firstOrNull()?.let { UsernameRules.normalize(it) }.orEmpty()
        return segment.takeIf { UsernameRules.isValidFormat(it) }
    }
}

/** Pure parallax math: banner moves at half the scroll speed (0.5x). */
fun computeBannerParallaxOffsetPx(scrollOffsetPx: Float): Float = scrollOffsetPx.coerceAtLeast(0f) * 0.5f

/** Pure collapse fraction in [0f, 1f] for the sticky compact profile header. */
fun computeCollapseFraction(scrollOffsetPx: Float, bannerHeightPx: Float): Float {
    if (bannerHeightPx <= 0f) return 0f
    return (scrollOffsetPx / bannerHeightPx).coerceIn(0f, 1f)
}

/** Formats the fact line under the display name: "@username · Joined <Month Year>". */
fun formatProfileFactLine(username: String, createdAtMillis: Long?): String {
    val clean = UsernameRules.normalize(username)
    val joined = formatJoinedMonthYear(createdAtMillis)
    return when {
        clean.isNotBlank() && joined != null -> "@$clean · $joined"
        clean.isNotBlank() -> "@$clean"
        joined != null -> joined
        else -> ""
    }
}

/** Generates a crisp monochrome QR bitmap for a profile link using ZXing. */
fun generateProfileQrBitmap(content: String, sizePx: Int = 512): Bitmap? = runCatching {
    if (content.isBlank() || sizePx <= 0) return@runCatching null
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val pixels = IntArray(sizePx * sizePx)
    for (y in 0 until sizePx) {
        val offset = y * sizePx
        for (x in 0 until sizePx) {
            pixels[offset + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
}.getOrNull()

/** Compact collapsing header shown once the banner scrolls off-screen: glass surface, 36 dp avatar, name, Share, More. */
@Composable
fun ProfileCompactCollapsingBar(
    visible: Boolean,
    displayName: String,
    avatarUrl: String,
    onShare: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(androidx.compose.animation.core.tween(ProfileMotionSpecs.COMPACT_FADE_MS)),
        exit = fadeOut(androidx.compose.animation.core.tween(ProfileMotionSpecs.COMPACT_FADE_MS)),
        modifier = modifier
    ) {
        Surface(
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .profileGlassBarBackground(collapseFraction = 1f)
                .testTag("profile_compact_collapsing_bar")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(ProfileUiTokens.CompactAvatarSize).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarUrl.isNotBlank()) {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Text(displayName.take(1).uppercase(), fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = displayName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onShare, modifier = Modifier.size(48.dp).testTag("profile_compact_share_btn")) {
                        Icon(Icons.Default.Share, contentDescription = "Share profile")
                    }
                    IconButton(onClick = onMore, modifier = Modifier.size(48.dp).testTag("profile_compact_more_btn")) {
                        Icon(Icons.Default.MoreHoriz, contentDescription = "More actions")
                    }
                }
                androidx.compose.material3.HorizontalDivider(
                    thickness = ProfileUiTokens.DividerThickness,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

/** Full-screen avatar viewer with 1/8 blurred backdrop, 0.5x rubber-band pull, spring return & enlarged haptic tick. */
@Composable
fun AvatarFullScreenViewer(
    avatarUrl: String,
    displayName: String,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val view = androidx.compose.ui.platform.LocalView.current
    val dragY = remember { Animatable(0f) }
    val enlargedTickPlayed = remember { androidx.compose.runtime.mutableStateOf(false) }
    val resistedDrag = dragY.value.coerceAtLeast(0f) * ProfileMotionSpecs.AVATAR_PULL_RESISTANCE
    val scale = (1f + (resistedDrag / 180f)).coerceIn(1f, 1.85f)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = ProfileBlurSpecs.AVATAR_BACKDROP_LEGACY_SCRIM))
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            enlargedTickPlayed.value = false
                            scope.launch { dragY.animateTo(0f, ProfileMotionSpecs.avatarReturnSpring()) }
                        },
                        onDragCancel = {
                            enlargedTickPlayed.value = false
                            scope.launch { dragY.animateTo(0f, ProfileMotionSpecs.avatarReturnSpring()) }
                        },
                        onVerticalDrag = { _, dragAmount ->
                            scope.launch {
                                val next = (dragY.value + dragAmount).coerceIn(0f, 360f)
                                dragY.snapTo(next)
                                if (next >= 220f && !enlargedTickPlayed.value) {
                                    enlargedTickPlayed.value = true
                                    co.znxdnd.echotalk.utils.EchoHaptics.tick(view, enabled = true)
                                }
                            }
                        }
                    )
                }
                .testTag("avatar_fullscreen_viewer")
        ) {
            if (avatarUrl.isNotBlank()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .profileLayerBlur(ProfileBlurSpecs.AVATAR_BACKDROP_BLUR)
                        .graphicsLayer { alpha = 0.45f }
                )
            }
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).size(48.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close avatar viewer", tint = Color.White)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(280.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationY = resistedDrag * 0.7f
                    }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                } else {
                    Text(displayName.take(1).uppercase(), fontSize = 64.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Share sheet showing `echotalk://user/<username>`, ZXing QR code with fade-in, Share as card, Copy link, Share, and Saved shortcut. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileShareSheet(
    username: String,
    displayName: String,
    onDismiss: () -> Unit,
    onOpenSavedMessages: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val clipboard = LocalClipboardManager.current
    val profileLink = remember(username) { ProfileLinkHelper.buildProfileLink(username) }
    val qrBitmap = remember(profileLink) { generateProfileQrBitmap(profileLink, 480) }
    val qrVisible = remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { qrVisible.value = true }

    EchoGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).testTag("profile_share_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Share profile", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(displayName, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedVisibility(visible = qrVisible.value && qrBitmap != null, enter = fadeIn(androidx.compose.animation.core.tween(ProfileMotionSpecs.QR_FADE_MS))) {
                if (qrBitmap != null) {
                    Surface(shape = RoundedCornerShape(18.dp), color = Color.White, tonalElevation = 2.dp) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Profile QR code",
                            modifier = Modifier.size(196.dp).padding(12.dp).testTag("profile_qr_image")
                        )
                    }
                }
            }
            Text(
                text = profileLink,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("profile_share_link_text")
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        co.znxdnd.echotalk.utils.EchoHaptics.tick(view, enabled = true)
                        clipboard.setText(AnnotatedString(profileLink))
                        Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_copy_link_btn")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Copy link")
                }
                Button(
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, profileLink)
                        }
                        context.startActivity(Intent.createChooser(send, "Share profile"))
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_system_share_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Share")
                }
            }
            OutlinedButton(
                onClick = {
                    val cardBitmap = renderProfileShareCardBitmap(displayName, username, qrBitmap)
                    val cacheFile = java.io.File(context.cacheDir, "share_cards").apply { mkdirs() }
                    val outFile = java.io.File(cacheFile, "echotalk_profile_card.png")
                    runCatching {
                        outFile.outputStream().use { cardBitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
                        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share as card"))
                    }.onFailure {
                        Toast.makeText(context, "Could not prepare share card.", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_share_as_card_btn")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Share as card")
            }
            if (onOpenSavedMessages != null) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenSavedMessages()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_share_saved_btn")
                ) {
                    Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Saved messages")
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
