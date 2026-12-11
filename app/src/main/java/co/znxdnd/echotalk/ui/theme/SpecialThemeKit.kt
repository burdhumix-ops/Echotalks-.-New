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
    val isDark: Boolean
)

/** Palette for a theme, or null for every normal theme. Pure function, so unit tests can call it. */
fun specialPaletteFor(theme: AppTheme): SpecialPalette? = when (theme) {
    AppTheme.SPECIAL_AIKO -> SpecialPalette(
        theme = theme,
        accent = Color(0xFFE0687F),
        accentEnd = Color(0xFFF6B8C8),
        onAccent = Color(0xFF2B0F1A),
        card = Color(0xB8FFF4F7),
        glassTop = Color(0xD6FFF6F9),
        glassBottom = Color(0xA8FFF0F5),
        glow = Color(0x59E0687F),
        faceRes = R.drawable.special_aiko_face,
        textureRes = R.drawable.special_aiko_paper,
        spiderRes = null,
        isDark = false
    )
    AppTheme.SPECIAL_WEB -> SpecialPalette(
        theme = theme,
        accent = Color(0xFFC9A7EB),
        accentEnd = Color(0xFFE88AC0),
        onAccent = Color(0xFF1A0F26),
        card = Color(0xB81A1024),
        glassTop = Color(0xD6261836),
        glassBottom = Color(0xA8140B20),
        glow = Color(0x66C9A7EB),
        faceRes = R.drawable.special_ichiro_face,
        textureRes = R.drawable.special_ichiro_web,
        spiderRes = R.drawable.special_ichiro_spider,
        isDark = true
    )
    else -> null
}

/** Palette of the theme active right now. Null for normal themes. */
@Composable
fun activeSpecialPalette(): SpecialPalette? = specialPaletteFor(ThemeManager.colors.theme)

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
fun Modifier.springPress(pressedScale: Float = 0.97f): Modifier = composed {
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

/** Lets a decorative element move a little under a drag, then spring back. Do NOT use it on lists or scrollable content. */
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

/** Frosted glass card for artwork themes. No border. Use it for any new card. */
@Composable
fun SpecialCard(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val palette = activeSpecialPalette()
    val shape = RoundedCornerShape(24.dp)
    val glow = palette?.glow ?: Color.Transparent
    val fill = if (palette != null) specialBarBrush(palette) else Brush.verticalGradient(listOf(Color.White, Color.White))
    Box(
        modifier = modifier
            .shadow(elevation = 12.dp, shape = shape, ambientColor = glow, spotColor = glow)
            .clip(shape)
            .background(fill)
            .springPress(),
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
