package io.github.aedev.flow.sharetogether.session

import android.content.Context
import io.github.aedev.flow.sharetogether.crypto.ShareTogetherCrypto
import io.github.aedev.flow.sharetogether.model.RoomChatMessage
import io.github.aedev.flow.sharetogether.model.RoomControlMode
import io.github.aedev.flow.sharetogether.model.RoomEmojiReaction
import io.github.aedev.flow.sharetogether.model.RoomMember
import io.github.aedev.flow.sharetogether.model.RoomRole
import io.github.aedev.flow.sharetogether.model.ShareTogetherFrame
import io.github.aedev.flow.sharetogether.model.SyncMediaState
import io.github.aedev.flow.sharetogether.net.NostrRelayPool
import io.github.aedev.flow.sharetogether.voice.VoiceFrames
import io.github.aedev.flow.sharetogether.voice.VoicePlayer
import io.github.aedev.flow.sharetogether.voice.VoiceRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.crypto.spec.SecretKeySpec

/**
 * Singleton managing Share Together room lifecycle over decentralized Nostr relays.
 * Enables zero-cost, end-to-end encrypted room connections across any network (Chennai ↔ Hyderabad).
 */
object ShareTogetherManager {
    internal val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val frameHandler by lazy { ShareTogetherRoomFrameHandler(this) }
    private val roomMessaging by lazy { ShareTogetherRoomMessaging(this) }
    internal val json = Json { ignoreUnknownKeys = true }

    private val _session = MutableStateFlow<ShareTogetherSession?>(null)
    val session: StateFlow<ShareTogetherSession?> = _session.asStateFlow()
    internal val sessionState: MutableStateFlow<ShareTogetherSession?> get() = _session

    private val _members = MutableStateFlow<List<RoomMember>>(emptyList())
    val members: StateFlow<List<RoomMember>> = _members.asStateFlow()
    internal val membersState: MutableStateFlow<List<RoomMember>> get() = _members

    private val _chatMessages = MutableStateFlow<List<RoomChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<RoomChatMessage>> = _chatMessages.asStateFlow()
    internal val chatMessagesState: MutableStateFlow<List<RoomChatMessage>> get() = _chatMessages

    private val _recentReactions = MutableStateFlow<List<RoomEmojiReaction>>(emptyList())
    val recentReactions: StateFlow<List<RoomEmojiReaction>> = _recentReactions.asStateFlow()
    internal val recentReactionsState: MutableStateFlow<List<RoomEmojiReaction>> get() = _recentReactions

    private val _isMicMuted = MutableStateFlow(true)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()
    internal val isMicMutedState: MutableStateFlow<Boolean> get() = _isMicMuted

    private val _isDeafened = MutableStateFlow(false)
    val isDeafened: StateFlow<Boolean> = _isDeafened.asStateFlow()
    internal val isDeafenedState: MutableStateFlow<Boolean> get() = _isDeafened

    private val _isConnecting = MutableStateFlow(false)
    val isConnecting: StateFlow<Boolean> = _isConnecting.asStateFlow()

    private val _connectedRelaysCount = MutableStateFlow(0)
    val connectedRelaysCount: StateFlow<Int> = _connectedRelaysCount.asStateFlow()

    private val _remoteMediaState = MutableStateFlow<SyncMediaState?>(null)
    val remoteMediaState: StateFlow<SyncMediaState?> = _remoteMediaState.asStateFlow()
    internal val remoteMediaStateFlow: MutableStateFlow<SyncMediaState?> get() = _remoteMediaState

    private var relayPool: NostrRelayPool? = null
    private var activeSecretKey: SecretKeySpec? = null
    private var activeTopicTag: String? = null
    private var eventConsumerJob: Job? = null
    private var hostBroadcastJob: Job? = null
    private var joinKnockJob: Job? = null
    private var heartbeatJob: Job? = null
    private var relayReadinessJob: Job? = null
    private var relayCountJob: Job? = null
    internal var voicePlayer: VoicePlayer? = null
    private var voiceRecorder: VoiceRecorder? = null
    private var currentClipId = UUID.randomUUID().toString().take(12)
    private var voiceSeq = 0

    val isRoomActive: Boolean
        get() = _session.value != null

    val isHost: Boolean
        get() = _session.value?.role == RoomRole.HOST

