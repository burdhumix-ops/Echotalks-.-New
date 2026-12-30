package co.znxdnd.echotalk.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.roundToInt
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
import kotlinx.coroutines.delay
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
    const val COMPACT_BAR_HEIGHT_DP = 56f
    const val EXPANDED_BAR_HEIGHT_DP = 56f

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
 * NavSlot: Renders a single navigation tab slot with generous touch targets (>= 48.dp),
 * live user avatar, unread badge, active pill background highlight, and zero cropping.
 */
@Composable
fun NavSlot(
    tab: NavTab,
    width: Dp,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    currentUser: User? = null,
    dmBadgeCount: Int = 0
) {
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val isAuroraPulse = ThemeManager.colors.isAuroraPulse
    val activePillBg = when {
        isAuroraPulse -> AuroraPulseViolet.copy(alpha = 0.18f)
        isDarkTheme -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    }
    val activeColor = if (isAuroraPulse) AuroraPulseRoyalBlue else MaterialTheme.colorScheme.primary
    val inactiveIconColor = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.90f)
    val inactiveTextColor = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.90f)
    NavTabItem(
        tab = tab,
        tabWidth = width,
        isSelected = selected,
        currentUser = currentUser,
        dmBadgeCount = dmBadgeCount,
        activePillBg = activePillBg,
        activeColor = activeColor,
        inactiveIconColor = inactiveIconColor,
        inactiveTextColor = inactiveTextColor,
        onClick = onClick,
        modifier = modifier
    )
}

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
    val reducedMotion = EchoAnimations.isMotionReduced()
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
    val pillScale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.90f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 80)
        } else {
            spring(dampingRatio = 0.68f, stiffness = 420f)
        },
        label = "activePillScale_${tab.id}"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 80)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 400f)
        },
        label = "activeIconScale_${tab.id}"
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
                .graphicsLayer(scaleX = pillScale, scaleY = pillScale)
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
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer(scaleX = iconScale, scaleY = iconScale),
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
    onTabBoundsChanged: (NavTab, Rect) -> Unit = { _, _ -> },
    onHideBar: (() -> Unit)? = null,
    onDoubleTapActiveTab: ((NavTab) -> Unit)? = null,
    widthState: BottomBarWidthState = remember { BottomBarWidthState() },
    reducedMotionOverride: Boolean? = null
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
    val barTabs = BottomBarStateSpecs.ORDERED_BAR_TABS
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = swipeTabTargetStartIndex(
            selectedIndex = barTabs.indexOf(tourFocusTab ?: activeTab).coerceAtLeast(0),
            itemCount = barTabs.size,
            visibleSlots = BottomBarStateSpecs.DEFAULT_VISIBLE_COUNT
        )
    )

    // Layered translucent frosted glass surface compatible with every EchoTalk theme
    val specialBarPalette = activeSpecialPalette()
    val frostSurfaceBrush = when {
        specialBarPalette != null -> specialBarBrush(specialBarPalette)
        isAuroraPulse -> Brush.horizontalGradient(
            listOf(
                Color(0xBFE6FBFF),
                Color(0xBAE5EEFF),
                Color(0xBCF1E4FF)
            )
        )
        isMintGlowLive -> Brush.verticalGradient(
            listOf(
                co.znxdnd.echotalk.ui.theme.MintGlowLiveSurface.copy(alpha = 0.78f),
                co.znxdnd.echotalk.ui.theme.MintGlowLiveCard.copy(alpha = 0.68f)
            )
        )
        isDarkTheme -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.74f),
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
            )
        )
        else -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.80f),
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.66f)
            )
        )
    }

    val specularBorder = when {
        isAuroraPulse -> BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.White.copy(alpha = 0.94f),
                    AuroraPulseCyan.copy(alpha = 0.60f),
                    AuroraPulseViolet.copy(alpha = 0.54f),
                    AuroraPulseMagenta.copy(alpha = 0.44f)
                )
            )
        )
        isMintGlowLive -> BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    co.znxdnd.echotalk.ui.theme.MintGlowPrimary.copy(alpha = 0.52f),
                    co.znxdnd.echotalk.ui.theme.MintGlowSecondary.copy(alpha = 0.40f),
                    co.znxdnd.echotalk.ui.theme.MintGlowBorder
                )
            )
        )
        else -> BorderStroke(
            width = 0.9.dp,
            brush = Brush.verticalGradient(
                listOf(
                    if (isDarkTheme) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.92f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.26f),
                    if (isDarkTheme) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)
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
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        val elasticController = ElasticInteractionController.instance
        val priorityManager = InteractionPriorityManager.instance
        val reducedMotion = reducedMotionOverride ?: EchoAnimations.isMotionReduced()
        val barDisplacementState = elasticController.barDisplacementPx.collectAsState()
        val screenWidthDp = maxWidth.value + 8f

        // Auto-close 2.5 s after the last touch while open and not touched/dragged.
        LaunchedEffect(
            widthState.isExpanded,
            widthState.isFingerDown,
            widthState.isDragging,
            widthState.lastTouchTimeMs
        ) {
            if (widthState.isExpanded && !widthState.isFingerDown && !widthState.isDragging) {
                val remaining = widthState.remainingAutoCloseMs()
                if (remaining > 0L) delay(remaining)
                if (widthState.shouldAutoClose()) {
                    widthState.close()
                }
            }
        }

        // Keep bar open briefly when horizontally scrolling tabs inside the bar.
        LaunchedEffect(listState.isScrollInProgress) {
            if (listState.isScrollInProgress) {
                priorityManager.notifyUserTouchedElement(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
                elasticController.cancelImmediate(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
                widthState.recordInteraction()
                if (!widthState.isExpanded) widthState.open()
            }
        }

        val targetExpandProgress = if (widthState.isDragging) {
            widthState.dragProgress
        } else if (widthState.isExpanded) {
            1f
        } else {
            0f
        }
        val expandProgressState = animateFloatAsState(
            targetValue = targetExpandProgress,
            animationSpec = when {
                widthState.isDragging -> tween(durationMillis = 0)
                reducedMotion -> tween(durationMillis = BottomBarStateSpecs.REDUCED_MOTION_WIDTH_MS)
                widthState.isExpanded -> BottomBarStateSpecs.openWidthSpring()
                else -> BottomBarStateSpecs.closeWidthSpring()
            },
            label = "bottomBarExpandProgress"
        )
        val chevronRotation by animateFloatAsState(
            targetValue = if (widthState.isExpanded) 180f else 0f,
            animationSpec = when {
                reducedMotion -> tween(durationMillis = BottomBarStateSpecs.REDUCED_MOTION_WIDTH_MS)
                widthState.isExpanded -> BottomBarStateSpecs.openWidthSpring()
                else -> BottomBarStateSpecs.closeWidthSpring()
            },
            label = "bottomBarChevronRotation"
        )
        val animatedElevation by animateDpAsState(
            targetValue = if (widthState.isExpanded) 10.dp else 6.dp,
            animationSpec = tween(durationMillis = if (reducedMotion) 100 else 180),
            label = "bottomBarGlassElevation"
        )

        val currentWidthDp = BottomBarStateSpecs.widthForProgress(expandProgressState.value, screenWidthDp)
        val barAnchors = remember(currentWidthDp.roundToInt()) {
            BottomBarStateSpecs.anchorsForWidth(currentWidthDp, chevronVisible = true)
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

        val fixedHeightPx = with(density) { BottomBarStateSpecs.FIXED_HEIGHT_DP.dp.roundToPx() }
        val slotWidthDp = BottomBarStateSpecs.SLOT_WIDTH_DP.dp
        val maxExpandedWidthPx = with(density) { BottomBarStateSpecs.maxExpandedWidthDp(screenWidthDp).dp.roundToPx() }
        val defaultWidthPx = with(density) { BottomBarStateSpecs.defaultWidthDp(screenWidthDp).dp.roundToPx() }

        // Ensure newly selected hidden tab scrolls cleanly into view when expanded.
        LaunchedEffect(activeTab, tourFocusTab) {
            val focusIdx = barTabs.indexOf(tourFocusTab ?: activeTab)
            if (focusIdx >= BottomBarStateSpecs.DEFAULT_VISIBLE_COUNT) {
                widthState.open()
                listState.animateScrollToItem(
                    (focusIdx - (BottomBarStateSpecs.EXPANDED_VISIBLE_COUNT - 1)).coerceAtLeast(0)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color.Transparent,
            border = specialBarBorder(specularBorder),
            shadowElevation = animatedElevation,
            tonalElevation = 0.dp,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val progress = expandProgressState.value.coerceIn(0f, 1f)
                    val targetWidth = (defaultWidthPx + (maxExpandedWidthPx - defaultWidthPx) * progress)
                        .roundToInt()
                        .coerceIn(constraints.minWidth, constraints.maxWidth)
                    val targetHeight = fixedHeightPx.coerceIn(constraints.minHeight, constraints.maxHeight)
                    val placeable = measurable.measure(
                        constraints.copy(
                            minWidth = targetWidth,
                            maxWidth = targetWidth,
                            minHeight = targetHeight,
                            maxHeight = targetHeight
                        )
                    )
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }
                .height(BottomBarStateSpecs.FIXED_HEIGHT_DP.dp)
                .graphicsLayer {
                    // Fixed height & bottom edge; never scale Y.
                    val disp = barDisplacementState.value
                    translationX = (disp * 0.14f).coerceIn(-16f, 16f)
                }
                .pointerInput(elasticController, priorityManager, widthState) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val anyPressed = event.changes.any { it.pressed }
                            if (anyPressed) {
                                if (!widthState.isFingerDown) {
                                    widthState.recordTouchDown()
                                } else {
                                    widthState.recordInteraction()
                                }
                                priorityManager.notifyUserTouchedElement(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
                                elasticController.cancelImmediate(ElasticInteractionController.BOTTOM_NAV_BAR_ELEMENT_ID)
                            } else if (widthState.isFingerDown) {
                                widthState.recordTouchUp()
                            }
                        }
                    }
                }
                .pointerInput(widthState, screenWidthDp) {
                    val tracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            tracker.resetTracking()
                            widthState.recordTouchDown()
                        },
                        onHorizontalDrag = { change, dragAmountPx ->
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val dragDp = with(density) { dragAmountPx.toDp().value }
                            widthState.onDragDelta(dragDp, screenWidthDp)
                        },
                        onDragEnd = {
                            val velocityDpPerSec = with(density) { tracker.calculateVelocity().x.toDp().value }
                            widthState.finishDragOrFling(velocityDpPerSec)
                            widthState.recordTouchUp()
                        },
                        onDragCancel = {
                            widthState.finishDragOrFling(0f)
                            widthState.recordTouchUp()
                        }
                    )
                }
                .clip(RoundedCornerShape(28.dp))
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
                    expansionProgress = expandProgressState.value,
                    isSafeForAutonomousPlay = true
                )
                .testTag("floating_bottom_nav_bar")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Frosted glass backdrop layer so blur softens only the glass, never icons or labels.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .let { base ->
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                base.blur(18.dp)
                            } else {
                                base
                            }
                        }
                        .background(frostSurfaceBrush)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDarkTheme) 0.14f else 0.42f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(10.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkTheme) 0.10f else 0.08f)
                                )
                            )
                        )
                )

                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(start = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = 48.dp)
                        .testTag("bottom_bar_tab_row")
                ) {
                    itemsIndexed(
                        items = barTabs,
                        key = { _, tab -> tab.id }
                    ) { index, tab ->
                        val isExtraSlot = index >= BottomBarStateSpecs.DEFAULT_VISIBLE_COUNT
                        val revealDelayMs = if (!isExtraSlot || reducedMotion) {
                            0
                        } else {
                            (index - BottomBarStateSpecs.DEFAULT_VISIBLE_COUNT) *
                                BottomBarStateSpecs.REVEAL_ICON_STAGGER_MS
                        }
                        val slotAlpha by animateFloatAsState(
                            targetValue = if (!isExtraSlot || widthState.isExpanded || widthState.dragProgress > 0.15f) 1f else 0f,
                            animationSpec = tween(
                                durationMillis = if (!isExtraSlot) 0 else BottomBarStateSpecs.REVEAL_ICON_FADE_MS,
                                delayMillis = revealDelayMs
                            ),
                            label = "barSlotAlpha_${tab.id}"
                        )
                        NavTabItem(
                            tab = tab,
                            tabWidth = slotWidthDp,
                            isSelected = activeTab == tab,
                            currentUser = currentUser,
                            dmBadgeCount = dmBadgeCount,
                            activePillBg = activePillBg,
                            activeColor = activeColor,
                            inactiveIconColor = inactiveIconColor,
                            inactiveTextColor = inactiveTextColor,
                            modifier = Modifier
                                .graphicsLayer { alpha = slotAlpha }
                                .onGloballyPositioned { coords ->
                                    onTabBoundsChanged(tab, coords.boundsInRoot())
                                },
                            onClick = {
                                widthState.recordInteraction()
                                EchoHapticManager.getInstance(context).performPixelClick(view)
                                PoliteSoundSynthesizer.playPopSound()
                                if (activeTab != tab) {
                                    onTabSelected(tab)
                                } else if (onDoubleTapActiveTab != null) {
                                    onDoubleTapActiveTab(tab)
                                } else {
                                    co.znxdnd.echotalk.data.repository.EchoTalkRepository.getInstance().triggerScrollToTop(tab.id)
                                }
                            }
                        )
                    }
                }

                // 28 dp visual chevron toggle at the right end inside a 48 dp touch target.
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .minimumInteractiveComponentSize()
                        .size(width = 48.dp, height = 48.dp)
                        .clickable {
                            EchoHapticManager.getInstance(context).performPixelClick(view)
                            widthState.toggle()
                        }
                        .testTag("bottom_bar_expand_chevron"),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .size(BottomBarStateSpecs.CHEVRON_VISUAL_DP.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = if (widthState.isExpanded) "Collapse navigation bar" else "Expand navigation bar",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                }

                if (onHideBar != null) {
                    NavBarHideButton(
                        onHideBar = onHideBar,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (-2).dp, y = (-6).dp)
                    )
                }
            }
        }
    }
}
