package io.github.aedev.flow.sharetogether.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.util.Base64
import android.util.Log
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Packaging AAC frames for network transmission: each framed with a 2-byte big-endian length.
 */
object VoiceFrames {
    fun pack(frames: List<ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        frames.forEach { f ->
            require(f.size <= 0xFFFF)
            out.write(f.size ushr 8)
            out.write(f.size and 0xFF)
            out.write(f)
        }
        return out.toByteArray()
    }

    fun unpack(data: ByteArray): List<ByteArray>? {
        val frames = mutableListOf<ByteArray>()
        var i = 0
        while (i < data.size) {
            if (i + 2 > data.size) return null
            val n = ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
            if (n == 0 || i + n > data.size) return null
            frames += data.copyOfRange(i, i + n)
            i += n
        }
        return frames
    }
}

private const val RATE = 16_000
private const val BITRATE = 24_000
private const val MIME = MediaFormat.MIMETYPE_AUDIO_AAC
private const val FRAME_SAMPLES = 1024
private const val TAG = "ShareTogetherVoice"

private fun framesMs(frames: Int): Long = frames * FRAME_SAMPLES * 1000L / RATE

/**
 * Voice activity detector (VAD): dynamic noise floor tracking that opens the gate
 * when speech loudness exceeds room ambient floor, keeping it open across inter-word pauses.
 */
internal class SpeechGate(
    private val hangFrames: Int = 10,
) {
    private var floor = 120.0
    private var loudRun = 0
    private var hang = 0
    var open = false
        private set

    fun next(rms: Double): Boolean {
        val loud = rms > maxOf(floor * 2.2, 260.0)
        floor =
            when {
                rms < floor -> floor * 0.8 + rms * 0.2
                open -> floor * 0.995 + rms * 0.005
                else -> floor * 0.98 + rms * 0.02
            }.coerceIn(25.0, 6_000.0)

        if (loud) {
            loudRun++
            if (loudRun >= 2) {
                open = true
                hang = hangFrames
            }
        } else {
            loudRun = 0
            if (open && --hang <= 0) open = false
        }
        return open
    }

    companion object {
        fun rms(
            pcm: ByteArray,
            bytes: Int,
        ): Double {
            var sum = 0.0
            val n = bytes / 2
            if (n == 0) return 0.0
            for (i in 0 until n) {
                val v = ((pcm[2 * i + 1].toInt() shl 8) or (pcm[2 * i].toInt() and 0xFF)).toShort().toDouble()
                sum += v * v
            }
            return kotlin.math.sqrt(sum / n)
        }
    }
}

/**
 * Microphone voice recorder using hardware AAC-LC encoding and dynamic speech detection.
 */
