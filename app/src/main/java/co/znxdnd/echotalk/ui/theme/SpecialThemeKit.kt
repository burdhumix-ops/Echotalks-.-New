package co.znxdnd.echotalk.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.repository.AppTheme
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Colours and artwork for one artwork theme. */
data class SpecialPalette(
    val theme: AppTheme,
    val accent: Color,
    val accentEnd: Color,
    val onAccent: Color,
    val card: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val glow: Color,
    val faceRes: Int,
    val textureRes: Int,
    val spiderRes: Int?,
    val isDark: Boolean,
    val textPrimary: Color,
    val textSecondary: Color,
    val textOnAccent: Color
)

/** Palette for a theme, or null for every normal theme. Pure function, so unit tests can call it. */
fun specialPaletteFor(theme: AppTheme): SpecialPalette? = when (theme) {
    AppTheme.SPECIAL_AIKO -> SpecialPalette(
        theme = theme,
        accent = Color(0xFFE0687F),
        accentEnd = Color(0xFFF6B8C8),
        onAccent = Color(0xFF210811),
        card = Color(0xCCFFF5F8),
        glassTop = Color(0xE0FFF7FA),
        glassBottom = Color(0xC2FFF0F5),
        glow = Color(0x59E0687F),
        faceRes = R.drawable.special_aiko_face,
        textureRes = R.drawable.special_aiko_paper,
        spiderRes = null,
        isDark = false,
        textPrimary = Color(0xFF330F1B),   // deep rose-brown (>= 7:1 on Aiko glass)
        textSecondary = Color(0xFF562333), // richer muted rose-brown (>= 5.5:1 on Aiko glass)
        textOnAccent = Color(0xFF210811)   // very dark plum (>= 4.5:1 on pink accent)
    )
    AppTheme.SPECIAL_WEB -> SpecialPalette(
        theme = theme,
        accent = Color(0xFFC9A7EB),
        accentEnd = Color(0xFFE88AC0),
        onAccent = Color(0xFF160B22),
        card = Color(0xD01A1024),
        glassTop = Color(0xE2241634),
        glassBottom = Color(0xC0140B20),
        glow = Color(0x66C9A7EB),
        faceRes = R.drawable.special_ichiro_face,
        textureRes = R.drawable.special_ichiro_web,
        spiderRes = R.drawable.special_ichiro_spider,
        isDark = true,
        textPrimary = Color(0xFFFAF6FF),   // crisp near-white lavender (>= 10:1 on Ichiro glass)
        textSecondary = Color(0xFFD7C7EC), // brighter soft lavender (>= 6:1 on Ichiro glass)
        textOnAccent = Color(0xFF160B22)   // very dark violet (>= 4.5:1 on lavender accent)
    )
    else -> null
}

/** WCAG 2.1 relative luminance for a colour (alpha ignored; flatten translucent surfaces first). */
fun relativeLuminance(color: Color): Float {
    fun linearize(channel: Float): Float =
        if (channel <= 0.03928f) channel / 12.92f else ((channel + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
    val r = linearize(color.red)
    val g = linearize(color.green)
    val b = linearize(color.blue)
    return 0.2126f * r + 0.7152f * g + 0.0722f * b
}

/** Composites a translucent foreground over an opaque backdrop. */
fun compositeOver(foreground: Color, backdrop: Color): Color {
    val a = foreground.alpha.coerceIn(0f, 1f)
    val inv = 1f - a
    return Color(
        red = foreground.red * a + backdrop.red * inv,
        green = foreground.green * a + backdrop.green * inv,
        blue = foreground.blue * a + backdrop.blue * inv,
        alpha = 1f
    )
}

/** Standard WCAG contrast ratio between two colours (1f to 21f). */
fun contrastRatio(foreground: Color, background: Color): Float {
    val bgOpaque = if (background.alpha < 1f) compositeOver(background, Color(0xFF808080)) else background
    val fgOpaque = if (foreground.alpha < 1f) compositeOver(foreground, bgOpaque) else foreground
    val l1 = relativeLuminance(fgOpaque)
    val l2 = relativeLuminance(bgOpaque)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

/**
 * Pure contrast selector.
 * Returns [preferred] when its contrast against [background] is at least 4.5:1.
 * Otherwise picks whichever candidate colour has the highest contrast against [background].
 */
fun readableTextOn(
    background: Color,
    preferred: Color,
    palette: SpecialPalette? = null
): Color {
    if (contrastRatio(preferred, background) >= 4.5f) return preferred
    val candidates = buildList {
        if (palette != null) {
            add(palette.textPrimary)
            add(palette.textSecondary)
            add(palette.textOnAccent)
        }
        add(Color(0xFF1A0B14)) // near-black plum
        add(Color(0xFFFFFFFF)) // pure white
        add(Color(0xFF000000)) // pure black
    }
    return candidates.maxByOrNull { contrastRatio(it, background) } ?: preferred
}

/** Palette of the theme active right now. Null for normal themes. */
@Composable
fun activeSpecialPalette(): SpecialPalette? = specialPaletteFor(ThemeManager.colors.theme)

/** Primary readable text colour for the active special theme, or M3 onSurface for normal themes. */
@Composable
fun activeSpecialTextPrimary(): Color =
    activeSpecialPalette()?.textPrimary ?: MaterialTheme.colorScheme.onSurface

/** Secondary readable text colour for the active special theme, or M3 onSurfaceVariant for normal themes. */
@Composable
fun activeSpecialTextSecondary(): Color =
    activeSpecialPalette()?.textSecondary ?: MaterialTheme.colorScheme.onSurfaceVariant

/** Motion tokens. Every spring is damped, so nothing overshoots far. */
object SpringTokens {
    val press: SpringSpec<Float> = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
    val release: SpringSpec<Float> = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
    val offset: SpringSpec<Offset> = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow)
}

/** Selected-tab gradient for the bottom bar. Translucent, so the label stays readable. */
fun SpecialPalette.navBrush(): Brush = Brush.horizontalGradient(
    listOf(accentEnd.copy(alpha = 0.34f), accent.copy(alpha = 0.34f))
)

/** Glass gradient for bars and cards. */
fun specialBarBrush(palette: SpecialPalette): Brush =
    Brush.verticalGradient(listOf(palette.glassTop, palette.glassBottom))

/** Card background tint. Normal themes keep their existing tint. */
@Composable
fun specialCardTint(): Color = activeSpecialPalette()?.card ?: Color(0x14FFFFFF)

/** Solid glass colour for a single-colour surface, such as the composer pill. */
@Composable
fun specialBarColor(default: Color): Color = activeSpecialPalette()?.card ?: default

/** Composer pill border. Artwork themes have no border, so this returns a transparent colour. */
@Composable
fun specialPillBorderColor(default: Color): Color =
    if (activeSpecialPalette() != null) Color.Transparent else default

/** Chat bubble border. Artwork themes have none, so this returns null. */
fun specialBubbleBorder(isMine: Boolean): BorderStroke? = null

/** Removes a BorderStroke for artwork themes. Normal themes keep it. */
@Composable
fun specialBarBorder(default: BorderStroke?): BorderStroke? =
    if (activeSpecialPalette() != null) null else default

/** Same as specialBarBorder, for cards. */
@Composable
fun specialBorderOrNull(border: BorderStroke?): BorderStroke? = specialBarBorder(border)

/** Removes a Modifier.border for artwork themes. Normal themes keep it. */
fun Modifier.borderUnlessArtwork(width: Dp, color: Color, shape: Shape): Modifier = composed {
    if (activeSpecialPalette() != null) this else this.border(width, color, shape)
}

/** Full-screen background for screens in artwork themes, so the artwork shows through. Normal themes keep their colour. */
@Composable
fun specialScreenBackground(default: Color): Color =
    if (activeSpecialPalette() != null) Color.Transparent else default

/** Presses a view with a springy shrink. Does not consume touches, so clicks still work. */
fun Modifier.springPress(pressedScale: Float = 0.985f): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                scope.launch { scale.animateTo(pressedScale, SpringTokens.press) }
                waitForUpOrCancellation()
                scope.launch { scale.animateTo(1f, SpringTokens.release) }
            }
        }
}

