package nl.drlotte.app.voice

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

const val SAMPLE_RATE = 16_000

/** Streams the agent's PCM 16 kHz mono audio. */
class PcmPlayer {
    private val exec = Executors.newSingleThreadExecutor()
    @Volatile private var written = 0L
    private val track: AudioTrack = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
        )
        .setAudioFormat(
            AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
        )
        .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT) * 4, 32_000))
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build().also { it.play() }

    fun write(pcm: ByteArray) = exec.execute {
        runCatching { track.write(pcm, 0, pcm.size); written += pcm.size / 2 }
    }

    /** True while queued audio has not been played yet. */
    val speaking: Boolean get() = runCatching { written - (track.playbackHeadPosition.toLong() and 0xffffffffL) > 800 }.getOrDefault(false)

    fun flush() = exec.execute {
        runCatching { track.pause(); track.flush(); track.play() }
        written = (track.playbackHeadPosition.toLong() and 0xffffffffL)
    }

    fun release() {
        exec.shutdownNow()
        runCatching { track.stop(); track.release() }
    }
}

/** Captures the microphone as PCM 16 kHz mono in 100 ms chunks. */
class MicRecorder(private val onChunk: (ByteArray) -> Unit) {
    private var record: AudioRecord? = null
    private var thread: Thread? = null
    @Volatile var muted = false
    @Volatile private var running = false

    @SuppressLint("MissingPermission") // checked by the UI before starting
    fun start(): Boolean {
        val min = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val r = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 6400))
        }.getOrNull() ?: return false
        if (r.state != AudioRecord.STATE_INITIALIZED) { r.release(); return false }
        if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(r.audioSessionId)?.enabled = true
        if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(r.audioSessionId)?.enabled = true
        record = r
        running = true
        r.startRecording()
        thread = Thread {
            val buf = ByteArray(3200)
            val silence = ByteArray(3200)
            while (running) {
                val n = r.read(buf, 0, buf.size)
                if (n > 0) onChunk(if (muted) silence.copyOf(n) else buf.copyOf(n))
            }
        }.apply { name = "drlotte-mic"; start() }
        return true
    }

    fun stop() {
        running = false
        thread?.join(300); thread = null
        record?.run { runCatching { stop() }; release() }
        record = null
    }

    companion object {
        fun echoCancelAvailable() = AcousticEchoCanceler.isAvailable()
    }
}

/** A soft synthesized bell for the end of a silent timer (no audio files, no music). */
object Bell {
    fun ring() {
        Thread {
            val seconds = 4.0
            val n = (SAMPLE_RATE * seconds).toInt()
            val pcm = ShortArray(n)
            for (i in 0 until n) {
                val t = i.toDouble() / SAMPLE_RATE
                val env = exp(-t * 1.3) * minOf(1.0, t * 200)
                val v = 0.55 * sin(2 * PI * 528 * t) + 0.25 * sin(2 * PI * 1056 * t) + 0.12 * sin(2 * PI * 1584.7 * t)
                pcm[i] = (v * env * 0.35 * Short.MAX_VALUE).toInt().toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(n * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            runCatching {
                track.write(pcm, 0, n)
                track.play()
                Thread.sleep((seconds * 1000).toLong() + 200)
            }
            track.release()
        }.start()
    }
}
