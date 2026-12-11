package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.data.personalization.AnimationLevel
import co.znxdnd.echotalk.data.personalization.PerformanceMode
import co.znxdnd.echotalk.data.personalization.PersonalizationManager
import co.znxdnd.echotalk.data.repository.AppTheme
import co.znxdnd.echotalk.data.repository.SPECIAL_ARTWORK_CREDIT
import co.znxdnd.echotalk.data.repository.ThemeGroup
import co.znxdnd.echotalk.ui.theme.SpecialThemeMotion
import co.znxdnd.echotalk.ui.theme.rememberTiltOffset

/** One heading of the theme picker: title, subtitle, count, and for Special Themes the artwork tiles. */
@Composable
fun ThemeGroupHeader(
    group: ThemeGroup,
    count: Int,
    showTiltToggle: Boolean,
    activeTheme: AppTheme,
    onPickSpecial: (AppTheme) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = group.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = group.subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(percent = 50),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = if (count == 1) "1 theme" else "$count themes",
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (group == ThemeGroup.SPECIAL) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SpecialArtworkTile(
                        theme = AppTheme.SPECIAL_AIKO,
                        selected = activeTheme == AppTheme.SPECIAL_AIKO,
                        onClick = { onPickSpecial(AppTheme.SPECIAL_AIKO) }
                    )
                    SpecialArtworkTile(
                        theme = AppTheme.SPECIAL_WEB,
                        selected = activeTheme == AppTheme.SPECIAL_WEB,
                        onClick = { onPickSpecial(AppTheme.SPECIAL_WEB) }
                    )
                }
                if (showTiltToggle) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Tilt motion",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Switch(
                            checked = SpecialThemeMotion.tiltEnabled.value,
                            onCheckedChange = { SpecialThemeMotion.setTilt(context, it) }
                        )
                    }
                }
            }
        }
    }
}

/** A tappable artwork tile with the theme name under it. The selected tile has a thicker primary border. */
@Composable
private fun SpecialArtworkTile(
    theme: AppTheme,
    selected: Boolean,
    onClick: () -> Unit
) {
    val useAikoTiltCover = theme == AppTheme.SPECIAL_AIKO && selected
    val artwork = when {
        useAikoTiltCover -> R.drawable.special_aiko_cover
        theme == AppTheme.SPECIAL_AIKO -> R.drawable.theme_special_aiko
        else -> R.drawable.theme_special_web
    }
    val context = LocalContext.current
    val personalization = remember(context) { PersonalizationManager.getInstance(context) }
    val config by personalization.config.collectAsState()
    val tiltAllowed = useAikoTiltCover &&
        SpecialThemeMotion.tiltEnabled.value &&
        !EchoAnimations.isMotionReduced() &&
        config.animationLevel != AnimationLevel.OFF &&
        config.performanceMode != PerformanceMode.BATTERY_SAVER
    val tilt = rememberTiltOffset(enabled = tiltAllowed)
    val density = LocalDensity.current
    val maxShiftX = with(density) { 8.dp.toPx() }
    val maxShiftY = with(density) { 6.dp.toPx() }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier.width(96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(width = 96.dp, height = 72.dp)
                .clip(shape)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = shape
                )
                .clickable(onClick = onClick)
        ) {
            Image(
                painter = painterResource(id = artwork),
                contentDescription = "${theme.displayName} theme. $SPECIAL_ARTWORK_CREDIT",
                contentScale = ContentScale.Crop,
                modifier = if (useAikoTiltCover) {
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.14f
                            scaleY = 1.14f
                            translationX = -tilt.value.x * maxShiftX
                            translationY = -tilt.value.y * maxShiftY
                        }
                } else {
                    Modifier.fillMaxSize()
                }
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = theme.displayName,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
