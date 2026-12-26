package co.znxdnd.echotalk.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.R
import co.znxdnd.echotalk.companion.interaction.AnchorRole
import co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder
import co.znxdnd.echotalk.navigation.custom.EchoNavBar
import co.znxdnd.echotalk.navigation.custom.NavIconCatalog
import co.znxdnd.echotalk.navigation.custom.NavMoreSheet
import co.znxdnd.echotalk.companion.interaction.ElasticInteractionController
import co.znxdnd.echotalk.companion.interaction.InteractionAnchor
import co.znxdnd.echotalk.companion.interaction.InteractionPhysicsProfile
import co.znxdnd.echotalk.companion.interaction.InteractionPriorityManager
import co.znxdnd.echotalk.companion.interaction.InteractiveResponseType
import co.znxdnd.echotalk.companion.interaction.registerInteractiveElement
import co.znxdnd.echotalk.companion.physics.SurfaceMaterial
import co.znxdnd.echotalk.companion.physics.SurfaceShape
import co.znxdnd.echotalk.companion.physics.registerPhysicsSurface
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.theme.AuroraPulseCyan
import co.znxdnd.echotalk.ui.theme.AuroraPulseElectricBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.AuroraPulseMagenta
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.activeSpecialPalette
import co.znxdnd.echotalk.ui.theme.navBrush
import co.znxdnd.echotalk.ui.theme.borderUnlessArtwork
import co.znxdnd.echotalk.ui.theme.specialBarBorder
import co.znxdnd.echotalk.ui.theme.specialBarBrush
import co.znxdnd.echotalk.ui.theme.EchoMetrics
import co.znxdnd.echotalk.ui.theme.EchoMotion
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.PoliteSoundSynthesizer
import kotlinx.coroutines.launch

/**
 * Bottom padding clearance provided to scrollable screens so their last items/controls
 * remain comfortably reachable above the overlapping frosted bottom navigation pill.
 */
val LocalFloatingBottomBarClearance = compositionLocalOf { 0.dp }

/**
 * NavTab: Core navigation destinations for EchoTalk.
 * The bar displays 4 prominent main tabs in the visible window:
 * Profile, Chats, Discover, and Settings.
 * The remaining tabs (Rooms, Arcade, EchoBot AI) appear smoothly after horizontal scroll.
 */
enum class NavTab(val id: String, val label: String, val icon: ImageVector) {
    PROFILE("profile", "Profile", Icons.Default.Person),
    DMS("dms", "Chats", Icons.Default.Forum),
    DISCOVER("discover", "Discover", Icons.Default.Explore),
    ROOMS("rooms", "Rooms", Icons.Default.Radio),
    ARCADE("arcade", "Arcade", Icons.Default.SportsEsports),
    AI("ai", "EchoBot", Icons.Default.AutoAwesome),
    SETTINGS("settings", "Settings", Icons.Default.Settings);

    companion object {
        val mainTabs = listOf(PROFILE, DMS, DISCOVER, SETTINGS)
        val scrollableTabs = listOf(ROOMS, ARCADE, AI)
        val allTabs = listOf(PROFILE, DMS, DISCOVER, SETTINGS, ROOMS, ARCADE, AI)
        val primaryTabs = allTabs
        val CHATS = DMS
    }
}

internal data class BottomBarDimensions(
    val compactBarWidthDp: Float,
    val expandedBarWidthDp: Float,
    val tabWidthDp: Float,
    val barInnerPaddingDp: Float
)

internal object BottomBarLayoutMath {
    const val DEFAULT_BAR_INNER_PADDING_DP = 8f
    const val MIN_TOUCH_TARGET_DP = 48f
    const val MAX_TAB_WIDTH_DP = 76f
    const val MAX_EXPANDED_BAR_WIDTH_DP = 384f
    const val MAX_COMPACT_BAR_WIDTH_DP = 336f

