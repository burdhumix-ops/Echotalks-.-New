package co.znxdnd.echotalk.premium

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.components.design.ESecondaryButton
import co.znxdnd.echotalk.ui.motion.EchoMotion
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion
import co.znxdnd.echotalk.ui.screens.settings.SettingsCardShape
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionTitle
import co.znxdnd.echotalk.ui.screens.settings.settingsGroupBorder
import co.znxdnd.echotalk.ui.screens.settings.settingsGroupSurfaceColor
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.EchoSpacing
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor

data class PlanUiModel(
    val id: String,
    val title: String,
    val price: String,
    val period: String,
    val savingsLabel: String? = null,
    val isRecommended: Boolean = false,
    val isPriceLoaded: Boolean = true
)

data class PremiumFeatureComparison(
    val icon: ImageVector,
    val title: String,
    val description: String,
    val freeText: String,
    val premiumText: String
)

fun defaultPremiumComparisons(): List<PremiumFeatureComparison> = listOf(
    PremiumFeatureComparison(
        icon = Icons.Default.Translate,
        title = "Live translation",
        description = "Auto-translate incoming chat messages and preview what you type",
        freeText = "5 AI / day + tap",
        premiumText = "100 AI / day + live"
    ),
    PremiumFeatureComparison(
        icon = Icons.Default.PushPin,
        title = "Pinned chats",
        description = "Keep important conversations at the top of your inbox",
        freeText = "5",
        premiumText = "10"
    ),
    PremiumFeatureComparison(
        icon = Icons.Default.Folder,
        title = "Chat folders",
        description = "Organize conversations into focused lists",
        freeText = "5",
        premiumText = "10"
    ),
    PremiumFeatureComparison(
        icon = Icons.Default.Palette,
        title = "Custom themes",
        description = "Save more bundled themes and wallpaper combinations",
        freeText = "3",
        premiumText = "10"
    ),
    PremiumFeatureComparison(
        icon = Icons.Default.EmojiEmotions,
        title = "Reactions & packs",
        description = "More emoji reactions and bundled sticker sets",
        freeText = "6 / 10 packs",
        premiumText = "20 / 30 packs"
    ),
    PremiumFeatureComparison(
        icon = Icons.Default.Apps,
        title = "Custom app icons",
        description = "Switch between Default, Gold, Night, Rose, Aurora and Obsidian launcher icons",
        freeText = "Default",
        premiumText = "All ${AppIconChoice.entries.size} icons"
    )
)

@Composable
fun PremiumHero(modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val turn = remember { Animatable(0f) }
    val primaryColor = MaterialTheme.colorScheme.primary
    LaunchedEffect(Unit) {
        if (reduce) turn.snapTo(360f)
        else turn.animateTo(360f, tween(1_200, easing = EchoMotion.Decelerate))
    }
    Box(
        modifier = modifier
            .size(120.dp)
            .graphicsLayer { rotationZ = turn.value }
            .drawBehind {
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(primaryColor, Color.Transparent, primaryColor)
                    ),
                    style = Stroke(width = 8.dp.toPx())
                )
            }
            .testTag("premium_hero_ring"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(40.dp)
        )
    }
}

@Composable
fun PlanCard(
    plan: PlanUiModel,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    val defaultBorder = settingsGroupBorder(AuroraGlassTint.VIOLET)
    Surface(
        onClick = onSelect,
        shape = SettingsCardShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
        else settingsGroupSurfaceColor(AuroraGlassTint.VIOLET),
        border = if (selected) BorderStroke(1.75.dp, MaterialTheme.colorScheme.primary) else defaultBorder,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .testTag("plan_card_${plan.id}")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plan.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryInk
                )
                Text(
                    text = plan.period,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryInk
                )
                plan.savingsLabel?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                text = plan.price,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = primaryInk
            )
        }
    }
}

@Composable
fun PremiumFeatureRow(
    feature: PremiumFeatureComparison,
    hasPremium: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()
    val reduce = rememberReduceMotion()
    val checkScale = remember(hasPremium) { Animatable(if (hasPremium && !reduce) 0.7f else 1f) }
    LaunchedEffect(hasPremium) {
        if (hasPremium && !reduce) checkScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 450f))
    }
    SettingsGroupCard(
        modifier = modifier,
        tint = AuroraGlassTint.CYAN
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(feature.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = feature.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryInk
                )
                Text(
                    text = feature.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryInk
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Free: ${feature.freeText}  •  Premium: ${feature.premiumText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryInk
                )
            }
            if (hasPremium) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Included in your plan",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { scaleX = checkScale.value; scaleY = checkScale.value }
                )
            }
        }
    }
}

@Composable
fun PremiumPage(
    entitlements: Entitlements,
    plans: List<PlanUiModel>,
    selectedPlanId: String?,
    statusMessage: String?,
    isBusy: Boolean,
    onSelectPlan: (String) -> Unit,
    onSubscribe: () -> Unit,
    onRestore: () -> Unit,
    onManageSubscription: () -> Unit,
    onClose: () -> Unit
) {
    val features = remember { defaultPremiumComparisons() }
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    Scaffold(
        containerColor = echoScaffoldContainerColor(),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EchoTalk Premium",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = primaryInk,
                    modifier = Modifier.padding(start = 8.dp)
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(EchoSpacing.minTouchTarget)
                        .testTag("premium_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Premium", tint = primaryInk)
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SettingsGroupCard(tint = AuroraGlassTint.VIOLET) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PremiumHero()
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = if (entitlements.isPremium) "Premium is active" else "More room, same free core",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = primaryInk
                            )
                            Text(
                                text = "Every free feature, safety tool, and privacy option stays free.",
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryInk
                            )
                        }
                    }
                }
                if (!statusMessage.isNullOrBlank()) {
                    item {
                        SettingsGroupCard(
                            modifier = Modifier.testTag("premium_status_message"),
                            tint = AuroraGlassTint.CYAN
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = primaryInk,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                item { SettingsSectionTitle(title = "Plans") }
                items(plans, key = { it.id }) { plan ->
                    PlanCard(plan = plan, selected = plan.id == selectedPlanId, onSelect = { onSelectPlan(plan.id) })
                }
                item {
                    val selectedPlan = plans.firstOrNull { it.id == selectedPlanId }
                    EPrimaryButton(
                        text = if (entitlements.isPremium) "Current plan active" else "Continue with selected plan",
                        onClick = onSubscribe,
                        enabled = !isBusy && selectedPlan != null && selectedPlan.isPriceLoaded && !entitlements.isPremium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("premium_subscribe_button")
                    )
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ESecondaryButton(
                            text = "Restore purchases",
                            onClick = onRestore,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("premium_restore_button")
                        )
                        TextButton(
                            onClick = onManageSubscription,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = EchoSpacing.minTouchTarget)
                                .testTag("premium_manage_button")
                        ) {
                            Text("Manage subscription")
                        }
                    }
                }
                item { SettingsSectionTitle(title = "Free vs Premium") }
                items(features, key = { it.title }) { feature ->
                    PremiumFeatureRow(feature = feature, hasPremium = entitlements.isPremium)
                }
            }
        }
    }
}
