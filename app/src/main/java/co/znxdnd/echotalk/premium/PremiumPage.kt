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
import co.znxdnd.echotalk.ui.components.design.ECardSurface
import co.znxdnd.echotalk.ui.components.design.EPrimaryButton
import co.znxdnd.echotalk.ui.components.design.ESecondaryButton
import co.znxdnd.echotalk.ui.components.design.ESectionHeader
import co.znxdnd.echotalk.ui.motion.EchoMotion
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion
import co.znxdnd.echotalk.ui.theme.EchoRadius
import co.znxdnd.echotalk.ui.theme.EchoSpacing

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
        description = "Switch between Default, Gold and Night launcher icons",
        freeText = "Default",
        premiumText = "All 3 icons"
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
    val borderColor = if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.outlineVariant
    Surface(
        onClick = onSelect,
        shape = EchoRadius.cardShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .testTag("plan_card_${plan.id}")
    ) {
        Row(
            modifier = Modifier.padding(EchoSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(plan.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(plan.period, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                plan.savingsLabel?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(plan.price, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun PremiumFeatureRow(
    feature: PremiumFeatureComparison,
    hasPremium: Boolean,
    modifier: Modifier = Modifier
) {
    val reduce = rememberReduceMotion()
    val checkScale = remember(hasPremium) { Animatable(if (hasPremium && !reduce) 0.7f else 1f) }
    LaunchedEffect(hasPremium) {
        if (hasPremium && !reduce) checkScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 450f))
    }
    ECardSurface(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(EchoSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EchoSpacing.md)
        ) {
            Icon(feature.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(feature.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(feature.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text("Free: ${feature.freeText}  •  Premium: ${feature.premiumText}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (hasPremium) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Included in your plan",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp).graphicsLayer { scaleX = checkScale.value; scaleY = checkScale.value }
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
    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = EchoSpacing.sm, vertical = EchoSpacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("EchoTalk Premium", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = EchoSpacing.sm))
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(EchoSpacing.minTouchTarget).testTag("premium_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Premium")
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                contentPadding = PaddingValues(EchoSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(EchoSpacing.md)
            ) {
                item {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        PremiumHero()
                        Spacer(Modifier.height(EchoSpacing.md))
                        Text(
                            text = if (entitlements.isPremium) "Premium is active" else "More room, same free core",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Every free feature, safety tool, and privacy option stays free.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!statusMessage.isNullOrBlank()) {
                    item {
                        ECardSurface(modifier = Modifier.fillMaxWidth().testTag("premium_status_message")) {
                            Text(statusMessage, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(EchoSpacing.md))
                        }
                    }
                }
                item { ESectionHeader(title = "Plans") }
                items(plans, key = { it.id }) { plan ->
                    PlanCard(plan = plan, selected = plan.id == selectedPlanId, onSelect = { onSelectPlan(plan.id) })
                }
                item {
                    val selectedPlan = plans.firstOrNull { it.id == selectedPlanId }
                    EPrimaryButton(
                        text = if (entitlements.isPremium) "Current plan active" else "Continue with selected plan",
                        onClick = onSubscribe,
                        enabled = !isBusy && selectedPlan != null && selectedPlan.isPriceLoaded && !entitlements.isPremium,
                        modifier = Modifier.fillMaxWidth().testTag("premium_subscribe_button")
                    )
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(EchoSpacing.sm)) {
                        ESecondaryButton(
                            text = "Restore purchases",
                            onClick = onRestore,
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).testTag("premium_restore_button")
                        )
                        TextButton(
                            onClick = onManageSubscription,
                            modifier = Modifier.weight(1f).heightIn(min = EchoSpacing.minTouchTarget).testTag("premium_manage_button")
                        ) {
                            Text("Manage subscription")
                        }
                    }
                }
                item { ESectionHeader(title = "Free vs Premium") }
                items(features, key = { it.title }) { feature ->
                    PremiumFeatureRow(feature = feature, hasPremium = entitlements.isPremium)
                }
            }
        }
    }
}
