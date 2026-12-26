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
import co.znxdnd.echotalk.ui.components.design.ECardSurface
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.components.design.ESectionHeader
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoSpacing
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
    val canUsePremiumIcons = entitlements.unlocks(PremiumFeature.PREMIUM_ICONS)
    var selectedIcon by remember(context) { mutableStateOf(loadSelectedIcon(context)) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("app_icon_picker_page"),
        contentPadding = PaddingValues(EchoSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(EchoSpacing.md)
    ) {
        item(key = "app_icon_header") {
            Column(verticalArrangement = Arrangement.spacedBy(EchoSpacing.xs)) {
                ESectionHeader(title = "Launcher icon")
                Text(
                    text = "Pick how EchoTalk appears on your home screen. Some launchers briefly refresh when switching icons.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(AppIconChoice.entries, key = { it.alias }) { choice ->
            val isSelected = selectedIcon == choice
            val isLocked = choice.requiresPremium && !canUsePremiumIcons
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (isPressed) 0.97f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "appIconPress_${choice.alias}"
            )

            Surface(
                shape = EchoRadius.cardShape,
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(EchoRadius.cardShape)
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
                    .testTag("app_icon_option_${choice.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .padding(horizontal = EchoSpacing.lg, vertical = EchoSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(iconDrawableRes(choice)),
                            contentDescription = "${choice.label} app icon preview",
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    Spacer(Modifier.width(EchoSpacing.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(EchoSpacing.xs)
                        ) {
                            Text(
                                text = choice.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (choice.requiresPremium) {
                                Surface(
                                    shape = EchoRadius.chipShape,
                                    color = if (canUsePremiumIcons) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "Premium",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (canUsePremiumIcons) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = iconSubtitle(choice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "app_icon_status") {
            AnimatedVisibility(visible = !statusBanner.isNullOrBlank()) {
                ECardSurface(modifier = Modifier.fillMaxWidth().testTag("app_icon_status_banner")) {
                    Text(
                        text = statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(EchoSpacing.md)
                    )
                }
            }
        }

        if (!canUsePremiumIcons) {
            item(key = "app_icon_upgrade_cta") {
                EPrimaryButton(
                    text = "See Premium",
                    onClick = onOpenPremium,
                    modifier = Modifier.fillMaxWidth().testTag("app_icon_see_premium_button")
                )
            }
        }
    }
}
