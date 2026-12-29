package co.znxdnd.echotalk.ui.screens.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import co.znxdnd.echotalk.ui.components.BlueTickBadge
import co.znxdnd.echotalk.ui.motion.EchoMotion
import coil.compose.AsyncImage
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.delay
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object ProfileFieldLimits {
    const val MAX_DISPLAY_NAME = 40
    const val MAX_BIO = 300
    const val MAX_STATUS = 60
    const val MAX_CHIPS = 6
    const val USERNAME_COOLDOWN_DAYS = 14
    const val USERNAME_RULE_COPY = "You can change your username once every 14 days."
    const val BANNER_ASPECT_RATIO = 16f / 5f
    val AVATAR_SIZE = 88.dp
}

object UsernameRules {
    private val FORMAT_REGEX = Regex("^[a-z0-9_]{3,24}$")

    fun normalize(raw: String): String = raw.trim().removePrefix("@").lowercase(Locale.ROOT)

    fun isValidFormat(raw: String): Boolean = FORMAT_REGEX.matches(normalize(raw))

    fun cooldownDaysRemaining(
        usernameChangedAtIso: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        if (usernameChangedAtIso.isNullOrBlank()) return 0
        val changedMs = runCatching { Instant.parse(usernameChangedAtIso).toEpochMilli() }
            .getOrNull() ?: return 0
        val elapsedMs = (nowMs - changedMs).coerceAtLeast(0L)
        val cooldownMs = TimeUnit.DAYS.toMillis(ProfileFieldLimits.USERNAME_COOLDOWN_DAYS.toLong())
        if (elapsedMs >= cooldownMs) return 0
        val remainingMs = cooldownMs - elapsedMs
        return ((remainingMs + TimeUnit.DAYS.toMillis(1) - 1L) / TimeUnit.DAYS.toMillis(1)).toInt()
    }

    fun canChangeNow(
        usernameChangedAtIso: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = cooldownDaysRemaining(usernameChangedAtIso, nowMs) == 0
}

sealed interface UsernameAvailabilityState {
    data object Idle : UsernameAvailabilityState
    data class Invalid(val reason: String) : UsernameAvailabilityState
    data object Checking : UsernameAvailabilityState
    data object Available : UsernameAvailabilityState
    data object Taken : UsernameAvailabilityState
    data class Error(val reason: String) : UsernameAvailabilityState
}

sealed interface ProfileSaveState {
    data object Idle : ProfileSaveState
    data object Saving : ProfileSaveState
    data object Saved : ProfileSaveState
    data class Failed(val reason: String) : ProfileSaveState
}

fun formatJoinedMonthYear(createdAtMillis: Long?): String? {
    if (createdAtMillis == null || createdAtMillis <= 0L) return null
    val formatted = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(createdAtMillis))
    return "Joined $formatted"
}

/** Calls verified RPC `check_username_available(candidate)`. Never logs user identifiers. */
suspend fun checkUsernameAvailableRpc(candidate: String): Result<Boolean> = runCatching {
    val normalized = UsernameRules.normalize(candidate)
    if (!UsernameRules.isValidFormat(normalized)) return@runCatching false
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to check availability while offline.")
    val params = buildJsonObject { put("candidate", normalized) }
    val raw = client.postgrest.rpc("check_username_available", params).data.trim()
    when (raw.lowercase(Locale.ROOT)) {
        "true" -> true
        "false" -> false
        else -> kotlinx.serialization.json.Json.parseToJsonElement(raw).jsonPrimitive.booleanOrNull ?: false
    }
}

/** Calls verified RPC `change_my_username(p_username)`. Never logs username or user id. */
suspend fun changeMyUsernameRpc(username: String): Result<Unit> = runCatching {
    val normalized = UsernameRules.normalize(username)
    require(UsernameRules.isValidFormat(normalized)) {
        "Use 3–24 lowercase letters, numbers, or underscores."
    }
    val client = SupabaseClientProvider.getClientOrNull()
        ?: error("Unable to update username while offline.")
    client.postgrest.rpc("change_my_username", buildJsonObject { put("p_username", normalized) })
}

/** 16:5 banner with dark scrim, 88 dp overlapping avatar, bold 1-line display name, and @username. */
@Composable
fun RedesignedProfileBannerHeader(
    displayName: String,
    username: String,
    bannerUrl: String,
    avatarUrl: String,
    isVerified: Boolean,
    isPremium: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().testTag("redesigned_profile_header")) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ProfileFieldLimits.BANNER_ASPECT_RATIO)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (bannerUrl.isNotBlank()) {
                    AsyncImage(
                        model = bannerUrl,
                        contentDescription = "Profile banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp)
                    .offset(y = 32.dp)
                    .size(ProfileFieldLimits.AVATAR_SIZE)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(3.dp, MaterialTheme.colorScheme.background, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                } else {
                    Text(
                        text = displayName.take(1).uppercase(),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(38.dp))
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = displayName,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isVerified) BlueTickBadge(size = 16.dp)
                if (isPremium) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "PRO",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            val handle = UsernameRules.normalize(username)
            if (handle.isNotBlank()) {
                Text(
                    text = "@$handle",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Bio block capped at 3 lines with a "Show more" / "Show less" toggle. */
@Composable
fun ProfileBioBlock(bio: String, modifier: Modifier = Modifier) {
    if (bio.isBlank()) return
    var expanded by remember { mutableStateOf(false) }
    var hasOverflow by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = bio,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result -> if (!expanded) hasOverflow = result.hasVisualOverflow }
        )
        if (hasOverflow || expanded) {
            Text(
                text = if (expanded) "Show less" else "Show more",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp)
                    .testTag("profile_bio_toggle")
            )
        }
    }
}

