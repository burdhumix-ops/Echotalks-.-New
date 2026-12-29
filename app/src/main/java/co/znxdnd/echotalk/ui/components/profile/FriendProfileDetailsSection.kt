package co.znxdnd.echotalk.ui.components.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.znxdnd.echotalk.data.albums.ProfileAlbum
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.ui.components.BlueTickBadge
import co.znxdnd.echotalk.ui.components.TrustBadgesChipRow
import co.znxdnd.echotalk.ui.components.rememberBoundedImageRequest
import co.znxdnd.echotalk.ui.components.visibleAgeText
import co.znxdnd.echotalk.ui.components.visibleCountryFlag
import co.znxdnd.echotalk.ui.components.visibleCountryName
import co.znxdnd.echotalk.ui.screens.profile.InterestsAndLanguagesChips
import co.znxdnd.echotalk.ui.screens.profile.ProfileBadgesRow
import co.znxdnd.echotalk.ui.screens.profile.ProfileBioTranslationHelper
import co.znxdnd.echotalk.ui.screens.profile.TranslateBioRow
import co.znxdnd.echotalk.ui.screens.profile.formatLastSeenLine
import co.znxdnd.echotalk.ui.screens.profile.formatProfileFactLine
import co.znxdnd.echotalk.ui.theme.AuroraGlassTint
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkPrimary
import co.znxdnd.echotalk.ui.theme.AuroraPulseInkSecondary
import co.znxdnd.echotalk.ui.theme.AuroraPulseRoyalBlue
import co.znxdnd.echotalk.ui.theme.AuroraPulseViolet
import co.znxdnd.echotalk.ui.theme.EchoTypeScale
import co.znxdnd.echotalk.ui.theme.auroraGlassBorder
import co.znxdnd.echotalk.ui.theme.echoAdaptiveSurfaceColor
import co.znxdnd.echotalk.utils.getGenderIcon
import kotlinx.coroutines.launch

