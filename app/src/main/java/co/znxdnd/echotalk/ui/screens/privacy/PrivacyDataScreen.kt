package co.znxdnd.echotalk.ui.screens.privacy

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.albums.AlbumsRepository
import co.znxdnd.echotalk.data.albums.ProfileAlbum
import co.znxdnd.echotalk.data.answers.QuestionAnswerItem
import co.znxdnd.echotalk.data.answers.QuestionAnswersRepository
import co.znxdnd.echotalk.data.presence.PresenceRepository
import co.znxdnd.echotalk.data.privacy.PrivacyRepository
import co.znxdnd.echotalk.ui.components.profile.WhatOthersSeeCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsCenteredTopAppBar
import co.znxdnd.echotalk.ui.screens.settings.SettingsGroupCard
import co.znxdnd.echotalk.ui.screens.settings.SettingsSectionTitle
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseLivingBackground
import co.znxdnd.echotalk.ui.theme.SpecialArtworkBackground
import co.znxdnd.echotalk.ui.theme.ThemeManager
import co.znxdnd.echotalk.ui.theme.activeSpecialTextPrimary
import co.znxdnd.echotalk.ui.theme.activeSpecialTextSecondary
import co.znxdnd.echotalk.ui.theme.echoScaffoldContainerColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDataScreen(
    userId: String,
    displayName: String,
    avatarUrl: String,
    onBack: () -> Unit,
    onRequestDeleteAccount: () -> Unit
) {
    val context = LocalContext.current
    val privacyRepo = remember { PrivacyRepository.getInstance() }
    val presenceState by PresenceRepository.getInstance().myPresence.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var exporting by remember { mutableStateOf(false) }
    var answers by remember { mutableStateOf<List<QuestionAnswerItem>>(emptyList()) }
    var albums by remember { mutableStateOf<List<ProfileAlbum>>(emptyList()) }

    LaunchedEffect(userId) {
        if (userId.isNotBlank()) {
            QuestionAnswersRepository.getInstance().answersFor(userId).onSuccess { answers = it }
            AlbumsRepository.getInstance().albumsFor(userId).onSuccess { albums = it }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            privacyRepo.cleanupExportsDir(context)
        }
    }

    val shareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        privacyRepo.cleanupExportsDir(context)
    }

    val themeColors = ThemeManager.colors
    val primaryInk = activeSpecialTextPrimary()
    val secondaryInk = activeSpecialTextSecondary()

    Box(modifier = Modifier.fillMaxSize()) {
        themeColors.artworkResId?.let { artworkRes ->
            SpecialArtworkBackground(
                artworkResId = artworkRes,
                veilTop = themeColors.artworkVeilTop,
                veilBottom = themeColors.artworkVeilBottom,
                modifier = Modifier.matchParentSize()
            )
        }
        if (themeColors.isAuroraPulse) {
            AuroraPulseLivingBackground(modifier = Modifier.matchParentSize())
        }

        Scaffold(
            containerColor = echoScaffoldContainerColor(),
            topBar = {
                SettingsCenteredTopAppBar(
                    title = "Privacy and data control",
                    onNavigateBack = onBack
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                item(key = "picture_assurance") {
                    SettingsGroupCard(tint = AuroraGlassTint.CYAN) {
                        Text(
                            text = "Your pictures are never shown to anyone unless you choose to share them.",
                            fontSize = 14.sp,
                            color = primaryInk,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                item(key = "download_data") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSectionTitle(title = "Export")
                        SettingsGroupCard(tint = AuroraGlassTint.BLUE) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "Download my data",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryInk
                                    )
                                }
                                Text(
                                    text = "Includes your profile, friends list, your discussions and replies, moments, letters you wrote, messages you sent, collections, album captions, answers, languages, reports, feedback and verification status. Messages others sent you are not included.",
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = secondaryInk
                                )
                                Button(
                                    onClick = {
                                        if (exporting) return@Button
                                        exporting = true
                                        scope.launch {
                                            val res = privacyRepo.exportMyData()
                                            exporting = false
                                            res.onSuccess { jsonText ->
                                                val file = runCatching {
                                                    privacyRepo.writeExportToCache(context, jsonText)
                                                }.getOrNull()
                                                if (file != null) {
                                                    val chooser = privacyRepo.buildShareIntent(context, file)
                                                    shareLauncher.launch(chooser)
                                                } else {
                                                    snackbarHostState.showSnackbar("Could not prepare export file.")
                                                }
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.message ?: "Could not export data.")
                                            }
                                        }
                                    },
                                    enabled = !exporting,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    if (exporting) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Download my data")
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "what_others_see") {
                    WhatOthersSeeCard(
                        displayName = displayName,
                        avatarUrl = avatarUrl,
                        presence = presenceState,
                        answers = answers,
                        albums = albums
                    )
                }

                item(key = "delete_account") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSectionTitle(title = "Danger zone")
                        SettingsGroupCard(tint = AuroraGlassTint.PINK) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.errorContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteForever,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "Delete my account",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryInk
                                    )
                                }
                                Text(
                                    text = "Permanently remove your profile and personal records from EchoTalk.",
                                    fontSize = 12.sp,
                                    color = secondaryInk
                                )
                                Button(
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    onClick = onRequestDeleteAccount,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Delete my account")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