class VoiceRecorder(
    private val onSpeaking: (Boolean) -> Unit,
    private val onPiece: (cfg: ByteArray?, frames: List<ByteArray>, msSoFar: Long, isLast: Boolean) -> Unit,
) {
    @Volatile private var running = false

    @Volatile var muted = false
    private var worker: Thread? = null

    val isRecording get() = running

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return false
        val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return false

        val record =
            runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 4,
                )
            }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED } ?: return false

        val codec =
            runCatching {
                MediaCodec.createEncoderByType(MIME).apply {
                    configure(
                        MediaFormat.createAudioFormat(MIME, RATE, 1).apply {
                            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                            setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
                            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, minBuf * 4)
                        },
                        null,
                        null,
                        MediaCodec.CONFIGURE_FLAG_ENCODE,
                    )
                    start()
                }
            }.getOrNull() ?: run {
                record.release()
                return false
            }

        running = true
        if (runCatching {
                record.startRecording()
                record.recordingState == AudioRecord.RECORDSTATE_RECORDING
            }.getOrDefault(false).not()
        ) {
            running = false
            record.release()
            runCatching { codec.stop() }
            codec.release()
            return false
        }
        worker =
            thread(name = "st-voice-record", isDaemon = true) {
                try {
                    encode(record, codec)
                } catch (e: Exception) {
                    Log.w(TAG, "Recording loop error", e)
                } finally {
                    runCatching { record.stop() }
                    record.release()
                    runCatching { codec.stop() }
                    codec.release()
                    running = false
                    onSpeaking(false)
                }
            }
        return true
    }

    fun stop() {
        running = false
        worker?.interrupt()
        worker = null
    }

    private fun encode(
        record: AudioRecord,
        codec: MediaCodec,
    ) {
        val info = MediaCodec.BufferInfo()
        val pcm = ByteArray(FRAME_SAMPLES * 2)
        var cfg: ByteArray? = null
        var pending = mutableListOf<ByteArray>()
        var samplesIn = 0L
        var eosQueued = false
        var done = false
        // Send small bursts (3 frames ~ 192ms) for real-time responsiveness
        val framesPerPiece = 3
        val speech = SpeechGate()
        val voiced = ArrayDeque<Boolean>()
        val preroll = ArrayDeque<ByteArray>()
        var spurt = false
        var spurtFrames = 0
        var micGone = false

        while (!done && running) {
            if (!eosQueued) {
                val inIndex = codec.dequeueInputBuffer(10_000)
                if (inIndex >= 0) {
                    val buf = codec.getInputBuffer(inIndex)!!
                    if (!running || micGone) {
                        codec.queueInputBuffer(inIndex, 0, 0, samplesIn * 1_000_000 / RATE, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        eosQueued = true
                    } else {
                        val n = record.read(pcm, 0, minOf(pcm.size, buf.capacity()))
                        if (n > 0) {
                            buf.clear()
                            buf.put(pcm, 0, n)
                            codec.queueInputBuffer(inIndex, 0, n, samplesIn * 1_000_000 / RATE, 0)
                            samplesIn += n / 2
                            voiced.addLast(speech.next(SpeechGate.rms(pcm, n)) && !muted)
                        } else {
                            if (n < 0) micGone = true
                            codec.queueInputBuffer(inIndex, 0, 0, samplesIn * 1_000_000 / RATE, 0)
                        }
                    }
                }
            }

            var outIndex = codec.dequeueOutputBuffer(info, 10_000)
            while (outIndex >= 0) {
                val out = codec.getOutputBuffer(outIndex)!!
                val bytes =
                    ByteArray(info.size).also {
                        out.position(info.offset)
                        out.get(it)
                    }
                val isCfg = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                codec.releaseOutputBuffer(outIndex, false)
                val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                if (eos) done = true

                if (isCfg) {
                    cfg = bytes
                } else if (cfg != null) {
                    val talk = bytes.isNotEmpty() && (voiced.removeFirstOrNull() ?: spurt)
                    if (talk) {
                        if (!spurt) {
                            spurt = true
                            pending = preroll.toMutableList()
                            preroll.clear()
                            spurtFrames = pending.size
                            onSpeaking(true)
                        }
                        pending += bytes
                        spurtFrames++
                    } else if (bytes.isNotEmpty()) {
                        preroll.addLast(bytes)
                        while (preroll.size > 3) preroll.removeFirst()
                    }

                    val end = spurt && (!talk || eos)
                    if (spurt && (pending.size >= framesPerPiece || end)) {
                        onPiece(cfg, pending, framesMs(spurtFrames), end)
                        pending = mutableListOf()
                    }
                    if (end) {
                        spurt = false
                        onSpeaking(false)
                    }
                }

                if (eos) break
                outIndex = codec.dequeueOutputBuffer(info, 0)
            }
        }
    }
}

/**
 * Incoming voice playback using hardware AAC decoding and low-latency AudioTrack streaming.
 */
