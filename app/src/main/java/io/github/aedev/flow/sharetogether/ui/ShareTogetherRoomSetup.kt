package io.github.aedev.flow.sharetogether.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.aedev.flow.R
import io.github.aedev.flow.sharetogether.session.ShareTogetherSession

@Composable
internal fun UnjoinedRoomContent(
    hasProfileName: Boolean,
    userName: String,
    avatarId: Int,
    isConnecting: Boolean,
    joinCodeInput: String,
    onJoinCodeChange: (String) -> Unit,
    onRequireProfile: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.share_together_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colorScheme.onSurface,
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.share_together_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(24.dp))

        // Create Room Button
        Button(
            onClick = {
                if (!hasProfileName || userName.isBlank()) {
                    onRequireProfile()
                } else {
                    onCreateRoom()
                }
            },
            enabled = !isConnecting,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(stringResource(R.string.share_together_create_room), style = MaterialTheme.typography.titleMedium)
        }

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f).height(1.dp).background(colorScheme.outlineVariant))
            Text(
                text = "  ${stringResource(R.string.share_together_or_separator)}  ",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f).height(1.dp).background(colorScheme.outlineVariant))
        }

        Spacer(Modifier.height(20.dp))

        // Join Room by Code
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = joinCodeInput,
                onValueChange = onJoinCodeChange,
                placeholder = { Text(stringResource(R.string.share_together_enter_code)) },
                singleLine = true,
                enabled = !isConnecting,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f),
            )

            FilledTonalButton(
                onClick = {
                    if (!hasProfileName || userName.isBlank()) {
                        onRequireProfile()
                    } else if (joinCodeInput.isNotBlank()) {
                        onJoinRoom(joinCodeInput.trim())
                    }
                },
                enabled = joinCodeInput.isNotBlank() && !isConnecting,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.height(52.dp),
            ) {
                Text(stringResource(R.string.share_together_join_room))
            }
        }

        if (isConnecting) {
            Spacer(Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth().padding(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = colorScheme.primary,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.share_together_connecting_relays),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.primary,
                )
            }
        }
    }
}

@Composable
internal fun ActiveRoomHeader(
    session: ShareTogetherSession,
    connectedRelays: Int,
    isConnecting: Boolean,
    onCopyCode: () -> Unit,
    onLeave: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = stringResource(R.string.share_together_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colorScheme.onSurface,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onCopyCode),
            ) {
                Text(
                    text = "${stringResource(R.string.share_together_room_code)}: ${session.roomCode}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colorScheme.primary,
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text =
                    if (isConnecting) {
                        stringResource(R.string.share_together_connecting_relays)
                    } else {
                        stringResource(R.string.share_together_live_relays, connectedRelays)
                    },
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
            )
        }

        IconButton(onClick = onLeave) {
            Icon(
                imageVector = Icons.Default.CallEnd,
                contentDescription = stringResource(R.string.share_together_leave_room),
                tint = colorScheme.error,
            )
        }
    }
}

