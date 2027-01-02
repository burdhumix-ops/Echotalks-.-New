package co.znxdnd.echotalk.ui.components.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.answers.QuestionAnswerItem
import co.znxdnd.echotalk.data.answers.QuestionAnswersRepository
import co.znxdnd.echotalk.data.answers.QuestionKeys
import co.znxdnd.echotalk.data.experience.ExperienceCatalog
import co.znxdnd.echotalk.data.experience.ProfileQuestion
import kotlinx.coroutines.launch

@Composable
fun QuestionCardsSection(
    userId: String,
    isOwnProfile: Boolean,
    modifier: Modifier = Modifier,
    onAnswersChanged: ((List<QuestionAnswerItem>) -> Unit)? = null
) {
    val repo = remember { QuestionAnswersRepository.getInstance() }
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var answers by remember { mutableStateOf<List<QuestionAnswerItem>>(emptyList()) }
    var editingQuestion by remember { mutableStateOf<ProfileQuestion?>(null) }

    suspend fun load() {
        if (userId.isBlank()) {
            loading = false
            return
        }
        loading = true
        errorText = null
        val res = repo.answersFor(userId)
        loading = false
        res.onSuccess { list ->
            answers = list
            onAnswersChanged?.invoke(list)
        }.onFailure { err ->
            errorText = err.message ?: "Could not load answers."
        }
    }

    LaunchedEffect(userId) {
        load()
    }

    val answersMap = remember(answers) { answers.associateBy { it.questionKey } }
    val visibleQuestions = remember(isOwnProfile, answersMap) {
        if (isOwnProfile) {
            ExperienceCatalog.profileQuestions
        } else {
            ExperienceCatalog.profileQuestions.filter { q ->
                !answersMap[q.id]?.answer.isNullOrBlank()
            }
        }
    }

    if (!isOwnProfile && !loading && errorText == null && visibleQuestions.isEmpty()) {
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Questions",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )

        if (loading) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
        } else if (errorText != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { scope.launch { load() } },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Retry")
                    }
                }
            }
        } else {
            visibleQuestions.forEach { question ->
                val answerItem = answersMap[question.id]
                val hasAnswer = !answerItem?.answer.isNullOrBlank()
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor(
                        co.znxdnd.echotalk.ui.theme.AuroraGlassTint.BLUE,
                        MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = co.znxdnd.echotalk.ui.theme.echoAdaptiveGlassBorder(
                        co.znxdnd.echotalk.ui.theme.AuroraGlassTint.BLUE
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .then(
                            if (isOwnProfile) {
                                Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { editingQuestion = question }
                            } else {
                                Modifier
                            }
                        )
                        .testTag("question_card_${question.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QuestionAnswer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = question.text,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (isOwnProfile) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = QuestionKeys.visibilityLabel(
                                            answerItem?.visibility ?: "everyone"
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (hasAnswer) answerItem?.answer.orEmpty() else "Add your answer",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (hasAnswer) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (isOwnProfile) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit answer",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(start = 8.dp)
                                        .size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingQuestion?.let { question ->
        val existing = answersMap[question.id]
        QuestionAnswerEditorSheet(
            question = question,
            initialAnswer = existing?.answer.orEmpty(),
            initialVisibility = existing?.visibility ?: "everyone",
            onDismiss = { editingQuestion = null },
            onSaved = {
                editingQuestion = null
                scope.launch { load() }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun QuestionAnswerEditorSheet(
    question: ProfileQuestion,
    initialAnswer: String,
    initialVisibility: String,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val repo = remember { QuestionAnswersRepository.getInstance() }
    val scope = rememberCoroutineScope()

    var answerText by remember { mutableStateOf(initialAnswer) }
    var visibility by remember { mutableStateOf(initialVisibility) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor(
            co.znxdnd.echotalk.ui.theme.AuroraGlassTint.DIALOG,
            MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = question.text,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = answerText,
                onValueChange = {
                    if (it.length <= QuestionKeys.MAX_ANSWER_LENGTH) answerText = it
                },
                label = { Text("Your answer") },
                supportingText = {
                    Text("${answerText.length}/${QuestionKeys.MAX_ANSWER_LENGTH} (leave empty to remove)")
                },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("question_answer_input")
            )

            Text(
                text = "Who can see this card",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuestionKeys.VISIBILITIES.forEach { (wire, label) ->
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

            Spacer(Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (initialAnswer.isNotBlank()) {
                    TextButton(
                        onClick = {
                            if (saving) return@TextButton
                            saving = true
                            errorMessage = null
                            scope.launch {
                                val res = repo.answersSet(question.id, "", visibility)
                                saving = false
                                res.onSuccess { onSaved() }
                                    .onFailure { errorMessage = it.message ?: "Could not remove answer." }
                            }
                        },
                        enabled = !saving,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Remove")
                    }
                }
                Button(
                    onClick = {
                        if (saving) return@Button
                        saving = true
                        errorMessage = null
                        scope.launch {
                            val res = repo.answersSet(question.id, answerText, visibility)
                            saving = false
                            res.onSuccess { onSaved() }
                                .onFailure { errorMessage = it.message ?: "Could not save answer." }
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("question_answer_save")
                ) {
                    if (saving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Save")
                    }
                }
            }
        }
    }
}
