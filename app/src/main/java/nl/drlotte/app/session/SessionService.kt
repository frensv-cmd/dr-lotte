package nl.drlotte.app.session

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.drlotte.app.DrLotteApp
import nl.drlotte.app.MainActivity
import nl.drlotte.app.R
import nl.drlotte.app.content.Breathing
import nl.drlotte.app.content.Guided
import nl.drlotte.app.content.Programs
import nl.drlotte.app.content.Scripts
import nl.drlotte.app.content.Vipassana
import nl.drlotte.app.data.SessionMemory
import nl.drlotte.app.data.Store

/**
 * Foreground media service that runs every voice-guided session (breathing, short
 * exercises, silent sitting, Vipassana/Anapana). It holds a partial wake lock during
 * intro, practicing and outro, so the timeline keeps running (and Dr. Lotte keeps
 * speaking) when the screen locks during a long silence.
 */
class SessionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loop: Job? = null
    private var seq: Sequencer? = null
    private var script: Script? = null
    private var handsFree = false
    private lateinit var player: ClipPlayer
    private var wakeLock: PowerManager.WakeLock? = null
    private var focusRequest: AudioFocusRequest? = null
    private var paused = false
    private var lastTick = 0L
    private var lastNotified = 0L
    private var lastPublished = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        player = ClipPlayer(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> intent.getStringExtra(EXTRA_ID)?.let {
                begin(
                    it,
                    intent.getIntExtra(EXTRA_CYCLES, -1).takeIf { c -> c > 0 },
                    intent.getIntExtra(EXTRA_MINUTES, -1).takeIf { m -> m > 0 },
                    intent.getBooleanExtra(EXTRA_HANDS_FREE, false),
                )
            } ?: stopSelf()
            ACTION_PAUSE -> setPaused(true)
            ACTION_RESUME -> setPaused(false)
            ACTION_STOP -> finish(stoppedEarly = true)
            else -> if (seq == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun buildScript(id: String, cycles: Int?, minutes: Int?): Script? {
        val scripts = Scripts(Programs.voice(this)) { player.durationOf(it) }
        val purpose = Programs.purposeFor(Store.completedCount(id))
        Breathing.byId(id)?.let { return scripts.breath(it, cycles ?: it.defaultCycles, purpose) }
        Guided.byId(id)?.let { return scripts.guided(it, purpose) }
        if (id == Programs.SILENT_ID) return scripts.silent(minutes ?: 5, purpose)
        Vipassana.load(this).exercises.firstOrNull { it.id == id }?.let { return scripts.vipassana(it, purpose) }
        return null
    }

    private fun begin(id: String, cycles: Int?, minutes: Int?, handsFree: Boolean) {
        Store.init(this)
        teardown()
        val sc = buildScript(id, cycles, minutes) ?: return stopSelf()
        script = sc
        this.handsFree = handsFree
        val s = Sequencer(sc) { player.durationOf(it) }
        seq = s
        paused = false
        publish()
        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification(),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
        )
        acquireWakeLock(s.plannedTotalMs)
        requestFocus()
        handle(s.start())
        lastTick = SystemClock.elapsedRealtime()
        loop = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                val now = SystemClock.elapsedRealtime()
                val dt = now - lastTick
                lastTick = now
                if (!paused) handle(s.advance(dt))
                if (now - lastPublished >= 200) { lastPublished = now; publish() }
                if (now - lastNotified > 5_000) { lastNotified = now; notifyUpdate() }
            }
        }
    }

    private fun handle(actions: List<SeqAction>) {
        val s = seq ?: return
        for (a in actions) when (a) {
            is SeqAction.Speak -> player.play(a.utterance.key, a.utterance.text) {
                if (seq === s) handle(s.onSpeechFinished())
            }
            is SeqAction.PhaseChanged -> {
                if (a.phase == Phase.COMPLETED) { finish(stoppedEarly = false); return }
                notifyUpdate()
            }
        }
        publish()
    }

    private fun setPaused(p: Boolean) {
        if (seq == null || paused == p) return
        paused = p
        lastTick = SystemClock.elapsedRealtime()
        if (p) player.pause() else player.resume()
        publish(); notifyUpdate()
    }

    private fun finish(stoppedEarly: Boolean) {
        val s = seq ?: return stopSelf()
        val sc = script!!
        val elapsedSec = (s.elapsedMs / 1000).toInt()
        if (!stoppedEarly || elapsedSec >= 60) Store.addPractice(sc.id, sc.title, elapsedSec, completed = !stoppedEarly)
        if (!stoppedEarly) SessionMemory.rememberPractice(sc.id, sc.title)
        SessionController._state.value = SessionController.state.value.copy(
            phase = Phase.COMPLETED, paused = false, speaking = false, stoppedEarly = stoppedEarly,
            elapsedMs = s.elapsedMs, handsFree = handsFree,
        )
        teardown()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun teardown() {
        loop?.cancel(); loop = null
        seq = null
        player.release()
        player = ClipPlayer(this)
        abandonFocus()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun publish() {
        val s = seq ?: return
        val sc = script ?: return
        SessionController._state.value = SessionUiState(
            exerciseId = sc.id, title = sc.title, phase = s.phase,
            paused = paused, speaking = s.speaking != null,
            elapsedMs = s.elapsedMs, totalMs = maxOf(s.plannedTotalMs, s.elapsedMs),
            practiceMs = s.practiceMs, breath = sc.breath, handsFree = handsFree,
        )
    }

    private fun acquireWakeLock(plannedMs: Long) {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DrLotte:session").apply {
            setReferenceCounted(false)
            acquire(plannedMs + 30 * 60_000L) // generous cap incl. pauses; released at the end
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) setPaused(true)
    }

    private fun requestFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener(focusListener)
            .setWillPauseWhenDucked(true)
            .build()
        am.requestAudioFocus(req)
        focusRequest = req
    }

    private fun abandonFocus() {
        focusRequest?.let { (getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun pending(action: String, code: Int) = PendingIntent.getService(
        this, code, Intent(this, SessionService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun buildNotification(): Notification {
        val s = seq
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val phaseText = when (s?.phase) {
            Phase.INTRO -> "Dr. Lotte leidt je in"
            Phase.PRACTICING -> if (s.speaking != null) "Dr. Lotte spreekt" else "Stilte"
            Phase.OUTRO -> "Afronding"
            else -> ""
        }
        val time = s?.let { "${mmss(it.elapsedMs)} / ${mmss(it.plannedTotalMs)}" }.orEmpty()
        return NotificationCompat.Builder(this, DrLotteApp.CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_stat_lotte)
            .setContentTitle(script?.title ?: "Dr. Lotte")
            .setContentText(if (paused) "Gepauzeerd · $time" else "$phaseText · $time")
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, if (paused) "Hervatten" else "Pauzeren", pending(if (paused) ACTION_RESUME else ACTION_PAUSE, 1))
            .addAction(0, "Stoppen", pending(ACTION_STOP, 2))
            .build()
    }

    private fun notifyUpdate() {
        if (seq == null) return
        runCatching { androidx.core.app.NotificationManagerCompat.from(this).notify(NOTIF_ID, buildNotification()) }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep running: the user may swipe the app away while sitting.
    }

    override fun onDestroy() {
        teardown()
        player.release()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "nl.drlotte.session.START"
        const val ACTION_PAUSE = "nl.drlotte.session.PAUSE"
        const val ACTION_RESUME = "nl.drlotte.session.RESUME"
        const val ACTION_STOP = "nl.drlotte.session.STOP"
        const val EXTRA_ID = "id"
        const val EXTRA_CYCLES = "cycles"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_HANDS_FREE = "handsFree"
        private const val NOTIF_ID = 31
        private const val TICK_MS = 100L
        fun mmss(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }
    }
}
