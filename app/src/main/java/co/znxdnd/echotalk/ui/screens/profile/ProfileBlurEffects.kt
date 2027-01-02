package co.znxdnd.echotalk.ui.screens.profile

import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Pure blur & scrim math for Profile V2 (Section 11). Static layers stay cheap and cached. */
object ProfileBlurSpecs {
    val BANNER_MAX_BLUR: Dp = 12.dp
    val BANNER_FLING_BLUR: Dp = 8.dp
    val BANNER_SCROLL_RANGE: Dp = 240.dp
    const val BANNER_LEGACY_MAX_SCRIM: Float = 0.60f

    val COMPACT_BAR_BLUR: Dp = 20.dp
    const val COMPACT_BAR_SURFACE_ALPHA: Float = 0.72f

    val AVATAR_BACKDROP_BLUR: Dp = 40.dp
    const val AVATAR_BACKDROP_LEGACY_SCRIM: Float = 0.85f
    const val AVATAR_BACKDROP_SCALE_DIVISOR: Int = 8

    val PLAYLIST_BACKDROP_BLUR: Dp = 24.dp
    const val PLAYLIST_OVERLAY_ALPHA: Float = 0.60f

    /** Computes banner blur dp from scroll offset, capping at 8 dp during fast fling (11.1 & 11.7). */
    fun bannerBlurDp(scrollOffsetDp: Float, isFastFling: Boolean): Float {
        val fraction = (scrollOffsetDp / BANNER_SCROLL_RANGE.value).coerceIn(0f, 1f)
        val cap = if (isFastFling) BANNER_FLING_BLUR.value else BANNER_MAX_BLUR.value
        return fraction * cap
    }

    /** Computes banner darkening scrim alpha for pre-Android 12 devices (0f..0.60f). */
    fun bannerLegacyScrimAlpha(scrollOffsetDp: Float): Float {
        val fraction = (scrollOffsetDp / BANNER_SCROLL_RANGE.value).coerceIn(0f, 1f)
        return fraction * BANNER_LEGACY_MAX_SCRIM
    }

    /** Downscales a bitmap to 1/8 of its width and height for cheap blurred backdrops (11.4 & 13.3). */
    fun downsampleForBackdrop(source: Bitmap): Bitmap {
        val targetW = (source.width / AVATAR_BACKDROP_SCALE_DIVISOR).coerceAtLeast(1)
        val targetH = (source.height / AVATAR_BACKDROP_SCALE_DIVISOR).coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    /** Averages sampled pixels to compute a calm dominant backdrop tint for legacy API levels. */
    fun dominantColorOf(source: Bitmap): Int {
        val tiny = Bitmap.createScaledBitmap(source, 4, 4, true)
        var r = 0L
        var g = 0L
        var b = 0L
        val count = 16L
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                val pixel = tiny.getPixel(x, y)
                r += (pixel shr 16) and 0xFF
                g += (pixel shr 8) and 0xFF
                b += pixel and 0xFF
            }
        }
        return android.graphics.Color.rgb((r / count).toInt(), (g / count).toInt(), (b / count).toInt())
    }
}

/** Applies RenderEffect blur on Android 12+ background layers only; no-op below API 31 (11.6). */
@Composable
fun Modifier.profileLayerBlur(blurDp: Dp): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || blurDp <= 0.dp) return this
    val radiusPx = with(LocalDensity.current) { blurDp.toPx() }
    if (radiusPx <= 0.5f) return this
    return graphicsLayer {
        renderEffect = RenderEffect.createBlurEffect(
            radiusPx,
            radiusPx,
            Shader.TileMode.CLAMP
        ).asComposeRenderEffect()
    }
}

/** Glass background surface for compact bar and sticky tab row (Sections 11.2 & 11.3). */
@Composable
fun Modifier.profileGlassBarBackground(collapseFraction: Float): Modifier {
    val clamped = collapseFraction.coerceIn(0f, 1f)
    val colors = co.znxdnd.echotalk.ui.theme.ThemeManager.colors
    val surface = MaterialTheme.colorScheme.surface
    return when {
        colors.isLiveSmoke || colors.isMintGlowLive -> {
            background(
                Brush.verticalGradient(
                    listOf(
                        colors.surfaceTranslucent.copy(alpha = (0.72f * clamped).coerceIn(0f, 1f)),
                        colors.surfaceTranslucent.copy(alpha = (0.56f * clamped).coerceIn(0f, 1f))
                    )
                )
            )
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            background(surface.copy(alpha = ProfileBlurSpecs.COMPACT_BAR_SURFACE_ALPHA * clamped))
        }
        else -> {
            background(
                Brush.verticalGradient(
                    listOf(
                        surface.copy(alpha = 0.94f * clamped),
                        surface.copy(alpha = 0.80f * clamped)
                    )
                )
            )
        }
    }
}

