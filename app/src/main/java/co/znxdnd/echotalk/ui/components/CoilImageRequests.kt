package co.znxdnd.echotalk.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.request.ImageRequest

/**
 * Builds a bounded Coil [ImageRequest] sized to the displayed bounds so avatars, cards,
 * stickers, and chat thumbnails never decode oversized multi-megapixel bitmaps into memory.
 */
@Composable
fun rememberBoundedImageRequest(
    data: Any?,
    width: Dp = 64.dp,
    height: Dp = width,
    crossfade: Boolean = true
): ImageRequest {
    val context = LocalContext.current
    val density = LocalDensity.current
    val widthPx = with(density) { width.roundToPx().coerceAtLeast(32) }
    val heightPx = with(density) { height.roundToPx().coerceAtLeast(32) }
    return remember(context, data, widthPx, heightPx, crossfade) {
        ImageRequest.Builder(context)
            .data(data)
            .size(widthPx, heightPx)
            .crossfade(crossfade)
            .build()
    }
}
