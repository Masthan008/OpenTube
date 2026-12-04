package io.github.aedev.flow.sharetogether.session

import io.github.aedev.flow.sharetogether.model.RoomChatMessage
import io.github.aedev.flow.sharetogether.model.RoomEmojiReaction
import io.github.aedev.flow.sharetogether.model.ShareTogetherFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class ShareTogetherRoomMessaging(private val manager: ShareTogetherManager) {
    private val scope get() = manager.scope
    private val _session get() = manager._session
    private val _chatMessages get() = manager._chatMessages
    private val _recentReactions get() = manager._recentReactions
    private fun publishFrame(frame: ShareTogetherFrame) = manager.publishFrame(frame)
    fun sendChatMessage(text: String) {
        val currentSession = _session.value ?: return
        if (text.isBlank()) return

        val msg =
            RoomChatMessage(
                senderId = currentSession.myMemberId,
                senderName = currentSession.myName,
                senderAvatarId = currentSession.myAvatarId,
                text = text.trim(),
            )
        _chatMessages.value += msg
        publishFrame(ShareTogetherFrame.Chat(msg))
    }

    /**
     * Send a live floating emoji reaction particle burst.
     */

    fun sendEmojiReaction(emoji: String) {
        val currentSession = _session.value ?: return
        val reaction =
            RoomEmojiReaction(
                emoji = emoji,
                senderName = currentSession.myName,
            )
        _recentReactions.value += reaction
        publishFrame(ShareTogetherFrame.Reaction(reaction))

        val reactionMsg =
            RoomChatMessage(
                senderId = "reaction",
                senderName = currentSession.myName,
                text = "${currentSession.myName} reacted $emoji",
                isSystem = true,
            )
        _chatMessages.value += reactionMsg

        scope.launch {
            delay(3500)
            _recentReactions.value = _recentReactions.value.filter { it.id != reaction.id }
        }
    }
}