    fun computeDimensions(
        maxWidthDp: Float,
        mainTabCount: Int,
        barInnerPaddingDp: Float = DEFAULT_BAR_INNER_PADDING_DP,
        maxTabWidthDp: Float = MAX_TAB_WIDTH_DP
    ): BottomBarDimensions {
        val safeCount = mainTabCount.coerceAtLeast(1)
        val safeMaxWidth = maxWidthDp.coerceAtLeast(0f)
        val expandedBarWidth = minOf(safeMaxWidth, MAX_EXPANDED_BAR_WIDTH_DP)
        val minRequiredForMainTabs = safeCount * MIN_TOUCH_TARGET_DP + barInnerPaddingDp * 2f
        val idealTabWidth = if (safeMaxWidth <= 0f) {
            maxTabWidthDp
        } else {
            val targetCompact = if (safeMaxWidth >= 352f) {
                minOf(safeMaxWidth - 16f, MAX_COMPACT_BAR_WIDTH_DP)
            } else {
                safeMaxWidth
            }
            ((targetCompact - barInnerPaddingDp * 2f) / safeCount)
                .coerceIn(MIN_TOUCH_TARGET_DP, maxTabWidthDp)
        }
        val requiredCompact = safeCount * idealTabWidth + barInnerPaddingDp * 2f
        val compactBarWidth = requiredCompact
            .coerceAtLeast(minOf(safeMaxWidth, minRequiredForMainTabs))
            .coerceAtMost(expandedBarWidth)
        return BottomBarDimensions(
            compactBarWidthDp = compactBarWidth,
            expandedBarWidthDp = expandedBarWidth,
            tabWidthDp = idealTabWidth,
            barInnerPaddingDp = barInnerPaddingDp
        )
    }

    fun targetScrollOffsetPx(
        tabIndex: Int,
        mainTabCount: Int,
        tabWidthPx: Float
    ): Int {
        if (tabIndex < mainTabCount) return 0
        return ((tabIndex - (mainTabCount - 1)) * tabWidthPx).toInt().coerceAtLeast(0)
    }
}

/**
 * NavTabItem: Renders a single navigation tab with generous touch targets,
 * live user avatar, active pill background highlight, and zero icon or label cropping.
 */
