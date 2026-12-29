package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.ui.theme.themeContrastRatio

/** One selectable accent option for Premium profiles (Section 7). */
data class ProfileAccentOption(
    val id: String,
    val label: String,
    val color: Color
)

/**
 * Curated set of 8 theme-safe accent colors checked for >= 4.5:1 contrast
 * against dark surfaces (Black default and all five live smoke themes).
 */
object ProfileAccentPalette {
    const val MIN_CONTRAST_RATIO = 4.5f

    val options: List<ProfileAccentOption> = listOf(
        ProfileAccentOption("sky", "Sky", Color(0xFF7DD3FC)),
        ProfileAccentOption("mint", "Mint", Color(0xFF6EE7B7)),
        ProfileAccentOption("amber", "Amber", Color(0xFFFCD34D)),
        ProfileAccentOption("coral", "Coral", Color(0xFFFDA4AF)),
        ProfileAccentOption("lavender", "Lavender", Color(0xFFC4B5FD)),
        ProfileAccentOption("lime", "Lime", Color(0xFFBEF264)),
        ProfileAccentOption("aqua", "Aqua", Color(0xFF5EEAD4)),
        ProfileAccentOption("silver", "Silver", Color(0xFFE5E7EB))
    )

    fun resolveOrDefault(accentId: String?, fallback: Color): Color =
        options.firstOrNull { it.id == accentId }?.color ?: fallback

    /** Returns true when foreground accent maintains WCAG AA >= 4.5:1 on background. */
    fun meetsAccentContrast(accent: Color, background: Color): Boolean =
        themeContrastRatio(accent, background) >= MIN_CONTRAST_RATIO
}

/** Pure gate logic for Premium profile accent selection. */
object ProfileAccentGate {
    fun canApplyAccent(isPremium: Boolean): Boolean = isPremium

    fun effectiveAccent(
        isPremium: Boolean,
        selectedAccentId: String?,
        themePrimary: Color
    ): Color {
        if (!isPremium) return themePrimary
        return ProfileAccentPalette.resolveOrDefault(selectedAccentId, themePrimary)
    }
}

/**
 * Profile accent picker (Section 7).
 * - Premium accounts select any of the 8 accents immediately.
 * - Non-Premium accounts see a calm "Premium" label and "See Premium" button
 *   with zero countdowns or pressure language.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileAccentPicker(
    isPremium: Boolean,
    selectedAccentId: String?,
    onSelectAccent: (String) -> Unit,
    onSeePremium: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("profile_accent_picker")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Profile accent",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!isPremium) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("profile_accent_premium_label")
                    ) {
                        Text(
                            text = "Premium",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProfileAccentPalette.options.forEach { option ->
                    val selected = isPremium && selectedAccentId == option.id
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(option.color.copy(alpha = if (isPremium) 1f else 0.55f))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                },
                                shape = CircleShape
                            )
                            .semantics { contentDescription = option.label }
                            .clickable(
                                role = Role.Button,
                                enabled = isPremium,
                                onClick = { onSelectAccent(option.id) }
                            )
                            .testTag("profile_accent_swatch_${option.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (!isPremium) {
                OutlinedButton(
                    onClick = onSeePremium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_accent_see_premium_btn")
                ) {
                    Text("See Premium")
                }
            }
        }
    }
}
