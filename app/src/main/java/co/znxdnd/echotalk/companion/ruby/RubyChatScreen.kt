package co.znxdnd.echotalk.companion.ruby

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import co.znxdnd.echotalk.ui.motion.isBatterySaverOn
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion
import co.znxdnd.echotalk.weather.EffectIntensity
import co.znxdnd.echotalk.weather.FrameGovernor
import co.znxdnd.echotalk.weather.RainVariant
import co.znxdnd.echotalk.weather.WeatherEffectController
import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.WeatherOverlay
import co.znxdnd.echotalk.weather.deviceTier
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import co.znxdnd.echotalk.media.MusicPlaybackManager
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/**
 * Full-screen local chat view for Ruby (Companion, age 24).
 * 160dp Ruby3DView header, Companion badge, quick replies, 1-2s typing indicator,
 * safety help card, replayable notebook, and Chapter 6 on-device memory card.
 */
@Composable
fun RubyChatScreen(
    onBack: () -> Unit,
    onOpenSafetyCenter: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val systemReduceMotion = rememberReduceMotion()
    val batterySaver = remember(context) { isBatterySaverOn(context) }
    val weatherTier = remember(context) { deviceTier(context) }
    val todayKey = remember { LocalDate.now().toString() }
    val currentHour = remember { LocalTime.now().hour }

    var state by remember { mutableStateOf(RubyPrefsStore.load(context)) }
    var inputText by remember { mutableStateOf("") }
    var isTyping by remember { mutableStateOf(false) }
    var activeBodyAction by remember { mutableStateOf("Idle") }
    var activeEarAction by remember { mutableStateOf("EarPerk") }
    var smileOpen by remember { mutableStateOf(true) }
    var activeCompanionEvent by remember { mutableStateOf(RubyCompanionEvent.IDLE) }
    var companionEventToken by remember { mutableStateOf(0L) }
    var showNotebook by remember { mutableStateOf(false) }
    var memoryCardMessage by remember { mutableStateOf<String?>(null) }
    var activeWeatherKind by remember { mutableStateOf<WeatherKind?>(null) }
    var weatherBudgetScale by remember { mutableFloatStateOf(1f) }
    val weatherGovernor = remember { FrameGovernor { weatherBudgetScale = it } }
    var rubyStageWidthPx by remember { mutableFloatStateOf(0f) }
    var rubyRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rubyRootSize by remember { mutableStateOf(Size.Zero) }
    var rubyStageRectInRoot by remember { mutableStateOf<Rect?>(null) }
    var rubyComposerRectInRoot by remember { mutableStateOf<Rect?>(null) }
    var rubyOffsetXTarget by remember { mutableFloatStateOf(0f) }
    var rubyHopYDpTarget by remember { mutableFloatStateOf(0f) }
    var catchBurstSeq by remember { mutableLongStateOf(0L) }
    var catchBurstEvent by remember { mutableStateOf<Pair<Long, Offset>?>(null) }
    var puddleSplashSeq by remember { mutableLongStateOf(0L) }
    val puddleSplashEvents = remember { mutableStateListOf<Pair<Long, Float>>() }
    var rainTriggerCount by remember { mutableIntStateOf(0) }
    var rainSessionId by remember { mutableLongStateOf(0L) }
    var activeRainVariant by remember { mutableStateOf(RainVariant.CAR_WINDSHIELD) }
    var puddleOnlyAftermath by remember { mutableStateOf(false) }
    var puddleAftermathJob by remember { mutableStateOf<Job?>(null) }
    var lastSentTextForWeather by remember { mutableStateOf("") }
    var weatherPlayJob by remember { mutableStateOf<Job?>(null) }
    val listState = rememberLazyListState()

    val musicState by MusicPlaybackManager.getInstance().playbackState.collectAsState()
    val effectiveReduceMotion = state.settings.reduceMotionFollowsSystem && systemReduceMotion
    val currentMood = remember(currentHour, state.energy) {
        RubyLogic.effectiveMood(currentHour, state.energy)
    }
    val currentChapter = remember(state.points) { RubyStory.currentChapter(state.points) }

    val animatedOffsetXFraction by animateFloatAsState(
        targetValue = if (effectiveReduceMotion) 0f else rubyOffsetXTarget,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "rubyWeatherOffsetX"
    )
    val animatedHopYDp by animateFloatAsState(
        targetValue = if (effectiveReduceMotion) 0f else rubyHopYDpTarget,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "rubyWeatherHopY"
    )

    val weatherController = remember(scope) {
        WeatherEffectController(
            scope = scope,
            onPlay = { kind ->
                puddleAftermathJob?.cancel()
                puddleAftermathJob = null
                puddleOnlyAftermath = false
                if (kind == WeatherKind.RAIN) {
                    activeRainVariant = RainVariant.pickForTrigger(lastSentTextForWeather, rainTriggerCount)
                    rainTriggerCount += 1
                    rainSessionId += 1L
                    puddleSplashEvents.clear()
                }
                activeWeatherKind = kind
                catchBurstEvent = null
                weatherPlayJob?.cancel()
                weatherPlayJob = scope.launch {
                    val steps = RubyWeatherPlay.plan(
                        kind = kind,
                        reduceMotion = effectiveReduceMotion,
                        batterySaver = batterySaver,
                        rainVariant = activeRainVariant
                    )
                    try {
                        for (step in steps) {
                            activeBodyAction = step.bodyAction
                            activeEarAction = step.earAction
                            smileOpen = step.smileOpen
                            activeCompanionEvent = step.event
                            companionEventToken += 1L
                            rubyOffsetXTarget = step.offsetXFraction
                            rubyHopYDpTarget = step.offsetYDp
                            if (step.emitCatchSparkle && !effectiveReduceMotion) {
                                catchBurstSeq += 1L
                                catchBurstEvent = catchBurstSeq to Offset(
                                    x = (0.5f + step.offsetXFraction * 0.9f).coerceIn(0.14f, 0.86f),
                                    y = step.sparkleNormalizedY.coerceIn(0.12f, 0.34f)
                                )
                            }
                            if (step.emitPuddleSplash && !effectiveReduceMotion) {
                                puddleSplashSeq += 1L
                                if (puddleSplashEvents.size > 12) puddleSplashEvents.removeAt(0)
                                puddleSplashEvents.add(puddleSplashSeq to step.puddleSplashX)
                            }
                            delay(step.holdMs)
                        }
                    } finally {
                        rubyOffsetXTarget = 0f
                        rubyHopYDpTarget = 0f
                    }
                }
            },
            onStop = {
                val stoppedKind = activeWeatherKind
                weatherPlayJob?.cancel()
                weatherPlayJob = null
                if (stoppedKind == WeatherKind.RAIN && !effectiveReduceMotion && !batterySaver) {
                    puddleAftermathJob?.cancel()
                    puddleOnlyAftermath = true
                    puddleAftermathJob = scope.launch {
                        val aftermathSteps = RubyWeatherPlay.rainPuddleAftermathPlan(
                            reduceMotion = effectiveReduceMotion,
                            batterySaver = batterySaver
                        )
                        try {
                            for (step in aftermathSteps) {
                                activeBodyAction = step.bodyAction
                                activeEarAction = step.earAction
                                smileOpen = step.smileOpen
                                activeCompanionEvent = step.event
                                companionEventToken += 1L
                                rubyOffsetXTarget = step.offsetXFraction
                                rubyHopYDpTarget = step.offsetYDp
                                if (step.emitPuddleSplash) {
                                    puddleSplashSeq += 1L
                                    if (puddleSplashEvents.size > 12) puddleSplashEvents.removeAt(0)
                                    puddleSplashEvents.add(puddleSplashSeq to step.puddleSplashX)
                                }
                                delay(step.holdMs)
                            }
                            delay(1_800L)
                        } finally {
                            puddleOnlyAftermath = false
                            activeWeatherKind = null
                            puddleSplashEvents.clear()
                            rubyOffsetXTarget = 0f
                            rubyHopYDpTarget = 0f
                        }
                    }
                } else {
                    puddleOnlyAftermath = false
                    activeWeatherKind = null
                    catchBurstEvent = null
                    puddleSplashEvents.clear()
                    rubyOffsetXTarget = 0f
                    rubyHopYDpTarget = 0f
                }
            }
        )
    }

    LaunchedEffect(lifecycleOwner, weatherController) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                awaitCancellation()
            } finally {
                puddleAftermathJob?.cancel()
                puddleAftermathJob = null
                puddleOnlyAftermath = false
                activeWeatherKind = null
                puddleSplashEvents.clear()
                weatherController.cancel()
                weatherPlayJob?.cancel()
                weatherPlayJob = null
                rubyOffsetXTarget = 0f
                rubyHopYDpTarget = 0f
            }
        }
    }

    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        val nowMs = System.currentTimeMillis()
        val recoveredEnergy = if (state.lastClosedEpochMs > 0L) {
            RubyLogic.recoverEnergyWhileClosed(state.energy, nowMs - state.lastClosedEpochMs)
        } else state.energy
        val next = RubyPointsEngine.applyEvent(
            state.copy(energy = recoveredEnergy),
            RubyPointEvent.DAILY_OPEN,
            todayKey
        )
        state = next
        RubyPrefsStore.save(context, next)
    }

    LaunchedEffect(state.chatHistory.size, isTyping) {
        val total = state.chatHistory.size + if (isTyping) 1 else 0
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    fun sendMessage(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty() || isTyping) return
        val userMsg = RubyChatEntry(UUID.randomUUID().toString(), true, clean, System.currentTimeMillis())
        val updatedWithUser = state.copy(chatHistory = state.chatHistory + userMsg)
        state = updatedWithUser
        RubyPrefsStore.save(context, updatedWithUser)
        inputText = ""
        isTyping = true
        if (state.settings.weatherNotes) {
            lastSentTextForWeather = clean
            weatherController.onNewMessage(
                messageId = userMsg.id,
                text = clean,
                enabled = WeatherKind.entries.toSet(),
                arrivedNow = true
            )
        }
        scope.launch {
            try {
                delay(1_200L)
                val isTrackPlaying = runCatching {
                    co.znxdnd.echotalk.media.MusicPlaybackManager.getInstance().playbackState.value.isPlaying
                }.getOrDefault(false)
                val reply = RubyChatEngine.reply(clean, state, currentMood, isMusicPlaying = isTrackPlaying)
                val nextSceneId = if (reply.pointEvent == RubyPointEvent.SCENE_COMPLETE) {
                    RubyStory.nextUnreadScene(state.points, state.completedScenes)?.id.orEmpty()
                } else ""
                val songId = if (reply.pointEvent == RubyPointEvent.SONG) "echo_hill_vinyl_1" else ""
                val energyNext = RubyLogic.consumeActionEnergy(state.energy)
                var nextState = state.copy(
                    energy = energyNext,
                    chatHistory = state.chatHistory + RubyChatEntry(
                        id = UUID.randomUUID().toString(),
                        fromUser = false,
                        text = reply.text,
                        timestampMs = System.currentTimeMillis(),
                        showSafetyHelp = reply.showSafetyHelp
                    )
                )
                reply.pointEvent?.let { evt ->
                    nextState = RubyPointsEngine.applyEvent(nextState, evt, todayKey, itemId = nextSceneId.ifBlank { songId })
                }
                val weatherDanceActive = reply.intent == RubyIntent.WEATHER && weatherPlayJob?.isActive == true
                if (!weatherDanceActive) {
                    activeBodyAction = reply.bodyAction
                    activeEarAction = reply.earAction
                    smileOpen = reply.smileOpen
                    activeCompanionEvent = when (reply.intent) {
                        RubyIntent.GREETING, RubyIntent.THANKS -> RubyCompanionEvent.POSITIVE_COMPANION_REACTION
                        RubyIntent.ONLY_FRIEND -> RubyCompanionEvent.SHY_REACTION
                        RubyIntent.MUSIC -> RubyCompanionEvent.PLAYFUL_INTERACTION
                        RubyIntent.WEATHER, RubyIntent.NOTEBOOK -> RubyCompanionEvent.CURIOUS_LOOK
                        RubyIntent.STORY -> RubyCompanionEvent.TALKING_PULSE
                        RubyIntent.SAFETY_CRISIS -> RubyCompanionEvent.CALM_RESET
                        else -> RubyCompanionEvent.HAPPY_REACTION
                    }
                    companionEventToken += 1L
                }
                state = nextState
                RubyPrefsStore.save(context, nextState)
                if (reply.openNotebook) showNotebook = true
            } finally {
                isTyping = false
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize().testTag("ruby_chat_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { rubyRootSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .onGloballyPositioned { coords -> rubyRootOrigin = coords.boundsInRoot().topLeft }
        ) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("ruby_chat_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(RubySpec.NAME, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = RubySpec.LABEL,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${currentMood.label} · Ch ${currentChapter.number} · ${state.points}/${RubyPointsEngine.MAX_POINTS} pts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showNotebook = true }, modifier = Modifier.testTag("ruby_notebook_button")) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "Open Ruby notebook")
                }
            }

            // 160dp Ruby 3D View header (with playful weather dash & hop translation)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(RubySpec.CHAT_HEADER_DP.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .onSizeChanged { rubyStageWidthPx = it.width.toFloat() }
                    .onGloballyPositioned { coords -> rubyStageRectInRoot = coords.boundsInRoot() },
                contentAlignment = Alignment.Center
            ) {
                Ruby3DView(
                    bodyAction = activeBodyAction,
                    earAction = activeEarAction,
                    smileOpen = smileOpen,
                    companionEvent = activeCompanionEvent,
                    eventToken = companionEventToken,
                    reducedMotion = effectiveReduceMotion,
                    batterySaver = batterySaver,
                    surface = RubyRenderSurface.CHAT,
                    isTalking = isTyping,
                    isMusicPlaying = musicState.isPlaying,
                    onTapWave = {
                        activeBodyAction = "Wave"
                        activeEarAction = "EarPerk"
                        smileOpen = true
                        activeCompanionEvent = RubyCompanionEvent.TAP_WAVE
                        companionEventToken += 1L
                    },
                    onHeadPat = {
                        activeBodyAction = "Hop"
                        activeEarAction = "EarFlutter"
                        smileOpen = true
                        activeCompanionEvent = RubyCompanionEvent.HAPPY_REACTION
                        companionEventToken += 1L
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = rubyStageWidthPx * animatedOffsetXFraction
                            translationY = with(density) { animatedHopYDp.dp.toPx() }
                        }
                )
            }

            // Messages list
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.chatHistory.isEmpty()) {
                    item(key = "ruby_intro") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = RubyStory.INTRO_LORE,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                items(state.chatHistory, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                    ) {
                        Column(horizontalAlignment = if (msg.fromUser) Alignment.End else Alignment.Start) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (msg.fromUser) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (msg.fromUser) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                            if (msg.showSafetyHelp) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = { onOpenSafetyCenter?.invoke() },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("ruby_safety_help_button")
                                ) {
                                    Icon(Icons.Default.HealthAndSafety, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open Safety Center")
                                }
                            }
                        }
                    }
                }
                if (isTyping) {
                    item(key = "ruby_typing") { RubyTypingDots() }
                }
            }

            // Quick reply chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(RubyChatEngine.quickReplyChips) { chip ->
                    AssistChip(
                        onClick = { sendMessage(chip) },
                        label = { Text(chip) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            // Input row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .onGloballyPositioned { coords -> rubyComposerRectInRoot = coords.boundsInRoot() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Say something to Ruby...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("ruby_chat_input")
                )
                IconButton(
                    onClick = { sendMessage(inputText) },
                    enabled = inputText.isNotBlank() && !isTyping,
                    modifier = Modifier.testTag("ruby_chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
                }
            }
            }
            if (activeWeatherKind != null && state.settings.weatherNotes) {
                val rootW = rubyRootSize.width
                val rootH = rubyRootSize.height
                val composerRectNorm = if (rootW > 1f && rootH > 1f && rubyComposerRectInRoot != null) {
                    val r = rubyComposerRectInRoot!!
                    Rect(
                        left = ((r.left - rubyRootOrigin.x) / rootW).coerceIn(0.02f, 0.35f),
                        top = ((r.top - rubyRootOrigin.y) / rootH).coerceIn(0.60f, 0.994f),
                        right = ((r.right - rubyRootOrigin.x) / rootW).coerceIn(0.65f, 0.98f),
                        bottom = ((r.bottom - rubyRootOrigin.y) / rootH).coerceIn(0.65f, 1.0f)
                    )
                } else {
                    Rect(0.04f, 0.90f, 0.96f, 0.95f)
                }
                val stageRectNorm = if (rootW > 1f && rootH > 1f && rubyStageRectInRoot != null) {
                    val s = rubyStageRectInRoot!!
                    Rect(
                        left = 0.06f,
                        top = ((s.top - rubyRootOrigin.y) / rootH).coerceIn(0.05f, 0.35f),
                        right = 0.94f,
                        bottom = ((s.bottom - rubyRootOrigin.y) / rootH).coerceIn(0.16f, 0.45f)
                    )
                } else {
                    Rect(0.06f, 0.12f, 0.94f, 0.30f)
                }
                WeatherOverlay(
                    kind = activeWeatherKind,
                    intensity = EffectIntensity.NORMAL,
                    reduceMotion = effectiveReduceMotion,
                    batterySaver = batterySaver,
                    tier = weatherTier,
                    budgetScale = weatherBudgetScale,
                    catchBurstEvent = catchBurstEvent,
                    rainVariant = activeRainVariant,
                    rainSessionId = rainSessionId,
                    puddleOnlyAftermath = puddleOnlyAftermath,
                    bottomBarRectNormalized = composerRectNorm,
                    puddleSplashYNormalized = stageRectNorm.bottom,
                    secondaryPuddleRectNormalized = stageRectNorm,
                    puddleSplashEvents = puddleSplashEvents.toList(),
                    onFrameDtMs = { weatherGovernor.onFrame(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showNotebook) {
        AlertDialog(
            onDismissRequest = { showNotebook = false },
            title = { Text("Echo Hill Notebook") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 320.dp)) {
                    items(RubyStory.unlockedChapters(state.points), key = { it.number }) { ch ->
                        Column {
                            Text("Chapter ${ch.number}: ${ch.title}", fontWeight = FontWeight.Bold)
                            ch.scenes.forEach { sc ->
                                TextButton(
                                    onClick = {
                                        activeBodyAction = sc.action
                                        activeEarAction = sc.earAction
                                        smileOpen = true
                                        val next = RubyPointsEngine.applyEvent(state, RubyPointEvent.SCENE_COMPLETE, todayKey, sc.id)
                                        state = next
                                        RubyPrefsStore.save(context, next)
                                        showNotebook = false
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text("${sc.title}${if (sc.id in state.completedScenes) " (saved)" else ""}")
                                }
                            }
                        }
                    }
                    if (state.points >= RubyPointsEngine.MAX_POINTS) {
                        item(key = "chapter6_card") {
                            Button(
                                onClick = {
                                    val bmp = RubyStory.createChapter6MemoryCardBitmap(state.points, state.completedScenes.size)
                                    memoryCardMessage = "Memory card prepared locally (${bmp.width}x${bmp.height}px)."
                                    bmp.recycle()
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text("Create Chapter 6 Memory Card") }
                            memoryCardMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotebook = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
            }
        )
    }
}

@Composable
private fun RubyTypingDots() {
    var activeDot by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(320L)
            activeDot = (activeDot + 1) % 3
        }
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.testTag("ruby_typing_indicator")
    ) {
        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { idx ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (idx == activeDot) 1f else 0.35f)
                        )
                )
            }
        }
    }
}