@Composable
private fun NavTabItem(
    tab: NavTab,
    tabWidth: Dp,
    isSelected: Boolean,
    currentUser: User?,
    dmBadgeCount: Int,
    activePillBg: Color,
    activeColor: Color,
    inactiveIconColor: Color,
    inactiveTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    val specialPalette = activeSpecialPalette()
    val animatedPillBrush = if (specialPalette != null && isSelected) {
        specialPalette.navBrush()
    } else if (isAuroraPulse && isSelected) {
        Brush.horizontalGradient(
            listOf(
                AuroraPulseCyan.copy(alpha = 0.28f),
                AuroraPulseViolet.copy(alpha = 0.28f)
            )
        )
    } else null
    val pillAnimMs = EchoAnimations.scaledDuration(EchoMotion.fadeDurationMs)
    val animatedPillColor by animateColorAsState(
        targetValue = if (isSelected) activePillBg else Color.Transparent,
        animationSpec = tween(durationMillis = pillAnimMs),
        label = "activePillColor_${tab.id}"
    )
    val animatedContentColor by animateColorAsState(
        targetValue = if (isSelected) activeColor else inactiveIconColor,
        animationSpec = tween(durationMillis = pillAnimMs),
        label = "contentColor_${tab.id}"
    )

    Box(
        modifier = modifier
            .width(tabWidth)
            .fillMaxHeight()
            .heightIn(min = 48.dp)
            .springButton(pressedScale = EchoMotion.pressedCardScale, onClick = onClick)
            .testTag("nav_tab_${tab.id}"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .let { baseMod ->
                    if (animatedPillBrush != null) {
                        baseMod.background(animatedPillBrush, RoundedCornerShape(22.dp))
                    } else {
                        baseMod.background(animatedPillColor, RoundedCornerShape(22.dp))
                    }
                }
                .padding(horizontal = 13.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(26.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (tab == NavTab.PROFILE) {
                        val avatarUrl = currentUser?.avatarUrl ?: ""
                        if (avatarUrl.isNotBlank()) {
                            AsyncImage(
                                model = rememberBoundedImageRequest(
                                    data = avatarUrl,
                                    width = 25.dp
                                ),
                                contentDescription = tab.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(25.dp)
                                    .clip(CircleShape)
                                    .borderUnlessArtwork(
                                        width = if (isSelected) 1.5.dp else 0.5.dp,
                                        color = if (isSelected) activeColor else Color.White.copy(alpha = 0.45f),
                                        shape = CircleShape
                                    )
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(25.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected -> activeColor
                                            isAuroraPulse -> AuroraPulseElectricBlue
                                            else -> MaterialTheme.colorScheme.secondary
                                        }
                                    )
                                    .borderUnlessArtwork(
                                        width = if (isSelected) 1.5.dp else 0.5.dp,
                                        color = if (isSelected) activeColor else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.65f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = (currentUser?.name?.take(1) ?: "U").uppercase(),
                                    fontSize = EchoTypeScale.minFontSize,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    } else {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = animatedContentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    if (tab == NavTab.DMS && dmBadgeCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 8.dp, y = (-5).dp)
                                .defaultMinSize(
                                    minWidth = EchoMetrics.unreadBadgeMinSize,
                                    minHeight = EchoMetrics.unreadBadgeMinSize
                                )
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (dmBadgeCount > 99) "99+" else "$dmBadgeCount",
                                fontSize = EchoTypeScale.minFontSize,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(1.dp))

                Text(
                    text = tab.label,
                    fontSize = EchoTypeScale.label.fontSize,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) activeColor else inactiveTextColor,
                    letterSpacing = 0.15.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Frosted Glass Translucent Floating Pill Bottom Navigation Bar:
 * Floats cleanly above scrolling content so lists move seamlessly underneath.
 * Displays 3 main tabs (Profile, Chats, Discover) with horizontal scroll for Rooms, Arcade, EchoBot.
 */
@Composable
fun BottomNavBar(
    activeTab: NavTab,
    onTabSelected: (NavTab) -> Unit,
    dmBadgeCount: Int = 0,
    currentUser: User?,
    modifier: Modifier = Modifier,
    tourFocusTab: NavTab? = null,
    onTabBoundsChanged: (NavTab, Rect) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val customNavLayout by CustomizationStateHolder.navLayout.collectAsState()
    val hasCustomLayout by CustomizationStateHolder.hasCustomNavLayout.collectAsState()
    val navSpecs = remember { NavIconCatalog.specs(NavTab.allTabs) }
    var showMoreSheet by remember { mutableStateOf(false) }
    LaunchedEffect(context) { CustomizationStateHolder.hydrate(context) }

    if (hasCustomLayout && customNavLayout.items.isNotEmpty()) {
        EchoNavBar(
            layout = customNavLayout,
            specs = navSpecs,
            selectedId = activeTab.id,
            onSelect = { id ->
                val tab = NavTab.allTabs.firstOrNull { it.id == id } ?: return@EchoNavBar
                EchoHapticManager.getInstance(context).performPixelClick(view)
                PoliteSoundSynthesizer.playPopSound()
                if (activeTab != tab) onTabSelected(tab)
                else co.znxdnd.echotalk.data.repository.EchoTalkRepository.getInstance().triggerScrollToTop(tab.id)
            },
            onMore = { showMoreSheet = true },
            modifier = modifier
        )
        if (showMoreSheet) {
            NavMoreSheet(
                hiddenItems = customNavLayout.items.filter { !it.visible },
                specs = navSpecs,
                onSelect = { id ->
                    val tab = NavTab.allTabs.firstOrNull { it.id == id } ?: return@NavMoreSheet
                    EchoHapticManager.getInstance(context).performPixelClick(view)
                    PoliteSoundSynthesizer.playPopSound()
                    if (activeTab != tab) onTabSelected(tab)
                    else co.znxdnd.echotalk.data.repository.EchoTalkRepository.getInstance().triggerScrollToTop(tab.id)
                },
                onDismiss = { showMoreSheet = false }
            )
        }
        return
    }

    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val themeColors = ThemeManager.colors
    val isAuroraPulse = themeColors.isAuroraPulse
    val isMintGlowLive = themeColors.isMintGlowLive
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    // Smooth translucent frosted glass surface that lets scrolling items & live backgrounds show softly underneath
    val specialBarPalette = activeSpecialPalette()
    val frostSurfaceBrush = when {
        specialBarPalette != null -> specialBarBrush(specialBarPalette)
        isAuroraPulse -> Brush.horizontalGradient(
            listOf(
                Color(0xCCE6FBFF),
                Color(0xC7E5EEFF),
                Color(0xC9F1E4FF)
            )
        )
        isMintGlowLive -> Brush.verticalGradient(
            listOf(
                co.znxdnd.echotalk.ui.theme.MintGlowLiveSurface,
                co.znxdnd.echotalk.ui.theme.MintGlowLiveCard
            )
        )
        isDarkTheme -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
            )
        )
        else -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.76f)
            )
        )
    }

    val specularBorder = when {
        isAuroraPulse -> BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.White.copy(alpha = 0.92f),
                    AuroraPulseCyan.copy(alpha = 0.55f),
                    AuroraPulseViolet.copy(alpha = 0.50f),
                    AuroraPulseMagenta.copy(alpha = 0.40f)
                )
            )
        )
        isMintGlowLive -> BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    co.znxdnd.echotalk.ui.theme.MintGlowPrimary.copy(alpha = 0.45f),
                    co.znxdnd.echotalk.ui.theme.MintGlowSecondary.copy(alpha = 0.35f),
                    co.znxdnd.echotalk.ui.theme.MintGlowBorder
                )
            )
        )
        else -> BorderStroke(
            width = 0.8.dp,
            brush = Brush.verticalGradient(
                listOf(
                    if (isDarkTheme) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.85f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    if (isDarkTheme) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                )
            )
        )
    }

    val activePillBg = when {
        isAuroraPulse -> AuroraPulseViolet.copy(alpha = 0.18f)
        isDarkTheme -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    }
    val activeColor = if (isAuroraPulse) AuroraPulseRoyalBlue else MaterialTheme.colorScheme.primary
    val inactiveIconColor = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.90f)
    val inactiveTextColor = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.90f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        val elasticController = ElasticInteractionController.instance
        val priorityManager = InteractionPriorityManager.instance
        val companionPullProgress by elasticController.barPullProgress.collectAsState()
        val companionDisplacementPx by elasticController.barDisplacementPx.collectAsState()

        LaunchedEffect(scrollState.isScrollInProgress) {
            if (scrollState.isScrollInProgress) {
                priorityManager.notifyUserTouchedElement(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
                elasticController.cancelImmediate(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
            }
        }

        var companionScrollDriven by remember { mutableStateOf(false) }
        val isSliding = !companionScrollDriven && (scrollState.isScrollInProgress || scrollState.value > 10)
        val barDims = BottomBarLayoutMath.computeDimensions(
            maxWidthDp = maxWidth.value,
            mainTabCount = NavTab.mainTabs.size
        )
        val expandedBarWidth = barDims.expandedBarWidthDp.dp
        val compactBarWidth = barDims.compactBarWidthDp.dp
        val companionTargetWidth = compactBarWidth + (expandedBarWidth - compactBarWidth) * companionPullProgress.coerceIn(0f, 1f)

        val animatedBarWidth by animateDpAsState(
            targetValue = if (isSliding) expandedBarWidth else companionTargetWidth,
            animationSpec = if (EchoAnimations.isMotionReduced()) tween(0) else spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            ),
            label = "navBarDynamicWidth"
        )

        val tabWidth = barDims.tabWidthDp.dp
        val barInnerPadding = barDims.barInnerPaddingDp.dp

        LaunchedEffect(companionPullProgress, tabWidth) {
            if (!scrollState.isScrollInProgress &&
                priorityManager.isAutonomousInteractionAllowed(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
            ) {
                if (companionPullProgress > 0.02f) {
                    companionScrollDriven = true
                    val pullPx = with(density) { (tabWidth * 1.35f).toPx() } * companionPullProgress
                    scrollState.scrollTo(pullPx.toInt().coerceAtLeast(0))
                } else if (companionScrollDriven) {
                    companionScrollDriven = false
                    val backTarget = BottomBarLayoutMath.targetScrollOffsetPx(
                        tabIndex = NavTab.allTabs.indexOf(activeTab),
                        mainTabCount = NavTab.mainTabs.size,
                        tabWidthPx = with(density) { tabWidth.toPx() }
                    )
                    scrollState.animateScrollTo(backTarget)
                }
            } else {
                companionScrollDriven = false
            }
        }

        val scrollTargetTab = tourFocusTab ?: activeTab
        LaunchedEffect(scrollTargetTab, tabWidth) {
            val index = NavTab.allTabs.indexOf(scrollTargetTab)
            if (index >= 0) {
                coroutineScope.launch {
                    val targetScrollPx = BottomBarLayoutMath.targetScrollOffsetPx(
                        tabIndex = index,
                        mainTabCount = NavTab.mainTabs.size,
                        tabWidthPx = with(density) { tabWidth.toPx() }
                    )
                    scrollState.animateScrollTo(targetScrollPx)
                }
            }
        }

        val barAnchors = remember {
            listOf(
                InteractionAnchor("nav_pull_right", AnchorRole.PULL_HANDLE, normalizedX = 0.94f, normalizedY = 0.3f),
                InteractionAnchor("nav_pull_left", AnchorRole.PULL_HANDLE, normalizedX = 0.06f, normalizedY = 0.3f),
                InteractionAnchor("nav_sit_center", AnchorRole.SIT_SPOT, normalizedX = 0.50f, normalizedY = 0.0f),
                InteractionAnchor("nav_peek_corner", AnchorRole.PEEK_CORNER, normalizedX = 0.86f, normalizedY = 0.0f)
            )
        }
        val barPhysicsProfile = remember {
            InteractionPhysicsProfile(
                springStiffness = 120f,
                springDamping = 16f,
                maxPullDisplacementPx = 92f,
                pullSensitivity = 1.0f,
                mass = 1.0f
            )
        }

        Surface(
            shape = RoundedCornerShape(30.dp),
            color = Color.Transparent,
            border = specialBarBorder(specularBorder),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .width(animatedBarWidth)
                .heightIn(min = 62.dp)
                .height(62.dp)
                .graphicsLayer {
                    translationX = (companionDisplacementPx * 0.14f).coerceIn(-16f, 16f)
                }
                .pointerInput(elasticController, priorityManager) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.pressed }) {
                                priorityManager.notifyUserTouchedElement(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
                                elasticController.cancelImmediate(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
                            }
                        }
                    }
                }
                .clip(RoundedCornerShape(30.dp))
                .background(frostSurfaceBrush)
                .registerPhysicsSurface(
                    surfaceId = "bottom_nav_bar_surface",
                    material = SurfaceMaterial.WALKABLE_BAR,
                    shape = SurfaceShape.ROUNDED_BAR
                )
                .registerInteractiveElement(
                    elementId = ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID,
                    isInteractive = true,
                    isGrabbable = true,
                    isPullable = true,
                    isExpandable = true,
                    isSittable = true,
                    anchors = barAnchors,
                    responseType = InteractiveResponseType.EXPAND_BAR,
                    physicsProfile = barPhysicsProfile,
                    expansionProgress = if (isSliding) 1f else companionPullProgress,
                    isSafeForAutonomousPlay = true
                )
                .testTag("floating_bottom_nav_bar")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Subtle top frost sheen line for realistic glass edge highlight
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDarkTheme) 0.08f else 0.30f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(scrollState)
                        .padding(horizontal = barInnerPadding, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavTab.allTabs.forEach { tab ->
                        NavTabItem(
                            tab = tab,
                            tabWidth = tabWidth,
                            isSelected = activeTab == tab,
                            currentUser = currentUser,
                            dmBadgeCount = dmBadgeCount,
                            activePillBg = activePillBg,
                            activeColor = activeColor,
                            inactiveIconColor = inactiveIconColor,
                            inactiveTextColor = inactiveTextColor,
                            modifier = Modifier.onGloballyPositioned { coords ->
                                onTabBoundsChanged(tab, coords.boundsInRoot())
                            },
                            onClick = {
                                EchoHapticManager.getInstance(context).performPixelClick(view)
                                PoliteSoundSynthesizer.playPopSound()
                                if (activeTab != tab) {
                                    onTabSelected(tab)
                                } else {
                                    co.znxdnd.echotalk.data.repository.EchoTalkRepository.getInstance().triggerScrollToTop(tab.id)
                                }
                            }
                        )
                    }
                }
            }
        }

        val canScrollRight by remember { derivedStateOf { scrollState.canScrollForward } }
        val canScrollLeft by remember { derivedStateOf { scrollState.canScrollBackward } }

        if (canScrollLeft) {
            IconButton(
                onClick = {
                    coroutineScope.launch { scrollState.animateScrollTo(0) }
                },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .minimumInteractiveComponentSize()
                    .testTag("bottom_nav_scroll_left")
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    tonalElevation = 2.dp
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = stringResource(R.string.nav_scroll_main_tabs),
                        tint = activeColor,
                        modifier = Modifier
                            .padding(2.dp)
                            .size(18.dp)
                    )
                }
            }
        }

        if (canScrollRight) {
            IconButton(
                onClick = {
                    coroutineScope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .minimumInteractiveComponentSize()
                    .testTag("bottom_nav_scroll_right")
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    tonalElevation = 2.dp
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = stringResource(R.string.nav_scroll_more_tabs),
                        tint = activeColor,
                        modifier = Modifier
                            .padding(2.dp)
                            .size(18.dp)
                    )
                }
            }
        }
    }
}
