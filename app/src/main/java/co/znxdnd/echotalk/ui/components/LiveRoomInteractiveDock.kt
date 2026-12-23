package co.znxdnd.echotalk.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class SpatialAudioMode(val label: String, val shortHint: String) {
    WIDE_STAGE("Wide Stage", "Full 360° room separation"),
    STUDIO_FOCUS("Studio Focus", "Crisp centered voices"),
    WARM_LOUNGE("Warm Lounge", "Relaxed intimate acoustics");

    fun next(): SpatialAudioMode = when (this) {
        WIDE_STAGE -> STUDIO_FOCUS
        STUDIO_FOCUS -> WARM_LOUNGE
        WARM_LOUNGE -> WIDE_STAGE
    }
}

data class RoomPollOption(
    val id: String,
    val label: String,
    val votes: Int
)

data class RoomLivePoll(
    val question: String,
    val options: List<RoomPollOption>,
    val userVoteOptionId: String? = null
) {
    val totalVotes: Int get() = options.sumOf { it.votes }

    fun vote(optionId: String): RoomLivePoll {
        if (userVoteOptionId == optionId) return this
        val updated = options.map { opt ->
            when {
                opt.id == optionId -> opt.copy(votes = opt.votes + 1)
                opt.id == userVoteOptionId -> opt.copy(votes = (opt.votes - 1).coerceAtLeast(0))
                else -> opt
            }
        }
        return copy(options = updated, userVoteOptionId = optionId)
    }

    fun fractionFor(option: RoomPollOption): Float =
        if (totalVotes <= 0) 0f else (option.votes.toFloat() / totalVotes.toFloat()).coerceIn(0f, 1f)

    companion object {
        fun defaultForRoom(roomTitle: String): RoomLivePoll = RoomLivePoll(
            question = "Next moment in $roomTitle?",
            options = listOf(
                RoomPollOption("qa", "Open Mic Q&A", 3),
                RoomPollOption("music", "Shared Music Jam", 2),
                RoomPollOption("topic", "Fresh Topic Spin", 1)
            )
        )
    }
}

@Composable
fun SpatialAudioModeChip(
    mode: SpatialAudioMode,
    onCycle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onCycle)
            .testTag("room_spatial_mode_chip"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = "Spatial audio mode: ${mode.label}",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = mode.label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun RoomSoundboardReactionBar(
    emojis: List<String> = listOf("🔥", "👏", "🎉", "❤️", "⚡", "✨"),
    onReact: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        emojis.forEachIndexed { idx, emoji ->
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .tactilePress(targetScale = 0.88f) { onReact(emoji) }
                    .testTag("room_reaction_$idx"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape,
                    tonalElevation = 2.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = emoji, fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun LiveRoomPollCard(
    poll: RoomLivePoll,
    onVote: (String) -> Unit,
    onCycleTopic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduced = EchoAnimations.isMotionReduced()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (reduced) Modifier else Modifier.animateContentSize())
            .testTag("room_live_poll_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.HowToVote,
                        contentDescription = "Live room poll",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = poll.question,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${poll.totalVotes} votes • Tap to vote",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onCycleTopic,
                    modifier = Modifier.testTag("room_poll_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "New poll question",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            poll.options.forEach { option ->
                val isSelected = poll.userVoteOptionId == option.id
                val targetFrac = poll.fractionFor(option)
                val animatedFrac by animateFloatAsState(
                    targetValue = targetFrac,
                    animationSpec = if (reduced) {
                        tween(0)
                    } else {
                        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                    },
                    label = "poll_bar_${option.id}"
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onVote(option.id) }
                        .testTag("room_poll_option_${option.id}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedFrac)
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                    }
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center)
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = option.label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(targetFrac * 100).toInt()}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
