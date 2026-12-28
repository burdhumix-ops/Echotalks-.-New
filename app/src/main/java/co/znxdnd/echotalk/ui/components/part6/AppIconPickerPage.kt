package co.znxdnd.echotalk.ui.components.part6

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.premium.AppIconChoice
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.PremiumFeature
import co.znxdnd.echotalk.premium.applyAppIcon
import co.znxdnd.echotalk.premium.unlocks
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsRowDivider
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionCaption
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionTitle
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.utils.EchoHapticManager

private const val PREFS_APP_ICON = "echotalk_app_icon_prefs"
private const val KEY_SELECTED_ICON = "selected_icon_alias"

private fun loadSelectedIcon(context: Context): AppIconChoice {
    val alias = context.getSharedPreferences(PREFS_APP_ICON, Context.MODE_PRIVATE)
        .getString(KEY_SELECTED_ICON, AppIconChoice.DEFAULT.alias)
    return AppIconChoice.entries.firstOrNull { it.alias == alias } ?: AppIconChoice.DEFAULT
}

private fun saveSelectedIcon(context: Context, choice: AppIconChoice) {
    context.getSharedPreferences(PREFS_APP_ICON, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_SELECTED_ICON, choice.alias)
        .apply()
}

private fun iconDrawableRes(choice: AppIconChoice): Int = when (choice) {
    AppIconChoice.DEFAULT -> R.drawable.ic_app_icon_default
    AppIconChoice.GOLD -> R.drawable.ic_app_icon_gold
    AppIconChoice.NIGHT -> R.drawable.ic_app_icon_night
    AppIconChoice.ROSE -> R.drawable.ic_app_icon_rose
    AppIconChoice.AURORA -> R.drawable.ic_app_icon_aurora
    AppIconChoice.OBSIDIAN -> R.drawable.ic_app_icon_obsidian
}

private fun iconSubtitle(choice: AppIconChoice): String = when (choice) {
    AppIconChoice.DEFAULT -> "Classic EchoTalk launcher look"
    AppIconChoice.GOLD -> "Warm gold crest for Premium members"
    AppIconChoice.NIGHT -> "Deep twilight icon for dark setups"
    AppIconChoice.ROSE -> "Velvet rose finish with blush accents"
    AppIconChoice.AURORA -> "Cyan-to-indigo aurora glow gradient"
    AppIconChoice.OBSIDIAN -> "Matte charcoal emblem with silver bubble"
}

@Composable
fun AppIconPickerPage(
    entitlements: Entitlements,
    onOpenPremium: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    val canUsePremiumIcons = entitlements.unlocks(PremiumFeature.PREMIUM_ICONS)
    var selectedIcon by remember(context) { mutableStateOf(loadSelectedIcon(context)) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("app_icon_picker_page"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "app_icon_group") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsSectionTitle(title = "Launcher icon")
                SettingsGroupCard(tint = AuroraGlassTint.VIOLET) {
                    AppIconChoice.entries.forEachIndexed { idx, choice ->
                        if (idx > 0) SettingsRowDivider(hasLeadingIcon = true)
                        val isSelected = selectedIcon == choice
                        val isLocked = choice.requiresPremium && !canUsePremiumIcons
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val scale by animateFloatAsState(
                            targetValue = if (isPressed) 0.985f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "appIconPress_${choice.alias}"
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .then(
                                    if (isSelected) {
                                        Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(interactionSource = interactionSource, indication = null) {
                                    EchoHapticManager.getInstance(context).performPixelClick(view)
                                    if (isLocked) {
                                        statusBanner = "${choice.label} icon is included with Premium."
                                    } else {
                                        applyAppIcon(context, choice)
                                        saveSelectedIcon(context, choice)
                                        selectedIcon = choice
                                        statusBanner = "App icon updated to ${choice.label}."
                                    }
                                }
                                .heightIn(min = 68.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("app_icon_option_${choice.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(iconDrawableRes(choice)),
                                    contentDescription = "${choice.label} app icon preview",
                                    modifier = Modifier.size(42.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = choice.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryInk
                                    )
                                    if (choice.requiresPremium) {
                                        Surface(
                                            shape = EchoRadius.chipShape,
                                            color = if (canUsePremiumIcons) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        ) {
                                            Text(
                                                text = "Premium",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (canUsePremiumIcons) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    secondaryInk
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = iconSubtitle(choice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryInk
                                )
                            }
                            when {
                                isSelected -> Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected icon",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                isLocked -> Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Premium icon locked",
                                    tint = secondaryInk
                                )
                            }
                        }
                    }
                }
                SettingsSectionCaption(
                    text = "Pick how EchoTalk appears on your home screen. Some launchers briefly refresh when switching icons."
                )
            }
        }

        item(key = "app_icon_status") {
            AnimatedVisibility(visible = !statusBanner.isNullOrBlank()) {
                SettingsGroupCard(
                    modifier = Modifier.testTag("app_icon_status_banner"),
                    tint = AuroraGlassTint.CYAN
                ) {
                    Text(
                        text = statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = primaryInk,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        if (!canUsePremiumIcons) {
            item(key = "app_icon_upgrade_cta") {
                EPrimaryButton(
                    text = "See Premium",
                    onClick = onOpenPremium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_icon_see_premium_button")
                )
            }
        }
    }
}
