package co.znxdnd.echotalk.ui.theme

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared design tokens for type scale, spacing, corner radii, motion, borders, elevation, and targets.
 * Complements MaterialTheme.colorScheme and ThemeManager without altering theme identities.
 */
object EchoTypeScale {
    val display: TextStyle = TextStyle(
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold
    )
    val title: TextStyle = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    )
    val body: TextStyle = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    )
    val label: TextStyle = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )

    val minFontSize: TextUnit = 12.sp
}

object EchoSpacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp

    // Canonical design-system scale (4, 8, 12, 16, 24, 32 dp)
    val space4: Dp = 4.dp
    val space8: Dp = 8.dp
    val space12: Dp = 12.dp
    val space16: Dp = 16.dp
    val space24: Dp = 24.dp
    val space32: Dp = 32.dp

    val screenHorizontal: Dp = 16.dp
    val inboxRowHeight: Dp = 72.dp
    val inboxAvatarSize: Dp = 48.dp
    val chatHeaderAvatarSize: Dp = 38.dp
    val minTouchTarget: Dp = 48.dp
    val bubbleGroupGap: Dp = 2.dp
    val bubbleInterGroupGap: Dp = 10.dp
}

object EchoRadius {
    val xs: Dp = 5.dp
    val sm: Dp = 10.dp
    val md: Dp = 14.dp
    val lg: Dp = 18.dp
    val xl: Dp = 24.dp
    val pill: Dp = 26.dp

    // Canonical design-system radii (8, 12, 16, 20, 28 dp)
    val r8: Dp = 8.dp
    val r12: Dp = 12.dp
    val r16: Dp = 16.dp
    val r20: Dp = 20.dp
    val r28: Dp = 28.dp

    val cardShape = RoundedCornerShape(r20)
    val sheetShape = RoundedCornerShape(topStart = r28, topEnd = r28)
    val dialogShape = RoundedCornerShape(r20)
    val chipShape = RoundedCornerShape(r16)
    val buttonShape = RoundedCornerShape(r12)
    val pillShape = RoundedCornerShape(pill)
}

object EchoMotion {
    const val pressDurationMs: Int = 150
    const val fadeDurationMs: Int = 200
    const val slideDurationMs: Int = 300
    const val pressedCardScale: Float = 0.98f
    val standardEasing: Easing = FastOutSlowInEasing
}

object EchoMetrics {
    val topBarHeight: Dp = 56.dp
    val searchBarHeight: Dp = 48.dp
    val chatAvatarSize: Dp = 48.dp
    val unreadBadgeMinSize: Dp = 20.dp
    val musicArtworkSize: Dp = 64.dp
    val musicSliderThumbSize: Dp = 12.dp
    const val bubbleMaxWidthFraction: Float = 0.75f
    const val discoverCardAspectRatio: Float = 3f / 4f
    const val bodyMinContrast: Float = 4.5f
    const val largeTextMinContrast: Float = 3.0f
}

object EchoElevation {
    val none: Dp = 0.dp
    val subtle: Dp = 1.dp
    val card: Dp = 2.dp
    val floating: Dp = 4.dp
    val modal: Dp = 6.dp
}

object EchoBorder {
    val hairline: Dp = 0.5.dp
    val subtle: Dp = 0.85.dp

    @Composable
    fun subtleStroke(alpha: Float = 0.24f): BorderStroke {
        val color: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha)
        return BorderStroke(hairline, color)
    }

    @Composable
    fun dividerColor(alpha: Float = 0.18f): Color {
        return MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha)
    }
}
