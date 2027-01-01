package co.znxdnd.echotalk.ui.screens.dms

import android.content.Context
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import co.znxdnd.echotalk.ai.GeminiChatService
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.physics.SurfaceRegistry
import co.znxdnd.echotalk.companion.weather.LivingCompanionCueAdapter
import co.znxdnd.echotalk.companion.weather.ReactionPlayer
import co.znxdnd.echotalk.companion.weather.pickReachTarget
import co.znxdnd.echotalk.companion.weather.rainPuddleAftermathPlan
import co.znxdnd.echotalk.companion.weather.reactionPlan
import co.znxdnd.echotalk.companion.weather.varyPlan
import co.znxdnd.echotalk.weather.FrameGovernor
import co.znxdnd.echotalk.weather.RainUiSurfaceSnapshot
import co.znxdnd.echotalk.weather.RainVariant
import co.znxdnd.echotalk.weather.WeatherEffectController
import co.znxdnd.echotalk.weather.WeatherKind
import co.znxdnd.echotalk.weather.WeatherOverlay
import co.znxdnd.echotalk.weather.deviceTier
import co.znxdnd.echotalk.weather.extractNormalizedRainSurfaces
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import co.znxdnd.echotalk.data.chat.ChatAppearanceConfig
import co.znxdnd.echotalk.data.experience.ExperiencePart4Store
import co.znxdnd.echotalk.data.experience.MessageMoodTag
import co.znxdnd.echotalk.data.experience.Part4ToggleKeys
import co.znxdnd.echotalk.data.model.ChatMessage
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.ChatBackgroundPreset
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.navigation.custom.CustomizationStateHolder
import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.translation.OfflineTranslationManager
import co.znxdnd.echotalk.translation.SharedLiveTranslationCache
import co.znxdnd.echotalk.translation.TranslationLine
import co.znxdnd.echotalk.translation.consumeAiTranslation
import co.znxdnd.echotalk.translation.translationKey
import co.znxdnd.echotalk.ui.components.ChatNewMessagesDivider
import co.znxdnd.echotalk.ui.components.EchoAnimations
import co.znxdnd.echotalk.ui.components.EchoConfirmationController
import co.znxdnd.echotalk.ui.components.EchoConfirmationSnackbarHost
import co.znxdnd.echotalk.ui.components.JumpToLatestButton
import co.znxdnd.echotalk.ui.components.TelegramChatBubble
import co.znxdnd.echotalk.ui.components.TelegramDateDivider
import co.znxdnd.echotalk.ui.components.TelegramDustDisintegrator
import co.znxdnd.echotalk.ui.components.part4.PrivateAnniversaryCard
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import co.znxdnd.echotalk.ui.components.viewportFadeIn
import co.znxdnd.echotalk.ui.motion.isBatterySaverOn
import co.znxdnd.echotalk.ui.motion.rememberReduceMotion
import co.znxdnd.echotalk.utils.EchoHapticManager
import co.znxdnd.echotalk.utils.MessageGroupingItem
import co.znxdnd.echotalk.audio.SoundEffectManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch

