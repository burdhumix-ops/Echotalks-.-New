package co.znxdnd.echotalk.companion.ruby

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import co.znxdnd.echotalk.media.MusicPlaybackManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import co.znxdnd.echotalk.ui.motion.isBatterySaverOn
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion

/**
 * Pure visibility & safety rules for cross-tab Ruby & Aiden coordination.
 * - Ruby and Aiden NEVER appear simultaneously when Aiden's overlay is visible.
 * - Ruby is strictly labelled "Companion" (age 24) and remains 100% local-only.
 */
object RubyCrossTabRules {
    fun shouldShowCard(rubyVisitsEnabled: Boolean, aidenOverlayVisible: Boolean): Boolean =
        shouldShowRubyVisitWidget(rubyVisitsEnabled = rubyVisitsEnabled, aidenOverlayVisible = aidenOverlayVisible)

    fun tabCue(tabId: String, chapterNumber: Int, chapterTitle: String): String = when (tabId.lowercase()) {
        "discover" -> "Ch. $chapterNumber ($chapterTitle) • Lantern lit for fresh stories on Echo Hill."
        "rooms" -> "Quiet lantern corner ready whenever you step out of a lounge."
        "moments" -> "Keep small highlights or weather notes in your Echo Hill notebook."
        "arcade" -> "Ch. $chapterNumber cheer squad • Stop by Echo Hill between matches."
        "profile" -> "Age ${RubySpec.AGE_YEARS} story character • Ch. $chapterNumber ($chapterTitle)."
        else -> "Echo Hill notebook open • Saved strictly on this device."
    }

    fun isStrictlyCompanionLabel(label: String): Boolean =
        label == RubySpec.LABEL
}

@Composable
fun RubyCrossTabCompanionCard(
    tabId: String,
    rubyVisitsEnabled: Boolean,
    aidenOverlayVisible: Boolean,
    onOpenRubyChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!RubyCrossTabRules.shouldShowCard(rubyVisitsEnabled, aidenOverlayVisible)) return

    val context = LocalContext.current
    val state = remember { RubyPrefsStore.load(context) }
    val chapter = remember(state.points) { RubyStory.currentChapter(state.points) }
    val batterySaver = isBatterySaverOn(context)
    val systemReduceMotion = rememberReduceMotion()
    val musicState by MusicPlaybackManager.getInstance().playbackState.collectAsState()
    val cueText = remember(tabId, chapter.number, chapter.title) {
        RubyCrossTabRules.tabCue(tabId, chapter.number, chapter.title)
    }

    Surface(
        onClick = onOpenRubyChat,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ruby_crosstab_card_$tabId")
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
                    .size(width = 52.dp, height = 48.dp)
            ) {
                Ruby3DView(
                    surface = RubyRenderSurface.FRIENDS_LIST,
                    batterySaver = batterySaver,
                    reducedMotion = state.settings.reduceMotionFollowsSystem && systemReduceMotion,
                    isMusicPlaying = musicState.isPlaying,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = RubySpec.NAME,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.testTag("ruby_crosstab_badge_$tabId")
                    ) {
                        Text(
                            text = RubySpec.LABEL,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = "${state.points}/${RubyPointsEngine.MAX_POINTS}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = cueText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onOpenRubyChat,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ruby_crosstab_talk_btn_$tabId")
            ) {
                Text("Talk")
            }
        }
    }
}

@Composable
fun RubyCrossTabChatDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenSafetyCenter: (() -> Unit)? = null
) {
    if (!visible) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler { onDismiss() }
        RubyChatScreen(
            onBack = onDismiss,
            onOpenSafetyCenter = onOpenSafetyCenter,
            modifier = Modifier.fillMaxSize()
        )
    }
}
