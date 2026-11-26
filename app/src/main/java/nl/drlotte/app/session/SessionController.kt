package nl.drlotte.app.session

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SessionUiState(
    val exerciseId: String? = null,
    val title: String = "",
    val phase: Phase = Phase.IDLE,
    val paused: Boolean = false,
    val speaking: Boolean = false,
    val elapsedMs: Long = 0,
    val totalMs: Long = 0,
    val practiceMs: Long = 0,
    val breath: BreathInfo? = null,
    /** Started by Dr. Lotte from a conversation: go back to her afterwards. */
    val handsFree: Boolean = false,
    /** True when the user stopped before the end. */
    val stoppedEarly: Boolean = false,
) {
    val active get() = phase == Phase.INTRO || phase == Phase.PRACTICING || phase == Phase.OUTRO
    val progress get() = if (totalMs <= 0) 0f else (elapsedMs.toFloat() / totalMs).coerceIn(0f, 1f)
}

/** UI-facing handle on [SessionService]. */
object SessionController {
    internal val _state = MutableStateFlow(SessionUiState())
    val state: StateFlow<SessionUiState> = _state.asStateFlow()

    fun start(context: Context, exerciseId: String, cycles: Int? = null, minutes: Int? = null, handsFree: Boolean = false) =
        send(context, SessionService.ACTION_START) {
            putExtra(SessionService.EXTRA_ID, exerciseId)
            cycles?.let { putExtra(SessionService.EXTRA_CYCLES, it) }
            minutes?.let { putExtra(SessionService.EXTRA_MINUTES, it) }
            putExtra(SessionService.EXTRA_HANDS_FREE, handsFree)
        }
    fun pause(context: Context) = send(context, SessionService.ACTION_PAUSE)
    fun resume(context: Context) = send(context, SessionService.ACTION_RESUME)
    fun stop(context: Context) = send(context, SessionService.ACTION_STOP)

    /** Leaves the completed/stopped screen. */
    fun reset() { if (!_state.value.active) _state.value = SessionUiState() }

    private fun send(context: Context, action: String, extras: Intent.() -> Unit = {}) {
        val i = Intent(context, SessionService::class.java).setAction(action).apply(extras)
        if (action == SessionService.ACTION_START) ContextCompat.startForegroundService(context, i)
        else if (_state.value.active) context.startService(i)
    }
}
