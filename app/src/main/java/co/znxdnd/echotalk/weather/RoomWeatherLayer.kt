package co.znxdnd.echotalk.weather

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.physics.SurfaceRegistry
import co.znxdnd.echotalk.companion.weather.LivingCompanionCueAdapter
import co.znxdnd.echotalk.companion.weather.ReactionPlayer
import co.znxdnd.echotalk.companion.weather.pickReachTarget
import co.znxdnd.echotalk.companion.weather.rainPuddleAftermathPlan
import co.znxdnd.echotalk.companion.weather.reactionPlan
import co.znxdnd.echotalk.companion.weather.varyPlan
import co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder
import co.znxdnd.echotalk.ui.motion.isBatterySaverOn
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Subtle, lifecycle-aware weather overlay and Aiden reaction host for Room chat timelines.
 * Always keeps intensity gentle (LOW) and never consumes pointer events.
 */
@Composable
fun RoomWeatherLayer(
    roomId: String,
    latestMessageId: String?,
    latestMessageText: String?,
    initialMessageIds: Set<String>,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val weatherPrefs by CustomizationStateHolder.weatherPrefs.collectAsStateWithLifecycle()
    val reduceMotion = rememberReduceMotion()
    val batterySaverOn = remember(context) { isBatterySaverOn(context) }
    val tier = remember(context) { deviceTier(context) }
    var catchBurstSeq by remember { mutableLongStateOf(0L) }
    var catchBurstEvent by remember(roomId) { mutableStateOf<Pair<Long, Offset>?>(null) }
    var puddleSplashSeq by remember { mutableLongStateOf(0L) }
    val puddleSplashEvents = remember(roomId) { mutableStateListOf<Pair<Long, Float>>() }
    var rainTriggerCount by remember(roomId) { mutableIntStateOf(0) }
    var rainSessionId by remember(roomId) { mutableLongStateOf(0L) }
    var activeRainVariant by remember(roomId) { mutableStateOf(RainVariant.CAR_WINDSHIELD) }
    var puddleOnlyAftermath by remember(roomId) { mutableStateOf(false) }
    var puddleAftermathJob by remember(roomId) { mutableStateOf<Job?>(null) }
    var latestMsgTextSnapshot by remember(roomId) { mutableStateOf("") }

    val companionController = remember(context) { LivingCompanionController.getInstance(context) }
    val companionCueAdapter = remember(companionController, roomId) {
        LivingCompanionCueAdapter(
            controller = companionController,
            onCatchSparkle = { normPos ->
                catchBurstSeq += 1L
                catchBurstEvent = catchBurstSeq to normPos
            },
            onPuddleSplash = { normX ->
                puddleSplashSeq += 1L
                if (puddleSplashEvents.size > 12) puddleSplashEvents.removeAt(0)
                puddleSplashEvents.add(puddleSplashSeq to normX)
            }
        )
    }
    companionCueAdapter.batterySaver = batterySaverOn
    val reactionPlayer = remember(coroutineScope, companionCueAdapter) {
        ReactionPlayer(scope = coroutineScope, sink = companionCueAdapter)
    }

    var areaSize by remember { mutableStateOf(Size.Zero) }
    var areaOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var lastMsgId by remember(roomId) { mutableStateOf("init") }
    var activeKind by remember(roomId) { mutableStateOf<WeatherKind?>(null) }
    var budgetScale by remember { mutableFloatStateOf(1f) }
    val governor = remember { FrameGovernor { budgetScale = it } }
    var knownIds by remember(roomId) { mutableStateOf(initialMessageIds) }

    val weatherController = remember(roomId, coroutineScope) {
        WeatherEffectController(
            scope = coroutineScope,
            onPlay = { kind ->
                puddleAftermathJob?.cancel()
                puddleAftermathJob = null
                puddleOnlyAftermath = false
                if (kind == WeatherKind.RAIN) {
                    activeRainVariant = RainVariant.pickForTrigger(latestMsgTextSnapshot, rainTriggerCount)
                    rainTriggerCount += 1
                    rainSessionId += 1L
                    puddleSplashEvents.clear()
                }
                activeKind = kind
                catchBurstEvent = null
                if (weatherPrefs.companionReacts) {
                    val target = if (areaSize.width > 0f && areaSize.height > 0f) {
                        pickReachTarget(areaSize, emptyList())
                    } else null
                    val normTarget = if (target != null && areaSize.width > 0f && areaSize.height > 0f) {
                        Offset(
                            (target.x / areaSize.width).coerceIn(0.14f, 0.86f),
                            (target.y / areaSize.height).coerceIn(0.24f, 0.78f)
                        )
                    } else {
                        Offset(0.5f, 0.62f)
                    }
                    companionCueAdapter.lastTargetNormalized = normTarget
                    val plan = varyPlan(reactionPlan(kind, target, normTarget), lastMsgId)
                    reactionPlayer.play(
                        plan = plan,
                        reduceMotion = reduceMotion,
                        batterySaver = batterySaverOn
                    )
                }
            },
            onStop = {
                val stoppedKind = activeKind
                if (stoppedKind == WeatherKind.RAIN && !reduceMotion && !(batterySaverOn && weatherPrefs.pauseInBatterySaver)) {
                    puddleAftermathJob?.cancel()
                    puddleOnlyAftermath = true
                    puddleAftermathJob = coroutineScope.launch {
                        if (weatherPrefs.companionReacts) {
                            val puddleX = companionController.uiState.value.anchorNormalizedX.coerceIn(0.22f, 0.78f)
                            reactionPlayer.play(
                                plan = varyPlan(rainPuddleAftermathPlan(puddleX), "${lastMsgId}_puddle"),
                                reduceMotion = reduceMotion,
                                batterySaver = batterySaverOn
                            )
                        }
                        delay(5_400L)
                        puddleOnlyAftermath = false
                        activeKind = null
                        puddleSplashEvents.clear()
                        reactionPlayer.cancel()
                    }
                } else {
                    puddleOnlyAftermath = false
                    activeKind = null
                    puddleSplashEvents.clear()
                    reactionPlayer.cancel()
                }
            }
        )
    }

    LaunchedEffect(latestMessageId, weatherPrefs) {
        val msgId = latestMessageId ?: return@LaunchedEffect
        val text = latestMessageText ?: return@LaunchedEffect
        if (msgId !in knownIds) {
            knownIds = knownIds + msgId
            lastMsgId = msgId
            latestMsgTextSnapshot = text
            if (!(batterySaverOn && weatherPrefs.pauseInBatterySaver)) {
                weatherController.onNewMessage(
                    messageId = msgId,
                    text = text,
                    enabled = weatherPrefs.enabledKinds(),
                    arrivedNow = true
                )
            }
        }
    }

    LaunchedEffect(lifecycleOwner, weatherController, reactionPlayer) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                awaitCancellation()
            } finally {
                puddleAftermathJob?.cancel()
                puddleAftermathJob = null
                puddleOnlyAftermath = false
                activeKind = null
                weatherController.cancel()
                reactionPlayer.cancel()
            }
        }
    }

    val surfaceSnapshot = if (activeKind == WeatherKind.RAIN) {
        val rawSurfaces = SurfaceRegistry.instance.getAllSurfaces().map { it.id to it.bounds }
        extractNormalizedRainSurfaces(
            rawSurfaceBounds = rawSurfaces,
            overlayOriginInRoot = areaOriginInRoot,
            overlaySize = areaSize,
            bottomBarSurfaceId = "room_composer_box_surface"
        )
    } else {
        RainUiSurfaceSnapshot(emptyList(), null)
    }

    Box(
        modifier = modifier
            .onSizeChanged { areaSize = Size(it.width.toFloat(), it.height.toFloat()) }
            .onGloballyPositioned { coords -> areaOriginInRoot = coords.boundsInRoot().topLeft }
            .pointerInput(reactionPlayer) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press) {
                            reactionPlayer.interrupt()
                        }
                    }
                }
            }
    ) {
        if (activeKind != null && !(batterySaverOn && weatherPrefs.pauseInBatterySaver)) {
            WeatherOverlay(
                kind = activeKind,
                intensity = EffectIntensity.LOW,
                reduceMotion = reduceMotion,
                batterySaver = batterySaverOn,
                tier = tier,
                budgetScale = budgetScale.coerceAtMost(0.75f),
                catchBurstEvent = catchBurstEvent,
                rainVariant = activeRainVariant,
                rainSessionId = rainSessionId,
                puddleOnlyAftermath = puddleOnlyAftermath,
                uiObstaclesNormalized = surfaceSnapshot.obstacles,
                bottomBarRectNormalized = surfaceSnapshot.bottomBarRect,
                surfaceSnapshotProvider = {
                    val rawSurfaces = SurfaceRegistry.instance.getAllSurfaces().map { it.id to it.bounds }
                    extractNormalizedRainSurfaces(
                        rawSurfaceBounds = rawSurfaces,
                        overlayOriginInRoot = areaOriginInRoot,
                        overlaySize = areaSize,
                        bottomBarSurfaceId = "room_composer_box_surface"
                    )
                },
                puddleSplashEvents = puddleSplashEvents.toList(),
                onFrameDtMs = { governor.onFrame(it) },
                modifier = Modifier.fillMaxSize()
            )
        }
        content()
    }
}
