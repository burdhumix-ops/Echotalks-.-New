package co.znxdnd.echotalk.companion.ruby

import android.content.Context
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import java.util.Calendar
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.filament.Filament
import io.github.sceneview.Scene
import io.github.sceneview.math.Position
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes
import io.github.sceneview.rememberRenderer
import io.github.sceneview.rememberScene
import io.github.sceneview.rememberView
import kotlinx.coroutines.delay
import kotlin.math.abs

enum class RubyRenderSurface { CHAT, FRIENDS_LIST }

/** Resolves the frame-rate cap for Ruby's 3D view based on surface & battery saver. */
fun rubyTargetFps(surface: RubyRenderSurface, batterySaver: Boolean): Int = when {
    batterySaver -> RubySpec.FPS_BATTERY_SAVER
    surface == RubyRenderSurface.FRIENDS_LIST -> RubySpec.FPS_FRIENDS_LIST
    else -> RubySpec.FPS_CHAT
}

/** Filters body action names when reduced motion is enabled. */
fun resolveRubyBodyAction(requested: String, reducedMotion: Boolean): String =
    if (reducedMotion) "Idle" else requested

/** Returns true if reduced motion should keep a still ear pose instead of continuous ear clips. */
fun shouldAnimateEarClip(reducedMotion: Boolean): Boolean = !reducedMotion

/**
 * In-app 3D view for Ruby using SceneView 2.3.0 + Filament, driven by a single
 * coordinated RubyAnimationDirector (simplified body rig, 21 curly hair chains,
 * 3-bone soft plush horizontal fawn/animal ears, facial rig, and event-driven blush controller).
 * Falls back safely to ruby_companion_cutout or Pixar-styled RubyPixarCanvas rig when
 * running on JVM/Robolectric without native Filament JNI libs or when GLB loading fails.
 */
