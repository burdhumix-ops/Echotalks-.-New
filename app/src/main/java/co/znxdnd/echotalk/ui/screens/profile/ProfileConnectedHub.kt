package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.echoAdaptiveGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.EchoHaptics

/**
 * Clean 2x2 iOS smoked-glass Bento hub connecting Profile to dedicated sub-pages
 * (Edit Studio, Photos & Grid, Theme Studio, Questions & Prompts) plus compact quick tools.
 */
@Composable
fun ProfileConnectedHubSection(
    activeTheme: AppTheme,
    photoCount: Int,
    trackCount: Int,
    answeredQuestionsCount: Int,
    isVerified: Boolean,
    timeCapsulesEnabled: Boolean,
    onOpenEditStudio: (EditStudioTab) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenCompanionStudio: () -> Unit,
    onOpenVerification: () -> Unit,
    onOpenSetupPreferences: () -> Unit,
    onOpenTimeCapsules: () -> Unit,
    onFindOnEchoTalk: () -> Unit
) {
    val view = LocalView.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_connected_hub"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HubBentoCard(
                title = "Edit Profile",
                subtitle = "Bio, handle & details",
                icon = Icons.Default.Edit,
                tint = AuroraGlassTint.CYAN,
                testTag = "profile_hub_edit_studio",
                onClick = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onOpenEditStudio(EditStudioTab.IDENTITY_BIO)
                },
                modifier = Modifier.weight(1f)
            )
            HubBentoCard(
                title = "Photos & Grid",
                subtitle = "$photoCount/6 grid & banner",
                icon = Icons.Default.PhotoLibrary,
                tint = AuroraGlassTint.BLUE,
                testTag = "profile_hub_photos_grid",
                onClick = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onOpenEditStudio(EditStudioTab.PHOTOS_GRID)
                },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HubBentoCard(
                title = "Theme Studio",
                subtitle = activeTheme.displayName,
                icon = Icons.Default.Palette,
                tint = AuroraGlassTint.VIOLET,
                swatchColors = themeStudioSwatchColors(activeTheme),
                testTag = "profile_hub_theme_studio",
                onClick = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onOpenThemeStudio()
                },
                modifier = Modifier.weight(1f)
            )
            HubBentoCard(
                title = "Questions",
                subtitle = if (answeredQuestionsCount > 0) "$answeredQuestionsCount answered" else "Answer prompts",
                icon = Icons.Default.QuestionAnswer,
                tint = AuroraGlassTint.PINK,
                testTag = "profile_hub_questions",
                onClick = {
                    EchoHaptics.tick(view, EchoHapticManager.getInstance(view.context).isVibrationEnabled)
                    onOpenEditStudio(EditStudioTab.QUESTIONS)
                },
                modifier = Modifier.weight(1f)
            )
        }

        // Compact scrollable utility strip linking secondary profile pages
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "hub_pill_sound") {
                HubQuickPill(
                    label = if (trackCount > 0) "Sound & Accent ($trackCount)" else "Sound & Accent",
                    icon = Icons.Default.GraphicEq,
                    testTag = "profile_hub_sound_accent",
                    onClick = { onOpenEditStudio(EditStudioTab.VIBE_PRIVACY) }
                )
            }
            item(key = "hub_pill_companions") {
                HubQuickPill(
                    label = "Companions",
                    icon = Icons.Default.AutoAwesome,
                    testTag = "profile_hub_companions",
                    onClick = onOpenCompanionStudio
                )
            }
            item(key = "hub_pill_verify") {
                HubQuickPill(
                    label = if (isVerified) "Verified" else "Blue Tick",
                    icon = if (isVerified) Icons.Default.Verified else Icons.Default.Shield,
                    testTag = "profile_get_blue_tick_button",
                    onClick = onOpenVerification
                )
            }
            if (timeCapsulesEnabled) {
                item(key = "hub_pill_capsules") {
                    HubQuickPill(
                        label = "Time Capsules",
                        icon = Icons.Default.HourglassBottom,
                        testTag = "profile_time_capsules_button",
                        onClick = onOpenTimeCapsules
                    )
                }
            }
            item(key = "hub_pill_find") {
                HubQuickPill(
                    label = "Preview Public",
                    icon = Icons.Default.Search,
                    testTag = "profile_hub_find_public",
                    onClick = onFindOnEchoTalk
                )
            }
            item(key = "hub_pill_setup") {
                HubQuickPill(
                    label = "Setup",
                    icon = Icons.Default.Tune,
                    testTag = "profile_setup_preferences_button",
                    onClick = onOpenSetupPreferences
                )
            }
        }
    }
}

@Composable
private fun HubBentoCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: AuroraGlassTint,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    swatchColors: List<Color>? = null
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = echoAdaptiveSurfaceColor(tint, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(tint),
        modifier = modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!swatchColors.isNullOrEmpty()) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(swatchColors))
                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HubQuickPill(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
        border = echoAdaptiveGlassBorder(AuroraGlassTint.CYAN, width = 0.8.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
