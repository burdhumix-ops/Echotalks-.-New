package co.znxdnd.echotalk.weather

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.weather.LivingCompanionCueAdapter
import co.znxdnd.echotalk.companion.weather.ReactionPlayer
import co.znxdnd.echotalk.companion.weather.pickReachTarget
import co.znxdnd.echotalk.companion.weather.reactionPlan
import co.znxdnd.echotalk.companion.weather.varyPlan
import co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder
import co.znxdnd.echotalk.ui.motion.isBatterySaverOn
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion
import kotlinx.coroutines.awaitCancellation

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
    val companionController = remember(context) { LivingCompanionController.getInstance(context) }
    val companionCueAdapter = remember(companionController) {
        LivingCompanionCueAdapter(companionController)
    }
    companionCueAdapter.batterySaver = batterySaverOn
    val reactionPlayer = remember(coroutineScope, companionCueAdapter) {
        ReactionPlayer(scope = coroutineScope, sink = companionCueAdapter)
    }

    var areaSize by remember { mutableStateOf(Size.Zero) }
    var lastMsgId by remember(roomId) { mutableStateOf("init") }
    var activeKind by remember(roomId) { mutableStateOf<WeatherKind?>(null) }
    var budgetScale by remember { mutableFloatStateOf(1f) }
    val governor = remember { FrameGovernor { budgetScale = it } }
    var knownIds by remember(roomId) { mutableStateOf(initialMessageIds) }

    val weatherController = remember(roomId, coroutineScope) {
        WeatherEffectController(
            scope = coroutineScope,
            onPlay = { kind ->
                activeKind = kind
                if (weatherPrefs.companionReacts) {
                    val target = if (areaSize.width > 0f && areaSize.height > 0f) {
                        pickReachTarget(areaSize, emptyList())
                    } else null
                    val plan = varyPlan(reactionPlan(kind, target), lastMsgId)
                    reactionPlayer.play(
                        plan = plan,
                        reduceMotion = reduceMotion,
                        batterySaver = batterySaverOn
                    )
                }
            },
            onStop = {
                activeKind = null
                reactionPlayer.cancel()
            }
        )
    }

    LaunchedEffect(latestMessageId, weatherPrefs) {
        val msgId = latestMessageId ?: return@LaunchedEffect
        val text = latestMessageText ?: return@LaunchedEffect
        if (msgId !in knownIds) {
            knownIds = knownIds + msgId
            lastMsgId = msgId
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
                weatherController.cancel()
                reactionPlayer.cancel()
            }
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { areaSize = Size(it.width.toFloat(), it.height.toFloat()) }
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
                onFrameDtMs = { governor.onFrame(it) },
                modifier = Modifier.fillMaxSize()
            )
        }
        content()
    }
}