    /**
     * Create and host a new Share Together room.
     */
    fun createRoom(
        context: Context? = null,
        hostName: String,
        avatarId: Int,
        controlMode: RoomControlMode = RoomControlMode.PARTY,
    ): String {
        leaveRoom()

        val roomCode = ShareTogetherCrypto.generateRoomCode()
        val topicTag = ShareTogetherCrypto.computeTopicTag(roomCode)
        val secretKey = ShareTogetherCrypto.deriveSecretKey(roomCode)

        activeTopicTag = topicTag
        activeSecretKey = secretKey

        val hostMemberId = UUID.randomUUID().toString()
        val hostMember =
            RoomMember(
                id = hostMemberId,
                name = hostName,
                avatarId = avatarId,
                isHost = true,
                isMuted = _isMicMuted.value,
            )

        val newSession =
            ShareTogetherSession(
                roomCode = roomCode,
                role = RoomRole.HOST,
                myMemberId = hostMemberId,
                myName = hostName,
                myAvatarId = avatarId,
                hostId = hostMemberId,
                hostAddress = "Global Nostr Relays",
                controlMode = controlMode,
            )

        _session.value = newSession
        _isConnecting.value = true
        _members.value = listOf(hostMember)
        context?.applicationContext?.let { voicePlayer = VoicePlayer(it) }
        _chatMessages.value =
            listOf(
                RoomChatMessage(
                    senderId = "system",
                    senderName = "OpenTube",
                    senderAvatarId = 0,
                    text = "Room $roomCode created! Share the code with friends anywhere in the world to join.",
                    isSystem = true,
                ),
            )

        // Start Nostr Relay Pool
        val pool = NostrRelayPool()
        relayPool = pool
        pool.start(topicTag)

        // Observe connected relays count
        relayCountJob =
            scope.launch {
                pool.connectedCount.collect { count ->
                    _connectedRelaysCount.value = count
                }
            }

        relayReadinessJob =
            scope.launch {
                while (isActive && _session.value?.myMemberId == hostMemberId) {
                    if (pool.connectedCount.value == 0) {
                        delay(500)
                        continue
                    }
                    val current = _session.value ?: break
                    val stateFrame =
                        ShareTogetherFrame.RoomState(
                            roomCode = current.roomCode,
                            hostId = current.myMemberId,
                            members = _members.value,
                            controlMode = current.controlMode,
                            mediaState = _remoteMediaState.value,
                        )
                    val eventId = publishFrame(stateFrame)
                    if (eventId == null) {
                        delay(500)
                        continue
                    }
                    val accepted =
                        withTimeoutOrNull(6_000) {
                            pool.acceptedEventIds.first { eventId in it }
                        }
                    if (accepted != null) {
                        _isConnecting.value = false
                        break
                    }
                }
            }

        // Listen for incoming frames from participants
        eventConsumerJob =
            scope.launch(Dispatchers.IO) {
                pool.events.collect { event ->
                    val decryptedJson = ShareTogetherCrypto.open(secretKey, topicTag, event.content) ?: return@collect
                    try {
                        val frame = json.decodeFromString(ShareTogetherFrame.serializer(), decryptedJson)
                        handleIncomingHostFrame(frame)
                    } catch (_: Exception) {
                    }
                }
            }

        // Periodic host sync heartbeat (every 1.5s) to keep all participants aligned
        hostBroadcastJob =
            scope.launch(Dispatchers.IO) {
                while (isActive) {
                    delay(1500)
                    val curSession = _session.value ?: break
                    if (_isConnecting.value) continue
                    if (curSession.role == RoomRole.HOST) {
                        val stateFrame =
                            ShareTogetherFrame.RoomState(
                                roomCode = curSession.roomCode,
                                hostId = curSession.myMemberId,
                                members = _members.value,
                                controlMode = curSession.controlMode,
                                mediaState = _remoteMediaState.value,
                            )
                        publishFrame(stateFrame)
                    }
                }
            }

        return roomCode
    }

