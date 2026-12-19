package co.znxdnd.echotalk.ui.components.experience

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.experience.ExperienceFeatureRules
import co.znxdnd.echotalk.data.experience.ExperienceFeaturesRepository
import co.znxdnd.echotalk.data.experience.ExperienceSettingsRepository
import co.znxdnd.echotalk.data.experience.ExperienceToggleKeys
import co.znxdnd.echotalk.data.experience.FriendshipWeatherInfo
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.specialCardTint

/**
 * Calm, number-free Friendship Weather card shown on a friend's profile.
 * Hidden whenever the viewer's friendship_weather switch is off or server returns enabled = false.
 */
@Composable
fun FriendshipWeatherCard(
    friendId: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settingsRepo = remember(context) { ExperienceSettingsRepository.getInstance(context) }
    val toggles by settingsRepo.toggles.collectAsState()
    val switchOn = ExperienceFeatureRules.isEnabled(toggles, ExperienceToggleKeys.FRIENDSHIP_WEATHER)

    val featuresRepo = remember { ExperienceFeaturesRepository.getInstance() }
    var info by remember(friendId) { mutableStateOf<FriendshipWeatherInfo?>(null) }

    LaunchedEffect(friendId, switchOn) {
        if (!switchOn || friendId.isBlank()) {
            info = null
            return@LaunchedEffect
        }
        info = featuresRepo.getFriendshipWeather(friendId).getOrNull()
    }

    val weatherInfo = info
    val stateLabel = ExperienceFeatureRules.friendshipWeatherLabel(weatherInfo?.state)
    val shouldShow = switchOn && weatherInfo != null && weatherInfo.enabled && stateLabel != null

    AnimatedVisibility(
        visible = shouldShow,
        enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 6 }
    ) {
        if (weatherInfo != null && stateLabel != null) {
            val lastTalked = ExperienceFeatureRules.friendshipLastTalkedLabel(weatherInfo.daysSinceContact)
            val isSpecial = activeSpecialPalette() != null
            val surfaceColor = if (isSpecial) specialCardTint() else MaterialTheme.colorScheme.surfaceVariant
            val primaryText = activeSpecialTextPrimary()
            val secondaryText = activeSpecialTextSecondary()

            val icon = when (weatherInfo.state?.trim()?.lowercase()) {
                "warm" -> Icons.Default.WbSunny
                "steady" -> Icons.Default.WbCloudy
                else -> Icons.Default.Cloud
            }

            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("friendship_weather_section"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = surfaceColor,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("friendship_weather_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = stateLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stateLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryText,
                                modifier = Modifier.testTag("friendship_weather_label")
                            )
                            if (lastTalked != null) {
                                Text(
                                    text = lastTalked,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = secondaryText,
                                    modifier = Modifier.testTag("friendship_weather_last_talked")
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Only you can see this.",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryText,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .testTag("friendship_weather_privacy_note")
                )
            }
        }
    }
}