class VoicePlayer(
    private val context: Context,
) {
    private class PlayJob(
        val id: String,
        @Volatile var cfg: ByteArray?,
        val pieces: LinkedBlockingQueue<VoicePiece> = LinkedBlockingQueue(),
        @Volatile var ended: Boolean = false,
        @Volatile var lastSequence: Int? = null,
        @Volatile var stopped: Boolean = false,
    )

    private data class VoicePiece(
        val sequence: Int,
        val frames: List<ByteArray>,
        val isLast: Boolean,
    )

    private val activeJobs = ConcurrentHashMap<String, PlayJob>()

    @Volatile var isSpeaking: Boolean = false
        private set

    fun playChunk(
        clipId: String,
        sequence: Int,
        cfgBase64: String?,
        dataBase64: String,
        isLast: Boolean,
    ) {
        val frames = VoiceFrames.unpack(Base64.decode(dataBase64, Base64.NO_WRAP)) ?: return
        val cfgBytes = cfgBase64?.let { Base64.decode(it, Base64.NO_WRAP) }

        val job =
            activeJobs.getOrPut(clipId) {
                PlayJob(clipId, cfgBytes).also { j ->
                    thread(name = "st-voice-play-$clipId", isDaemon = true) {
                        runCatching {
                            decodeAndPlay(j)
                        }.onFailure { Log.w(TAG, "Voice playback failed for $clipId", it) }
                        activeJobs.remove(clipId)
                        if (activeJobs.isEmpty()) {
                            isSpeaking = false
                        }
                    }
                }
            }

        if (job.cfg == null && cfgBytes != null) job.cfg = cfgBytes

        job.pieces.put(VoicePiece(sequence, frames, isLast))
        if (isLast) {
            job.lastSequence = sequence
            job.ended = true
        }
    }

    fun stop() {
        activeJobs.values.forEach { it.stopped = true }
        activeJobs.clear()
        isSpeaking = false
    }

    private fun decodeAndPlay(job: PlayJob) {
        val configDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
        while (job.cfg == null && !job.stopped && System.nanoTime() < configDeadline) {
            Thread.sleep(25)
        }
        val codecConfig = job.cfg ?: return

        isSpeaking = true

        val format =
            MediaFormat.createAudioFormat(MIME, RATE, 1).apply {
                setByteBuffer("csd-0", ByteBuffer.wrap(codecConfig))
            }

        val codec =
            runCatching {
                MediaCodec.createDecoderByType(MIME).apply {
                    configure(format, null, null, 0)
                    start()
                }
            }.getOrNull() ?: return

        val minBuf = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track =
            AudioTrack
                .Builder()
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                ).setAudioFormat(
                    AudioFormat
                        .Builder()
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build(),
                ).setBufferSizeInBytes(minBuf * 4)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

        track.play()
        val info = MediaCodec.BufferInfo()
        var pts = 0L
        val frames = ArrayDeque<ByteArray>()
        val pendingPieces = sortedMapOf<Int, VoicePiece>()
        var inputDone = false
        var waitedMs = 0L
        var missingSequenceWaitMs = 0L
        var nextSequence = 0

        try {
            while (!job.stopped) {
                if (frames.isEmpty() && !inputDone) {
                    val piece = job.pieces.poll(100, TimeUnit.MILLISECONDS)
                    if (piece != null) {
                        pendingPieces.putIfAbsent(piece.sequence, piece)
                        waitedMs = 0L
                    } else {
                        waitedMs += 100L
                        if (pendingPieces.containsKey(nextSequence)) {
                            missingSequenceWaitMs = 0L
                        } else if (pendingPieces.isNotEmpty()) {
                            missingSequenceWaitMs += 100L
                            if (missingSequenceWaitMs >= 350L) {
                                nextSequence = pendingPieces.firstKey()
                                missingSequenceWaitMs = 0L
                            }
                        }
                        while (true) {
                            val ready = pendingPieces.remove(nextSequence) ?: break
                            frames.addAll(ready.frames)
                            nextSequence++
                        }
                        if ((job.lastSequence?.let { nextSequence > it } == true) || waitedMs > 3500L) {
                            inputDone = true
                        }
                    }
                }

                if (frames.isNotEmpty() || inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        if (frames.isEmpty()) {
                            codec.queueInputBuffer(inIndex, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        } else {
                            val f = frames.removeFirst()
                            codec.getInputBuffer(inIndex)!!.apply {
                                clear()
                                put(f)
                            }
                            codec.queueInputBuffer(inIndex, 0, f.size, pts, 0)
                            pts += FRAME_SAMPLES * 1_000_000L / RATE
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                if (outIndex >= 0) {
                    val out = codec.getOutputBuffer(outIndex)!!
                    val pcm =
                        ByteArray(info.size).also {
                            out.position(info.offset)
                            out.get(it)
                        }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (pcm.isNotEmpty()) {
                        track.write(pcm, 0, pcm.size)
                    }
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        } finally {
            runCatching { track.stop() }
            track.release()
            runCatching { codec.stop() }
            codec.release()
        }
    }
}
