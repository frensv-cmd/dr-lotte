package nl.drlotte.app.session

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

/**
 * Plays Dr. Lotte's pre-rendered Dutch clips (ElevenLabs, same voice as the coach) from
 * assets/audio/<key>.mp3. If a clip is missing it falls back to Android's Dutch TTS, so a
 * session never goes silent by accident.
 */
class ClipPlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingTts: Pair<String, () -> Unit>? = null
    private var ttsText: String? = null
    private var ttsDone: (() -> Unit)? = null
    private val durations = HashMap<String, Long?>()

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    fun hasClip(key: String) = runCatching { context.assets.openFd("audio/$key.mp3").close(); true }.getOrDefault(false)

    /** Length of what will be played for [u]: the clip, the bell, or an estimate for TTS. */
    fun durationOf(u: Utterance): Long = when {
        u.key == BELL -> BELL_MS
        else -> durationMs(u.key) ?: Sequencer.estimateSpeechMs(u.text)
    }

    fun durationMs(key: String): Long? = durations.getOrPut(key) {
        runCatching {
            context.assets.openFd("audio/$key.mp3").use { fd ->
                MediaMetadataRetriever().run {
                    setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    release(); d
                }
            }
        }.getOrNull()
    }

    fun play(key: String, text: String, onDone: () -> Unit) {
        stopCurrent()
        if (key == BELL) {
            nl.drlotte.app.voice.Bell.ring()
            val r = Runnable { onDone() }
            bellDone = r
            main.postDelayed(r, BELL_MS)
            return
        }
        if (hasClip(key)) {
            runCatching {
                val mp = MediaPlayer()
                context.assets.openFd("audio/$key.mp3").use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                mp.setAudioAttributes(attrs)
                mp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
                mp.setOnCompletionListener { onDone() }
                mp.setOnErrorListener { _, what, extra -> Log.w(TAG, "clip error $what/$extra"); onDone(); true }
                mp.prepare()
                mp.start()
                player = mp
                return
            }.onFailure { Log.w(TAG, "clip $key failed, using TTS", it) }
        }
        speakTts(text, onDone)
    }

    private fun speakTts(text: String, onDone: () -> Unit) {
        ttsText = text; ttsDone = onDone
        val engine = tts
        if (engine == null) {
            pendingTts = text to onDone
            tts = TextToSpeech(context) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                tts?.apply {
                    language = Locale.forLanguageTag("nl-NL")
                    setSpeechRate(0.85f)
                    setAudioAttributes(attrs)
                    setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {}
                        override fun onDone(id: String?) { mainDone() }
                        @Deprecated("Deprecated in Java") override fun onError(id: String?) { mainDone() }
                    })
                }
                val p = pendingTts; pendingTts = null
                if (p != null) { if (ttsReady) speakTts(p.first, p.second) else p.second() }
            }
            return
        }
        if (!ttsReady) { onDone(); return }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u${System.nanoTime()}")
    }

    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private fun mainDone() = main.post { val d = ttsDone; ttsDone = null; ttsText = null; d?.invoke() }

    fun pause() {
        player?.let { if (it.isPlaying) it.pause() }
        if (ttsText != null) tts?.stop() // TTS cannot pause; the utterance is repeated on resume
    }

    fun resume() {
        player?.start()
        val t = ttsText; val d = ttsDone
        if (player == null && t != null && d != null) speakTts(t, d)
    }

    private var bellDone: Runnable? = null

    private fun stopCurrent() {
        bellDone?.let { main.removeCallbacks(it) }; bellDone = null
        player?.run { setOnCompletionListener(null); runCatching { stop() }; release() }
        player = null
        ttsDone = null; ttsText = null
        tts?.stop()
    }

    fun release() {
        stopCurrent()
        tts?.shutdown(); tts = null
    }

    companion object {
        private const val TAG = "ClipPlayer"
        const val BELL = "bell"
        const val BELL_MS = 4_200L
    }
}
