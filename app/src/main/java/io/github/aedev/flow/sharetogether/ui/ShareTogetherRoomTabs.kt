package io.github.aedev.flow.sharetogether.ui
import androidx.compose.runtime.getValue
import io.github.aedev.flow.sharetogether.model.SyncMediaState

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.HearingDisabled
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aedev.flow.R
import io.github.aedev.flow.sharetogether.model.RoomControlMode
import io.github.aedev.flow.sharetogether.model.RoomMember
import io.github.aedev.flow.sharetogether.model.RoomRole
import io.github.aedev.flow.sharetogether.player.ShareTogetherSyncEngine
import io.github.aedev.flow.sharetogether.session.ShareTogetherManager
import io.github.aedev.flow.sharetogether.session.ShareTogetherSession


@Composable
internal fun RoomMembersTab(
    session: ShareTogetherSession,
    members: List<RoomMember>,
    isMicMuted: Boolean,
    isDeafened: Boolean,
    onToggleMic: () -> Unit,
    onToggleDeafen: () -> Unit,
    onToggleControlMode: () -> Unit,
    onKickMember: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val remoteMedia by ShareTogetherManager.remoteMediaState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxWidth()) {
        // Voice Action Bar
        Surface(
            shape = MaterialTheme.shapes.large,
            color = colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleMic) {
                        Icon(
                            imageVector = if (isMicMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = null,
                            tint = if (isMicMuted) colorScheme.outline else colorScheme.primary,
                        )
                    }
                    Text(
                        text =
                            if (isMicMuted) {
                                stringResource(
                                    R.string.share_together_mic_unmute,
                                )
                            } else {
                                stringResource(R.string.share_together_mic_mute)
                            },
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleDeafen) {
                        Icon(
                            imageVector = if (isDeafened) Icons.Default.HearingDisabled else Icons.Default.Hearing,
                            contentDescription = null,
                            tint = if (isDeafened) colorScheme.error else colorScheme.primary,
                        )
                    }
                    Text(
                        text =
                            if (isDeafened) {
                                stringResource(
                                    R.string.share_together_undeafen,
                                )
                            } else {
                                stringResource(R.string.share_together_deafen)
                            },
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Control Mode Card (Party Mode vs Host DJ Mode)
        Surface(
            shape = MaterialTheme.shapes.large,
            color = colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.share_together_mode_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text =
                            if (session.controlMode == RoomControlMode.HOST_DJ) {
                                stringResource(R.string.share_together_dj_mode)
                            } else {
                                stringResource(R.string.share_together_party_mode)
                            },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colorScheme.primary,
                    )
                    Text(
                        text =
                            if (session.controlMode == RoomControlMode.HOST_DJ) {
                                stringResource(R.string.share_together_host_dj_desc)
                            } else {
                                stringResource(R.string.share_together_party_desc)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }

                if (session.role == RoomRole.HOST) {
                    FilledTonalButton(
                        onClick = onToggleControlMode,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(
                            text =
                                if (session.controlMode == RoomControlMode.HOST_DJ) {
                                    stringResource(R.string.share_together_party_mode)
                                } else {
                                    stringResource(R.string.share_together_dj_mode)
                                },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        // Live Room Playback Bar & Sync Action
        val currentMedia = remoteMedia
        if (currentMedia != null && currentMedia.mediaId.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = MaterialTheme.shapes.large,
                color = colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.share_together_playing_now),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.primary,
                        )
                        Text(
                            text = currentMedia.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colorScheme.onSurface,
                            maxLines = 1,
                        )
                        if (currentMedia.subtitle.isNotBlank()) {
                            Text(
                                text = currentMedia.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = { ShareTogetherSyncEngine.forceSync() },
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.share_together_sync_now),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Members List
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 340.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(members, key = { it.id }) { member ->
                MemberRow(
                    member = member,
                    isCurrentUserHost = session.role == RoomRole.HOST,
                    currentUserId = session.myMemberId,
                    onKick = { onKickMember(member.id) },
                )
            }
        }
    }
}

@Composable
private fun MemberRow(
    member: RoomMember,
    isCurrentUserHost: Boolean,
    currentUserId: String,
    onKick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val avatarColor = ShareTogetherAvatarColors.getOrElse(member.avatarId) { ShareTogetherAvatarColors[0] }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Avatar with speaking halo
            Box(
                modifier =
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(avatarColor)
                        .border(
                            width = if (member.isSpeaking) 2.dp else 0.dp,
                            color = if (member.isSpeaking) colorScheme.tertiary else Color.Transparent,
                            shape = CircleShape,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = member.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onPrimary,
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colorScheme.onSurface,
                    )
                    if (member.isHost) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = stringResource(R.string.share_together_host),
                            tint = colorScheme.secondary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Text(
                    text =
                        if (member.isSpeaking) {
                            "Speaking..."
                        } else if (member.isMuted) {
                            "Muted"
                        } else {
                            "Listening"
                        },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (member.isSpeaking) colorScheme.tertiary else colorScheme.onSurfaceVariant,
                )
            }

            Icon(
                imageVector = if (member.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                contentDescription = null,
                tint = if (member.isMuted) colorScheme.outline else colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )

            if (isCurrentUserHost && member.id != currentUserId && !member.isHost) {
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onKick) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.share_together_kick_member),
                        tint = colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
