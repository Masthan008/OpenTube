package io.github.aedev.flow.sharetogether.session

import io.github.aedev.flow.sharetogether.model.RoomChatMessage
import io.github.aedev.flow.sharetogether.model.RoomControlMode
import io.github.aedev.flow.sharetogether.model.RoomMember
import io.github.aedev.flow.sharetogether.model.ShareTogetherFrame
import io.github.aedev.flow.sharetogether.player.ShareTogetherSyncEngine
import io.github.aedev.flow.sharetogether.voice.VoicePlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class ShareTogetherRoomFrameHandler(
    private val manager: ShareTogetherManager,
) {
    private val scope get() = manager.scope
    private val sessionState get() = manager.sessionState
    private val membersState get() = manager.membersState
    private val chatMessagesState get() = manager.chatMessagesState
    private val recentReactionsState get() = manager.recentReactionsState
    private val isMicMutedState get() = manager.isMicMutedState
    private val isDeafenedState get() = manager.isDeafenedState
    private val remoteMediaStateFlow get() = manager.remoteMediaStateFlow
    private var voicePlayer: VoicePlayer?
        get() = manager.voicePlayer
        set(value) {
            manager.voicePlayer = value
        }

    private fun publishFrame(frame: ShareTogetherFrame) = manager.publishFrame(frame)

    private fun leaveRoom() = manager.leaveRoom()

    fun handleHost(frame: ShareTogetherFrame) {
        scope.launch(Dispatchers.Main) {
            val currentSession = sessionState.value ?: return@launch
            when (frame) {
                is ShareTogetherFrame.Join -> {
                    val newMember = frame.member
                    if (membersState.value.none { it.id == newMember.id }) {
                        membersState.value = membersState.value + newMember

                        val sysMsg =
                            RoomChatMessage(
                                senderId = "system",
                                senderName = "OpenTube",
                                text = "${newMember.name} joined the room",
                                isSystem = true,
                            )
                        chatMessagesState.value += sysMsg
                        publishFrame(ShareTogetherFrame.Chat(sysMsg))
                    }

                    // Always send complete room state back so guest is fully acknowledged
                    val roomState =
                        ShareTogetherFrame.RoomState(
                            roomCode = currentSession.roomCode,
                            hostId = currentSession.myMemberId,
                            members = membersState.value,
                            controlMode = currentSession.controlMode,
                            mediaState = remoteMediaStateFlow.value,
                        )
                    publishFrame(roomState)
                }

                is ShareTogetherFrame.Heartbeat -> {
                    val member = frame.member
                    if (membersState.value.none { it.id == member.id }) {
                        membersState.value = membersState.value + member
                        val roomState =
                            ShareTogetherFrame.RoomState(
                                roomCode = currentSession.roomCode,
                                hostId = currentSession.myMemberId,
                                members = membersState.value,
                                controlMode = currentSession.controlMode,
                                mediaState = remoteMediaStateFlow.value,
                            )
                        publishFrame(roomState)
                    }
                }

                is ShareTogetherFrame.Chat -> {
                    if (chatMessagesState.value.none { it.id == frame.message.id }) {
                        chatMessagesState.value += frame.message
                    }
                    val senderId = frame.message.senderId
                    if (senderId != "system" && senderId != "reaction" && membersState.value.none { it.id == senderId }) {
                        membersState.value =
                            membersState.value +
                            RoomMember(
                                id = senderId,
                                name = frame.message.senderName,
                                avatarId = frame.message.senderAvatarId,
                            )
                    }
                }

                is ShareTogetherFrame.Reaction -> {
                    if (recentReactionsState.value.none { it.id == frame.reaction.id }) {
                        recentReactionsState.value += frame.reaction
                        val reactionMsg =
                            RoomChatMessage(
                                senderId = "reaction",
                                senderName = frame.reaction.senderName,
                                text = "${frame.reaction.senderName} reacted ${frame.reaction.emoji}",
                                isSystem = true,
                            )
                        chatMessagesState.value += reactionMsg
                        scope.launch {
                            delay(3500)
                            recentReactionsState.value = recentReactionsState.value.filter { it.id != frame.reaction.id }
                        }
                    }
                }

                is ShareTogetherFrame.VoiceStatus -> {
                    membersState.value =
                        membersState.value.map { m ->
                            if (m.id == frame.memberId) m.copy(isMuted = frame.isMuted, isSpeaking = frame.isSpeaking) else m
                        }
                    publishFrame(frame)
                }

                is ShareTogetherFrame.VoiceAudioChunk -> {
                    if (frame.memberId != currentSession.myMemberId) {
                        publishFrame(frame)
                    }
                    val myId = currentSession.myMemberId
                    if (!isDeafenedState.value && frame.memberId != myId) {
                        if (voicePlayer == null) {
                            voicePlayer = VoicePlayer(io.github.aedev.flow.FlowApplication.appContext)
                        }
                        voicePlayer?.playChunk(frame.clipId, frame.seq, frame.cfg, frame.data, frame.isLast)
                        membersState.value =
                            membersState.value.map { m ->
                                if (m.id == frame.memberId) m.copy(isSpeaking = !frame.isLast) else m
                            }
                    }
                }

                is ShareTogetherFrame.SyncMedia -> {
                    val senderIsMember = membersState.value.any { it.id == frame.memberId }
                    if (senderIsMember && currentSession.controlMode == RoomControlMode.PARTY) {
                        remoteMediaStateFlow.value = frame.mediaState
                        publishFrame(frame)
                        ShareTogetherSyncEngine.applyRemoteMedia(frame.mediaState)
                    }
                }

                is ShareTogetherFrame.Leave -> {
                    val leavingMember = membersState.value.find { it.id == frame.memberId }
                    if (leavingMember != null) {
                        membersState.value = membersState.value.filter { it.id != frame.memberId }
                        val sysMsg =
                            RoomChatMessage(
                                senderId = "system",
                                senderName = "OpenTube",
                                text = "${leavingMember.name} left the room",
                                isSystem = true,
                            )
                        chatMessagesState.value += sysMsg
                    }
                }

                else -> {}
            }
        }
    }

    /**
     * Handle incoming frames on Participant.
     */

    fun handleParticipant(frame: ShareTogetherFrame) {
        scope.launch(Dispatchers.Main) {
            when (frame) {
                is ShareTogetherFrame.RoomState -> {
                    val current = sessionState.value ?: return@launch
                    if (frame.roomCode != current.roomCode || frame.hostId.isBlank()) return@launch
                    sessionState.value =
                        current.copy(
                            hostId = frame.hostId,
                            controlMode = frame.controlMode,
                        )
                    val cur = sessionState.value
                    val myId = cur?.myMemberId ?: ""
                    val myName = cur?.myName ?: ""
                    val myAvatar = cur?.myAvatarId ?: 0
                    val safeMembers =
                        if (frame.members.any { it.id == myId }) {
                            frame.members
                        } else {
                            frame.members +
                                RoomMember(
                                    id = myId,
                                    name = myName,
                                    avatarId = myAvatar,
                                    isHost = false,
                                    isMuted = isMicMutedState.value,
                                )
                        }
                    membersState.value = safeMembers
                    sessionState.value = cur?.copy(controlMode = frame.controlMode)
                    if (frame.mediaState != null) {
                        remoteMediaStateFlow.value = frame.mediaState
                    }
                }

                is ShareTogetherFrame.MemberJoined -> {
                    val newMember = frame.member
                    if (membersState.value.none { it.id == newMember.id }) {
                        membersState.value += newMember
                    }
                }

                is ShareTogetherFrame.MemberLeft -> {
                    membersState.value = membersState.value.filter { it.id != frame.memberId }
                }

                is ShareTogetherFrame.Kick -> {
                    val myId = sessionState.value?.myMemberId
                    if (frame.targetMemberId == myId) {
                        leaveRoom()
                    } else {
                        membersState.value = membersState.value.filter { it.id != frame.targetMemberId }
                    }
                }

                is ShareTogetherFrame.Chat -> {
                    if (chatMessagesState.value.none { it.id == frame.message.id }) {
                        chatMessagesState.value += frame.message
                    }
                }

                is ShareTogetherFrame.Reaction -> {
                    if (recentReactionsState.value.none { it.id == frame.reaction.id }) {
                        recentReactionsState.value += frame.reaction
                        val reactionMsg =
                            RoomChatMessage(
                                senderId = "reaction",
                                senderName = frame.reaction.senderName,
                                text = "${frame.reaction.senderName} reacted ${frame.reaction.emoji}",
                                isSystem = true,
                            )
                        chatMessagesState.value += reactionMsg
                        scope.launch {
                            delay(3500)
                            recentReactionsState.value = recentReactionsState.value.filter { it.id != frame.reaction.id }
                        }
                    }
                }

                is ShareTogetherFrame.VoiceStatus -> {
                    membersState.value =
                        membersState.value.map { m ->
                            if (m.id == frame.memberId) m.copy(isMuted = frame.isMuted, isSpeaking = frame.isSpeaking) else m
                        }
                }

                is ShareTogetherFrame.VoiceAudioChunk -> {
                    val myId = sessionState.value?.myMemberId
                    if (!isDeafenedState.value && frame.memberId != myId) {
                        if (voicePlayer == null) {
                            voicePlayer = VoicePlayer(io.github.aedev.flow.FlowApplication.appContext)
                        }
                        voicePlayer?.playChunk(frame.clipId, frame.seq, frame.cfg, frame.data, frame.isLast)
                        membersState.value =
                            membersState.value.map { m ->
                                if (m.id == frame.memberId) m.copy(isSpeaking = !frame.isLast) else m
                            }
                    }
                }

                is ShareTogetherFrame.SyncMedia -> {
                    val current = sessionState.value ?: return@launch
                    val senderIsAuthorized =
                        when (current.controlMode) {
                            RoomControlMode.HOST_DJ -> frame.memberId == current.hostId
                            RoomControlMode.PARTY -> frame.memberId == current.hostId || membersState.value.any { it.id == frame.memberId }
                        }
                    if (senderIsAuthorized) {
                        remoteMediaStateFlow.value = frame.mediaState
                    }
                }

                is ShareTogetherFrame.UpdateControlMode -> {
                    val current = sessionState.value ?: return@launch
                    if (frame.memberId == current.hostId) {
                        sessionState.value = current.copy(controlMode = frame.mode)
                    }
                }

                else -> {}
            }
        }
    }
}
