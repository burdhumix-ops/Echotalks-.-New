package co.znxdnd.echotalk.ui.screens.verification

import android.graphics.BitmapFactory
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.znxdnd.echotalk.data.verification.SelfieFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelfieCameraScreen(
    onUsePicture: (File) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_FRONT) }
    var hasSecondCamera by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var preparedFile by remember { mutableStateOf<File?>(null) }
    var handedOff by remember { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val previewBitmap by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = preparedFile) {
        value = preparedFile?.takeIf { it.exists() }?.let { file ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                co.znxdnd.echotalk.data.media.ReliableImageUploadEngine
                    .decodeOrientedBitmap(context, android.net.Uri.fromFile(file), maxLongSide = 1280)
                    .getOrNull()
                    ?.asImageBitmap()
            }
        }
    }

    fun cleanupAndCancel() {
        SelfieFiles.deleteFileQuietly(preparedFile)
        preparedFile = null
        SelfieFiles.cleanupExpiredFiles(context)
        onCancel()
    }

    BackHandler {
        cleanupAndCancel()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraProviderRef?.unbindAll() }
            if (!handedOff) {
                SelfieFiles.deleteFileQuietly(preparedFile)
            }
            SelfieFiles.cleanupExpiredFiles(context)
        }
    }

    LaunchedEffect(lensFacing, preparedFile == null) {
        if (preparedFile != null) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                runCatching {
                    val provider = providerFuture.get()
                    cameraProviderRef = provider
                    val hasFront = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                    val hasBack = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    hasSecondCamera = hasFront && hasBack
                    if (!hasFront && lensFacing == CameraSelector.LENS_FACING_FRONT) {
                        cameraError = "This phone has no front camera. Verification needs one."
                        return@addListener
                    }

                    val selector = CameraSelector.Builder()
                        .requireLensFacing(lensFacing)
                        .build()

                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()

                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                    imageCapture = capture
                    cameraError = null
                }.onFailure {
                    cameraError = "Could not start the camera. Try again."
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("selfie_camera_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (preparedFile == null) "Take verification picture" else "Check picture",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { cleanupAndCancel() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("selfie_camera_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Cancel"
                        )
                    }
                },
                actions = {
                    if (preparedFile == null && hasSecondCamera) {
                        IconButton(
                            onClick = {
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                                    CameraSelector.LENS_FACING_BACK
                                } else {
                                    CameraSelector.LENS_FACING_FRONT
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("selfie_switch_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cameraswitch,
                                contentDescription = "Switch camera"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            val activeBitmap = previewBitmap
            val currentFile = preparedFile
            if (currentFile != null && activeBitmap != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .size(300.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = activeBitmap,
                            contentDescription = "Captured verification picture preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                SelfieFiles.deleteFileQuietly(currentFile)
                                preparedFile = null
                                cameraError = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("selfie_take_again_button")
                        ) {
                            Text("Take again", fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = {
                                handedOff = true
                                onUsePicture(currentFile)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("selfie_use_picture_button")
                        ) {
                            Text("Use this picture", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )

                    val scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)
                    val guideColor = MaterialTheme.colorScheme.primary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val ovalWidth = minOf(size.width * 0.72f, size.height * 0.52f)
                        val ovalHeight = ovalWidth * 1.25f
                        val left = (size.width - ovalWidth) / 2f
                        val top = (size.height - ovalHeight) / 2f - size.height * 0.05f
                        val ovalRect = Rect(Offset(left, top), Size(ovalWidth, ovalHeight))

                        val ovalPath = Path().apply { addOval(ovalRect) }
                        clipPath(ovalPath, clipOp = ClipOp.Difference) {
                            drawRect(color = scrimColor)
                        }
                        drawOval(
                            color = guideColor,
                            topLeft = ovalRect.topLeft,
                            size = ovalRect.size,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 24.dp, vertical = 20.dp)
                    ) {
                        Text(
                            text = "Look at the camera. Keep your face inside the oval.",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }

                    if (!cameraError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp)
                        ) {
                            Text(
                                text = cameraError.orEmpty(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val capture = imageCapture ?: return@Button
                            if (isCapturing) return@Button
                            isCapturing = true
                            cameraError = null
                            val rawCaptureFile = SelfieFiles.createTempCaptureFile(context)
                            val outputOptions = ImageCapture.OutputFileOptions.Builder(rawCaptureFile).build()
                            capture.takePicture(
                                outputOptions,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        scope.launch {
                                            val prepared = withContext(Dispatchers.IO) {
                                                val res = SelfieFiles.prepareSquareWebp(context, rawCaptureFile)
                                                SelfieFiles.deleteFileQuietly(rawCaptureFile)
                                                res
                                            }
                                            isCapturing = false
                                            prepared.onSuccess { webpFile ->
                                                SelfieFiles.deleteFileQuietly(preparedFile)
                                                preparedFile = webpFile
                                            }.onFailure { err ->
                                                cameraError = err.message ?: SelfieFiles.PREPARE_ERROR_MESSAGE
                                            }
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        SelfieFiles.deleteFileQuietly(rawCaptureFile)
                                        isCapturing = false
                                        cameraError = SelfieFiles.PREPARE_ERROR_MESSAGE
                                    }
                                }
                            )
                        },
                        enabled = !isCapturing && imageCapture != null,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 32.dp)
                            .height(56.dp)
                            .testTag("selfie_take_picture_button")
                    ) {
                        if (isCapturing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(
                                text = "Take picture",
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
