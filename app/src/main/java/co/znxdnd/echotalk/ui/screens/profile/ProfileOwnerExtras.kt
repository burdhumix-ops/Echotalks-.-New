package co.znxdnd.echotalk.ui.screens.profile

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.ui.motion.EchoMotion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Last-seen label respecting presence visibility (Section 14.1). */
fun formatLastSeenLine(
    online: Boolean,
    lastSeenAtMillis: Long?,
    showLastSeen: Boolean,
    nowMillis: Long = System.currentTimeMillis()
): String? {
    if (!showLastSeen) return null
    if (online) return "Online"
    if (lastSeenAtMillis == null || lastSeenAtMillis <= 0L) return "Last seen recently"
    val diffMs = (nowMillis - lastSeenAtMillis).coerceAtLeast(0L)
    if (diffMs < 6L * 60L * 60L * 1000L) return "Last seen recently"
    val date = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(lastSeenAtMillis))
    return "Last seen $date"
}

/** Six-item owner onboarding checklist (Section 15). */
data class ProfileCompletionItem(val id: String, val label: String, val completed: Boolean)

object ProfileCompletionRules {
    const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

    fun items(
        hasPhoto: Boolean,
        hasBanner: Boolean,
        hasBio: Boolean,
        hasSong: Boolean,
        hasMainTab: Boolean,
        hasLanguageOrInterest: Boolean
    ): List<ProfileCompletionItem> = listOf(
        ProfileCompletionItem("photo", "Add a photo", hasPhoto),
        ProfileCompletionItem("banner", "Set a banner", hasBanner),
        ProfileCompletionItem("bio", "Write a bio", hasBio),
        ProfileCompletionItem("song", "Add a song", hasSong),
        ProfileCompletionItem("main_tab", "Choose a main tab", hasMainTab),
        ProfileCompletionItem("interest", "Add a language or an interest", hasLanguageOrInterest)
    )

    fun completionFraction(items: List<ProfileCompletionItem>): Float {
        if (items.isEmpty()) return 1f
        return items.count { it.completed }.toFloat() / items.size.toFloat()
    }

    fun shouldShowCard(items: List<ProfileCompletionItem>, dismissed: Boolean): Boolean =
        !dismissed && items.any { !it.completed }

    fun shouldShowBioSuggestion(
        hasBio: Boolean,
        createdAtMillis: Long?,
        dismissed: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean = !dismissed && !hasBio && createdAtMillis != null && (nowMillis - createdAtMillis) >= SEVEN_DAYS_MS
}

/** Draws a shareable profile card locally on device — nothing is uploaded (Section 18.1). */
fun renderProfileShareCardBitmap(
    displayName: String,
    username: String,
    qrBitmap: Bitmap?,
    avatarBitmap: Bitmap? = null,
    backgroundColor: Int = android.graphics.Color.WHITE,
    inkColor: Int = android.graphics.Color.rgb(18, 20, 26),
    widthPx: Int = 720,
    heightPx: Int = 920
): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(backgroundColor)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor
        textSize = 48f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor
        alpha = 180
        textSize = 32f
        textAlign = Paint.Align.CENTER
    }
    if (avatarBitmap != null) {
        val scaled = Bitmap.createScaledBitmap(avatarBitmap, 140, 140, true)
        canvas.drawBitmap(scaled, (widthPx - 140) / 2f, 80f, null)
    }
    canvas.drawText(displayName, widthPx / 2f, 290f, titlePaint)
    val handle = if (username.startsWith("@")) username else "@$username"
    canvas.drawText(handle, widthPx / 2f, 342f, handlePaint)
    if (qrBitmap != null) {
        val qrSize = 420
        val scaledQr = Bitmap.createScaledBitmap(qrBitmap, qrSize, qrSize, false)
        canvas.drawBitmap(scaledQr, (widthPx - qrSize) / 2f, 400f, null)
    }
    return bmp
}

/** 5-second Undo removal state machine — commits deletion only when timeout finishes (Section 20.2). */
class UndoRemovalController<T>(val durationMs: Long = 5_000L) {
    private var pending: T? = null
    private var commitBlock: (suspend (T) -> Unit)? = null

    val hasPending: Boolean get() = pending != null
    val pendingItem: T? get() = pending

    fun stage(item: T, onCommit: suspend (T) -> Unit) {
        pending = item
        commitBlock = onCommit
    }