/** Lets a decorative header sticker move a little under a drag, then spring back. Do NOT use on lists, cards, or text fields. */
fun Modifier.springDragClamped(maxDp: Float = 14f): Modifier = composed {
    val maxPx = with(LocalDensity.current) { maxDp.dp.toPx() }
    val offsetState = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    this
        .offset { IntOffset(offsetState.value.x.roundToInt(), offsetState.value.y.roundToInt()) }
        .pointerInput(Unit) {
            detectDragGestures(
                onDragEnd = { scope.launch { offsetState.animateTo(Offset.Zero, SpringTokens.offset) } },
                onDragCancel = { scope.launch { offsetState.animateTo(Offset.Zero, SpringTokens.offset) } },
                onDrag = { change, dragAmount ->
                    change.consume()
                    val next = offsetState.value + dragAmount * 0.5f
                    val clamped = Offset(
                        next.x.coerceIn(-maxPx, maxPx),
                        next.y.coerceIn(-maxPx, maxPx)
                    )
                    scope.launch { offsetState.snapTo(clamped) }
                }
            )
        }
}

/**
 * Frosted glass card for artwork themes. No border.
 * Press scale (0.985) applies ONLY when [onClick] is non-null.
 * Display-only cards do not scale when touched.
 */
@Composable
fun SpecialCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = activeSpecialPalette()
    val shape = RoundedCornerShape(24.dp)
    val glow = palette?.glow ?: Color.Transparent
    val fill = if (palette != null) {
        specialBarBrush(palette)
    } else {
        Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
    }
    val interactiveModifier = if (onClick != null) {
        Modifier
            .springPress(pressedScale = 0.985f)
            .clickable(onClick = onClick)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .shadow(elevation = 10.dp, shape = shape, ambientColor = glow, spotColor = glow)
            .clip(shape)
            .background(fill)
            .then(interactiveModifier),
        content = content
    )
}

/** Full-size texture. Use it as the first child of a Box. */
@Composable
fun BoxScope.SpecialTextureLayer(palette: SpecialPalette, alpha: Float = 0.22f) {
    Image(
        painter = painterResource(id = palette.textureRes),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize().alpha(alpha)
    )
}

/** Spider drawing for Ichiro. Draws nothing for other themes. */
@Composable
fun BoxScope.SpecialSpiderSticker(palette: SpecialPalette, modifier: Modifier = Modifier) {
    val spider = palette.spiderRes ?: return
    Image(
        painter = painterResource(id = spider),
        contentDescription = null,
        modifier = modifier.alpha(0.88f)
    )
}

/** Circular face with a soft glow. No border. */
@Composable
fun SpecialFaceBadge(palette: SpecialPalette, diameterDp: Int = 40, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(id = palette.faceRes),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(diameterDp.dp)
            .shadow(elevation = 6.dp, shape = CircleShape, ambientColor = palette.glow, spotColor = palette.glow)
            .clip(CircleShape)
    )
}
