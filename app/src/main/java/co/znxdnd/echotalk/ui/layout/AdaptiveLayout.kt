package co.znxdnd.echotalk.ui.layout

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowMetricsCalculator

enum class WindowWidthClass {
    COMPACT, // < 600dp (phones, flip cover if very narrow, portrait fold)
    MEDIUM,  // 600dp .. 839dp (foldable unfolded, small tablets, landscape phones)
    EXPANDED // >= 840dp (tablets, large foldables, desktop)
}

enum class WindowHeightClass {
    COMPACT, // < 480dp (flip cover screens, landscape phones)
    MEDIUM,  // 480dp .. 899dp (standard phones, foldables)
    EXPANDED // >= 900dp (tall phones, large tablets)
}

enum class FoldPostureState {
    FLAT,
    HALF_OPENED, // Tabletop, Flex, or Book posture
    UNKNOWN
}

enum class HingeOrientation {
    NONE,
    HORIZONTAL,
    VERTICAL
}

/**
 * High-level physical device class for general layout sizing.
 */
enum class DeviceFormFactor {
    FLIP_COVER,         // Clamshell outer display (Z Flip 3/4/5/6, Razr, Find N Flip)
    NARROW_PHONE,       // Narrow outer screen (< 360dp wide, tall)
    STANDARD_PHONE,     // Standard phone (< 600dp wide, >= 480dp high)
    FOLD_UNFOLDED,      // Medium square-ish or wide inner display (600..839dp)
    TABLET_EXPANDED     // >= 840dp wide
}

/**
 * Precise foldable/display classification distinguishing clamshell flip phones,
 * book-style foldables (flat vs half-opened), tabletop/flex posture, dual-screen
 * spanning devices, slabs, and tablets without conflating flat inner screens with
 * half-opened postures.
 */
enum class FoldableKind {
    STANDARD_PHONE,
    NARROW_PHONE,
    FLIP_COVER,
    FLIP_UNFOLDED,
    FLIP_FLEX_HALF_OPENED,
    BOOK_UNFOLDED_FLAT,
    BOOK_HALF_OPENED,
    TABLETOP_HALF_OPENED,
    DUAL_SCREEN_SPAN,
    TABLET_EXPANDED
}

enum class AdaptiveNavigationMode {
    BOTTOM_BAR,             // Compact phone width
    FLIP_SIDE_RAIL,         // Short & narrow flip cover (compact side icon rail)
    RAIL_COLLAPSED,         // Medium width (foldable unfolded, small tablet)
    RAIL_PERMANENT_LABELED  // Expanded width (tablet, large foldable)
}

data class HingeTelemetry(
    val hasHinge: Boolean = false,
    val orientation: HingeOrientation = HingeOrientation.NONE,
    val hingePositionDp: Dp = 0.dp,
    val hingeThicknessDp: Dp = 0.dp,
    val isSeparating: Boolean = false,
    val hingeStartDp: Dp = 0.dp,
    val hingeEndDp: Dp = 0.dp,
    val featureState: FoldPostureState = FoldPostureState.UNKNOWN,
    val isOccluded: Boolean = false
)

data class AdaptiveLayoutState(
    val widthClass: WindowWidthClass,
    val heightClass: WindowHeightClass,
    val screenWidthDp: Dp,
    val screenHeightDp: Dp,
    val fontScale: Float,
    val isShortAndNarrow: Boolean, // Flip cover or very compact display (~260x300..420x460)
    val isLandscape: Boolean,
    val foldPosture: FoldPostureState,
    val isTabletop: Boolean,
    val hinge: HingeTelemetry,
    val navigationMode: AdaptiveNavigationMode,
    val gridColumns: Int,
    val maxBubbleWidth: Dp,
    val contentPadding: Dp,
    val isTwoPaneSplit: Boolean,
    val railWidth: Dp,
    val formFactor: DeviceFormFactor = DeviceFormFactor.STANDARD_PHONE,
    val isFlipCover: Boolean = isShortAndNarrow,
    val isNarrowCover: Boolean = false,
    val isBook: Boolean = false,
    val compactHeaderHeight: Dp = if (isShortAndNarrow) 38.dp else 56.dp,
    val compactMediaMaxHeight: Dp = if (isShortAndNarrow) 118.dp else 180.dp,
    val topPaneHeightDp: Dp = screenHeightDp * 0.5f,
    val bottomPaneHeightDp: Dp = screenHeightDp * 0.5f,
    val foldableKind: FoldableKind = FoldableKind.STANDARD_PHONE,
    val leftPaneWidthDp: Dp = screenWidthDp * 0.5f,
    val rightPaneWidthDp: Dp = screenWidthDp * 0.5f,
    val isDualScreenSpan: Boolean = false
) {
    /**
     * Plain-language label describing the detected device kind and posture.
     */
    fun humanReadableLabel(): String = when (foldableKind) {
        FoldableKind.FLIP_COVER -> "Flip cover"
        FoldableKind.FLIP_UNFOLDED -> "Flip unfolded"
        FoldableKind.FLIP_FLEX_HALF_OPENED -> "Flip flex posture"
        FoldableKind.BOOK_UNFOLDED_FLAT -> "Book foldable (flat)"
        FoldableKind.BOOK_HALF_OPENED -> "Book posture"
        FoldableKind.TABLETOP_HALF_OPENED -> "Tabletop posture"
        FoldableKind.DUAL_SCREEN_SPAN -> "Dual screen"
        FoldableKind.NARROW_PHONE -> "Narrow cover screen"
        FoldableKind.TABLET_EXPANDED -> "Tablet"
        FoldableKind.STANDARD_PHONE -> "Phone"
    }
}