/** Up to 6 language or interest chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileChipsRow(chips: List<String>, modifier: Modifier = Modifier) {
    val limited = remember(chips) { chips.filter { it.isNotBlank() }.take(ProfileFieldLimits.MAX_CHIPS) }
    if (limited.isEmpty()) return
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        limited.forEach { label ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/** Action row: own profile shows "Edit profile"; others show Message, Friend status, and More menu. */
@Composable
fun ProfileActionRow(
    isOwnProfile: Boolean,
    friendLabel: String,
    onEditProfile: () -> Unit = {},
    onMessage: () -> Unit = {},
    onFriendAction: () -> Unit = {},
    onBlock: () -> Unit = {},
    onReport: () -> Unit = {},
    onCopyProfileLink: () -> Unit = {},
    onGift: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("profile_action_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isOwnProfile) {
            Button(
                onClick = onEditProfile,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_edit_button")
            ) {
                Text("Edit profile", fontWeight = FontWeight.SemiBold)
            }
        } else {
            Button(
                onClick = onMessage,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_message_button")
            ) {
                Text("Message", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onFriendAction,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_friend_button")
            ) {
                Text(friendLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(48.dp).testTag("profile_more_button")
                ) {
                    Icon(Icons.Default.MoreHoriz, contentDescription = "More actions")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Block") }, onClick = { menuOpen = false; onBlock() })
                    DropdownMenuItem(text = { Text("Report") }, onClick = { menuOpen = false; onReport() })
                    DropdownMenuItem(text = { Text("Copy profile link") }, onClick = { menuOpen = false; onCopyProfileLink() })
                    DropdownMenuItem(text = { Text("Gift") }, onClick = { menuOpen = false; onGift() })
                }
            }
        }
    }
}

/** Non-looping fade-in skeleton placeholder shown while profile details load. */
@Composable
fun ProfileSkeletonCard(modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(EchoMotion.BASE_MS, easing = EchoMotion.Standard))
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(88.dp)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .testTag("profile_skeleton_card")
        )
    }
}

/** Live username editor enforcing format, 14-day cooldown, and `check_username_available` RPC. */
@Composable
fun UsernameEditField(
    currentUsername: String,
    value: String,
    onValueChange: (String) -> Unit,
    usernameChangedAtIso: String?,
    availabilityChecker: suspend (String) -> Result<Boolean> = ::checkUsernameAvailableRpc,
    modifier: Modifier = Modifier
) {
    val cooldownDays = remember(usernameChangedAtIso) { UsernameRules.cooldownDaysRemaining(usernameChangedAtIso) }
    var status by remember { mutableStateOf<UsernameAvailabilityState>(UsernameAvailabilityState.Idle) }
    val normalizedCurrent = remember(currentUsername) { UsernameRules.normalize(currentUsername) }
    val normalizedNext = remember(value) { UsernameRules.normalize(value) }

    LaunchedEffect(normalizedNext, normalizedCurrent, cooldownDays) {
        when {
            cooldownDays > 0 -> status = UsernameAvailabilityState.Idle
            normalizedNext.isEmpty() || normalizedNext == normalizedCurrent -> status = UsernameAvailabilityState.Idle
            !UsernameRules.isValidFormat(normalizedNext) -> status =
                UsernameAvailabilityState.Invalid("Use 3–24 lowercase letters, numbers, or underscores.")
            else -> {
                status = UsernameAvailabilityState.Checking
                delay(300L)
                status = availabilityChecker(normalizedNext).fold(
                    onSuccess = { avail -> if (avail) UsernameAvailabilityState.Available else UsernameAvailabilityState.Taken },
                    onFailure = { UsernameAvailabilityState.Error("Could not verify availability.") }
                )
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(UsernameRules.normalize(it).take(24)) },
            enabled = cooldownDays == 0,
            label = { Text("Username") },
            prefix = { Text("@") },
            singleLine = true,
            supportingText = {
                val hint = when {
                    cooldownDays > 0 -> "${ProfileFieldLimits.USERNAME_RULE_COPY} Available again in $cooldownDays days."
                    status is UsernameAvailabilityState.Invalid -> (status as UsernameAvailabilityState.Invalid).reason
                    status is UsernameAvailabilityState.Checking -> "Checking availability…"
                    status is UsernameAvailabilityState.Available -> "Username is available"
                    status is UsernameAvailabilityState.Taken -> "That username is already taken"
                    status is UsernameAvailabilityState.Error -> (status as UsernameAvailabilityState.Error).reason
                    else -> ProfileFieldLimits.USERNAME_RULE_COPY
                }
                Text(hint, fontSize = 12.sp)
            },
            trailingIcon = {
                if (status is UsernameAvailabilityState.Checking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("edit_profile_username_input")
        )
    }
}