    /**
     * Join an existing Share Together room using room code.
     */
    fun joinRoom(
        context: Context? = null,
        roomCodeOrAddress: String,
        memberName: String,
        avatarId: Int,
        onResult: (Boolean) -> Unit = {},
    ) {
        leaveRoom()
        _isConnecting.value = true

        val cleanCode = roomCodeOrAddress.trim().uppercase()
        val topicTag = ShareTogetherCrypto.computeTopicTag(cleanCode)
        val secretKey = ShareTogetherCrypto.deriveSecretKey(cleanCode)

        activeTopicTag = topicTag
        activeSecretKey = secretKey

        val myMemberId = UUID.randomUUID().toString()
        val preliminarySession =
            ShareTogetherSession(
                roomCode = cleanCode,
                role = RoomRole.PARTICIPANT,
                myMemberId = myMemberId,
                myName = memberName,
                myAvatarId = avatarId,
                hostId = "",
                hostAddress = "Global Nostr Relays",
            )
        _session.value = preliminarySession

        val myMember =
            RoomMember(
                id = myMemberId,
                name = memberName,
                avatarId = avatarId,
                isHost = false,
                isMuted = _isMicMuted.value,
            )
        _members.value = listOf(myMember)
        context?.applicationContext?.let { voicePlayer = VoicePlayer(it) }
        _chatMessages.value =
            listOf(
                RoomChatMessage(
                    senderId = "system",
                    senderName = "OpenTube",
                    senderAvatarId = 0,
                    text = "Connecting to room $cleanCode over global relays...",
                    isSystem = true,
                ),
            )

        val pool = NostrRelayPool()
        relayPool = pool
        pool.start(topicTag)

        relayCountJob =
            scope.launch {
                pool.connectedCount.collect { count ->
                    _connectedRelaysCount.value = count
                }
            }

        var isRoomAcknowledged = false

        // Listen for incoming frames from host
        eventConsumerJob =
            scope.launch(Dispatchers.IO) {
                pool.events.collect { event ->
                    val decryptedJson = ShareTogetherCrypto.open(secretKey, topicTag, event.content) ?: return@collect
                    try {
                        val frame = json.decodeFromString(ShareTogetherFrame.serializer(), decryptedJson)
                        handleIncomingParticipantFrame(frame)
                        if (!isRoomAcknowledged) {
                            val acknowledged =
                                when (frame) {
                                    is ShareTogetherFrame.RoomState -> frame.members.any { it.id == myMemberId }
                                    is ShareTogetherFrame.MemberJoined -> frame.member.id == myMemberId
                                    else -> false
                                }
                            if (acknowledged) {
                                isRoomAcknowledged = true
                                withContext(Dispatchers.Main) {
                                    _isConnecting.value = false
                                    onResult(true)
                                }
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }

        // Send knock / join frame repeatedly until acknowledged or timeout (15s)
        joinKnockJob =
            scope.launch(Dispatchers.IO) {
                val joinFrame = ShareTogetherFrame.Join(member = myMember, roomCode = cleanCode)
                var attempts = 0
                while (isActive && !isRoomAcknowledged && attempts < 10) {
                    publishFrame(joinFrame)
                    delay(1500)
                    attempts++
                }
                if (!isRoomAcknowledged) {
                    // Fallback: If room state was received from host, complete join
                    if (_session.value?.hostId?.isNotBlank() == true) {
                        isRoomAcknowledged = true
                        withContext(Dispatchers.Main) {
                            _isConnecting.value = false
                            onResult(true)
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            leaveRoom()
                            _isConnecting.value = false
                            onResult(false)
                        }
                    }
                }
            }

        // Periodic participant heartbeat to maintain live presence
        heartbeatJob =
            scope.launch(Dispatchers.IO) {
                while (isActive) {
                    delay(8000)
                    val cur = _session.value ?: break
                    if (cur.role == RoomRole.PARTICIPANT) {
                        publishFrame(ShareTogetherFrame.Heartbeat(myMember))
                    }
                }
            }
    }

    /**
     * Handle incoming frames on Host.
     */
    private fun handleIncomingHostFrame(frame: ShareTogetherFrame) = frameHandler.handleHost(frame)

    private fun handleIncomingParticipantFrame(frame: ShareTogetherFrame) = frameHandler.handleParticipant(frame)

    internal fun publishFrame(frame: ShareTogetherFrame): String? {
        val pool = relayPool ?: return null
        val key = activeSecretKey ?: return null
        val tag = activeTopicTag ?: return null

        return try {
            val plainJson = json.encodeToString(ShareTogetherFrame.serializer(), frame)
            val sealedCiphertext = ShareTogetherCrypto.seal(key, tag, plainJson)
            pool.publishEvent(sealedCiphertext, tag)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Leave the room and clean up state.
     */
    fun leaveRoom() {
        val cur = _session.value
        if (cur != null) {
            publishFrame(ShareTogetherFrame.Leave(cur.myMemberId))
        }

        eventConsumerJob?.cancel()
        eventConsumerJob = null
        hostBroadcastJob?.cancel()
        hostBroadcastJob = null
        joinKnockJob?.cancel()
        joinKnockJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        relayCountJob?.cancel()
        relayCountJob = null
        relayReadinessJob?.cancel()
        relayReadinessJob = null

        relayPool?.close()
        relayPool = null
        activeSecretKey = null
        activeTopicTag = null

        voiceRecorder?.stop()
        voiceRecorder = null
        voicePlayer?.stop()
        voicePlayer = null

        _session.value = null
        _members.value = emptyList()
        _chatMessages.value = emptyList()
        _recentReactions.value = emptyList()
        _remoteMediaState.value = null
        _isConnecting.value = false
        _isMicMuted.value = true
        _isDeafened.value = false
        _connectedRelaysCount.value = 0
    }

    /**
     * Send a text chat message in the room.
     */
    fun sendChatMessage(text: String) = roomMessaging.sendChatMessage(text)

    fun sendEmojiReaction(emoji: String) = roomMessaging.sendEmojiReaction(emoji)

    /**
     * Kick a member from the room (Host only).
     */
    fun kickMember(targetMemberId: String) {
        val currentSession = _session.value ?: return
        if (currentSession.role != RoomRole.HOST) return
        val target = _members.value.find { it.id == targetMemberId } ?: return
        _members.value = _members.value.filter { it.id != targetMemberId }

        val sysMsg =
            RoomChatMessage(
                senderId = "system",
                senderName = "OpenTube",
                text = "${target.name} was removed by host",
                isSystem = true,
            )
        _chatMessages.value += sysMsg
        publishFrame(ShareTogetherFrame.Kick(targetMemberId))
        publishFrame(ShareTogetherFrame.Chat(sysMsg))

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

    /**
     * Toggle microphone mute/unmute.
     */
    fun toggleMicMute(): Boolean {
        val currentSession = _session.value ?: return false
        val newMute = !_isMicMuted.value
        if (!newMute && !startVoiceRecording()) return false
        _isMicMuted.value = newMute

        _members.value =
            _members.value.map { member ->
                if (member.id == currentSession.myMemberId) {
                    member.copy(isMuted = newMute, isSpeaking = if (newMute) false else member.isSpeaking)
                } else {
                    member
                }
            }

        if (newMute) {
            voiceRecorder?.muted = true
            voiceRecorder?.stop()
            voiceRecorder = null
        }

        val voiceFrame =
            ShareTogetherFrame.VoiceStatus(
                memberId = currentSession.myMemberId,
                isMuted = newMute,
                isSpeaking = false,
            )
        publishFrame(voiceFrame)
        return true
    }

    private fun startVoiceRecording(): Boolean {
        voiceRecorder?.stop()
        currentClipId = UUID.randomUUID().toString().take(12)
        voiceSeq = 0

        val recorder =
            VoiceRecorder(
                onSpeaking = { isTalking ->
                    val s = _session.value ?: return@VoiceRecorder
                    _members.value =
                        _members.value.map { m ->
                            if (m.id == s.myMemberId) m.copy(isSpeaking = isTalking) else m
                        }
                    publishFrame(ShareTogetherFrame.VoiceStatus(s.myMemberId, isMuted = false, isSpeaking = isTalking))
                },
                onPiece = { cfg, frames, ms, isLast ->
                    val s = _session.value ?: return@VoiceRecorder
                    val dataStr = android.util.Base64.encodeToString(VoiceFrames.pack(frames), android.util.Base64.NO_WRAP)
                    val cfgStr = cfg?.let { android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) }
                    val chunk =
                        ShareTogetherFrame.VoiceAudioChunk(
                            memberId = s.myMemberId,
                            clipId = currentClipId,
                            seq = voiceSeq++,
                            cfg = cfgStr,
                            data = dataStr,
                            isLast = isLast,
                            durationMs = ms,
                        )
                    publishFrame(chunk)
                    if (isLast) {
                        currentClipId = UUID.randomUUID().toString().take(12)
                        voiceSeq = 0
                    }
                },
            )
        if (recorder.start()) {
            voiceRecorder = recorder
            return true
        }
        return false
    }

    /**
     * Toggle deafen (mute incoming voice audio).
     */
    fun toggleDeafen() {
        val newDeafen = !_isDeafened.value
        _isDeafened.value = newDeafen
        if (newDeafen) {
            voicePlayer?.stop()
        }
    }

    /**
     * Update room control mode (Host DJ vs. Party).
     */
    fun setControlMode(mode: RoomControlMode) {
        val currentSession = _session.value ?: return
        if (currentSession.role != RoomRole.HOST) return

        _session.value = currentSession.copy(controlMode = mode)
        val modeText = if (mode == RoomControlMode.HOST_DJ) "Host DJ Mode" else "Party Mode"
        val sysMsg =
            RoomChatMessage(
                senderId = "system",
                senderName = "OpenTube",
                senderAvatarId = 0,
                text = "Room mode changed to $modeText",
                isSystem = true,
            )
        _chatMessages.value += sysMsg

        publishFrame(ShareTogetherFrame.UpdateControlMode(mode, currentSession.myMemberId))
        publishFrame(ShareTogetherFrame.Chat(sysMsg))
    }

    /**
     * Broadcast media playback state from local player to room members.
     */
    fun broadcastMediaState(state: SyncMediaState) {
        val currentSession = _session.value ?: return
        if (currentSession.role != RoomRole.HOST && currentSession.controlMode == RoomControlMode.HOST_DJ) {
            return
        }
        _remoteMediaState.value = state
        publishFrame(ShareTogetherFrame.SyncMedia(state, currentSession.myMemberId))
    }

    /**
     * Apply remote media state received from host or another member.
     */
    fun applyRemoteMediaState(state: SyncMediaState) {
        _remoteMediaState.value = state
    }
}