val LocalAdaptiveLayout = compositionLocalOf<AdaptiveLayoutState> {
    computeAdaptiveLayoutState(393.dp, 852.dp)
}

/**
 * Pure calculation helper enabling deterministic testing for all device targets,
 * foldable kinds, fold postures, and font scale variations.
 */
fun computeAdaptiveLayoutState(
    widthDp: Dp,
    heightDp: Dp,
    fontScale: Float = 1.0f,
    isLandscape: Boolean = widthDp > heightDp,
    hinge: HingeTelemetry = HingeTelemetry(),
    forcePosture: FoldPostureState? = null,
    overrideWidthClass: WindowWidthClass? = null
): AdaptiveLayoutState {
    val widthClass = overrideWidthClass ?: when {
        widthDp < 600.dp -> WindowWidthClass.COMPACT
        widthDp < 840.dp -> WindowWidthClass.MEDIUM
        else -> WindowWidthClass.EXPANDED
    }

    val heightClass = when {
        heightDp < 480.dp -> WindowHeightClass.COMPACT
        heightDp < 900.dp -> WindowHeightClass.MEDIUM
        else -> WindowHeightClass.EXPANDED
    }

    val maxDim = maxOf(widthDp, heightDp)
    val minDim = minOf(widthDp, heightDp).coerceAtLeast(1.dp)
    val aspectRatio = maxDim.value / minDim.value

    // Flip cover detection:
    // Captures legacy outer screens (260x300, 300x340) and modern Flex windows
    // (Z Flip 5/6: ~360x374dp; Razr 40/50: ~384x388dp to 412x416dp)
    // while strictly excluding landscape standard phones (whose max dimension is >= 600dp)
    // and portrait standard phones (whose height is >= 600dp).
    val isFlipCover = (widthDp <= 320.dp && heightDp <= 420.dp) ||
        (widthDp <= 300.dp && heightDp <= 480.dp) ||
        (widthDp <= 340.dp && heightDp <= 340.dp) ||
        (widthDp <= 430.dp && heightDp <= 480.dp && maxDim <= 520.dp)

    val isShortAndNarrow = isFlipCover
    val isNarrowCover = widthDp < 360.dp && heightDp >= 480.dp

    // Respect real FoldingFeature state whenever present:
    // - FLAT inner displays stay FLAT (no longer falsely marked HALF_OPENED).
    // - Only HALF_OPENED features enter tabletop/flex/book posture.
    // - Separating physical hinges without explicit state indicate dual-screen / half-opened.
    val posture = forcePosture ?: when {
        hinge.hasHinge && hinge.featureState == FoldPostureState.FLAT -> FoldPostureState.FLAT
        hinge.hasHinge && hinge.featureState == FoldPostureState.HALF_OPENED -> FoldPostureState.HALF_OPENED
        hinge.hasHinge && hinge.isSeparating -> FoldPostureState.HALF_OPENED
        hinge.hasHinge -> FoldPostureState.HALF_OPENED
        else -> FoldPostureState.FLAT
    }

    val isHorizontalHinge = hinge.hasHinge && hinge.orientation == HingeOrientation.HORIZONTAL
    val isVerticalHinge = hinge.hasHinge && hinge.orientation == HingeOrientation.VERTICAL

    // Strictly mutually exclusive: a VERTICAL hinge is Book posture, never Tabletop.
    val isBook = posture == FoldPostureState.HALF_OPENED && isVerticalHinge
    val isTabletop = posture == FoldPostureState.HALF_OPENED && isHorizontalHinge

    // Dual-screen span: vertical hinge that physically separates or occludes two panels.
    val isDualScreenSpan = isVerticalHinge && (hinge.isSeparating || hinge.isOccluded) && widthDp >= 540.dp

    // Near-square inner display heuristic for book-style foldables when WindowInfoTracker
    // reports a flat hinge OR no hinge at all in single-window mode.
    val isBookRatioInnerDisplay = widthClass == WindowWidthClass.MEDIUM &&
        aspectRatio in 0.9f..1.45f &&
        !isFlipCover

    // Tall narrow clamshell unfolded inner screen (e.g. Z Flip ~22:9, aspect ratio >= 2.05).
    val isFlipUnfoldedCandidate = !isFlipCover &&
        !isLandscape &&
        widthDp in 350.dp..440.dp &&
        heightDp >= 820.dp &&
        aspectRatio >= 2.05f

    val foldableKind = when {
        isFlipCover -> FoldableKind.FLIP_COVER
        isTabletop && (widthClass == WindowWidthClass.COMPACT || isFlipUnfoldedCandidate) ->
            FoldableKind.FLIP_FLEX_HALF_OPENED
        isTabletop -> FoldableKind.TABLETOP_HALF_OPENED
        isDualScreenSpan && posture != FoldPostureState.HALF_OPENED -> FoldableKind.DUAL_SCREEN_SPAN
        isBook -> FoldableKind.BOOK_HALF_OPENED
        isDualScreenSpan -> FoldableKind.DUAL_SCREEN_SPAN
        hinge.hasHinge && isHorizontalHinge && posture == FoldPostureState.FLAT ->
            FoldableKind.FLIP_UNFOLDED
        hinge.hasHinge && isVerticalHinge && posture == FoldPostureState.FLAT ->
            FoldableKind.BOOK_UNFOLDED_FLAT
        isBookRatioInnerDisplay -> FoldableKind.BOOK_UNFOLDED_FLAT
        isFlipUnfoldedCandidate -> FoldableKind.FLIP_UNFOLDED
        isNarrowCover -> FoldableKind.NARROW_PHONE
        widthClass == WindowWidthClass.EXPANDED -> FoldableKind.TABLET_EXPANDED
        widthClass == WindowWidthClass.MEDIUM && isLandscape -> FoldableKind.STANDARD_PHONE
        else -> FoldableKind.STANDARD_PHONE
    }

    val formFactor = when {
        isFlipCover -> DeviceFormFactor.FLIP_COVER
        isNarrowCover -> DeviceFormFactor.NARROW_PHONE
        widthClass == WindowWidthClass.MEDIUM -> DeviceFormFactor.FOLD_UNFOLDED
        widthClass == WindowWidthClass.EXPANDED -> DeviceFormFactor.TABLET_EXPANDED
        else -> DeviceFormFactor.STANDARD_PHONE
    }

    val navigationMode = when {
        isShortAndNarrow -> AdaptiveNavigationMode.FLIP_SIDE_RAIL
        widthClass == WindowWidthClass.COMPACT -> AdaptiveNavigationMode.BOTTOM_BAR
        widthClass == WindowWidthClass.MEDIUM -> AdaptiveNavigationMode.RAIL_COLLAPSED
        else -> AdaptiveNavigationMode.RAIL_PERMANENT_LABELED
    }

    val railWidth = when (navigationMode) {
        AdaptiveNavigationMode.FLIP_SIDE_RAIL -> 54.dp
        AdaptiveNavigationMode.RAIL_COLLAPSED -> 80.dp
        AdaptiveNavigationMode.RAIL_PERMANENT_LABELED -> 98.dp
        AdaptiveNavigationMode.BOTTOM_BAR -> 0.dp
    }

    val columns = when {
        isShortAndNarrow || isNarrowCover -> 1
        widthClass == WindowWidthClass.COMPACT -> 2
        widthClass == WindowWidthClass.MEDIUM -> if (foldableKind == FoldableKind.BOOK_HALF_OPENED) 2 else 3
        else -> 4
    }

    // Pane width for chat bubble measurement
    val conversationPaneWidth = when {
        (isBook || isDualScreenSpan) && hinge.hasHinge && hinge.hingePositionDp > 0.dp ->
            (widthDp - hinge.hingePositionDp - (hinge.hingeThicknessDp * 0.5f)).coerceAtLeast(180.dp)
        widthClass != WindowWidthClass.COMPACT && !isShortAndNarrow ->
            (widthDp - railWidth) * 0.62f
        else -> widthDp - railWidth
    }
    val maxBubble = maxBubbleWidthForPane(conversationPaneWidth)

    val padding = when (widthClass) {
        WindowWidthClass.COMPACT -> if (isShortAndNarrow) 8.dp else 16.dp
        WindowWidthClass.MEDIUM -> 24.dp
        WindowWidthClass.EXPANDED -> 32.dp
    }

    val twoPane = (widthClass != WindowWidthClass.COMPACT && !isShortAndNarrow) || isDualScreenSpan

    val topPaneHeight = if (isTabletop && hinge.hasHinge && hinge.hingePositionDp > 0.dp) {
        (hinge.hingePositionDp - (hinge.hingeThicknessDp * 0.5f)).coerceAtLeast(0.dp)
    } else {
        heightDp * 0.5f
    }

    val bottomPaneHeight = if (isTabletop && hinge.hasHinge && hinge.hingePositionDp > 0.dp) {
        (heightDp - (hinge.hingePositionDp + (hinge.hingeThicknessDp * 0.5f))).coerceAtLeast(0.dp)
    } else {
        heightDp * 0.5f
    }

    val leftPaneWidth = if ((isBook || isDualScreenSpan) && hinge.hasHinge && hinge.hingePositionDp > 0.dp) {
        (hinge.hingePositionDp - (hinge.hingeThicknessDp * 0.5f)).coerceAtLeast(0.dp)
    } else {
        widthDp * 0.5f
    }

    val rightPaneWidth = if ((isBook || isDualScreenSpan) && hinge.hasHinge && hinge.hingePositionDp > 0.dp) {
        (widthDp - (hinge.hingePositionDp + (hinge.hingeThicknessDp * 0.5f))).coerceAtLeast(0.dp)
    } else {
        widthDp * 0.5f
    }

    val compactHeader = if (isShortAndNarrow) 38.dp else 56.dp
    val compactMediaMax = if (isShortAndNarrow) 118.dp else 180.dp

    return AdaptiveLayoutState(
        widthClass = widthClass,
        heightClass = heightClass,
        screenWidthDp = widthDp,
        screenHeightDp = heightDp,
        fontScale = fontScale,
        isShortAndNarrow = isShortAndNarrow,
        isLandscape = isLandscape,
        foldPosture = posture,
        isTabletop = isTabletop,
        hinge = hinge,
        navigationMode = navigationMode,
        gridColumns = columns,
        maxBubbleWidth = maxBubble,
        contentPadding = padding,
        isTwoPaneSplit = twoPane,
        railWidth = railWidth,
        formFactor = formFactor,
        isFlipCover = isFlipCover,
        isNarrowCover = isNarrowCover,
        isBook = isBook,
        compactHeaderHeight = compactHeader,
        compactMediaMaxHeight = compactMediaMax,
        topPaneHeightDp = topPaneHeight,
        bottomPaneHeightDp = bottomPaneHeight,
        foldableKind = foldableKind,
        leftPaneWidthDp = leftPaneWidth,
        rightPaneWidthDp = rightPaneWidth,
        isDualScreenSpan = isDualScreenSpan
    )
}

