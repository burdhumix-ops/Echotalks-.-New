package co.znxdnd.echotalk.ui.screens.languages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.data.experience.ExperienceCatalog
import co.znxdnd.echotalk.data.languages.LanguagePreference
import co.znxdnd.echotalk.data.languages.LanguageRepository
import co.znxdnd.echotalk.data.languages.LanguageRules
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import co.znxdnd.echotalk.translation.OfflineTranslationManager
import co.znxdnd.echotalk.translation.TranslationPackInfo
import co.znxdnd.echotalk.translation.TranslationPackStatus
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSettingsScreen(
    onBack: () -> Unit,
    onOpenPartners: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val repo = remember { LanguageRepository.getInstance() }
    val appRepo = remember { EchoTalkRepository.getInstance() }
    val appSettings by appRepo.settings.collectAsState()
    val translationManager = remember(context) { OfflineTranslationManager.getInstance(context) }
    val offlinePacks by translationManager.packs.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<LanguagePreference>>(emptyList()) }
    var addForRole by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        items = repo.loadCachedLanguages(context)
        translationManager.refreshDownloadedPacks()
        loading = false
    }

    fun saveUpdated(nextList: List<LanguagePreference>) {
        val previous = items
        items = nextList
        saving = true
        scope.launch {
            val res = repo.setLanguages(context, nextList)
            saving = false
            res.onFailure { err ->
                items = previous
                snackbarHostState.showSnackbar(err.message ?: "Could not save languages.")
            }
        }
    }

    val speaks = items.filter { it.role == "speaks" }
    val learns = items.filter { it.role == "learns" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Languages") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 16.dp)
                                .size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else if (items.isNotEmpty() && onOpenPartners != null) {
                        TextButton(
                            onClick = onOpenPartners,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Partners")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                item(key = "speaks_header") {
                    LanguageSectionHeader(
                        title = "I speak",
                        canAdd = speaks.size < LanguageRules.MAX_PER_ROLE,
                        onAdd = { addForRole = "speaks" }
                    )
                }

                if (speaks.isEmpty()) {
                    item(key = "speaks_empty") {
                        EmptyLanguageCard("Add the languages you feel comfortable speaking.")
                    }
                } else {
                    items(speaks, key = { "speaks:${it.code}" }) { pref ->
                        LanguagePreferenceCard(
                            pref = pref,
                            onChangeLevel = { newLevel ->
                                saveUpdated(items.map {
                                    if (it.role == "speaks" && it.code == pref.code) it.copy(level = newLevel) else it
                                })
                            },
                            onRemove = {
                                saveUpdated(items.filterNot { it.role == "speaks" && it.code == pref.code })
                            }
                        )
                    }
                }

                item(key = "learns_header") {
                    LanguageSectionHeader(
                        title = "I'm learning",
                        canAdd = learns.size < LanguageRules.MAX_PER_ROLE,
                        onAdd = { addForRole = "learns" },
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                if (learns.isEmpty()) {
                    item(key = "learns_empty") {
                        EmptyLanguageCard("Add languages you would like to practise with others.")
                    }
                } else {
                    items(learns, key = { "learns:${it.code}" }) { pref ->
                        LanguagePreferenceCard(
                            pref = pref,
                            onChangeLevel = { newLevel ->
                                saveUpdated(items.map {
                                    if (it.role == "learns" && it.code == pref.code) it.copy(level = newLevel) else it
                                })
                            },
                            onRemove = {
                                saveUpdated(items.filterNot { it.role == "learns" && it.code == pref.code })
                            }
                        )
                    }
                }

                item(key = "offline_packs_header") {
                    Text(
                        text = "Offline translation packs",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                item(key = "offline_packs_mobile_data") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Download packs on mobile data",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Off by default to save cellular data",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = appSettings.allowMobileDataTranslationPacks,
                                onCheckedChange = { enabled ->
                                    appRepo.updateAllowMobileDataTranslationPacks(enabled)
                                },
                                modifier = Modifier.testTag("translation_mobile_data_switch")
                            )
                        }
                    }
                }

                items(offlinePacks, key = { "pack:${it.code}" }) { pack ->
                    OfflinePackRowCard(
                        pack = pack,
                        onDownload = {
                            translationManager.downloadPack(
                                code = pack.code,
                                allowMobileData = appSettings.allowMobileDataTranslationPacks
                            )
                        },
                        onDelete = {
                            translationManager.deletePack(pack.code)
                        }
                    )
                }
            }
        }
    }

    addForRole?.let { role ->
        val existingCodes = items.filter { it.role == role }.map { it.code }.toSet()
        val available = remember(existingCodes) {
            ExperienceCatalog.languages().filterNot { it.id in existingCodes }
        }
        AlertDialog(
            onDismissRequest = { addForRole = null },
            title = { Text(if (role == "speaks") "Add a language you speak" else "Add a language you're learning") },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(available, key = { it.id }) { lang ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    addForRole = null
                                    val defaultLevel = if (role == "speaks") "native" else "beginner"
                                    saveUpdated(items + LanguagePreference(lang.id, role, defaultLevel))
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = LanguageRules.displayName(lang.id),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = lang.id,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { addForRole = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun LanguageSectionHeader(
    title: String,
    canAdd: Boolean,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (canAdd) {
            TextButton(
                onClick = onAdd,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("add_language_$title")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Add", modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun EmptyLanguageCard(message: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguagePreferenceCard(
    pref: LanguagePreference,
    onChangeLevel: (String) -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Translate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = LanguageRules.displayName(pref.code),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove language")
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LanguageRules.ALLOWED_LEVELS.forEach { level ->
                    FilterChip(
                        selected = pref.level == level,
                        onClick = { onChangeLevel(level) },
                        label = { Text(LanguageRules.levelLabel(level)) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflinePackRowCard(
    pack: TranslationPackInfo,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    val statusText = when (pack.status) {
        TranslationPackStatus.DOWNLOADED -> "Downloaded • ~${pack.estimatedSizeMb} MB"
        TranslationPackStatus.QUEUED -> "Queued for Wi-Fi"
        TranslationPackStatus.DOWNLOADING -> "Downloading..."
        TranslationPackStatus.FAILED -> "Download failed"
        TranslationPackStatus.NOT_DOWNLOADED -> "Not downloaded • ~${pack.estimatedSizeMb} MB"
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("translation_pack_row_${pack.code}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pack.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (pack.status == TranslationPackStatus.DOWNLOADED) {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("translation_pack_delete_${pack.code}")
                ) {
                    Text("Delete")
                }
            } else if (pack.status == TranslationPackStatus.DOWNLOADING) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                TextButton(
                    onClick = onDownload,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("translation_pack_download_${pack.code}")
                ) {
                    Text("Download")
                }
            }
        }
    }
}
