package co.znxdnd.echotalk.ui.components.discover

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.discover.DiscoverCard
import co.znxdnd.echotalk.data.discover.DiscoverRules
import kotlinx.coroutines.launch

@Composable
fun DiscoverCardView(
    card: DiscoverCard,
    cardsLeft: Int,
    totalCards: Int,
    onSayHello: () -> Unit,
    onNotForMe: () -> Unit,
    showReasons: Boolean = true,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val swipeThresholdPx = screenWidthPx * 0.35f

    val isExplore = remember(card) { DiscoverRules.isExploreCard(card) }
    val reasons = remember(card) { DiscoverRules.getVisibleReasons(card) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .graphicsLayer {
                translationX = offsetX.value
            }
            .pointerInput(card.userId) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val currentX = offsetX.value
                        if (currentX > swipeThresholdPx) {
                            // Swiped right -> Say hello
                            coroutineScope.launch {
                                offsetX.animateTo(
                                    targetValue = screenWidthPx * 1.2f,
                                    animationSpec = tween(durationMillis = 200)
                                )
                                onSayHello()
                            }
                        } else if (currentX < -swipeThresholdPx) {
                            // Swiped left -> Not for me
                            coroutineScope.launch {
                                offsetX.animateTo(
                                    targetValue = -screenWidthPx * 1.2f,
                                    animationSpec = tween(durationMillis = 200)
                                )
                                onNotForMe()
                            }
                        } else {
                            coroutineScope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 200)
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            offsetX.animateTo(0f, animationSpec = tween(durationMillis = 200))
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        coroutineScope.launch {
                            offsetX.snapTo(offsetX.value + dragAmount)
                        }
                    }
                )
            }
            .testTag("discover_card"),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Deck progress label: "3 of 12 today"
            Text(
                text = DiscoverRules.deckProgressLabel(cardsLeft, totalCards),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("discover_deck_progress")
            )

            // Large Avatar
            Box(
                modifier = Modifier
                    .size(136.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .testTag("discover_avatar_box"),
                contentAlignment = Alignment.Center
            ) {
                if (card.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = card.avatarUrl,
                        contentDescription = "Avatar of ${card.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Default avatar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }

            // Name
            Text(
                text = card.name.ifBlank { "EchoTalker" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("discover_card_name")
            )

            // Reasons or Explore Badge
            if (isExplore) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.testTag("discover_explore_chip")
                ) {
                    Text(
                        text = DiscoverRules.EXPLORE_LABEL,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            } else if (showReasons && reasons.isNotEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("discover_reasons_container")
                ) {
                    reasons.forEachIndexed { idx, reasonText ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.testTag("discover_reason_chip_$idx")
                        ) {
                            Text(
                                text = reasonText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Action Buttons: "Not for me" and "Say hello"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = {
                        coroutineScope.launch {
                            offsetX.animateTo(
                                targetValue = -screenWidthPx * 1.2f,
                                animationSpec = tween(durationMillis = 200)
                            )
                            onNotForMe()
                        }
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("not_for_me_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Not for me",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Button(
                    onClick = {
                        coroutineScope.launch {
                            offsetX.animateTo(
                                targetValue = screenWidthPx * 1.2f,
                                animationSpec = tween(durationMillis = 200)
                            )
                            onSayHello()
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("say_hello_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.WavingHand,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Say hello",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
