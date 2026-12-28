package co.znxdnd.echotalk.companion.ui

import android.content.Context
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.renderer.LivingCharacterCanvas
import co.znxdnd.echotalk.companion.story.AidenStage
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

/**
 * In-app 3D view for Aiden using SceneView 2.3.0.
 * Loads one model at a time (Aiden_Kid.glb or Aiden_Adult.glb), keeps Blender bone names intact,
 * frames both 1.15 m and 1.75 m heights with one shared camera, caps morph ticks at 60 fps,
 * releases model memory in background, and falls back to the 2D companion if GLB loading fails.
 * NEEDS_DEVICE_CHECK: verify SceneView runtime rendering and morph playback with exported GLBs.
 */
@Composable
fun Aiden3DView(
    stage: AidenStage,
    animationName: String = "Idle",
    playGrowthScene: Boolean = false,
    onGrowthSceneCompleted: () -> Unit = {},
    fallbackController: LivingCompanionController? = null,
    isVisible: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember { mutableStateOf(true) }
    var loadFailed by remember(stage) { mutableStateOf(false) }

    val assetPath = remember(stage) {
        when (stage) {
            AidenStage.KID -> "models/Aiden_Kid.glb"
            AidenStage.ADULT -> "models/Aiden_Adult.glb"
        }
    }

    val assetExists = remember(context, assetPath) {
        hasBundledAsset(context, assetPath)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isForeground = event.targetState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!assetExists || loadFailed) {
        Box(modifier = modifier.testTag("aiden_3d_fallback_2d")) {
            if (fallbackController != null) {
                LivingCharacterCanvas(
                    controller = fallbackController,
                    isPaused = !isVisible || !isForeground,
                    showSpeechCues = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        return
    }

    if (!isVisible || !isForeground) {
        Box(modifier = modifier.testTag("aiden_3d_paused"))
        return
    }

    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val view = rememberView(engine)
    val renderer = rememberRenderer(engine)
    val scene = rememberScene(engine)
    val cameraNode = rememberCameraNode(engine) {
        // Shared framing keeps both 1.15 m Kid and 1.75 m Adult forms centered with comfortable headroom.
        position = Position(0f, 0.92f, 3.05f)
        lookAt(Position(0f, 0.85f, 0f))
    }
    val mainLightNode = rememberMainLightNode(engine) {
        intensity = 85_000f
    }
    val childNodes = rememberNodes()
    var activeNode by remember(assetPath) { mutableStateOf<ModelNode?>(null) }
    val faceController = remember { AidenFaceController() }
    var lastFrameNanos by remember { mutableLongStateOf(0L) }

    DisposableEffect(assetPath, modelLoader) {
        val createdNode = runCatching {
            val instance = modelLoader.createModelInstance(assetPath)
                ?: throw IllegalStateException("Missing model instance")
            ModelNode(modelInstance = instance, scaleToUnits = null).apply {
                position = Position(0f, 0f, 0f)
            }
        }.getOrElse {
            loadFailed = true
            null
        }
        if (createdNode != null) {
            childNodes.clear()
            childNodes.add(createdNode)
            activeNode = createdNode
        }
        onDispose {
            childNodes.clear()
            activeNode?.destroy()
            activeNode = null
        }
    }

    LaunchedEffect(activeNode, animationName, playGrowthScene) {
        val node = activeNode ?: return@LaunchedEffect
        if (playGrowthScene) {
            runCatching { node.playAnimation("GrowthScene", loop = false) }
            delay(3_000L)
            onGrowthSceneCompleted()
            runCatching { node.playAnimation("Idle", loop = true) }
        } else {
            runCatching { node.playAnimation(animationName, loop = true) }
        }
    }

    Box(modifier = modifier.testTag("aiden_3d_scene_container")) {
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
                val minFrameNanos = 16_666_667L // 60 fps cap
                if (lastFrameNanos == 0L || frameTimeNanos - lastFrameNanos >= minFrameNanos) {
                    val dtSec = if (lastFrameNanos == 0L) 0.016f
                    else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    lastFrameNanos = frameTimeNanos
                    val weights = faceController.step(dtSec).toFloatArray()
                    activeNode?.let { node ->
                        runCatching { node.setMorphWeights(weights) }
                    }
                }
            }
        )
    }
}

private fun hasBundledAsset(context: Context, assetPath: String): Boolean {
    return runCatching {
        context.assets.open(assetPath).use { true }
    }.getOrDefault(false)
}
