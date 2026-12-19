package co.znxdnd.echotalk.ui.screens.forums

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.drafts.DraftContent
import co.znxdnd.echotalk.data.drafts.DraftRules
import co.znxdnd.echotalk.data.drafts.DraftsRepository
import co.znxdnd.echotalk.data.forums.ForumRepository
import co.znxdnd.echotalk.data.forums.ForumRules
import co.znxdnd.echotalk.ui.theme.echoScreenBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewTopicScreen(
    repository: ForumRepository,
    initialCategory: String = "general",
    onBack: () -> Unit,
    onTopicCreated: (topicId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val draftsRepo = remember { DraftsRepository.getInstance() }
    val draftKey = remember { DraftRules.forumTopicKey() }
    var selectedCategory by remember {
        mutableStateOf(
            if (ForumRules.CATEGORIES.any { it.id == initialCategory }) initialCategory
            else ForumRules.CATEGORIES.first().id
        )
    }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var pendingRestoreDraft by remember { mutableStateOf<DraftContent?>(null) }
    var draftPromptDismissed by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(draftKey) {
        val saved = draftsRepo.get(draftKey).getOrNull()
        if (saved != null && (saved.title.isNotBlank() || saved.body.isNotBlank())) {
            pendingRestoreDraft = saved
        }
    }

    LaunchedEffect(title, body) {
        if (pendingRestoreDraft != null && !draftPromptDismissed && title.isBlank() && body.isBlank()) {
            return@LaunchedEffect
        }
        delay(DraftRules.AUTOSAVE_DELAY_MS)
        draftsRepo.save(draftKey, title, body)
    }

    BackHandler {
        if (!isSubmitting) {
            onBack()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .echoScreenBackground(),
        topBar = {
            TopAppBar(
                title = { Text("New Forum Topic", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = { if (!isSubmitting) onBack() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("forum_new_topic_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            pendingRestoreDraft?.takeIf { !draftPromptDismissed }?.let { draft ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Saved topic draft found",
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                title = draft.title.take(ForumRules.MAX_TITLE_LENGTH)
                                body = draft.body.take(ForumRules.MAX_BODY_LENGTH)
                                draftPromptDismissed = true
                                pendingRestoreDraft = null
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Restore draft")
                        }
                        TextButton(
                            onClick = {
                                draftPromptDismissed = true
                                pendingRestoreDraft = null
                                scope.launch { draftsRepo.delete(draftKey) }
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Dismiss")
                        }
                    }
                }
            }
            Text("Category", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ForumRules.CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat.id,
                        onClick = { if (!isSubmitting) selectedCategory = cat.id },
                        label = { Text(cat.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= ForumRules.MAX_TITLE_LENGTH) title = it },
                label = { Text("Topic title") },
                supportingText = { Text("${title.trim().length}/${ForumRules.MAX_TITLE_LENGTH}") },
                singleLine = true,
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("forum_new_topic_title_input")
            )

            OutlinedTextField(
                value = body,
                onValueChange = { if (it.length <= ForumRules.MAX_BODY_LENGTH) body = it },
                label = { Text("What would you like to discuss?") },
                supportingText = { Text("${body.trim().length}/${ForumRules.MAX_BODY_LENGTH}") },
                minLines = 5,
                maxLines = 12,
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("forum_new_topic_body_input")
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    if (!ForumRules.isValidTitle(title)) {
                        errorMessage = "Title must be at least ${ForumRules.MIN_TITLE_LENGTH} characters."
                        return@Button
                    }
                    if (!ForumRules.isValidBody(body)) {
                        errorMessage = "Please add a message to start the topic."
                        return@Button
                    }
                    isSubmitting = true
                    errorMessage = null
                    scope.launch {
                        repository.createTopic(selectedCategory, title, body)
                            .onSuccess { newId ->
                                pendingRestoreDraft = null
                                draftsRepo.delete(draftKey)
                                isSubmitting = false
                                onTopicCreated(newId)
                            }
                            .onFailure { err ->
                                isSubmitting = false
                                errorMessage = err.message ?: "Could not publish topic."
                            }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("forum_new_topic_publish_button")
            ) {
                Text(if (isSubmitting) "Publishing..." else "Publish Topic")
            }
        }
    }
}
