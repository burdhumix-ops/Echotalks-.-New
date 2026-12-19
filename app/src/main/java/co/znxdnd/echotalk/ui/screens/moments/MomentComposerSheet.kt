package co.znxdnd.echotalk.ui.screens.moments

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.drafts.DraftContent
import co.znxdnd.echotalk.data.drafts.DraftRules
import co.znxdnd.echotalk.data.drafts.DraftsRepository
import co.znxdnd.echotalk.data.moments.MomentRules
import co.znxdnd.echotalk.data.moments.MomentsRepository
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MomentComposerSheet(
    onDismiss: () -> Unit,
    onPublished: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val momentsRepo = remember { MomentsRepository.getInstance() }
    val draftsRepo = remember { DraftsRepository.getInstance() }
    val draftKey = remember { DraftRules.momentKey() }
    val scope = rememberCoroutineScope()

    var body by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf("everyone") }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var publishing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingDraft by remember { mutableStateOf<DraftContent?>(null) }
    var draftLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        draftsRepo.get(draftKey).onSuccess { existing ->
            if (existing != null && existing.body.isNotBlank()) {
                pendingDraft = existing
            }
        }
        draftLoaded = true
    }

    LaunchedEffect(body, draftLoaded) {
        if (!draftLoaded || publishing) return@LaunchedEffect
        delay(DraftRules.AUTOSAVE_DELAY_MS)
        draftsRepo.save(draftKey, null, body)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedPhotoUri = uri
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!publishing) onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "New moment",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Moments disappear after 24 hours. You can archive one to keep it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            pendingDraft?.let { draft ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                body = draft.body.take(MomentRules.MAX_BODY_LENGTH)
                                pendingDraft = null
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Restore draft")
                        }
                        IconButton(
                            onClick = {
                                pendingDraft = null
                                scope.launch { draftsRepo.delete(draftKey) }
                            }
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss draft")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = body,
                onValueChange = {
                    if (it.length <= MomentRules.MAX_BODY_LENGTH) body = it
                },
                label = { Text("Share what's on your mind") },
                supportingText = {
                    Text("${body.length}/${MomentRules.MAX_BODY_LENGTH}")
                },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("moment_body_input")
            )

            selectedPhotoUri?.let { uri ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(uri)
                            .size(800)
                            .build(),
                        contentDescription = "Selected photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    IconButton(
                        onClick = { selectedPhotoUri = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove photo",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("moment_pick_photo_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (selectedPhotoUri == null) "Add photo" else "Change photo",
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Text(
                text = "Who can see this",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MomentRules.VISIBILITY_OPTIONS.forEach { (wire, label) ->
                    FilterChip(
                        selected = visibility == wire,
                        onClick = { visibility = wire },
                        label = { Text(label) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }
            }

            errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = {
                        scope.launch { draftsRepo.delete(draftKey) }
                        onDismiss()
                    },
                    enabled = !publishing,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Discard")
                }

                Button(
                    onClick = {
                        if (publishing) return@Button
                        publishing = true
                        errorMessage = null
                        scope.launch {
                            val res = momentsRepo.create(
                                context = context,
                                body = body,
                                photoUri = selectedPhotoUri,
                                visibility = visibility
                            )
                            publishing = false
                            res.onSuccess {
                                draftsRepo.delete(draftKey)
                                onPublished()
                            }.onFailure { err ->
                                errorMessage = err.message ?: "Could not post moment."
                            }
                        }
                    },
                    enabled = MomentRules.isValidBody(body, selectedPhotoUri != null) && !publishing,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("moment_publish_button")
                ) {
                    if (publishing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Post")
                    }
                }
            }
        }
    }
}
