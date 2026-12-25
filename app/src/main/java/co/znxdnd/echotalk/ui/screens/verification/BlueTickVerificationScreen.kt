package co.znxdnd.echotalk.ui.screens.verification

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import co.znxdnd.echotalk.data.remote.SupabaseMappers
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.data.verification.SelfieFiles
import co.znxdnd.echotalk.data.verification.VerificationRepository
import co.znxdnd.echotalk.data.verification.VerificationStatusInfo
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val VERIFICATION_PRIVACY_COPY =
    "We'll verify your picture. You'll be notified shortly.\n" +
        "Your picture isn't shown on your profile or posted anywhere, and it's deleted after verification, whether it's approved or not."

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlueTickVerificationScreen(
    onBack: () -> Unit,
    verificationRepository: VerificationRepository = VerificationRepository.getInstance(),
    appRepository: EchoTalkRepository = EchoTalkRepository.getInstance()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var statusInfo by remember { mutableStateOf<VerificationStatusInfo?>(null) }
    var isLoadingStatus by remember { mutableStateOf(true) }
    var isUploading by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }
    var showCamera by remember { mutableStateOf(false) }
    var showCameraRationale by remember { mutableStateOf(false) }

    val hasFrontCamera = remember(context) {
        hasDeviceFrontCamera(context)
    }

    fun refreshStatus() {
        scope.launch {
            isLoadingStatus = true
            val result = verificationRepository.status()
            isLoadingStatus = false
            result.onSuccess { info ->
                statusInfo = info
                appRepository.syncCurrentUserVerificationFromStatus(
                    isVerified = info.isVerified,
                    verificationStatus = info.state
                )
            }.onFailure { err ->
                errorMessage = err.message ?: "Could not load verification status."
            }
        }
    }

    LaunchedEffect(Unit) {
        SelfieFiles.cleanupExpiredFiles(context)
        refreshStatus()
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            errorMessage = null
            showCamera = true
        } else {
            permissionDenied = true
        }
    }

    BackHandler {
        if (showCamera) {
            showCamera = false
        } else {
            onBack()
        }
    }

    if (showCamera) {
        SelfieCameraScreen(
            onUsePicture = { file: File ->
                showCamera = false
                isUploading = true
                errorMessage = null
                feedbackMessage = null
                scope.launch {
                    val result = verificationRepository.submit(file)
                    SelfieFiles.deleteFileQuietly(file)
                    SelfieFiles.cleanupExpiredFiles(context)
                    isUploading = false
                    result.onSuccess {
                        feedbackMessage = "Your picture was sent for review."
                        refreshStatus()
                    }.onFailure { err ->
                        errorMessage = err.message ?: "Could not submit your verification picture."
                    }
                }
            },
            onCancel = {
                showCamera = false
                SelfieFiles.cleanupExpiredFiles(context)
            }
        )
        return
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("blue_tick_verification_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Get the blue tick",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("verification_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Verification privacy",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = VERIFICATION_PRIVACY_COPY,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VerificationStepRow(
                            icon = Icons.Default.CameraAlt,
                            text = "Take a picture with the camera"
                        )
                        VerificationStepRow(
                            icon = Icons.Default.CheckCircleOutline,
                            text = "We check that it is you"
                        )
                        VerificationStepRow(
                            icon = Icons.Default.DeleteOutline,
                            text = "The picture is deleted"
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verification_status_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Status",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isLoadingStatus) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Checking status...",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else {
                            val lines = formatStatusLines(statusInfo)
                            lines.forEachIndexed { index, line ->
                                Text(
                                    text = line,
                                    fontSize = if (index == 0) 15.sp else 13.sp,
                                    fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (index == 0) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                if (!hasFrontCamera) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = "This phone has no front camera. Verification needs one.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                if (permissionDenied) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Camera permission is needed to take your verification picture inside EchoTalks.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = { openAppSettings(context) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("verification_open_settings_button")
                            ) {
                                Text("Open settings", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                if (!feedbackMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = feedbackMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                val isAlreadyVerified = statusInfo?.state == "verified" || statusInfo?.isVerified == true
                val isPending = statusInfo?.state == "pending"

                Button(
                    onClick = {
                        errorMessage = null
                        feedbackMessage = null
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            permissionDenied = false
                            showCamera = true
                        } else {
                            showCameraRationale = true
                        }
                    },
                    enabled = hasFrontCamera && !isUploading && !isAlreadyVerified && !isPending,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("verification_start_button")
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Start", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showCameraRationale) {
        co.znxdnd.echotalk.ui.components.PermissionRationaleDialog(
            title = androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.permission_camera_title),
            body = androidx.compose.ui.res.stringResource(co.znxdnd.echotalk.R.string.permission_camera_body),
            continueTestTag = "camera_rationale_continue",
            dismissTestTag = "camera_rationale_not_now",
            onContinue = {
                showCameraRationale = false
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onDismiss = { showCameraRationale = false }
        )
    }
}

@Composable
private fun VerificationStepRow(
    icon: ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatStatusLines(info: VerificationStatusInfo?): List<String> {
    if (info == null) return listOf("Not verified yet")
    return when (info.state.trim().lowercase(Locale.US)) {
        "pending" -> listOf("Your picture is being checked. You'll be notified shortly.")
        "verified" -> {
            val formattedDate = formatVerificationDate(info.verifiedAt ?: info.lastDecidedAt)
            listOf("Verified on $formattedDate")
        }
        "rejected" -> {
            val reasonText = info.reason?.trim()?.takeIf { it.isNotBlank() } ?: "No reason provided"
            listOf(
                "Not approved: $reasonText",
                "You can try again 24 hours after the last attempt."
            )
        }
        "none" -> listOf("Not verified yet")
        else -> listOf("Not verified yet")
    }
}

private fun formatVerificationDate(iso: String?): String {
    val millis = SupabaseMappers.parseIsoMillis(iso) ?: System.currentTimeMillis()
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
}

private fun hasDeviceFrontCamera(context: Context): Boolean {
    return runCatching {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)
    }.getOrDefault(false)
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
