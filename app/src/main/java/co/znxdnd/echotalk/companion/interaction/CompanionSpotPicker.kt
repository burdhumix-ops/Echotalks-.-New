package co.znxdnd.echotalk.companion.interaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.companion.physics.SurfaceRegistry
import kotlin.math.hypot

/**
 * Named destination spot a companion can walk to when autonomous or user-commanded.
 */
data class CompanionSpotTarget(
    val id: String,
    val label: String,
    val positionPx: Offset
)

/**
 * Builds at least 8 distinct interactive spots for each main screen from live layout surfaces
 * plus screen-relative anchors (card corners, avatar, search field, filter chip, left/right edges
 * at 18% and 82% width, and the bottom bar open chevron).
 */
object ScreenSpotRegistry {
    const val MIN_SPOTS_PER_SCREEN = 8

    fun spotsForScreen(
        screenId: String,
        viewportW: Float,
        viewportH: Float,
        surfaceRegistry: SurfaceRegistry = SurfaceRegistry.instance
    ): List<CompanionSpotTarget> {
        val w = viewportW.coerceAtLeast(320f)
        val h = viewportH.coerceAtLeast(560f)
        val spots = linkedMapOf<String, CompanionSpotTarget>()

        // Harvest registered live card / surface top-left & top-right corners first.
        surfaceRegistry.getAllSurfaces().forEachIndexed { idx, surface ->
            if (idx < 3 && surface.bounds.width > 40f) {
                spots.putIfAbsent(
                    "${surface.surfaceId}_tl",
                    CompanionSpotTarget(
                        id = "${surface.surfaceId}_tl",
                        label = "Card left",
                        positionPx = Offset(surface.bounds.left + 12f, surface.bounds.top)
                    )
                )
                spots.putIfAbsent(
                    "${surface.surfaceId}_tr",
                    CompanionSpotTarget(
                        id = "${surface.surfaceId}_tr",
                        label = "Card right",
                        positionPx = Offset((surface.bounds.right - 12f).coerceAtLeast(surface.bounds.left), surface.bounds.top)
                    )
                )
            }
        }

        // Guarantee every main screen exposes at least 8 distinct named spots.
        val canonicalSpots = listOf(
            CompanionSpotTarget("${screenId}_card_tl", "Top-left card", Offset(w * 0.14f, h * 0.34f)),
            CompanionSpotTarget("${screenId}_card_tr", "Top-right card", Offset(w * 0.86f, h * 0.34f)),
            CompanionSpotTarget("${screenId}_avatar", "Avatar", Offset(w * 0.18f, h * 0.16f)),
            CompanionSpotTarget("${screenId}_search", "Search", Offset(w * 0.50f, h * 0.14f)),
            CompanionSpotTarget("${screenId}_filter", "Filter chip", Offset(w * 0.32f, h * 0.22f)),
            CompanionSpotTarget("${screenId}_edge_left", "Left edge", Offset(w * 0.18f, h * 0.56f)),
            CompanionSpotTarget("${screenId}_edge_right", "Right edge", Offset(w * 0.82f, h * 0.56f)),
            CompanionSpotTarget("${screenId}_bar_chevron", "Bar chevron", Offset(w * 0.78f, h * 0.90f))
        )
        canonicalSpots.forEach { spots.putIfAbsent(it.id, it) }

        return spots.values.toList()
    }

    /** Returns up to [limit] spots nearest to [fromPosition], ordered closest first. */
    fun nearestSpots(
        fromPosition: Offset,
        spots: List<CompanionSpotTarget>,
        limit: Int = 3
    ): List<CompanionSpotTarget> {
        if (spots.isEmpty() || limit <= 0) return emptyList()
        return spots
            .sortedBy { hypot(it.positionPx.x - fromPosition.x, it.positionPx.y - fromPosition.y) }
            .take(limit)
    }
}

/**
 * Compact picker row shown on long-press of Aiden with the 3 nearest destinations.
 * Each option enforces a minimum 48 dp touch target and single-line non-wrapping text.
 */
@Composable
fun CompanionSpotPickerRow(
    spots: List<CompanionSpotTarget>,
    onPickSpot: (CompanionSpotTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    if (spots.isEmpty()) return
    Row(
        modifier = modifier
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("companion_spot_picker_row"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        spots.take(3).forEachIndexed { idx, spot ->
            Surface(
                onClick = { onPickSpot(spot) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("companion_spot_option_$idx")
            ) {
                Text(
                    text = spot.label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
