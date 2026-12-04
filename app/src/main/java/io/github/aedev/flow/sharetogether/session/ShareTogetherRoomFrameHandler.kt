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

internal class ShareTogetherRoomFrameHandler(private val manager: ShareTogetherManager) {
    private val scope get() = manager.scope
    private val _session get() = manager._session
    private val _members get() = manager._members
    private val _chatMessages get() = manager._chatMessages
    private val _recentReactions get() = manager._recentReactions
    private val _isMicMuted get() = manager._isMicMuted
    private val _isDeafened get() = manager._isDeafened
    private val _remoteMediaState get() = manager._remoteMediaState
    private var voicePlayer: VoicePlayer?
        get() = manager.voicePlayer
        set(value) { manager.voicePlayer = value }
    private fun publishFrame(frame: ShareTogetherFrame) = manager.publishFrame(frame)
    private fun leaveRoom() = manager.leaveRoom()
    fun handleHost(frame: ShareTogetherFrame) {
        scope.launch(Dispatchers.Main) {
            val currentSession = _session.value ?: return@launch
            when (frame) {
                is ShareTogetherFrame.Join -> {
                    val newMember = frame.member
                    if (_members.value.none { it.id == newMember.id }) {
                        _members.value = _members.value + newMember

                        val sysMsg =
                            RoomChatMessage(
                                senderId = "system",
                                senderName = "OpenTube",
                                text = "${newMember.name} joined the room",
                                isSystem = true,
                            )
                        _chatMessages.value += sysMsg
                        publishFrame(ShareTogetherFrame.Chat(sysMsg))
                    }

                    // Always send complete room state back so guest is fully acknowledged
                    val roomState =
                        ShareTogetherFrame.RoomState(
                            roomCode = currentSession.roomCode,
                            hostId = currentSession.myMemberId,
                            members = _members.value,
                            controlMode = currentSession.controlMode,
                            mediaState = _remoteMediaState.value,
                        )
                    publishFrame(roomState)
                }

                is ShareTogetherFrame.Heartbeat -> {
                    val member = frame.member
                    if (_members.value.none { it.id == member.id }) {
                        _members.value = _members.value + member
                        val roomState =
                            ShareTogetherFrame.RoomState(
                                roomCode = currentSession.roomCode,
                                hostId = currentSession.myMemberId,
                                members = _members.value,
                                controlMode = currentSession.controlMode,
                                mediaState = _remoteMediaState.value,
                            )
                        publishFrame(roomState)
                    }
                }

                is ShareTogetherFrame.Chat -> {
                    if (_chatMessages.value.none { it.id == frame.message.id }) {
                        _chatMessages.value += frame.message
                    }
                    val senderId = frame.message.senderId
                    if (senderId != "system" && senderId != "reaction" && _members.value.none { it.id == senderId }) {
                        _members.value =
                            _members.value +
                            RoomMember(
                                id = senderId,
                                name = frame.message.senderName,
                                avatarId = frame.message.senderAvatarId,
                            )
                    }
                }

                is ShareTogetherFrame.Reaction -> {
                    if (_recentReactions.value.none { it.id == frame.reaction.id }) {
                        _recentReactions.value += frame.reaction
                        val reactionMsg =
                            RoomChatMessage(
                                senderId = "reaction",
                                senderName = frame.reaction.senderName,
                                text = "${frame.reaction.senderName} reacted ${frame.reaction.emoji}",
                                isSystem = true,
                            )
                        _chatMessages.value += reactionMsg
                        scope.launch {
                            delay(3500)
                            _recentReactions.value = _recentReactions.value.filter { it.id != frame.reaction.id }
                        }
                    }
                }

                is ShareTogetherFrame.VoiceStatus -> {
                    _members.value =
                        _members.value.map { m ->
                            if (m.id == frame.memberId) m.copy(isMuted = frame.isMuted, isSpeaking = frame.isSpeaking) else m
                        }
                    publishFrame(frame)
                }

                is ShareTogetherFrame.VoiceAudioChunk -> {
                    if (frame.memberId != currentSession.myMemberId) {
                        publishFrame(frame)
                    }
                    val myId = currentSession.myMemberId
                    if (!_isDeafened.value && frame.memberId != myId) {
                        if (voicePlayer == null) {
                            voicePlayer = VoicePlayer(io.github.aedev.flow.FlowApplication.appContext)
                        }
                        voicePlayer?.playChunk(frame.clipId, frame.seq, frame.cfg, frame.data, frame.isLast)
                        _members.value =
                            _members.value.map { m ->
                                if (m.id == frame.memberId) m.copy(isSpeaking = !frame.isLast) else m
                            }
                    }
                }

                is ShareTogetherFrame.SyncMedia -> {
                    val senderIsMember = _members.value.any { it.id == frame.memberId }
                    if (senderIsMember && currentSession.controlMode == RoomControlMode.PARTY) {
                        _remoteMediaState.value = frame.mediaState
                        publishFrame(frame)
                        ShareTogetherSyncEngine.applyRemoteMedia(frame.mediaState)
                    }
                }

                is ShareTogetherFrame.Leave -> {
                    val leavingMember = _members.value.find { it.id == frame.memberId }
                    if (leavingMember != null) {
                        _members.value = _members.value.filter { it.id != frame.memberId }
                        val sysMsg =
                            RoomChatMessage(
                                senderId = "system",
                                senderName = "OpenTube",
                                text = "${leavingMember.name} left the room",
                                isSystem = true,
                            )
                        _chatMessages.value += sysMsg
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
                    val current = _session.value ?: return@launch
                    if (frame.roomCode != current.roomCode || frame.hostId.isBlank()) return@launch
                    _session.value =
                        current.copy(
                            hostId = frame.hostId,
                            controlMode = frame.controlMode,
                        )
                    val cur = _session.value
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
                                    isMuted = _isMicMuted.value,
                                )
                        }
                    _members.value = safeMembers
                    _session.value = cur?.copy(controlMode = frame.controlMode)
                    if (frame.mediaState != null) {
                        _remoteMediaState.value = frame.mediaState
                    }
                }

                is ShareTogetherFrame.MemberJoined -> {
                    val newMember = frame.member
                    if (_members.value.none { it.id == newMember.id }) {
                        _members.value += newMember
                    }
                }

                is ShareTogetherFrame.MemberLeft -> {
                    _members.value = _members.value.filter { it.id != frame.memberId }
                }

                is ShareTogetherFrame.Kick -> {
                    val myId = _session.value?.myMemberId
                    if (frame.targetMemberId == myId) {
                        leaveRoom()
                    } else {
                        _members.value = _members.value.filter { it.id != frame.targetMemberId }
                    }
                }

                is ShareTogetherFrame.Chat -> {
                    if (_chatMessages.value.none { it.id == frame.message.id }) {
                        _chatMessages.value += frame.message
                    }
                }

                is ShareTogetherFrame.Reaction -> {
                    if (_recentReactions.value.none { it.id == frame.reaction.id }) {
                        _recentReactions.value += frame.reaction
                        val reactionMsg =
                            RoomChatMessage(
                                senderId = "reaction",
                                senderName = frame.reaction.senderName,
                                text = "${frame.reaction.senderName} reacted ${frame.reaction.emoji}",
                                isSystem = true,
                            )
                        _chatMessages.value += reactionMsg
                        scope.launch {
                            delay(3500)
                            _recentReactions.value = _recentReactions.value.filter { it.id != frame.reaction.id }
                        }
                    }
                }

                is ShareTogetherFrame.VoiceStatus -> {
                    _members.value =
                        _members.value.map { m ->
                            if (m.id == frame.memberId) m.copy(isMuted = frame.isMuted, isSpeaking = frame.isSpeaking) else m
                        }
                }

                is ShareTogetherFrame.VoiceAudioChunk -> {
                    val myId = _session.value?.myMemberId
                    if (!_isDeafened.value && frame.memberId != myId) {
                        if (voicePlayer == null) {
                            voicePlayer = VoicePlayer(io.github.aedev.flow.FlowApplication.appContext)
                        }
                        voicePlayer?.playChunk(frame.clipId, frame.seq, frame.cfg, frame.data, frame.isLast)
                        _members.value =
                            _members.value.map { m ->
                                if (m.id == frame.memberId) m.copy(isSpeaking = !frame.isLast) else m
                            }
                    }
                }

                is ShareTogetherFrame.SyncMedia -> {
                    val current = _session.value ?: return@launch
                    val senderIsAuthorized =
                        when (current.controlMode) {
                            RoomControlMode.HOST_DJ -> frame.memberId == current.hostId
                            RoomControlMode.PARTY -> frame.memberId == current.hostId || _members.value.any { it.id == frame.memberId }
                        }
                    if (senderIsAuthorized) {
                        _remoteMediaState.value = frame.mediaState
                    }
                }

                is ShareTogetherFrame.UpdateControlMode -> {
                    val current = _session.value ?: return@launch
                    if (frame.memberId == current.hostId) {
                        _session.value = current.copy(controlMode = frame.mode)
                    }
                }

                else -> {}
            }
        }
    }

    /**
     * Encrypt and publish a frame to the relay pool.
     */
}
