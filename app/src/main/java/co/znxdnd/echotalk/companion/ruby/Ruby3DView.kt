package co.znxdnd.echotalk.companion.ruby

import android.content.Context
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    onTapWave: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }

    val director = remember { RubyAnimationDirector() }
    var frameSnapshot by remember { mutableStateOf(director.latestFrame) }

    val hasGlb = remember(context) { hasRubyAsset(context, RubySpec.GLB_ASSET_PATH) }
    val filamentAvailable = remember { canUseFilamentRuntime() }
    val canRenderGlb = hasGlb && filamentAvailable && !loadFailed

    val cutoutResId = remember(context) {
        context.resources.getIdentifier(RubySpec.CUTOUT_DRAWABLE_NAME, "drawable", context.packageName)
    }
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

    LaunchedEffect(bodyAction) {
        director.requestActionClip(resolveRubyBodyAction(bodyAction, reducedMotion))
    }

    LaunchedEffect(eventToken, companionEvent) {
        if (eventToken > 0L || companionEvent != RubyCompanionEvent.IDLE) {
            director.onCompanionEvent(companionEvent)
        }
    }

    // Drive director tick loop for fallback rig (SceneView drives onFrame when GLB is rendered).
    LaunchedEffect(canRenderGlb, isVisible, isForeground, reducedMotion, targetFps) {
        if (canRenderGlb) return@LaunchedEffect
        val stepMs = (1000L / targetFps.coerceAtLeast(1)).coerceAtLeast(16L)
        while (isVisible && isForeground) {
            frameSnapshot = director.step(stepMs / 1000f, reducedMotion)
            delay(stepMs)
        }
    }

    val clickModifier = if (onTapWave != null) {
        Modifier.clickable(role = Role.Button, onClickLabel = "Tap Ruby to wave") {
            director.onCompanionEvent(RubyCompanionEvent.TAP_WAVE)
            onTapWave()
        }
    } else Modifier

    val rootModifier = modifier
        .semantics { contentDescription = "${RubySpec.NAME}, ${RubySpec.LABEL}" }
        .then(clickModifier)

    if (!isVisible || !isForeground) {
        Box(modifier = rootModifier.testTag("ruby_3d_paused"))
        return
    }

    if (!canRenderGlb) {
        Box(modifier = rootModifier.testTag("ruby_3d_fallback"), contentAlignment = Alignment.Center) {
            if (cutoutResId != 0 && yawAngleDeg == 0f) {
                Image(
                    painter = painterResource(id = cutoutResId),
                    contentDescription = "${RubySpec.NAME} ${RubySpec.LABEL}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                RubyPixarCanvas(
                    frame = frameSnapshot,
                    yawAngleDeg = yawAngleDeg,
                    smileOverride = smileOpen,
                    modifier = Modifier.fillMaxSize()
                )
            }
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
