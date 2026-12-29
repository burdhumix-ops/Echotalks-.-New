package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.motion.EchoMotion
import kotlinx.coroutines.delay

/** Design tokens for Profile V2 UI system (Section 10). */
object ProfileUiTokens {
    val Space4: Dp = 4.dp
    val Space8: Dp = 8.dp
    val Space12: Dp = 12.dp
    val Space16: Dp = 16.dp
    val Space24: Dp = 24.dp
    val Space32: Dp = 32.dp

    val PageMargin: Dp = Space16
    val CardGap: Dp = Space12
    val CardRadius: Dp = 20.dp
    val CardShape: RoundedCornerShape = RoundedCornerShape(CardRadius)
    const val CardAlpha: Float = 0.90f
    val DividerThickness: Dp = 0.5.dp

    val AvatarSize: Dp = 96.dp
    val AvatarRingWidth: Dp = 3.dp
    val CompactAvatarSize: Dp = 36.dp

    val ActionHeight: Dp = 48.dp
    val TabIconSize: Dp = 20.dp
    val TabPillRadius: Dp = 12.dp
    val PlaylistArtworkSize: Dp = 56.dp
    val MediaGridGap: Dp = 2.dp
    val MediaRowHeight: Dp = 64.dp
    val MediaLeadingCircle: Dp = 40.dp
    val EmptyIconSize: Dp = 64.dp

    val SheetTopCornerRadius: Dp = 28.dp
    val SheetHandleWidth: Dp = 32.dp
    val SheetHandleHeight: Dp = 4.dp
    const val SheetScrimAlpha: Float = 0.40f
}

/** Motion specs for Profile V2 (Section 12). Zero looping animations. */
object ProfileMotionSpecs {
    const val OPEN_DURATION_MS = 300
    const val OPEN_RISE_DP = 12f
    const val COMPACT_FADE_MS = 200
    const val TAB_CROSSFADE_MS = 200
    const val TAB_SLIDE_MS = 250
    const val FOLLOW_WIDTH_MS = 200
    const val REORDER_MS = 200
    const val PRESS_SCALE = 0.97f
    const val PRESS_RELEASE_MS = 120
    const val STAGGER_COUNT = 6
    const val STAGGER_STEP_MS = 20L
    const val STAGGER_RISE_DP = 8f
    const val SHARE_SHEET_MS = 300
    const val QR_FADE_MS = 200
    const val REDUCED_MOTION_MS = 150
    const val AVATAR_PULL_RESISTANCE = 0.5f

    fun avatarReturnSpring() = spring<Float>(dampingRatio = 0.8f, stiffness = 400f)
    fun compactAvatarSpring() = spring<Float>(dampingRatio = 0.9f, stiffness = 500f)
    fun tabPillSpring() = spring<Float>(dampingRatio = 0.85f, stiffness = 450f)
    fun checkPopSpring() = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
}

/** Returns the profile card background colour: surfaceContainerHigh at 90% opacity (Section 10.3). */
@Composable
fun profileCardContainerColor(): Color =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = ProfileUiTokens.CardAlpha)

/** Tactile 0.97 press scale returning cleanly in 120 ms (Section 12.9). */
fun Modifier.profilePressScale(
    reducedMotion: Boolean = false,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    if (reducedMotion) return@composed this
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) ProfileMotionSpecs.PRESS_SCALE else 1f,
        animationSpec = if (pressed) {
            spring(dampingRatio = 0.85f, stiffness = 520f)
        } else {
            tween(durationMillis = ProfileMotionSpecs.PRESS_RELEASE_MS, easing = EchoMotion.Standard)
        },
        label = "ProfilePressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Stagger entrance for the first six tab items: fade + 8 dp rise, 20 ms apart, runs once (Section 12.8). */
@Composable
fun ProfileStaggerItem(
    index: Int,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val shouldStagger = !reducedMotion && index in 0 until ProfileMotionSpecs.STAGGER_COUNT
    var visible by remember(index, shouldStagger) { mutableStateOf(!shouldStagger) }
    LaunchedEffect(index, shouldStagger) {
        if (shouldStagger) {
            delay(index * ProfileMotionSpecs.STAGGER_STEP_MS)
            visible = true
        }
    }
    if (!shouldStagger) {
        content()
        return
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(ProfileMotionSpecs.TAB_CROSSFADE_MS, easing = EchoMotion.Standard)) +
            slideInVertically(tween(ProfileMotionSpecs.TAB_CROSSFADE_MS, easing = EchoMotion.Standard)) {
                ProfileMotionSpecs.STAGGER_RISE_DP.toInt()
            }
    ) {
        content()
    }
}

/** Bio in bodyLarge up to 3 lines with a primary-colour "Show more" / "Show less" control (Section 10.2). */
@Composable
fun ExpandableProfileBio(
    bio: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    if (bio.isBlank()) return
    var expanded by remember(bio) { mutableStateOf(false) }
    var hasOverflow by remember(bio) { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space4)) {
        Text(
            text = bio,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (!expanded) hasOverflow = result.hasVisualOverflow
            },
            modifier = Modifier.testTag("profile_bio_text")
        )
        if (hasOverflow || expanded) {
            Text(
                text = if (expanded) "Show less" else "Show more",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = accentColor,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .padding(vertical = ProfileUiTokens.Space8)
                    .semantics { contentDescription = if (expanded) "Collapse bio" else "Expand bio" }
                    .testTag("profile_bio_toggle")
            )
        }
    }
}

/** Centred empty state with 64 dp icon, titleMedium and bodyMedium description (Section 10.8). */
@Composable
fun ProfileMediaEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ProfileUiTokens.Space24, vertical = ProfileUiTokens.Space32),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ProfileUiTokens.EmptyIconSize)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** Centred error state matching empty layout with a 48 dp Retry button (Section 10.8). */
@Composable
fun ProfileMediaErrorState(
    icon: ImageVector,
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ProfileUiTokens.Space24, vertical = ProfileUiTokens.Space32),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ProfileUiTokens.Space8)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(ProfileUiTokens.EmptyIconSize)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(ProfileUiTokens.Space4))
        Button(
            onClick = onRetry,
            modifier = Modifier
                .heightIn(min = ProfileUiTokens.ActionHeight)
                .testTag("profile_tab_retry_btn")
        ) {
            Text("Retry")
        }
    }
}
