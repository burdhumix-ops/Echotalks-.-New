package co.znxdnd.echotalk.ui.screens.guide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.znxdnd.echotalk.ui.screens.UserGuideScreen
import co.znxdnd.echotalk.ui.theme.echoScreenBackground

enum class GuideTab(val label: String) {
    GUIDE("Guide"),
    HELP("Help"),
    PRIVACY("Privacy & safety"),
    PREFERENCES("My preferences")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideHubScreen(
    onBack: () -> Unit,
    onOpenSupport: (() -> Unit)? = null
) {
    var selectedIndex by rememberSaveable { mutableStateOf(0) }
    val tabs = GuideTab.entries

    Column(modifier = Modifier.fillMaxSize().echoScreenBackground()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 8.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("guide_hub_back_button")) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "Guide & help",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (onOpenSupport != null) {
                androidx.compose.material3.TextButton(
                    onClick = onOpenSupport,
                    modifier = Modifier.testTag("guide_hub_support_button")
                ) {
                    Text("Report or suggest")
                }
            }
        }

        PrimaryTabRow(
            selectedTabIndex = selectedIndex,
            containerColor = Color.Transparent
        ) {
            tabs.forEachIndexed { index, tab ->
                Tab(
                    selected = selectedIndex == index,
                    onClick = { selectedIndex = index },
                    modifier = Modifier.testTag("guide_tab_${tab.name.lowercase()}"),
                    text = {
                        Text(text = tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tabs[selectedIndex]) {
                GuideTab.GUIDE -> UserGuideScreen(onBack = onBack, showHeader = false)
                GuideTab.HELP -> HelpCenterScreen()
                GuideTab.PRIVACY -> PrivacySafetyScreen()
                GuideTab.PREFERENCES -> MyPreferencesScreen()
            }
        }
    }
}
