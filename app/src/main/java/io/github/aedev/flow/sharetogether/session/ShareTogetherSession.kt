package io.github.aedev.flow.sharetogether.session

import io.github.aedev.flow.sharetogether.model.RoomControlMode
import io.github.aedev.flow.sharetogether.model.RoomRole

/**
 * Live active session metadata for Share Together.
 */
data class ShareTogetherSession(
    val roomCode: String,
    val role: RoomRole,
    val myMemberId: String,
    val myName: String,
    val myAvatarId: Int,
    val hostId: String,
    val hostAddress: String = "",
    val controlMode: RoomControlMode = RoomControlMode.PARTY,
)
