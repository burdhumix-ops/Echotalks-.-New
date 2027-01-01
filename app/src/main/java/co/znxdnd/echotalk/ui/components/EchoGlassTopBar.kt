package co.znxdnd.echotalk.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.ui.motion.EchoMotion

/** Shared design constants for the compact glass header and matching sheets. */
object EchoGlassHeaderSpecs {
    val COLLAPSED_HEIGHT: Dp = 56.dp
    val EXPANDED_HEIGHT: Dp = 120.dp
    val BLUR_RADIUS: Dp = 20.dp
    val SEARCH_FIELD_HEIGHT: Dp = 44.dp
    val DIVIDER_SCROLL_THRESHOLD: Dp = 8.dp
    val SHEET_TOP_CORNER: Dp = 28.dp
    val DRAG_HANDLE_WIDTH: Dp = 32.dp
    val DRAG_HANDLE_HEIGHT: Dp = 4.dp
    const val SURFACE_ALPHA: Float = 0.72f
    const val SHEET_SCRIM_ALPHA: Float = 0.40f
    const val COLLAPSED_TITLE_SP: Float = 17f
    const val EXPANDED_TITLE_SP: Float = 28f
}

/**
 * Shared compact glass header for Settings and every settings sub-screen.
 * The blur modifier is applied strictly to the background layer so foreground text stays sharp.
 */
@Composable
fun EchoGlassTopBar(
    title: String,
    collapsed: Boolean,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showDivider: Boolean = collapsed,
    backIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    backContentDescription: String = "Back",
    backButtonTestTag: String? = null,
    onCollapsedSearchClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val height by animateDpAsState(
        targetValue = if (collapsed) EchoGlassHeaderSpecs.COLLAPSED_HEIGHT else EchoGlassHeaderSpecs.EXPANDED_HEIGHT,
        animationSpec = tween(EchoMotion.BASE_MS, easing = EchoMotion.Standard),
        label = "glassHeight"
    )
    val titleSizeSp by animateFloatAsState(
        targetValue = if (collapsed) EchoGlassHeaderSpecs.COLLAPSED_TITLE_SP else EchoGlassHeaderSpecs.EXPANDED_TITLE_SP,
        animationSpec = tween(EchoMotion.BASE_MS, easing = EchoMotion.Standard),
        label = "glassTitleSize"
    )
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val dividerColor = MaterialTheme.colorScheme.outlineVariant
        .takeIf { it != Color.Transparent }
        ?.copy(alpha = 0.38f)
        ?: onSurface.copy(alpha = 0.14f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height + statusTop)
            .testTag("echo_glass_top_bar")
    ) {
        // Background layer only: content drawn above this sibling is never blurred.
        EchoGlassHeaderBackground(
            surfaceColor = surfaceColor,
            modifier = Modifier.matchParentSize()
        )

        // Collapsed top row (56 dp + status bar inset)
        Row(
            modifier = Modifier
                .padding(top = statusTop)
                .fillMaxWidth()
                .height(EchoGlassHeaderSpecs.COLLAPSED_HEIGHT)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                val backMod = Modifier
                    .size(48.dp)
                    .then(if (backButtonTestTag != null) Modifier.testTag(backButtonTestTag) else Modifier)
                IconButton(onClick = onBack, modifier = backMod) {
                    Icon(
                        imageVector = backIcon,
                        contentDescription = backContentDescription,
                        tint = onSurface
                    )
                }
            }
            if (collapsed) {
                Text(
                    text = title,
                    fontSize = titleSizeSp.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .testTag("echo_glass_top_bar_collapsed_title")
                )
            } else {
                Box(modifier = Modifier.weight(1f))
            }
            AnimatedVisibility(
                visible = collapsed && onCollapsedSearchClick != null,
                enter = fadeIn(tween(EchoMotion.BASE_MS, easing = EchoMotion.Standard)),
                exit = fadeOut(tween(EchoMotion.FAST_MS, easing = EchoMotion.Standard))
            ) {
                IconButton(
                    onClick = { onCollapsedSearchClick?.invoke() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("echo_glass_header_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search settings",
                        tint = onSurface
                    )
                }
            }
            actions()
        }

        // Expanded large title positioned cleanly below the 56 dp navigation row.
        if (!collapsed) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
            ) {
                Text(
                    text = title,
                    fontSize = titleSizeSp.sp,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("echo_glass_top_bar_expanded_title")
                )
            }
        }

        // Hairline divider appears once the list has scrolled past 8 dp.
        AnimatedVisibility(
            visible = showDivider,
            enter = fadeIn(tween(EchoMotion.BASE_MS, easing = EchoMotion.Standard)),
            exit = fadeOut(tween(EchoMotion.FAST_MS, easing = EchoMotion.Standard)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = dividerColor,
                modifier = Modifier.testTag("echo_glass_top_bar_divider")
            )
        }
    }
}

@Composable
private fun EchoGlassHeaderBackground(
    surfaceColor: Color,
    modifier: Modifier = Modifier
) {
    val translucentSurface = surfaceColor.copy(alpha = EchoGlassHeaderSpecs.SURFACE_ALPHA)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Box(
            modifier = modifier
                .blur(EchoGlassHeaderSpecs.BLUR_RADIUS)
                .background(translucentSurface)
        )
    } else {
        // Shaded gradient fallback for Android 11 and older where RenderEffect blur is unavailable.
        Box(
            modifier = modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        surfaceColor.copy(alpha = 0.90f),
                        translucentSurface,
                        surfaceColor.copy(alpha = 0.62f)
                    )
                )
            )
        )
    }
}

/** Compact 44 dp in-list search field used under the glass header. */
@Composable
fun EchoGlassSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search settings",
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    placeholderColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    testTag: String = "settings_search_input"
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(EchoGlassHeaderSpecs.SEARCH_FIELD_HEIGHT)
            .clip(shape)
            .background(containerColor)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = placeholderColor,
            modifier = Modifier.size(18.dp)
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 14.sp,
                    color = placeholderColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onQueryChange("") }
                    .semantics { contentDescription = "Clear search" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Clear",
                    tint = placeholderColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Matching glass bottom sheet: 28 dp top corners, 32x4 dp drag handle, and 40% scrim. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EchoGlassBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetShape = RoundedCornerShape(
        topStart = EchoGlassHeaderSpecs.SHEET_TOP_CORNER,
        topEnd = EchoGlassHeaderSpecs.SHEET_TOP_CORNER
    )
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = EchoGlassHeaderSpecs.SURFACE_ALPHA),
        scrimColor = Color.Black.copy(alpha = EchoGlassHeaderSpecs.SHEET_SCRIM_ALPHA),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(EchoGlassHeaderSpecs.DRAG_HANDLE_WIDTH)
                    .height(EchoGlassHeaderSpecs.DRAG_HANDLE_HEIGHT)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                    .testTag("echo_glass_sheet_handle")
            )
        },
        modifier = modifier.testTag("echo_glass_bottom_sheet"),
        content = content
    )
}
