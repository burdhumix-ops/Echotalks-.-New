package co.znxdnd.echotalk.ui.components.part2

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.ui.design.ESectionHeader
import co.znxdnd.echotalk.ui.design.Radius
import co.znxdnd.echotalk.ui.design.Spacing
import co.znxdnd.echotalk.ui.design.TouchTarget
import co.znxdnd.echotalk.ui.theme.specialCardTint

object Part2MusicMetrics {
    val artworkSize = 64.dp
    val artworkCorner = Radius.m
    val sliderThumbSize = DpSize(12.dp, 12.dp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicCardContent(
    title: String,
    artist: String,
    artworkUrl: String?,
    sourceLabel: String,
    progress: Float,
    isPlaying: Boolean,
    onToggle: () -> Unit,
    onSeek: (Float) -> Unit,
    trailing: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.m)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = "$title artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(Part2MusicMetrics.artworkSize)
                    .clip(RoundedCornerShape(Part2MusicMetrics.artworkCorner))
            )
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AssistChip(
                    onClick = {},
                    label = { Text(sourceLabel) },
                    modifier = Modifier.heightIn(min = TouchTarget.min)
                )
            }
            trailing()
        }
        Slider(
            value = progress.coerceIn(0f, 1f),
            onValueChange = onSeek,
            interactionSource = interaction,
            thumb = {
                SliderDefaults.Thumb(
                    interactionSource = interaction,
                    thumbSize = Part2MusicMetrics.sliderThumbSize
                )
            }
        )
        IconButton(
            onClick = onToggle,
            modifier = Modifier
                .size(TouchTarget.min)
                .semantics { contentDescription = if (isPlaying) "Pause" else "Play" }
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play"
            )
        }
    }
}

data class DiscoverCardUi(
    val id: String,
    val name: String,
    val photoUrl: String?,
    val reason: String?
)

const val DISCOVER_GRID_COLUMNS = 2
const val DISCOVER_CARD_ASPECT_RATIO = 3f / 4f

@Composable
fun DiscoverGrid(
    cards: List<DiscoverCardUi>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(DISCOVER_GRID_COLUMNS),
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
        contentPadding = PaddingValues(Spacing.m)
    ) {
        items(items = cards, key = { it.id }, contentType = { "discover" }) { card ->
            Surface(
                shape = RoundedCornerShape(Radius.xl),
                color = specialCardTint(),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(DISCOVER_CARD_ASPECT_RATIO)
                    .clip(RoundedCornerShape(Radius.xl))
                    .clickable { onOpen(card.id) }
            ) {
                Column(Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = card.photoUrl,
                        contentDescription = "${card.name} photo",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentScale = ContentScale.Crop
                    )
                    Column(Modifier.padding(Spacing.s)) {
                        Text(
                            text = card.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        card.reason?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

data class NotificationUi(
    val id: String,
    val title: String,
    val time: String,
    val unread: Boolean,
    val isRequest: Boolean
)

class UndoableNotificationList(initial: List<NotificationUi>) {
    private val items = initial.toMutableList()
    private var lastRemoved: Pair<Int, NotificationUi>? = null

    fun snapshot(): List<NotificationUi> = items.toList()

    fun dismiss(id: String): NotificationUi? {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return null
        val removed = items.removeAt(index)
        lastRemoved = index to removed
        return removed
    }

    fun undo(): Boolean {
        val (index, item) = lastRemoved ?: return false
        items.add(index.coerceIn(0, items.size), item)
        lastRemoved = null
        return true
    }
}

@Composable
fun NotificationRow(
    item: NotificationUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(color = specialCardTint(), modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = Spacing.l, vertical = Spacing.m),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.unread) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Spacer(Modifier.width(Spacing.s))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.isRequest) {
                    Text(
                        text = "Request",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(Spacing.s))
            Text(
                text = item.time,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NotificationList(
    groups: List<Pair<String, List<NotificationUi>>>,
    onDismiss: (NotificationUi) -> Unit,
    onOpen: (NotificationUi) -> Unit
) {
    LazyColumn {
        groups.forEach { (header, groupItems) ->
            stickyHeader { ESectionHeader(header) }
            items(items = groupItems, key = { it.id }, contentType = { "notification" }) { item ->
                val state = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value != SwipeToDismissBoxValue.Settled) {
                            onDismiss(item)
                            true
                        } else {
                            false
                        }
                    }
                )
                SwipeToDismissBox(
                    state = state,
                    backgroundContent = {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.errorContainer)
                        )
                    }
                ) {
                    NotificationRow(item = item, onClick = { onOpen(item) })
                }
            }
        }
    }
}
