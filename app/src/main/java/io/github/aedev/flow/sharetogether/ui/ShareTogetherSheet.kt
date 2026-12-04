package io.github.aedev.flow.sharetogether.ui
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aedev.flow.R
import io.github.aedev.flow.sharetogether.model.RoomChatMessage
import io.github.aedev.flow.sharetogether.model.RoomControlMode
import io.github.aedev.flow.sharetogether.model.RoomMember
import io.github.aedev.flow.sharetogether.model.RoomRole
import io.github.aedev.flow.sharetogether.session.ShareTogetherManager
import io.github.aedev.flow.sharetogether.session.ShareTogetherSession

/**
 * Full Share Together Room sheet: Room setup, participant list, voice controls, and live chat.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareTogetherSheet(
    onDismiss: () -> Unit,
    onRequireProfile: () -> Unit,
    hasProfileName: Boolean,
    userName: String,
    avatarId: Int,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val session by ShareTogetherManager.session.collectAsStateWithLifecycle()
    val members by ShareTogetherManager.members.collectAsStateWithLifecycle()
    val messages by ShareTogetherManager.chatMessages.collectAsStateWithLifecycle()
    val isMicMuted by ShareTogetherManager.isMicMuted.collectAsStateWithLifecycle()
    val isDeafened by ShareTogetherManager.isDeafened.collectAsStateWithLifecycle()
    val isConnecting by ShareTogetherManager.isConnecting.collectAsStateWithLifecycle()
    val connectedRelays by ShareTogetherManager.connectedRelaysCount.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val micPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                if (!ShareTogetherManager.toggleMicMute()) {
                    Toast.makeText(context, context.getString(R.string.share_together_mic_start_failed), Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(context, context.getString(R.string.share_together_mic_permission_denied), Toast.LENGTH_SHORT).show()
            }
        }
    var selectedTab by remember { mutableIntStateOf(0) }
    var joinCodeInput by remember { mutableStateOf("") }
    var chatInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        val view = LocalView.current
        DisposableEffect(view) {
            var parent = view.parent
            while (parent != null && parent !is DialogWindowProvider) {
                parent = parent.parent
            }
            val dialogWindow = (parent as? DialogWindowProvider)?.window
            val previousMode = dialogWindow?.attributes?.softInputMode
            dialogWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            onDispose {
                if (dialogWindow != null && previousMode != null) {
                    dialogWindow.setSoftInputMode(previousMode)
                }
            }
        }

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            val currentSession = session
            if (currentSession == null) {
                // Not in room: Create or Join
                UnjoinedRoomContent(
                    hasProfileName = hasProfileName,
                    userName = userName,
                    avatarId = avatarId,
                    isConnecting = isConnecting,
                    joinCodeInput = joinCodeInput,
                    onJoinCodeChange = { joinCodeInput = it },
                    onRequireProfile = onRequireProfile,
                    onCreateRoom = {
                        ShareTogetherManager.createRoom(
                            context = context,
                            hostName = userName,
                            avatarId = avatarId,
                        )
                    },
                    onJoinRoom = { code ->
                        ShareTogetherManager.joinRoom(
                            context = context,
                            roomCodeOrAddress = code,
                            memberName = userName,
                            avatarId = avatarId,
                            onResult = { joined ->
                                if (!joined) {
                                    Toast
                                        .makeText(
                                            context,
                                            context.getString(R.string.share_together_join_failed),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                }
                            },
                        )
                    },
                )
            } else {
                // Active Room Session
                ActiveRoomHeader(
                    session = currentSession,
                    connectedRelays = connectedRelays,
                    isConnecting = isConnecting,
                    onCopyCode = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val copyText = currentSession.roomCode
                        clipboard.setPrimaryClip(ClipData.newPlainText("Share Together Code", copyText))
                        Toast
                            .makeText(
                                context,
                                "${context.getString(R.string.share_together_copied)}: $copyText",
                                Toast.LENGTH_SHORT,
                            ).show()
                    },
                    onLeave = {
                        ShareTogetherManager.leaveRoom()
                    },
                )

                Spacer(Modifier.height(12.dp))

                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("${stringResource(R.string.share_together_members)} (${members.size})") },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(stringResource(R.string.share_together_chat)) },
                    )
                }

                Spacer(Modifier.height(12.dp))

                when (selectedTab) {
                    0 -> {
                        RoomMembersTab(
                            session = currentSession,
                            members = members,
                            isMicMuted = isMicMuted,
                            isDeafened = isDeafened,
                            onToggleMic = {
                                if (!isMicMuted) {
                                    ShareTogetherManager.toggleMicMute()
                                } else if (
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    if (!ShareTogetherManager.toggleMicMute()) {
                                        Toast
                                            .makeText(
                                                context,
                                                context.getString(R.string.share_together_mic_start_failed),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                    }
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onToggleDeafen = { ShareTogetherManager.toggleDeafen() },
                            onToggleControlMode = {
                                val next =
                                    if (currentSession.controlMode == RoomControlMode.PARTY) {
                                        RoomControlMode.HOST_DJ
                                    } else {
                                        RoomControlMode.PARTY
                                    }
                                ShareTogetherManager.setControlMode(next)
                            },
                            onKickMember = { memberId ->
                                ShareTogetherManager.kickMember(memberId)
                            },
                        )
                    }

                    1 -> {
                        RoomChatTab(
                            messages = messages,
                            chatInput = chatInput,
                            onChatInputChange = { chatInput = it },
                            onSendChat = {
                                ShareTogetherManager.sendChatMessage(chatInput)
                                chatInput = ""
                            },
                            onSendReaction = { emoji ->
                                ShareTogetherManager.sendEmojiReaction(emoji)
                            },
                        )
                    }
                }
            }
        }
    }
}
