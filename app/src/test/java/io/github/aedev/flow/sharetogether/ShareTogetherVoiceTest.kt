package io.github.aedev.flow.sharetogether

import io.github.aedev.flow.sharetogether.model.ShareTogetherFrame
import io.github.aedev.flow.sharetogether.voice.SpeechGate
import io.github.aedev.flow.sharetogether.voice.VoiceFrames
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareTogetherVoiceTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun voiceFramesPackAndUnpack() {
        val frame1 = byteArrayOf(1, 2, 3, 4, 5)
        val frame2 = byteArrayOf(10, 20, 30)
        val frame3 = ByteArray(100) { it.toByte() }

        val original = listOf(frame1, frame2, frame3)
        val packed = VoiceFrames.pack(original)

        val unpacked = VoiceFrames.unpack(packed)
        assertNotNull(unpacked)
        assertEquals(3, unpacked!!.size)
        assertTrue(frame1.contentEquals(unpacked[0]))
        assertTrue(frame2.contentEquals(unpacked[1]))
        assertTrue(frame3.contentEquals(unpacked[2]))
    }

    @Test
    fun voiceFramesEmptyUnpack() {
        val empty = VoiceFrames.unpack(ByteArray(0))
        assertNotNull(empty)
        assertTrue(empty!!.isEmpty())
    }

    @Test
    fun speechGateDetectsLoudVoice() {
        val gate = SpeechGate(hangFrames = 5)

        // Low volume ambient noise shouldn't open gate
        assertFalse(gate.next(100.0))
        assertFalse(gate.next(110.0))
        assertFalse(gate.open)

        // Consecutive loud speech opens the gate
        gate.next(1000.0)
        assertTrue(gate.next(1200.0))
        assertTrue(gate.open)

        // Brief quiet keeps gate open due to hangFrames
        assertTrue(gate.next(100.0))
        assertTrue(gate.open)
    }

    @Test
    fun voiceAudioChunkSerialization() {
        val chunk =
            ShareTogetherFrame.VoiceAudioChunk(
                memberId = "test-member-123",
                clipId = "clip-abc",
                seq = 1,
                cfg = "AABB",
                data = "AQIDBA==",
                isLast = false,
                durationMs = 192L,
            )

        val encoded = json.encodeToString(ShareTogetherFrame.serializer(), chunk)
        assertTrue(encoded.contains("voice_chunk"))
        assertTrue(encoded.contains("test-member-123"))

        val decoded = json.decodeFromString(ShareTogetherFrame.serializer(), encoded)
        assertTrue(decoded is ShareTogetherFrame.VoiceAudioChunk)
        val restored = decoded as ShareTogetherFrame.VoiceAudioChunk
        assertEquals("test-member-123", restored.memberId)
        assertEquals("clip-abc", restored.clipId)
        assertEquals(1, restored.seq)
        assertEquals(192L, restored.durationMs)
    }
}