/**
 * Bubble width rule: max width stays at 75 percent of the pane,
 * and never more than 560dp so bubbles are not overstretched on wide screens.
 */
fun maxBubbleWidthForPane(paneWidthDp: Dp): Dp {
    return minOf(paneWidthDp * co.znxdnd.echotalk.ui.theme.EchoMetrics.bubbleMaxWidthFraction, 560.dp)
}

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}

@OptIn(androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun rememberAdaptiveLayoutState(): AdaptiveLayoutState {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val activity = remember(context) { context.findActivityOrNull() }

    // Prefer WindowMetricsCalculator for exact multi-window / foldable transition bounds.
    val metricsSize = remember(activity, configuration, density) {
        activity?.let { act ->
            runCatching {
                val bounds = WindowMetricsCalculator.getOrCreate()
                    .computeCurrentWindowMetrics(act)
                    .bounds
                with(density) { bounds.width().toDp() to bounds.height().toDp() }
            }.getOrNull()
        }
    }
    val widthDp = metricsSize?.first?.takeIf { it > 0.dp } ?: configuration.screenWidthDp.dp
    val heightDp = metricsSize?.second?.takeIf { it > 0.dp } ?: configuration.screenHeightDp.dp
    val fontScale = density.fontScale
    val isLandscape = widthDp > heightDp || configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val windowSizeClass = activity?.let {
        runCatching {
            androidx.compose.material3.windowsizeclass.calculateWindowSizeClass(it)
        }.getOrNull()
    }
    val derivedWidthClass = when (windowSizeClass?.widthSizeClass) {
        androidx.compose.material3.windowsizeclass.WindowWidthSizeClass.Compact -> WindowWidthClass.COMPACT
        androidx.compose.material3.windowsizeclass.WindowWidthSizeClass.Medium -> WindowWidthClass.MEDIUM
        androidx.compose.material3.windowsizeclass.WindowWidthSizeClass.Expanded -> WindowWidthClass.EXPANDED
        else -> null
    }
    var hingeTelemetry by remember { mutableStateOf(HingeTelemetry()) }

    LaunchedEffect(activity) {
        if (activity == null) return@LaunchedEffect
        runCatching {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { layoutInfo ->
                    val fold = layoutInfo.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull()
                    hingeTelemetry = if (fold != null) {
                        val orient = if (fold.orientation == FoldingFeature.Orientation.HORIZONTAL) {
                            HingeOrientation.HORIZONTAL
                        } else {
                            HingeOrientation.VERTICAL
                        }
                        val posDp = with(density) {
                            if (orient == HingeOrientation.HORIZONTAL) {
                                fold.bounds.centerY().toDp()
                            } else {
                                fold.bounds.centerX().toDp()
                            }
                        }
                        val thicknessDp = with(density) {
                            if (orient == HingeOrientation.HORIZONTAL) {
                                fold.bounds.height().toDp()
                            } else {
                                fold.bounds.width().toDp()
                            }
                        }
                        val startDp = with(density) {
                            if (orient == HingeOrientation.HORIZONTAL) fold.bounds.top.toDp() else fold.bounds.left.toDp()
                        }
                        val endDp = with(density) {
                            if (orient == HingeOrientation.HORIZONTAL) fold.bounds.bottom.toDp() else fold.bounds.right.toDp()
                        }
                        val featureState = when (fold.state) {
                            FoldingFeature.State.FLAT -> FoldPostureState.FLAT
                            FoldingFeature.State.HALF_OPENED -> FoldPostureState.HALF_OPENED
                            else -> FoldPostureState.UNKNOWN
                        }
                        val isOccluded = fold.occlusionType == FoldingFeature.OcclusionType.FULL
                        HingeTelemetry(
                            hasHinge = true,
                            orientation = orient,
                            hingePositionDp = posDp,
                            hingeThicknessDp = thicknessDp,
                            isSeparating = fold.isSeparating,
                            hingeStartDp = startDp,
                            hingeEndDp = endDp,
                            featureState = featureState,
                            isOccluded = isOccluded
                        )
                    } else {
                        HingeTelemetry()
                    }
                }
        }
    }

    return remember(widthDp, heightDp, fontScale, isLandscape, hingeTelemetry, derivedWidthClass) {
        computeAdaptiveLayoutState(
            widthDp = widthDp,
            heightDp = heightDp,
            fontScale = fontScale,
            isLandscape = isLandscape,
            hinge = hingeTelemetry,
            overrideWidthClass = derivedWidthClass
        )
    }
}

/**
 * PostureSplitLayout splits content across a horizontal fold in Tabletop/Flex posture
 * or across a vertical fold in Book / Dual-Screen posture, avoiding the hinge zone completely.
 */
@Composable
fun PostureSplitLayout(
    modifier: Modifier = Modifier,
    adaptiveLayout: AdaptiveLayoutState = LocalAdaptiveLayout.current,
    primaryContent: @Composable () -> Unit,
    secondaryContent: @Composable () -> Unit
) {
    if (adaptiveLayout.isTabletop && adaptiveLayout.hinge.hasHinge) {
        Column(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(adaptiveLayout.topPaneHeightDp)
            ) {
                primaryContent()
            }
            if (adaptiveLayout.hinge.hingeThicknessDp > 0.dp) {
                Spacer(modifier = Modifier.height(adaptiveLayout.hinge.hingeThicknessDp))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                secondaryContent()
            }
        }
    } else if ((adaptiveLayout.isBook || adaptiveLayout.isDualScreenSpan) && adaptiveLayout.hinge.hasHinge) {
        Row(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(adaptiveLayout.leftPaneWidthDp)
            ) {
                primaryContent()
            }
            if (adaptiveLayout.hinge.hingeThicknessDp > 0.dp) {
                Spacer(modifier = Modifier.width(adaptiveLayout.hinge.hingeThicknessDp))
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(1f)
            ) {
                secondaryContent()
            }
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                primaryContent()
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                secondaryContent()
            }
        }
    }
}