@Composable
fun FriendChallengeShortcutBanner(
    userName: String,
    isAuroraPulse: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, Color(0x1F6366F1)),
        border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.VIOLET) else null
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = "\uD83C\uDFAE", fontSize = 24.sp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Challenge to 1v1 Arcade Game",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                )
                Text(
                    text = "Send instant Chess invite to $userName",
                    fontSize = 11.sp,
                    color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.7f)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = if (isAuroraPulse) AuroraPulseViolet else Color(0xFF818CF8),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FriendProfileDetailsSection(
    user: User,
    liveUser: User,
    viewerUserId: String,
    isAuroraPulse: Boolean,
    showRoleChip: Boolean,
    isStaleOffline: Boolean,
    isPlayingAudio: Boolean,
    audioProgress: Float,
    onToggleAudio: () -> Unit,
    onOpenAlbum: (ProfileAlbum) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bioExpanded by remember(liveUser.id) { mutableStateOf(false) }
    var translatedBioText by remember(liveUser.id, liveUser.bio) { mutableStateOf<String?>(null) }
    var bioTranslationStatus by remember(liveUser.id, liveUser.bio) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = user.name,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isAuroraPulse) AuroraPulseInkPrimary else MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                val ageDisplay = visibleAgeText(user)
                if (ageDisplay != null) {
                    Text(
                        text = ageDisplay,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                    )
                }
                if (user.isVerified) {
                    BlueTickBadge(size = 18.dp)
                }
            }
            val factLine = formatProfileFactLine(liveUser.handle, liveUser.createdAt)
            val declaredCountry = visibleCountryName(user)
            val declaredFlag = visibleCountryFlag(user)
            val handleSubtitle = buildString {
                append(factLine.ifBlank { user.handle })
                if (declaredCountry != null) {
                    val countryPart = listOf(declaredFlag, declaredCountry)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    append(" • ")
                    append(countryPart)
                }
            }
            Text(
                text = handleSubtitle,
                fontSize = EchoTypeScale.minFontSize,
                color = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("profile_fact_line")
            )
            val lastSeenLabel = formatLastSeenLine(
                online = liveUser.online,
                lastSeenAtMillis = liveUser.lastSeenAtMillis,
                showLastSeen = true
            )
            if (lastSeenLabel != null) {
                Text(
                    text = lastSeenLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("profile_last_seen_line")
                )
            }
            if (isStaleOffline) {
                Text(
                    text = "Offline · Showing saved profile",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("profile_offline_badge")
                )
            }
            ProfileBadgesRow(
                isVerified = liveUser.isVerified,
                showPremiumBadge = !liveUser.profileAccentId.isNullOrBlank(),
                createdAtMillis = liveUser.createdAt
            )
            InterestsAndLanguagesChips(
                countryFlag = visibleCountryFlag(user).takeIf { it.isNotBlank() },
                countryLabel = visibleCountryName(user),
                languageCodes = emptyList(),
                interests = emptyList()
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.PINK, Color(0x1AFFFFFF)),
                border = if (isAuroraPulse) auroraGlassBorder(0.75f, AuroraGlassTint.PINK) else null
            ) {
                Text(
                    text = "${getGenderIcon(user.gender)} ${user.gender}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            if (showRoleChip) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = echoAdaptiveSurfaceColor(AuroraGlassTint.VIOLET, Color(0x1A6366F1))
                ) {
                    Text(
                        text = user.role.replaceFirstChar { it.uppercase() },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isAuroraPulse) AuroraPulseViolet else Color(0xFF818CF8),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            TrustBadgesChipRow(user = user)
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onToggleAudio),
            shape = RoundedCornerShape(16.dp),
            color = echoAdaptiveSurfaceColor(AuroraGlassTint.BLUE, Color(0x14FFFFFF)),
            border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.BLUE) else null
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isAuroraPulse) AuroraPulseRoyalBlue else Color(0xFF6366F1)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlayingAudio) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play Audio Preview",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = user.audioPreviewTitle.ifBlank { "5-Second Ambient Voice / Music Snippet" },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAuroraPulse) AuroraPulseInkPrimary else Color.White
                            )
                            Text(
                                text = if (isPlayingAudio) "Playing audio snippet... (5s)" else "Tap to listen to ${user.name}'s voice / audio track",
                                fontSize = 10.sp,
                                color = if (isAuroraPulse) AuroraPulseInkSecondary else Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                    Text(
                        text = "5.0s",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isAuroraPulse) AuroraPulseRoyalBlue else Color(0xFF818CF8)
                    )
                }

                if (isPlayingAudio || audioProgress > 0f) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { audioProgress },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = if (isAuroraPulse) AuroraPulseRoyalBlue else Color(0xFF818CF8),
                        trackColor = if (isAuroraPulse) AuroraPulseInkPrimary.copy(alpha = 0.14f) else Color(0x33FFFFFF)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val resolvedBio = user.bio.ifBlank { "No bio added yet. Discover more on EchoTalk!" }
            var hasBioOverflow by remember(resolvedBio) { mutableStateOf(false) }
            Text(
                text = "ABOUT",
                fontSize = EchoTypeScale.minFontSize,
                fontWeight = FontWeight.Bold,
                color = if (isAuroraPulse) AuroraPulseInkSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = echoAdaptiveSurfaceColor(AuroraGlassTint.CYAN, MaterialTheme.colorScheme.surfaceContainerHigh),
                border = if (isAuroraPulse) auroraGlassBorder(1f, AuroraGlassTint.CYAN) else null
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = resolvedBio,
                        fontSize = EchoTypeScale.body.fontSize,
                        color = if (isAuroraPulse) AuroraPulseInkPrimary else MaterialTheme.colorScheme.onSurface,
                        lineHeight = 20.sp,
                        maxLines = if (bioExpanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { layoutResult ->
                            if (!bioExpanded) {
                                hasBioOverflow = layoutResult.hasVisualOverflow
                            }
                        },
                        modifier = Modifier.testTag("profile_bio_text")
                    )
                    if (hasBioOverflow || bioExpanded) {
                        TextButton(
                            onClick = { bioExpanded = !bioExpanded },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("profile_bio_toggle_button")
                        ) {
                            Text(
                                text = if (bioExpanded) "Show less" else "Read more",
                                fontSize = EchoTypeScale.minFontSize,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    TranslateBioRow(
                        visible = user.bio.isNotBlank() && user.id != viewerUserId,
                        translatedText = translatedBioText,
                        quotaMessage = bioTranslationStatus,
                        onTranslate = {
                            scope.launch {
                                bioTranslationStatus = "Translating..."
                                val outcome = ProfileBioTranslationHelper.translateBio(context, user.bio)
                                translatedBioText = outcome.translatedText
                                bioTranslationStatus = outcome.statusMessage
                            }
                        }
                    )
                }
            }
        }

        if (user.bannerUrl.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "BANNER HIGHLIGHT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isAuroraPulse) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.5f),
                    letterSpacing = 1.sp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(
                            data = user.bannerUrl,
                            width = 360.dp,
                            height = 130.dp
                        ),
                        contentDescription = "User Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        QuestionCardsSection(
            userId = user.id,
            isOwnProfile = (user.id == viewerUserId)
        )
        Spacer(modifier = Modifier.height(12.dp))
        AlbumsSection(
            userId = user.id,
            isOwnProfile = (user.id == viewerUserId),
            onOpenAlbum = onOpenAlbum
        )
    }
}
