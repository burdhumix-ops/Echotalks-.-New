package co.znxdnd.echotalk.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.repository.AppTheme

/** Colours and artwork that decorate one artwork theme. */
data class SpecialPalette(
    val theme: AppTheme,
    val accent: Color,
    val accentEnd: Color,
    val border: Color,
    val onAccent: Color,
    val faceRes: Int,
    val textureRes: Int,
    val spiderRes: Int?,
    val isDark: Boolean
)

/** Palette for a theme, or null for every normal theme. Pure function, so it can be unit tested. */
fun specialPaletteFor(theme: AppTheme): SpecialPalette? = when (theme) {
    AppTheme.SPECIAL_AIKO -> SpecialPalette(
        theme = theme,
        accent = Color(0xFFD9607F),
        accentEnd = Color(0xFFF4A7BC),
        border = Color(0xFFE7C6D2),
        onAccent = Color(0xFF2B0F1A),
        faceRes = R.drawable.special_aiko_face,
        textureRes = R.drawable.special_aiko_paper,
        spiderRes = null,
        isDark = false
    )
    AppTheme.SPECIAL_WEB -> SpecialPalette(
        theme = theme,
        accent = Color(0xFFC9A7EB),
        accentEnd = Color(0xFFE88AC0),
        border = Color(0xFF4A3366),
        onAccent = Color(0xFF1A0F26),
        faceRes = R.drawable.special_ichiro_face,
        textureRes = R.drawable.special_ichiro_web,
        spiderRes = R.drawable.special_ichiro_spider,
        isDark = true
    )
    else -> null
}

/** Palette of the theme that is active right now. Null when a normal theme is active. */
@Composable
fun activeSpecialPalette(): SpecialPalette? = specialPaletteFor(ThemeManager.colors.theme)

/** True only when the active theme is Aiko. Pure helper for unit tests and UI gating. */
fun isAikoThemeActive(theme: AppTheme): Boolean = theme == AppTheme.SPECIAL_AIKO

/** True only while the Aiko theme is the currently active theme. */
@Composable
fun isAikoActive(): Boolean = isAikoThemeActive(ThemeManager.colors.theme)

/**
 * Wide Aiko cover artwork with tilt parallax and pastel readability veil.
 * Renders nothing unless the Aiko theme is active.
 */
@Composable
fun BoxScope.SpecialAikoCoverBackdrop(
    veilTop: Color = Color(0xD1FBF4F6),
    veilBottom: Color = Color(0xBDF3E4EC),
    imageAlpha: Float = 0.92f,
    shiftX: Dp = 10.dp,
    shiftY: Dp = 7.dp
) {
    if (!isAikoActive()) return
    val tiltAllowed = rememberSpecialTiltAllowed()
    val tilt = rememberTiltOffset(enabled = tiltAllowed)
    val density = LocalDensity.current
    val maxShiftX = with(density) { shiftX.toPx() }
    val maxShiftY = with(density) { shiftY.toPx() }

    Box(
        modifier = Modifier
            .matchParentSize()
            .clipToBounds()
    ) {
        Image(
            painter = painterResource(id = R.drawable.special_aiko_cover),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(imageAlpha)
                .graphicsLayer {
                    scaleX = 1.12f
                    scaleY = 1.12f
                    translationX = -tilt.value.x * maxShiftX
                    translationY = -tilt.value.y * maxShiftY
                }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(veilTop, veilBottom)))
        )
    }
}

/** Selected-tab gradient for the bottom bar. Translucent, so the icon and label stay readable. */
fun SpecialPalette.navBrush(): Brush = Brush.horizontalGradient(
    listOf(accentEnd.copy(alpha = 0.32f), accent.copy(alpha = 0.32f))
)

/** Background tint for Discover cards. Normal themes keep their current tint. */
@Composable
fun specialCardTint(): Color {
    val palette = activeSpecialPalette() ?: return Color(0x14FFFFFF)
    return if (palette.isDark) Color(0x2AC9A7EB) else Color(0x33F4A7BC)
}

/** Border colour for the composer pill. Normal themes keep their current colour. */
@Composable
fun specialPillBorderColor(default: Color): Color {
    val palette = activeSpecialPalette() ?: return default
    return palette.accent.copy(alpha = 0.75f)
}

/** Thin border for chat bubbles. Null for normal themes, so their bubbles stay exactly as they are. */
@Composable
fun specialBubbleBorder(isMine: Boolean): BorderStroke? {
    val palette = activeSpecialPalette() ?: return null
    val color = if (isMine) palette.accentEnd.copy(alpha = 0.9f) else palette.border.copy(alpha = 0.9f)
    return BorderStroke(1.dp, color)
}

/** Full-size paper or web texture, drawn inside a Box. Use it as the first child of a card. */
@Composable
fun BoxScope.SpecialTextureLayer(palette: SpecialPalette, alpha: Float = 0.22f) {
    Image(
        painter = painterResource(id = palette.textureRes),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize().alpha(alpha)
    )
}

/** Small spider drawing for Ichiro. Draws nothing for other themes. */
@Composable
fun BoxScope.SpecialSpiderSticker(palette: SpecialPalette, modifier: Modifier = Modifier) {
    val spider = palette.spiderRes ?: return
    Image(
        painter = painterResource(id = spider),
        contentDescription = null,
        modifier = modifier.alpha(0.85f)
    )
}

/** Circular face portrait with a thin accent ring. Use it as a theme badge or a decorative frame. */
@Composable
fun SpecialFaceBadge(palette: SpecialPalette, diameterDp: Int = 40, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(id = palette.faceRes),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(diameterDp.dp)
            .clip(CircleShape)
            .border(1.5.dp, palette.accent, CircleShape)
    )
}