    fun undo(): T? {
        val restored = pending
        pending = null
        commitBlock = null
        return restored
    }

    suspend fun commitIfPending(): Boolean {
        val item = pending ?: return false
        val block = commitBlock ?: return false
        pending = null
        commitBlock = null
        block(item)
        return true
    }
}

/** Owner completion card with 400 ms progress ring, spring checkmarks, and 7-day bio hint (Section 15 & 23.2). */
@Composable
fun ProfileCompletionChecklistCard(
    items: List<ProfileCompletionItem>,
    showBioSuggestion: Boolean,
    onItemClick: (ProfileCompletionItem) -> Unit,
    onDismiss: () -> Unit,
    onDismissBioSuggestion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val targetFraction = ProfileCompletionRules.completionFraction(items)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 400, easing = EchoMotion.Standard),
        label = "CompletionRing"
    )
    val ringColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = ProfileUiTokens.CardShape,
        color = profileCardContainerColor(),
        modifier = modifier.fillMaxWidth().testTag("profile_completion_card")
    ) {
        Column(modifier = Modifier.padding(ProfileUiTokens.Space16), verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space12)) {
                ComposeCanvas(modifier = Modifier.size(40.dp).testTag("profile_completion_ring")) {
                    val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(trackColor, -90f, 360f, false, style = stroke)
                    drawArc(ringColor, -90f, 360f * animatedFraction, false, style = stroke)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Complete your profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${items.count { it.completed }}/${items.size} done", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp).testTag("profile_completion_dismiss")) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss checklist")
                }
            }
            if (showBioSuggestion) {
                Row(modifier = Modifier.fillMaxWidth().testTag("profile_bio_suggestion"), verticalAlignment = Alignment.CenterVertically) {
                    Text("Add a short bio so friends know a bit about you.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismissBioSuggestion, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss suggestion", modifier = Modifier.size(16.dp))
                    }
                }
            }
            items.forEach { item ->
                val checkScale by animateFloatAsState(if (item.completed) 1f else 0.85f, ProfileMotionSpecs.checkPopSpring(), label = "CheckPop")
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onItemClick(item) }.testTag("completion_item_${item.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space12)
                ) {
                    Icon(
                        imageVector = if (item.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = if (item.completed) "${item.label}, completed" else item.label,
                        tint = if (item.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp).graphicsLayer { scaleX = checkScale; scaleY = checkScale }
                    )
                    Text(item.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** Owner-only "Your profile at a glance" summary card (Section 20.1). */
@Composable
fun ProfileAtAGlanceCard(
    friendsCount: Int,
    songsCount: Int,
    momentsCount: Int,
    photosCount: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = ProfileUiTokens.CardShape,
        color = profileCardContainerColor(),
        modifier = modifier.fillMaxWidth().testTag("profile_at_a_glance_card")
    ) {
        Column(modifier = Modifier.padding(ProfileUiTokens.Space16), verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8)) {
            Text("Your profile at a glance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                GlanceStat("Friends", friendsCount)
                GlanceStat("Songs", songsCount)
                GlanceStat("Moments", momentsCount)
                GlanceStat("Photos", photosCount)
            }
        }
    }
}

@Composable
private fun GlanceStat(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Owner-only "Find on EchoTalk" shortcut opening people search with own username (Section 18.3). */
@Composable
fun FindOnEchoTalkButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = ProfileUiTokens.ActionHeight).testTag("find_on_echotalk_btn")
    ) {
        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
        Text("Find on EchoTalk", modifier = Modifier.padding(start = ProfileUiTokens.Space8))
    }
}

/** Private received Gifts card visible ONLY to the profile owner (Section 20.3). */
@Composable
fun PrivateReceivedGiftsCard(
    isOwner: Boolean,
    giftMessages: List<ChatMessage>,
    modifier: Modifier = Modifier
) {
    if (!isOwner || giftMessages.isEmpty()) return
    Surface(
        shape = ProfileUiTokens.CardShape,
        color = profileCardContainerColor(),
        modifier = modifier.fillMaxWidth().testTag("private_gifts_card")
    ) {
        Column(modifier = Modifier.padding(ProfileUiTokens.Space16), verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8)) {
                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Gifts received (private)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            giftMessages.take(5).forEach { msg ->
                Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
