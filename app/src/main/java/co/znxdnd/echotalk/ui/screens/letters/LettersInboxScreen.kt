package co.znxdnd.echotalk.ui.screens.letters

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.letters.LetterThreadSummary
import co.znxdnd.echotalk.data.letters.LettersRepository
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.theme.echoScreenBackground

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LettersInboxScreen(
    currentUserId: String,
    friends: List<User>,
    onBack: () -> Unit,
    initialPartnerId: String? = null,
    modifier: Modifier = Modifier,
    onOpenSafetyCenter: (() -> Unit)? = null
) {
    val repository = remember { LettersRepository.getInstance() }
    var threads by remember { mutableStateOf<List<LetterThreadSummary>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    var selectedPartnerId by rememberSaveable { mutableStateOf<String?>(initialPartnerId) }
    var selectedPartnerName by rememberSaveable {
        mutableStateOf(friends.firstOrNull { it.id == initialPartnerId }?.name ?: "")
    }
    var showSavedScreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(initialPartnerId) {
        if (!initialPartnerId.isNullOrBlank()) {
            selectedPartnerId = initialPartnerId
            selectedPartnerName = friends.firstOrNull { it.id == initialPartnerId }?.name ?: ""
        }
    }

    BackHandler(enabled = selectedPartnerId == null && !showSavedScreen) {
        onBack()
    }

    LaunchedEffect(refreshKey, currentUserId) {
        isLoading = true
        errorMessage = null
        repository.listInboxThreads()
            .onSuccess { list -> threads = list; isLoading = false }
            .onFailure { err -> errorMessage = err.message ?: "Could not load letters."; isLoading = false }
    }

    if (showSavedScreen) {
        SavedLettersScreen(
            currentUserId = currentUserId,
            repository = repository,
            onBack = { showSavedScreen = false },
            onOpenThread = { partnerId ->
                showSavedScreen = false
                val matchName = threads.firstOrNull { it.partnerId == partnerId }?.partnerName
                    ?: friends.firstOrNull { it.id == partnerId }?.name
                    ?: "Friend"
                selectedPartnerName = matchName
                selectedPartnerId = partnerId
            },
            modifier = modifier
        )
        return
    }

    selectedPartnerId?.let { partnerId ->
        LetterThreadScreen(
            partnerId = partnerId,
            partnerName = selectedPartnerName.ifBlank { "Friend" },
            currentUserId = currentUserId,
            repository = repository,
            onBack = {
                selectedPartnerId = null
                refreshKey++
            },
            modifier = modifier,
            onOpenSafetyCenter = onOpenSafetyCenter
        )
        return
    }

    val threadPartnerIds = remember(threads) { threads.map { it.partnerId }.toSet() }
    val friendsWithoutThreads = remember(friends, threadPartnerIds) {
        friends.filter { (it.isFriend || it.friendStatus == "accepted") && it.id !in threadPartnerIds }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .echoScreenBackground(),
        topBar = {
            TopAppBar(
                title = { Text("Slow Letters", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("letters_inbox_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    OutlinedButton(
                        onClick = { showSavedScreen = true },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .heightIn(min = 48.dp)
                            .testTag("letters_saved_button")
                    ) {
                        Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Saved")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                        Button(
                            onClick = { refreshKey++ },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Retry")
                        }
                    }
                }
                threads.isEmpty() && friendsWithoutThreads.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MailOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text("No slow letter threads yet", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            text = "Add friends first, then exchange thoughtful slow letters from here or their profile.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (threads.isNotEmpty()) {
                            item(key = "threads_header") {
                                Text("Conversations", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            items(threads, key = { it.partnerId }) { thread ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedPartnerName = thread.partnerName
                                            selectedPartnerId = thread.partnerId
                                        },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 64.dp)
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(thread.partnerName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                            Text(
                                                text = thread.lastSubject,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (thread.hasInTransit) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(13.dp))
                                                    Text("In transit", fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (friendsWithoutThreads.isNotEmpty()) {
                            item(key = "start_header") {
                                Text(
                                    text = "Write to a friend",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            items(friendsWithoutThreads, key = { "friend_${it.id}" }) { friend ->
                                Surface(
                                    onClick = {
                                        selectedPartnerName = friend.name
                                        selectedPartnerId = friend.id
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(friend.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                            Text(friend.handle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(
                                            text = "Write letter",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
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
