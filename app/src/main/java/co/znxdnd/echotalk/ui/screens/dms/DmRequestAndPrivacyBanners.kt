package co.znxdnd.echotalk.ui.screens.dms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.model.User
import co.znxdnd.echotalk.data.repository.EchoTalkRepository
import kotlinx.coroutines.launch

@Composable
internal fun DmPreviewPrivacyShield(
    currentUser: User,
    onExitPreview: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxSize()
            .testTag("dm_preview_privacy_shield")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Private messages protected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.size(14.dp))
            Text(
                text = "Private messages are hidden in preview",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "Direct messages for ${currentUser.name} remain private while Owner Preview is active.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.size(18.dp))
            Button(
                onClick = onExitPreview,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Exit Preview")
            }
        }
    }
}

@Composable
internal fun DmRequestStatusStrip(
    activePartner: User,
    myConsecutiveCount: Int,
    isDeclinedPartner: Boolean,
    isOutgoingRequestByMe: Boolean,
    isPartnerRequestInFlight: Boolean,
    isAuroraPulse: Boolean,
    repository: EchoTalkRepository,
    snackbarHostState: SnackbarHostState
) {
    val scope = rememberCoroutineScope()
    val containerColor = if (isAuroraPulse) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Surface(
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dm_request_status_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isDeclinedPartner -> "Message request declined"
                        isOutgoingRequestByMe -> "Message request pending (${3 - myConsecutiveCount} left before acceptance)"
                        else -> "${activePartner.name} sent a message request"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isOutgoingRequestByMe) {
                        "You can send up to 3 intro messages until they accept."
                    } else {
                        "Accept to connect or decline to remove this request."
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!isOutgoingRequestByMe && !isDeclinedPartner) {
                OutlinedButton(
                    enabled = !isPartnerRequestInFlight,
                    onClick = {
                        scope.launch {
                            repository.declineRequestSuspend(activePartner.id).onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Could not decline request.")
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Decline", fontSize = 12.sp)
                }
                Button(
                    enabled = !isPartnerRequestInFlight,
                    onClick = {
                        scope.launch {
                            repository.acceptRequestSuspend(activePartner.id).onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Could not accept request.")
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Accept", fontSize = 12.sp)
                }
            }
        }
    }
}