@Composable
fun Ruby3DView(
    bodyAction: String = "Idle",
    earAction: String = "EarPerk",
    smileOpen: Boolean = false,
    companionEvent: RubyCompanionEvent = RubyCompanionEvent.IDLE,
    eventToken: Long = 0L,
    yawAngleDeg: Float = 0f,
    reducedMotion: Boolean = false,
    batterySaver: Boolean = false,
    surface: RubyRenderSurface = RubyRenderSurface.CHAT,
    isVisible: Boolean = true,
    isTalking: Boolean = false,
    isMusicPlaying: Boolean = false,
    enableHairTouchPhysics: Boolean = surface == RubyRenderSurface.CHAT,
    onTapWave: (() -> Unit)? = null,
    onHeadPat: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }

    val director = remember { RubyAnimationDirector() }
    val coilEngine = remember { RubyCoilHairEngine() }
    var frameSnapshot by remember { mutableStateOf(director.latestFrame) }
    var spriteElapsedSec by remember { mutableStateOf(0f) }
    var meshTick by remember { mutableLongStateOf(0L) }
    var tapWhipSign by remember { mutableStateOf(1f) }
    var prevAnimState by remember { mutableStateOf(RubyAnimState.IDLE) }
    var gazeX by remember { mutableFloatStateOf(0f) }
    var gazeY by remember { mutableFloatStateOf(0f) }
    var gazeStrength by remember { mutableFloatStateOf(0f) }

    val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val effectiveBodyAction = RubyLivingMoodRules.resolveAmbientBodyAction(
        requestedAction = resolveRubyBodyAction(bodyAction, reducedMotion),
        isMusicPlaying = isMusicPlaying && !reducedMotion,
        isTalking = isTalking && !reducedMotion,
        hourOfDay = currentHour
    )

    val hasGlb = remember(context) { hasRubyAsset(context, RubySpec.GLB_ASSET_PATH) }
    val filamentAvailable = remember { canUseFilamentRuntime() }
    val canRenderGlb = hasGlb && filamentAvailable && !loadFailed

    val cutoutResId = remember(context) {
        context.resources.getIdentifier(RubySpec.CUTOUT_DRAWABLE_NAME, "drawable", context.packageName)
    }
    // Always show the 100% pixel-identical canonical image in front view.
    // Activate the 3D GLB/Filament scene only when explicitly rotated for side/back inspection.
    val useExactReferenceView = cutoutResId != 0 && abs(yawAngleDeg) <= 12f
    val useGlbScene = canRenderGlb && !useExactReferenceView
    val targetFps = remember(surface, batterySaver) { rubyTargetFps(surface, batterySaver) }
    val minFrameNanos = remember(targetFps) { 1_000_000_000L / targetFps.coerceAtLeast(1) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val fg = event.targetState.isAtLeast(Lifecycle.State.STARTED)
            isForeground = fg
            director.setPaused(!fg || !isVisible)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isVisible) {
        director.setPaused(!isVisible || !isForeground)
    }

    LaunchedEffect(effectiveBodyAction) {
        director.requestActionClip(resolveRubyBodyAction(effectiveBodyAction, reducedMotion))
    }

    LaunchedEffect(eventToken, companionEvent, isMusicPlaying, isTalking) {
        val resolvedEvent = if (eventToken > 0L || companionEvent != RubyCompanionEvent.IDLE) {
            companionEvent
        } else {
            RubyLivingMoodRules.resolveAmbientEvent(
                isMusicPlaying = isMusicPlaying && !reducedMotion,
                isTalking = isTalking && !reducedMotion,
                hourOfDay = currentHour
            )
        }
        if (resolvedEvent != RubyCompanionEvent.IDLE) {
            director.onCompanionEvent(resolvedEvent)
            if (!reducedMotion) {
                when (resolvedEvent) {
                    RubyCompanionEvent.TAP_WAVE -> {
                        coilEngine.applyWhipImpulse(0.32f * tapWhipSign, -0.22f, waveKick = 3.2f)
                        tapWhipSign = -tapWhipSign
                    }
                    RubyCompanionEvent.PLAYFUL_INTERACTION,
                    RubyCompanionEvent.HAPPY_REACTION,
                    RubyCompanionEvent.POSITIVE_COMPANION_REACTION -> {
                        coilEngine.applyWhipImpulse(0.24f * tapWhipSign, -0.28f, waveKick = 2.0f)
                        tapWhipSign = -tapWhipSign
                    }
                    RubyCompanionEvent.SURPRISED_MOMENT -> {
                        coilEngine.applyWhipImpulse(0f, -0.45f)
                    }
                    else -> Unit
                }
            }
        }
    }

    // Drive director + coil-spring hair tick loop for exact-reference mesh rig (SceneView drives onFrame when GLB is active).
    LaunchedEffect(useGlbScene, isVisible, isForeground, reducedMotion, targetFps, effectiveBodyAction) {
        if (useGlbScene) return@LaunchedEffect
        val stepMs = (1000L / targetFps.coerceAtLeast(1)).coerceAtLeast(16L)
        while (isVisible && isForeground) {
            val dtSec = stepMs / 1000f
            val nextFrame = director.step(dtSec, reducedMotion)
            if (nextFrame.state != prevAnimState && !reducedMotion) {
                when (nextFrame.state) {
                    RubyAnimState.JUMPING -> coilEngine.applyWhipImpulse(0.08f * tapWhipSign, -0.42f)
                    RubyAnimState.LANDING -> coilEngine.applyWhipImpulse(0.10f * tapWhipSign, 0.56f)
                    RubyAnimState.HAPPY -> coilEngine.applyWhipImpulse(0.18f * tapWhipSign, -0.18f)
                    RubyAnimState.SURPRISED -> coilEngine.applyWhipImpulse(0f, -0.36f)
                    else -> Unit
                }
                prevAnimState = nextFrame.state
            }
            coilEngine.step(dtSec, nextFrame, resolveRubyBodyAction(effectiveBodyAction, reducedMotion), reducedMotion)
            frameSnapshot = nextFrame
            if (reducedMotion) {
                gazeStrength = 0f
            } else {
                if (gazeStrength > 0f) {
                    gazeStrength = (gazeStrength - dtSec * 0.78f).coerceAtLeast(0f)
                }
                spriteElapsedSec += dtSec
                meshTick += 1L
            }
            delay(stepMs)
        }
    }

    fun triggerTapWave() {
        director.onCompanionEvent(RubyCompanionEvent.TAP_WAVE)
        if (!reducedMotion) {
            coilEngine.applyWhipImpulse(0.38f * tapWhipSign, -0.26f, waveKick = 3.8f)
            tapWhipSign = -tapWhipSign
        }
        onTapWave?.invoke()
    }

    fun triggerHeadPat() {
        director.onCompanionEvent(RubyCompanionEvent.HAPPY_REACTION)
        if (!reducedMotion) {
            coilEngine.applyWhipImpulse(0.22f * tapWhipSign, -0.34f, waveKick = 2.6f)
            tapWhipSign = -tapWhipSign
        }
        (onHeadPat ?: onTapWave)?.invoke()
    }

    val interactiveActive = onTapWave != null || onHeadPat != null || enableHairTouchPhysics
    val gestureModifier = if (interactiveActive) {
        Modifier.pointerInput(enableHairTouchPhysics, reducedMotion, onTapWave, onHeadPat) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val w = size.width.coerceAtLeast(1).toFloat()
                val h = size.height.coerceAtLeast(1).toFloat()
                var dragged = false
                if (enableHairTouchPhysics) {
                    val slopChange = awaitTouchSlopOrCancellation(down.id) { change, over ->
                        dragged = true
                        change.consume()
                        if (!reducedMotion) {
                            coilEngine.applyWhipImpulse(
                                (over.x / w * 2.2f).coerceIn(-1.2f, 1.2f),
                                (over.y / h * 1.8f).coerceIn(-1.0f, 1.0f)
                            )
                            gazeX = ((change.position.x / w) - 0.40f) * 2.4f
                            gazeY = ((change.position.y / h) - 0.42f) * 2.4f
                            gazeStrength = 1f
                        }
                    }
                    if (dragged && slopChange != null) {
                        drag(slopChange.id) { dragChange ->
                            val delta = dragChange.positionChange()
                            dragChange.consume()
                            if (!reducedMotion) {
                                coilEngine.applyWhipImpulse(
                                    (delta.x / w * 3.4f).coerceIn(-1.3f, 1.3f),
                                    (delta.y / h * 2.6f).coerceIn(-1.1f, 1.1f)
                                )
                                gazeX = ((dragChange.position.x / w) - 0.40f) * 2.4f
                                gazeY = ((dragChange.position.y / h) - 0.42f) * 2.4f
                                gazeStrength = 1f
                            }
                        }
                    }
                }
                if (!dragged) {
                    val nx = (down.position.x / w).coerceIn(0f, 1f)
                    val ny = (down.position.y / h).coerceIn(0f, 1f)
                    if (!reducedMotion) {
                        gazeX = (nx - 0.40f) * 2.4f
                        gazeY = (ny - 0.42f) * 2.4f
                        gazeStrength = 1f
                    }
                    if (RubyLivingMoodRules.isCrownPatZone(nx, ny)) {
                        triggerHeadPat()
                    } else {
                        triggerTapWave()
                    }
                }
            }
        }
    } else Modifier

    val rootModifier = modifier
        .semantics {
            contentDescription = "${RubySpec.NAME}, ${RubySpec.LABEL}"
            if (interactiveActive) {
                role = Role.Button
                onClick(label = "Tap Ruby to wave") {
                    triggerTapWave()
                    true
                }
            }
        }
        .then(gestureModifier)

    if (!isVisible || !isForeground) {
        Box(modifier = rootModifier.testTag("ruby_3d_paused"))
        return
    }

    if (!useGlbScene) {
        Box(modifier = rootModifier.testTag("ruby_3d_fallback"), contentAlignment = Alignment.Center) {
            RubySpriteView(
                cutoutResId = cutoutResId,
                frame = frameSnapshot,
                elapsedTimeSec = spriteElapsedSec,
                moodTiltDeg = if (smileOpen) 3f else 0f,
                bodyAction = resolveRubyBodyAction(effectiveBodyAction, reducedMotion),
                reducedMotion = reducedMotion,
                coilEngine = coilEngine,
                meshTick = meshTick,
                gazeX = gazeX,
                gazeY = gazeY,
                gazeStrength = gazeStrength,
                showContactShadow = surface == RubyRenderSurface.CHAT,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val view = rememberView(engine)
    val renderer = rememberRenderer(engine)
    val scene = rememberScene(engine)
    val cameraNode = rememberCameraNode(engine) {
        position = Position(0f, 0.54f, 1.75f)
        lookAt(Position(0f, 0.52f, 0f))
    }
    val mainLightNode = rememberMainLightNode(engine) {
        intensity = 96_000f
        isShadowCaster = true
    }
    val childNodes = rememberNodes()
    var activeNode by remember { mutableStateOf<ModelNode?>(null) }
    var rigBinder by remember { mutableStateOf<RubyFilamentRigBinder?>(null) }
    var lastFrameNanos by remember { mutableLongStateOf(0L) }

    DisposableEffect(modelLoader, engine) {
        val created = runCatching {
            val instance = modelLoader.createModelInstance(RubySpec.GLB_ASSET_PATH)
                ?: throw IllegalStateException("Ruby GLB missing")
            val binder = RubyFilamentRigBinder.bind(engine, instance)
            val node = ModelNode(modelInstance = instance, scaleToUnits = null).apply {
                position = Position(0f, 0f, 0f)
            }
            binder to node
        }.getOrElse {
            loadFailed = true
            null
        }
        if (created != null) {
            val (binder, node) = created
            childNodes.clear()
            childNodes.add(node)
            rigBinder = binder
            activeNode = node
            // Apply initial coordinated frame before the first draw call
            runCatching { binder.applyFrame(node, director.latestFrame, yawAngleDeg) }
        }
        onDispose {
            director.setPaused(true)
            childNodes.clear()
            rigBinder = null
            activeNode?.destroy()
            activeNode = null
        }
    }

    LaunchedEffect(activeNode, rigBinder, bodyAction, earAction, reducedMotion) {
        val node = activeNode ?: return@LaunchedEffect
        val binder = rigBinder
        // When procedural binder has 102 bones resolved, RubyAnimationDirector owns skeletal + spring transforms directly.
        if (binder == null || binder.boundBoneCount == 0) {
            val clip = resolveRubyBodyAction(bodyAction, reducedMotion)
            runCatching { node.playAnimation(clip, loop = clip == "Idle") }
            if (shouldAnimateEarClip(reducedMotion)) {
                runCatching { node.playAnimation(earAction, loop = true) }
            }
        }
    }

    Box(modifier = rootModifier.testTag("ruby_3d_scene_container")) {
        Scene(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            view = view,
            renderer = renderer,
            scene = scene,
            modelLoader = modelLoader,
            mainLightNode = mainLightNode,
            cameraNode = cameraNode,
            childNodes = childNodes,
            onFrame = { frameTimeNanos ->
                if (lastFrameNanos == 0L || frameTimeNanos - lastFrameNanos >= minFrameNanos) {
                    val dt = if (lastFrameNanos == 0L) 0.016f
                    else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    lastFrameNanos = frameTimeNanos
                    val f = director.step(dt, reducedMotion)
                    frameSnapshot = f
                    val node = activeNode
                    if (node != null) {
                        runCatching {
                            val binder = rigBinder
                            if (binder != null && binder.boundBoneCount > 0) {
                                binder.applyFrame(node, f, yawAngleDeg)
                            } else {
                                node.setMorphWeights(f.face.toMorphWeightArray())
                                node.modelInstance.animator.updateBoneMatrices()
                            }
                        }
                    }
                }
            }
        )
    }
}

private fun canUseFilamentRuntime(): Boolean {
    if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return false
    return runCatching {
        Filament.init()
        true
    }.getOrDefault(false)
}

private fun hasRubyAsset(context: Context, assetPath: String): Boolean =
    runCatching { context.assets.open(assetPath).use { true } }.getOrDefault(false)
