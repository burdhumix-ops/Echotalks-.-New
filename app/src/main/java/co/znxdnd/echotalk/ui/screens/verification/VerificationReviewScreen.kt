package co.znxdnd.echotalk.ui.screens.verification

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import co.znxdnd.echotalk.data.verification.SelfieFiles
import co.znxdnd.echotalk.data.verification.VerificationPendingDeletionItem
import co.znxdnd.echotalk.data.verification.VerificationQueueItem
import co.znxdnd.echotalk.data.verification.VerificationRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerificationReviewScreen(
    onBack: () -> Unit,
    verificationRepository: VerificationRepository = VerificationRepository.getInstance()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        val hadSecureFlag = if (window != null) {
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        } else {
            false
        }
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (!hadSecureFlag) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    var reviewerRole by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var queueItems by remember { mutableStateOf<List<VerificationQueueItem>>(emptyList()) }
    var failedDeletions by remember { mutableStateOf<List<VerificationPendingDeletionItem>>(emptyList()) }
    var autoDeletedCount by remember { mutableIntStateOf(0) }
    var selectedItem by remember { mutableStateOf<VerificationQueueItem?>(null) }
    var signedPhotoUrl by remember { mutableStateOf<String?>(null) }
    var isLoadingPhoto by remember { mutableStateOf(false) }
    var showRejectReason by remember { mutableStateOf(false) }
    var rejectReason by remember { mutableStateOf("") }
    var isSubmittingDecision by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun deleteStorageAndMark(requestId: String, selfiePath: String): Boolean {
        val delRes = verificationRepository.deleteSelfieFile(selfiePath)
        if (delRes.isFailure) return false
        val markRes = verificationRepository.markSelfieDeleted(requestId)
        return markRes.isSuccess
    }

    fun loadAll() {
        scope.launch {
            isLoading = true
            errorMessage = null
            val role = verificationRepository.reviewerRole().getOrNull()
            reviewerRole = role
            if (role == null) {
                isLoading = false
                queueItems = emptyList()
                return@launch
            }

            verificationRepository.expireOld()
            val pendingDelRes = verificationRepository.pendingDeletions()
            val stillFailed = mutableListOf<VerificationPendingDeletionItem>()
            var deletedNow = 0
            pendingDelRes.getOrNull().orEmpty().forEach { item ->
                if (deleteStorageAndMark(item.requestId, item.selfiePath)) {
                    deletedNow++
                } else {
                    stillFailed += item
                }
            }
            autoDeletedCount = deletedNow
            failedDeletions = stillFailed

            val qRes = verificationRepository.queue()
            isLoading = false
            qRes.onSuccess { list ->
                queueItems = list
            }.onFailure { err ->
                errorMessage = err.message ?: "Could not load verification queue."
            }
        }
    }

    LaunchedEffect(Unit) {
        loadAll()
    }

    BackHandler {
        if (selectedItem != null) {
            selectedItem = null
            signedPhotoUrl = null
            showRejectReason = false
            rejectReason = ""
        } else {
            onBack()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("verification_review_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Blue tick review",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (selectedItem != null) {
                                selectedItem = null
                                signedPhotoUrl = null
                                showRejectReason = false
                                rejectReason = ""
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("verification_review_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { loadAll() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("verification_review_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh review queue"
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
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                reviewerRole == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Reviewer access is required.",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                selectedItem != null -> {
                    val active = selectedItem!!
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = active.displayName.ifBlank { "Verification request" },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                isLoadingPhoto -> CircularProgressIndicator()
                                !signedPhotoUrl.isNullOrBlank() -> {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(signedPhotoUrl)
                                            .diskCachePolicy(CachePolicy.DISABLED)
                                            .memoryCachePolicy(CachePolicy.DISABLED)
                                            .build(),
                                        contentDescription = "Verification picture",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "Could not load picture.",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (showRejectReason) {
                            OutlinedTextField(
                                value = rejectReason,
                                onValueChange = { next ->
                                    if (next.length <= SelfieFiles.MAX_REJECTION_REASON_LENGTH) {
                                        rejectReason = next
                                    }
                                },
                                label = { Text("Reason (required, up to 300 characters)") },
                                supportingText = {
                                    Text("${rejectReason.length}/${SelfieFiles.MAX_REJECTION_REASON_LENGTH}")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("verification_reject_reason_input")
                            )
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 13.sp
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                enabled = !isSubmittingDecision,
                                onClick = {
                                    if (!showRejectReason) {
                                        showRejectReason = true
                                        errorMessage = null
                                        return@OutlinedButton
                                    }
                                    if (!SelfieFiles.isValidRejectionReason(rejectReason)) {
                                        errorMessage = "Please enter a reason up to 300 characters."
                                        return@OutlinedButton
                                    }
                                    scope.launch {
                                        isSubmittingDecision = true
                                        errorMessage = null
                                        val decideRes = verificationRepository.decide(
                                            requestId = active.requestId,
                                            approve = false,
                                            reason = rejectReason.trim()
                                        )
                                        if (decideRes.isFailure) {
                                            isSubmittingDecision = false
                                            errorMessage = decideRes.exceptionOrNull()?.message
                                                ?: "Could not save verification decision."
                                            return@launch
                                        }
                                        val deleted = deleteStorageAndMark(active.requestId, active.selfiePath)
                                        isSubmittingDecision = false
                                        queueItems = queueItems.filterNot { it.requestId == active.requestId }
                                        if (!deleted) {
                                            failedDeletions = (failedDeletions + VerificationPendingDeletionItem(
                                                requestId = active.requestId,
                                                selfiePath = active.selfiePath
                                            )).distinctBy { it.requestId }
                                            statusMessage = "The picture could not be deleted. Try again."
                                        } else {
                                            statusMessage = "Decision saved and picture deleted."
                                        }
                                        selectedItem = null
                                        signedPhotoUrl = null
                                        showRejectReason = false
                                        rejectReason = ""
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("verification_reject_button")
                            ) {
                                Text("Not approved", fontWeight = FontWeight.SemiBold)
                            }

                            Button(
                                enabled = !isSubmittingDecision,
                                onClick = {
                                    scope.launch {
                                        isSubmittingDecision = true
                                        errorMessage = null
                                        val decideRes = verificationRepository.decide(
                                            requestId = active.requestId,
                                            approve = true,
                                            reason = null
                                        )
                                        if (decideRes.isFailure) {
                                            isSubmittingDecision = false
                                            errorMessage = decideRes.exceptionOrNull()?.message
                                                ?: "Could not save verification decision."
                                            return@launch
                                        }
                                        val deleted = deleteStorageAndMark(active.requestId, active.selfiePath)
                                        isSubmittingDecision = false
                                        queueItems = queueItems.filterNot { it.requestId == active.requestId }
                                        if (!deleted) {
                                            failedDeletions = (failedDeletions + VerificationPendingDeletionItem(
                                                requestId = active.requestId,
                                                selfiePath = active.selfiePath
                                            )).distinctBy { it.requestId }
                                            statusMessage = "The picture could not be deleted. Try again."
                                        } else {
                                            statusMessage = "Approved and picture deleted."
                                        }
                                        selectedItem = null
                                        signedPhotoUrl = null
                                        showRejectReason = false
                                        rejectReason = ""
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("verification_approve_button")
                            ) {
                                Text("Approve", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (autoDeletedCount > 0) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Cleaned up $autoDeletedCount finished verification ${if (autoDeletedCount == 1) "picture" else "pictures"}.",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }

                        if (!statusMessage.isNullOrBlank()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = statusMessage.orEmpty(),
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }

                        if (failedDeletions.isNotEmpty()) {
                            items(failedDeletions, key = { "del_${it.requestId}" }) { pendingDel ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "The picture could not be deleted. Try again.",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    val ok = deleteStorageAndMark(
                                                        pendingDel.requestId,
                                                        pendingDel.selfiePath
                                                    )
                                                    if (ok) {
                                                        failedDeletions = failedDeletions.filterNot {
                                                            it.requestId == pendingDel.requestId
                                                        }
                                                        statusMessage = "Picture deleted."
                                                    } else {
                                                        errorMessage = "The picture could not be deleted. Try again."
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("verification_try_delete_again_${pendingDel.requestId}")
                                        ) {
                                            Text("Try delete again")
                                        }
                                    }
                                }
                            }
                        }

                        if (queueItems.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Text(
                                            text = "No verification requests waiting.",
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(queueItems, key = { it.requestId }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.displayName.ifBlank { "Member request" },
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = item.submittedAt?.take(16)?.replace('T', ' ') ?: "Pending",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                selectedItem = item
                                                signedPhotoUrl = null
                                                showRejectReason = false
                                                rejectReason = ""
                                                errorMessage = null
                                                isLoadingPhoto = true
                                                scope.launch {
                                                    val urlRes = verificationRepository.signedUrl(item.selfiePath)
                                                    isLoadingPhoto = false
                                                    urlRes.onSuccess { signedPhotoUrl = it }
                                                        .onFailure { err ->
                                                            errorMessage = err.message ?: "Could not load picture."
                                                        }
                                                }
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("verification_open_${item.requestId}")
                                        ) {
                                            Text("Review")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