@Composable
fun DmConversationMessageList(
    modifier: Modifier = Modifier,
    context: Context,
    view: View,
    weatherLifecycleOwner: LifecycleOwner,
    activePartnerRef: User,
    currentUser: User,
    dmSyncConvId: String,
    partnerThreadRef: List<ChatMessage>,
    displayedMessages: List<ChatMessage>,
    timelineItems: List<MessageGroupingItem>,
    listState: LazyListState,
    lastReadMessageId: String?,
    dmChatSearchQuery: String,
    hasMoreOlderDms: Boolean,
    isLoadingOlderDms: Boolean,
    onLoadOlderDms: () -> Unit,
    chatBackground: ChatBackgroundPreset,
    isAuroraPulse: Boolean,
    activeBubbleColor: Color,
    chatAppearance: ChatAppearanceConfig,
    isPageTranslationOn: Boolean,
    entitlements: Entitlements,
    offlineTranslator: OfflineTranslationManager,
    aiService: GeminiChatService?,
    onShowAiQuotaDialog: () -> Unit,
    translatedCache: MutableMap<String, String>,
    dissolvingMessageIds: MutableList<String>,
    currentPinnedIds: Set<String>,
    currentBookmarkedIds: Set<String>,
    part4Toggles: Map<String, Boolean>,
    moodTags: Map<String, MessageMoodTag>,
    highlightedMessageId: String?,
    isNearBottom: Boolean,
    unreadWhileScrolledUp: Int,
    onResetUnreadWhileScrolledUp: () -> Unit,
    repository: EchoTalkRepository,
    snackbarHostState: SnackbarHostState,
    confirmationController: EchoConfirmationController,
    coroutineScope: CoroutineScope,
    onLongPressMessage: (ChatMessage) -> Unit,
    onOpenViewOnce: (ChatMessage) -> Unit,
    onOpenMediaLightbox: (ChatMessage) -> Unit,
    onLaunchGameChallenge: (String, String) -> Unit,
    onReactionLimitReached: (Int, Int) -> Unit,
    onSendError: (String?) -> Unit,
    onJumpToMessage: (String) -> Unit,
    onStickerPackTap: ((String) -> Unit)? = null
) {
    val weatherPrefs by CustomizationStateHolder.weatherPrefs.collectAsStateWithLifecycle()
    val reduceMotionWeather = rememberReduceMotion()
    val batterySaverOn = remember(context) { isBatterySaverOn(context) }
    val weatherTier = remember(context) { deviceTier(context) }
    var catchBurstSeq by remember { mutableLongStateOf(0L) }
    var catchBurstEvent by remember(activePartnerRef.id) { mutableStateOf<Pair<Long, Offset>?>(null) }
    var puddleSplashSeq by remember { mutableLongStateOf(0L) }
    val puddleSplashEvents = remember(activePartnerRef.id) { mutableStateListOf<Pair<Long, Float>>() }
    var rainTriggerCount by remember(activePartnerRef.id) { mutableIntStateOf(0) }
    var rainSessionId by remember(activePartnerRef.id) { mutableLongStateOf(0L) }
    var activeRainVariant by remember(activePartnerRef.id) { mutableStateOf(RainVariant.CAR_WINDSHIELD) }
    var puddleOnlyAftermath by remember(activePartnerRef.id) { mutableStateOf(false) }
    var puddleAftermathJob by remember(activePartnerRef.id) { mutableStateOf<Job?>(null) }
    var lastWeatherMsgText by remember(activePartnerRef.id) { mutableStateOf("") }

    val companionController = remember(context) { LivingCompanionController.getInstance(context) }
    val companionCueAdapter = remember(companionController, activePartnerRef.id) {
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
    val drawerPrefs = remember(context) { co.znxdnd.echotalk.data.local.EmojiDrawerPreferences.getInstance(context) }
    val repoSettings by repository.settings.collectAsState()
    val quickEmoji = repoSettings.quickReactionEmoji
    var whoReactedState by remember(activePartnerRef.id) { mutableStateOf<Pair<ChatMessage, String>?>(null) }
    var messageAreaSize by remember { mutableStateOf(Size.Zero) }
    var messageAreaOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val messageBubbleBounds = remember(activePartnerRef.id) { mutableStateMapOf<String, Rect>() }
    var lastWeatherMsgId by remember(activePartnerRef.id) { mutableStateOf("init") }
    var activeWeatherKind by remember(activePartnerRef.id) { mutableStateOf<WeatherKind?>(null) }
    var weatherBudgetScale by remember { mutableFloatStateOf(1f) }
    val weatherGovernor = remember { FrameGovernor { weatherBudgetScale = it } }
    val weatherController = remember(activePartnerRef.id, coroutineScope) {
        WeatherEffectController(
            scope = coroutineScope,
            onPlay = { kind ->
                puddleAftermathJob?.cancel()
                puddleAftermathJob = null
                puddleOnlyAftermath = false
                if (kind == WeatherKind.RAIN) {
                    activeRainVariant = RainVariant.pickForTrigger(lastWeatherMsgText, rainTriggerCount)
                    rainTriggerCount += 1
                    rainSessionId += 1L
                    puddleSplashEvents.clear()
                }
                activeWeatherKind = kind
                catchBurstEvent = null
                if (weatherPrefs.companionReacts) {
                    val target = if (messageAreaSize.width > 0f && messageAreaSize.height > 0f) {
                        pickReachTarget(messageAreaSize, messageBubbleBounds.values.toList())
                    } else null
                    val normTarget = if (target != null && messageAreaSize.width > 0f && messageAreaSize.height > 0f) {
                        Offset(
                            (target.x / messageAreaSize.width).coerceIn(0.14f, 0.86f),
                            (target.y / messageAreaSize.height).coerceIn(0.24f, 0.78f)
                        )
                    } else {
                        Offset(0.5f, 0.62f)
                    }
                    companionCueAdapter.lastTargetNormalized = normTarget
                    val plan = varyPlan(reactionPlan(kind, target, normTarget), lastWeatherMsgId)
                    reactionPlayer.play(
                        plan = plan,
                        reduceMotion = reduceMotionWeather,
                        batterySaver = batterySaverOn
                    )
                }
            },
            onStop = {
                val stoppedKind = activeWeatherKind
                if (stoppedKind == WeatherKind.RAIN && !reduceMotionWeather && !(batterySaverOn && weatherPrefs.pauseInBatterySaver)) {
                    puddleAftermathJob?.cancel()
                    puddleOnlyAftermath = true
                    puddleAftermathJob = coroutineScope.launch {
                        if (weatherPrefs.companionReacts) {
                            val puddleX = companionController.uiState.value.anchorNormalizedX.coerceIn(0.22f, 0.78f)
                            reactionPlayer.play(
                                plan = varyPlan(rainPuddleAftermathPlan(puddleX), "${lastWeatherMsgId}_puddle"),
                                reduceMotion = reduceMotionWeather,
                                batterySaver = batterySaverOn
                            )
                        }
                        delay(5_400L)
                        puddleOnlyAftermath = false
                        activeWeatherKind = null
                        puddleSplashEvents.clear()
                        reactionPlayer.cancel()
                    }
                } else {
                    puddleOnlyAftermath = false
                    activeWeatherKind = null
                    puddleSplashEvents.clear()
                    reactionPlayer.cancel()
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { messageAreaSize = Size(it.width.toFloat(), it.height.toFloat()) }
            .onGloballyPositioned { coords -> messageAreaOriginInRoot = coords.boundsInRoot().topLeft }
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
        val gradientColors = chatBackground.gradientColors?.takeIf { it.size >= 2 }
        if (gradientColors != null) {
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(colors = gradientColors.map { Color(it) })
                )
            )
        } else if (chatBackground.imageUrl != null) {
            AsyncImage(
                model = rememberBoundedImageRequest(data = chatBackground.imageUrl, width = 480.dp, height = 720.dp),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (!isAuroraPulse) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0E1621)))
        }

        if (chatBackground.scrimAlpha > 0f && (!isAuroraPulse || gradientColors != null || chatBackground.imageUrl != null)) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = chatBackground.scrimAlpha)))
        }

        var knownMessageIds by remember(activePartnerRef.id) {
            mutableStateOf(partnerThreadRef.map { it.id }.toSet())
        }
        LaunchedEffect(activePartnerRef.id) {
            CustomizationStateHolder.hydrate(context) { currentUser.id }
        }
        LaunchedEffect(partnerThreadRef.lastOrNull()?.id, weatherPrefs, isPageTranslationOn, entitlements.isPremium) {
            val newest = partnerThreadRef.lastOrNull() ?: return@LaunchedEffect
            if (newest.id !in knownMessageIds) {
                knownMessageIds = knownMessageIds + newest.id
                lastWeatherMsgId = newest.id
                lastWeatherMsgText = newest.text
                val shouldPauseForBattery = batterySaverOn && weatherPrefs.pauseInBatterySaver
                if (!shouldPauseForBattery) {
                    weatherController.onNewMessage(
                        messageId = newest.id,
                        text = newest.text,
                        enabled = weatherPrefs.enabledKinds(),
                        arrivedNow = true
                    )
                }
                if (isPageTranslationOn && entitlements.isPremium &&
                    !newest.sender.equals(currentUser.name, ignoreCase = true) &&
                    newest.text.isNotBlank() &&
                    !translatedCache.containsKey(newest.id)
                ) {
                    val targetLang = java.util.Locale.getDefault().language.ifBlank { "en" }
                    val cacheKey = translationKey(targetLang, newest.text)
                    val cached = SharedLiveTranslationCache.instance.get(cacheKey)
                    if (cached != null) {
                        translatedCache[newest.id] = cached
                    } else {
                        coroutineScope.launch {
                            val res = offlineTranslator.translate(
                                text = newest.text,
                                targetLanguageCode = targetLang,
                                onlineFallback = { src, tgt ->
                                    val quota = runCatching { consumeAiTranslation() }.getOrNull()
                                    if (quota != null && !quota.allowed) {
                                        onShowAiQuotaDialog()
                                        null
                                    } else {
                                        aiService?.let { svc ->
                                            runCatching { svc.translateText("Translate to $tgt only, no notes: $src") }.getOrNull()
                                        }
                                    }
                                }
                            )
                            res.getOrNull()?.translatedText?.let { tr ->
                                SharedLiveTranslationCache.instance.put(cacheKey, tr)
                                translatedCache[newest.id] = tr
                            }
                        }
                    }
                }
            }
        }
        LaunchedEffect(weatherLifecycleOwner, weatherController, reactionPlayer) {
            weatherLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    awaitCancellation()
                } finally {
                    puddleAftermathJob?.cancel()
                    puddleAftermathJob = null
                    puddleOnlyAftermath = false
                    activeWeatherKind = null
                    weatherController.cancel()
                    reactionPlayer.cancel()
                }
            }
        }
        val dmRainSnapshot = if (activeWeatherKind == WeatherKind.RAIN) {
            val rawSurfaces = SurfaceRegistry.instance.getAllSurfaces().map { it.id to it.bounds }
            extractNormalizedRainSurfaces(
                rawSurfaceBounds = rawSurfaces,
                overlayOriginInRoot = messageAreaOriginInRoot,
                overlaySize = messageAreaSize,
                bottomBarSurfaceId = null
            )
        } else {
            RainUiSurfaceSnapshot(emptyList(), null)
        }
        val showWeatherLayer = activeWeatherKind != null && !(batterySaverOn && weatherPrefs.pauseInBatterySaver)
        if (showWeatherLayer) {
            WeatherOverlay(
                kind = activeWeatherKind,
                intensity = weatherPrefs.intensityValue(),
                reduceMotion = reduceMotionWeather,
                batterySaver = batterySaverOn,
                tier = weatherTier,
                budgetScale = weatherBudgetScale,
                catchBurstEvent = catchBurstEvent,
                rainVariant = activeRainVariant,
                rainSessionId = rainSessionId,
                puddleOnlyAftermath = puddleOnlyAftermath,
                uiObstaclesNormalized = dmRainSnapshot.obstacles,
                bottomBarRectNormalized = Rect(0.03f, 0.995f, 0.97f, 1.0f),
                surfaceSnapshotProvider = {
                    val rawSurfaces = SurfaceRegistry.instance.getAllSurfaces().map { it.id to it.bounds }
                    val snap = extractNormalizedRainSurfaces(
                        rawSurfaceBounds = rawSurfaces,
                        overlayOriginInRoot = messageAreaOriginInRoot,
                        overlaySize = messageAreaSize,
                        bottomBarSurfaceId = null
                    )
                    snap.copy(bottomBarRect = Rect(0.03f, 0.995f, 0.97f, 1.0f))
                },
                puddleSplashEvents = puddleSplashEvents.toList(),
                onFrameDtMs = { weatherGovernor.onFrame(it) },
                modifier = Modifier.fillMaxSize()
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            if (part4Toggles[Part4ToggleKeys.ANNIVERSARY_CARDS] == true && partnerThreadRef.isNotEmpty()) {
                item(key = "private_anniversary_card", contentType = "private_anniversary_card") {
                    PrivateAnniversaryCard(text = ExperiencePart4Store.buildPrivateAnniversaryText(activePartnerRef.name))
                }
            }
            if (hasMoreOlderDms) {
                item(key = "load_older_dms", contentType = "load_more") {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                        TextButton(enabled = !isLoadingOlderDms, onClick = onLoadOlderDms) {
                            Text(
                                text = if (isLoadingOlderDms) "Loading..." else "Load older messages",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                timelineItems,
                key = { _, item -> item.message.id },
                contentType = { _, item ->
                    when {
                        item.message.isMusic -> "dm_music"
                        item.message.isChallenge -> "dm_challenge"
                        !item.message.mediaUrl.isNullOrBlank() -> "dm_media"
                        else -> "dm_text"
                    }
                }
            ) { _, item ->
                val msg = item.message
                val showUnreadHere = item.message.id == lastReadMessageId && dmChatSearchQuery.isBlank()
                val isMe = msg.sender == currentUser.name
                val isDissolving = dissolvingMessageIds.contains(msg.id)
                val bubbleColor = if (isMe) activeBubbleColor else MaterialTheme.colorScheme.surfaceVariant
                val isTranslated = translatedCache.containsKey(msg.id)
                val showLiveTranslationLine = isPageTranslationOn && entitlements.isPremium && !isMe && msg.text.isNotBlank() && !msg.isMusic && !msg.isAudio && !msg.isSticker && !msg.isChallenge
                val displayedText = if (isTranslated && !showLiveTranslationLine) translatedCache[msg.id] ?: msg.text else msg.text

                val itemTopSpacing = when {
                    item.dateDividerLabel != null || showUnreadHere -> 6.dp
                    item.isFirstInGroup -> 10.dp
                    else -> 2.dp
                }

                DisposableEffect(msg.id) {
                    onDispose { messageBubbleBounds.remove(msg.id) }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = itemTopSpacing)
                        .onGloballyPositioned { coords ->
                            val r = coords.boundsInRoot()
                            val rel = Rect(
                                left = (r.left - messageAreaOriginInRoot.x - 12f).coerceAtLeast(0f),
                                top = (r.top - messageAreaOriginInRoot.y - 12f).coerceAtLeast(0f),
                                right = r.right - messageAreaOriginInRoot.x + 12f,
                                bottom = r.bottom - messageAreaOriginInRoot.y + 12f
                            )
                            messageBubbleBounds[msg.id] = rel
                        }
                        .animateItem()
                        .viewportFadeIn(key = msg.id, slideOffsetDp = 12f)
                ) {
                    item.dateDividerLabel?.let { TelegramDateDivider(text = it) }
                    if (showUnreadHere) ChatNewMessagesDivider()

                    TelegramDustDisintegrator(
                        isDissolving = isDissolving,
                        onDissolved = {
                            val deletedIdx = partnerThreadRef.indexOfFirst { it.id == msg.id }.coerceAtLeast(0)
                            repository.deleteDM(activePartnerRef.id, msg.id)
                            dissolvingMessageIds.remove(msg.id)
                            confirmationController.show(
                                message = "Message deleted.",
                                actionLabel = "Undo",
                                onAction = { repository.restoreDMMessage(activePartnerRef.id, msg, deletedIdx) }
                            )
                        }
                    ) {
                        TelegramChatBubble(
                            message = msg,
                            isMe = isMe,
                            bubbleColor = bubbleColor,
                            displayedText = displayedText,
                            onLongPress = { onLongPressMessage(msg) },
                            onTap = {
                                if (msg.isViewOnce) onOpenViewOnce(msg)
                                else {
                                    val mUrl = msg.mediaUrl
                                    val isOpenableMedia = msg.isDoodle || (!mUrl.isNullOrBlank() && (mUrl.startsWith("/") || mUrl.startsWith("http") || mUrl.startsWith("content://") || mUrl.startsWith("file://")))
                                    if (isOpenableMedia) onOpenMediaLightbox(msg)
                                }
                            },
                            onViewOnceClick = { onOpenViewOnce(msg) },
                            onLaunchGame = onLaunchGameChallenge,
                            onReactionClick = { emoji ->
                                val added = repository.toggleReactionOnDM(activePartnerRef.id, msg.id, emoji)
                                if (added) drawerPrefs.recordReactionUsed(emoji)
                                confirmationController.show(if (added) "Reaction added." else "Reaction removed.")
                            },
                            onDoubleTapQuickReact = {
                                val added = repository.toggleReactionOnDM(activePartnerRef.id, msg.id, quickEmoji)
                                if (added) drawerPrefs.recordReactionUsed(quickEmoji)
                            },
                            onReactionLongPress = { emoji ->
                                whoReactedState = msg to emoji
                            },
                            isOneToOneDm = true,
                            currentUserId = currentUser.id,
                            currentUserName = currentUser.name,
                            quickReactionEmoji = quickEmoji,
                            reactorAvatarResolver = { reactorKey ->
                                when {
                                    reactorKey == currentUser.id || reactorKey.equals(currentUser.name, ignoreCase = true) -> currentUser.avatarUrl
                                    reactorKey == activePartnerRef.id || reactorKey.equals(activePartnerRef.name, ignoreCase = true) -> activePartnerRef.avatarUrl
                                    else -> null
                                }
                            },
                            onStickerTap = { packId ->
                                if (!packId.isNullOrBlank()) {
                                    if (onStickerPackTap != null) {
                                        onStickerPackTap(packId)
                                    } else {
                                        confirmationController.show("Sticker pack: $packId")
                                    }
                                }
                            },
                            messageTextSizeSp = chatAppearance.resolvedTextSize.sp.coerceAtLeast(12f),
                            bubbleStyle = chatAppearance.resolvedBubbleStyle,
                            chatDensity = chatAppearance.resolvedDensity,
                            onRetryFailed = {
                                coroutineScope.launch {
                                    val (ok, err) = repository.retryFailedDMWithUpload(context, activePartnerRef.id, msg.id)
                                    if (ok) {
                                        EchoHapticManager.getInstance(context).performMessageSent(view)
                                        SoundEffectManager.getInstance(context).playSendMessage()
                                    } else {
                                        onSendError(err)
                                        confirmationController.show(err ?: "Something went wrong. Try again.")
                                    }
                                }
                            },
                            isFirstInGroup = item.isFirstInGroup,
                            isLastInGroup = item.isLastInGroup,
                            showMetadata = item.isLastInGroup,
                            musicConversationId = dmSyncConvId,
                            musicPartnerId = activePartnerRef.id,
                            musicPartnerName = activePartnerRef.name,
                            onReplyClick = { replyTargetId ->
                                if (!replyTargetId.isNullOrBlank()) onJumpToMessage(replyTargetId)
                            },
                            isPinned = currentPinnedIds.contains(msg.id),
                            isBookmarked = currentBookmarkedIds.contains(msg.id),
                            moodTag = if (part4Toggles[Part4ToggleKeys.MESSAGE_MOOD_TAGS] == true) moodTags[msg.id] else null,
                            modifier = if (msg.id == highlightedMessageId) {
                                Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                            } else Modifier
                        )
                    }
                    if (showLiveTranslationLine) {
                        TranslationLine(
                            translation = translatedCache[msg.id],
                            modifier = Modifier.padding(start = 12.dp, end = 48.dp, top = 2.dp)
                        )
                    }
                }
            }
        }

        JumpToLatestButton(
            visible = !isNearBottom && displayedMessages.isNotEmpty(),
            unreadCount = unreadWhileScrolledUp,
            onClick = {
                coroutineScope.launch {
                    if (displayedMessages.isNotEmpty()) {
                        val targetIdx = (displayedMessages.lastIndex + if (hasMoreOlderDms) 1 else 0).coerceAtLeast(0)
                        if (EchoAnimations.isMotionReduced()) listState.scrollToItem(targetIdx)
                        else listState.animateScrollToItem(targetIdx)
                        onResetUnreadWhileScrolledUp()
                    }
                }
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 12.dp)
        )

        EchoConfirmationSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 14.dp, vertical = 10.dp)
        )

        whoReactedState?.let { (targetMsg, targetEmoji) ->
            co.znxdnd.echotalk.ui.components.WhoReactedSheet(
                message = targetMsg,
                selectedEmoji = targetEmoji,
                usersByKey = mapOf(
                    currentUser.id to currentUser,
                    currentUser.name to currentUser,
                    activePartnerRef.id to activePartnerRef,
                    activePartnerRef.name to activePartnerRef
                ),
                currentUser = currentUser,
                onDismiss = { whoReactedState = null }
            )
        }
    }
}
