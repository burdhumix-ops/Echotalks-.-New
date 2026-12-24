package co.znxdnd.echotalk.ui.components.part2

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.design.Radius
import co.znxdnd.echotalk.ui.design.Spacing
import kotlin.math.max
import kotlin.math.min

data class ThemePreview(
    val id: String,
    val name: String,
    val background: Color,
    val accent: Color,
    val text: Color
)

@Composable
fun ThemeGallery(
    themes: List<ThemePreview>,
    selectedId: String,
    onSelect: (String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.m)
    ) {
        items(items = themes, key = { it.id }, contentType = { "theme" }) { theme ->
            Surface(
                shape = RoundedCornerShape(Radius.xl),
                color = theme.background,
                border = if (theme.id == selectedId) BorderStroke(2.dp, theme.accent) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.7f)
                    .clickable { onSelect(theme.id) }
                    .semantics { contentDescription = "${theme.name} theme" }
            ) {
                Column(Modifier.padding(Spacing.m)) {
                    Box(
                        Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(theme.accent)
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = theme.name,
                        color = theme.text,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}

data class CustomThemeSpec(
    val name: String,
    val background: Long,
    val card: Long,
    val accent: Long,
    val text: Long
)

fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    val hi = max(la, lb)
    val lo = min(la, lb)
    return (hi + 0.05f) / (lo + 0.05f)
}

// Returns the colour that fails, or null when the theme is readable.
fun unreadableColour(spec: CustomThemeSpec): String? {
    val text = Color(spec.text)
    return when {
        contrastRatio(text, Color(spec.background)) < 4.5f -> "background"
        contrastRatio(text, Color(spec.card)) < 4.5f -> "card"
        else -> null
    }
}
