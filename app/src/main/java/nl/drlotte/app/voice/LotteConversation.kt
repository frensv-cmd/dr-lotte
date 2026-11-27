package nl.drlotte.app.voice

import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import nl.drlotte.app.content.Breathing
import nl.drlotte.app.content.Guided
import nl.drlotte.app.data.Store
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

enum class Talk { CONNECTING, LISTENING, SPEAKING, ENDED, ERROR }

data class Line(val fromLotte: Boolean, val text: String)

/** What the agent asked the screen to show through a client tool. */
sealed interface Overlay {
    data class Breath(val patternId: String, val cycles: Int, val startedAt: Long) : Overlay
    data class Steps(val exerciseId: String, val step: Int) : Overlay
    data class Silent(val minutes: Double, val label: String, val startedAt: Long) : Overlay
}

/** A voice-guided session Dr. Lotte asked the app to start (start_guided_session). */
data class Launch(val programId: String, val cycles: Int?, val minutes: Int?)

data class TalkState(
    val status: Talk = Talk.CONNECTING,
    val lines: List<Line> = emptyList(),
    val overlay: Overlay? = null,
    val error: String? = null,
    val micMuted: Boolean = false,
    /** Set once Dr. Lotte has finished her sentence: the screen then hands over to the session. */
    val launch: Launch? = null,
)

/** Where the conversation was opened from; passed to the agent as {{entry_point}}. */
data class EntryPoint(val key: String, val firstMessage: String? = null)

/**
 * Real-time voice conversation with Dr. Lotte on ElevenLabs Conversational AI, over the
 * same WebSocket protocol and client tools as Rustpunt 2.0.
 */
class LotteConversation(
    private val entry: EntryPoint,
    private val textOnly: Boolean,
    /** Exercise ids the app can guide by voice (for start_guided_session). */
    private val programIds: Set<String> = emptySet(),
) {
    private var pendingLaunch: Launch? = null
    private var pendingSince = 0L
    private var quietSince = 0L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).readTimeout(0, TimeUnit.SECONDS).build()
    private val _state = MutableStateFlow(TalkState())
    val state: StateFlow<TalkState> = _state.asStateFlow()

    private var ws: WebSocket? = null
    private var player: PcmPlayer? = null
    private var mic: MicRecorder? = null
    private var monitor: Job? = null
    private var ready = false
    private var closedByUs = false

    fun start() = scope.launch {
        val data = Store.data.value
        if (data.agentId.isBlank()) return@launch fail("Er is nog geen ElevenLabs agent-ID ingesteld.")
        val url = runCatching { withContext(Dispatchers.IO) { resolveUrl(data.agentId.trim(), data.apiKey.trim()) } }
            .getOrElse { return@launch fail(it.message ?: "Geen verbinding met ElevenLabs. Controleer je internetverbinding.") }
        player = PcmPlayer()
        ws = http.newWebSocket(Request.Builder().url(url).build(), listener)
    }

    private fun resolveUrl(agentId: String, apiKey: String): String {
        val enc = URLEncoder.encode(agentId, "UTF-8")
        if (apiKey.isEmpty()) return "wss://api.elevenlabs.io/v1/convai/conversation?agent_id=$enc"
        val req = Request.Builder()
            .url("https://api.elevenlabs.io/v1/convai/conversation/get-signed-url?agent_id=$enc")
            .header("xi-api-key", apiKey).build()
        val resp = try { http.newCall(req).execute() } catch (e: Exception) {
            throw IllegalStateException("Geen verbinding met ElevenLabs. Controleer je internetverbinding.")
        }
        resp.use {
            if (!it.isSuccessful) throw IllegalStateException("ElevenLabs weigerde de sessie (code ${it.code}). Controleer agent-ID en API-sleutel.")
            val body = it.body?.string().orEmpty()
            return runCatching { json.parseToJsonElement(body).jsonObject["signed_url"]?.jsonPrimitive?.contentOrNull }.getOrNull()
                ?: throw IllegalStateException("ElevenLabs gaf geen sessie-adres terug.")
        }
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            webSocket.send(initMessage())
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val msg = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
            scope.launch { handle(msg) }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            scope.launch { if (!closedByUs) end() }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            scope.launch {
                if (closedByUs) return@launch
                if (response != null && response.code in 400..499) fail("ElevenLabs weigerde de sessie (code ${response.code}). Controleer agent-ID en API-sleutel.")
                else if (!ready) fail("Geen verbinding met ElevenLabs. Controleer je internetverbinding.")
                else fail("De verbinding met Dr. Lotte werd onderbroken.")
            }
        }
    }

    private fun initMessage(): String {
        val d = Store.data.value
        val recent = d.moods.takeLast(3).joinToString(", ") { "${it.feeling} (${it.score}/10)" }.ifBlank { "onbekend" }
        val last = d.practices.lastOrNull()?.title ?: "onbekend"
        return buildJsonObject {
            put("type", "conversation_initiation_client_data")
            putJsonObject("dynamic_variables") {
                put("user_name", d.userName.ifBlank { "daar" })
                put("time_of_day", nl.drlotte.app.content.Suggestions.timeOfDay())
                put("recent_mood", recent)
                put("days_practiced", Store.daysPracticedLast7(d))
                put("last_exercise", last)
                put("entry_point", entry.key)
                put("sessions_done", d.practices.filter { it.completed }.groupingBy { it.exerciseId }.eachCount()
                    .entries.joinToString(", ") { "${it.key}: ${it.value}x" }.ifBlank { "nog geen" })
            }
            putJsonObject("conversation_config_override") {
                if (entry.firstMessage != null) putJsonObject("agent") { put("first_message", entry.firstMessage) }
                if (textOnly) putJsonObject("conversation") { put("text_only", true) }
            }
        }.toString()
    }

    private fun handle(m: JsonObject) {
        when (m.str("type")) {
            "conversation_initiation_metadata" -> {
                ready = true
                _state.update { it.copy(status = Talk.LISTENING) }
                if (!textOnly) startMic()
                startMonitor()
            }
            "audio" -> m.obj("audio_event")?.str("audio_base_64")?.let {
                player?.write(Base64.decode(it, Base64.DEFAULT))
            }
            "agent_response" -> m.obj("agent_response_event")?.str("agent_response")?.let { say(true, it) }
            "agent_response_correction" -> m.obj("agent_response_correction_event")?.str("corrected_agent_response")?.let { fixed ->
                _state.update { s ->
                    val i = s.lines.indexOfLast { it.fromLotte }
                    if (i < 0) s else s.copy(lines = s.lines.toMutableList().also { it[i] = Line(true, stripVoiceTags(fixed)) })
                }
            }
            "user_transcript" -> m.obj("user_transcription_event")?.str("user_transcript")?.takeIf { it.isNotBlank() }?.let { say(false, it) }
            "interruption" -> player?.flush()
            "ping" -> {
                val id = m.obj("ping_event")?.get("event_id")?.jsonPrimitive?.longOrNull ?: return
                val delayMs = m.obj("ping_event")?.get("ping_ms")?.jsonPrimitive?.longOrNull ?: 0
                scope.launch { delay(delayMs); ws?.send("""{"type":"pong","event_id":$id}""") }
            }
            "client_tool_call" -> m.obj("client_tool_call")?.let { toolCall(it) }
        }
    }

    private fun toolCall(c: JsonObject) {
        val name = c.str("tool_name")
        val id = c.str("tool_call_id") ?: return
        val p = c.obj("parameters") ?: JsonObject(emptyMap())
        val result: String = when (name) {
            "start_guided_session" -> {
                val sid = p.str("session")?.trim()
                if (sid == null || sid !in programIds) return sendResult(id, "Onbekende oefening. Kies uit: ${programIds.joinToString()}", true)
                pendingLaunch = Launch(
                    sid,
                    p["cycles"]?.jsonPrimitive?.intOrNull?.coerceIn(3, 20),
                    p["minutes"]?.jsonPrimitive?.doubleOrNull?.toInt()?.coerceIn(1, 30),
                )
                pendingSince = System.currentTimeMillis()
                quietSince = 0L
                "De app start de oefening zodra je zin af is. Jouw stem begeleidt de oefening; daarna kom je terug voor een kort nagesprek."
            }
            "start_breathing_exercise" -> {
                val pattern = p.str("pattern")?.takeIf { Breathing.byId(it) != null } ?: "coherent"
                val cycles = (p["cycles"]?.jsonPrimitive?.intOrNull ?: Breathing.byId(pattern)!!.defaultCycles).coerceIn(1, 20)
                _state.update { it.copy(overlay = Overlay.Breath(pattern, cycles, System.currentTimeMillis())) }
                "Ademcirkel gestart: $pattern, $cycles cycli."
            }
            "show_exercise" -> {
                val ex = p.str("exercise")?.takeIf { Guided.byId(it) != null } ?: return sendResult(id, "Onbekende oefening", true)
                val step = (p["step"]?.jsonPrimitive?.intOrNull ?: 1).coerceIn(1, Guided.byId(ex)!!.steps.size)
                _state.update { it.copy(overlay = Overlay.Steps(ex, step)) }
                "Stap $step van $ex wordt getoond."
            }
            "start_silent_timer" -> {
                val min = (p["minutes"]?.jsonPrimitive?.doubleOrNull ?: 3.0).coerceIn(0.5, 10.0)
                _state.update { it.copy(overlay = Overlay.Silent(min, p.str("label") ?: "Stilte", System.currentTimeMillis())) }
                "Stille timer van $min minuten gestart."
            }
            "log_mood" -> {
                val score = p["score"]?.jsonPrimitive?.intOrNull
                val feeling = p.str("feeling")
                if (score == null || feeling.isNullOrBlank()) return sendResult(id, "score en feeling zijn nodig", true)
                Store.addMood(score, feeling, p.str("note").orEmpty(), source = "lotte")
                "Bewaard."
            }
            "end_exercise" -> {
                val completed = p["completed"]?.jsonPrimitive?.booleanOrNull ?: true
                val ov = _state.value.overlay
                recordOverlayPractice(ov, completed)
                _state.update { it.copy(overlay = null) }
                "Oefening gesloten."
            }
            else -> return sendResult(id, "Onbekende tool $name", true)
        }
        sendResult(id, result, false)
    }

    private fun recordOverlayPractice(ov: Overlay?, completed: Boolean) {
        val secs = when (ov) {
            is Overlay.Breath -> ((System.currentTimeMillis() - ov.startedAt) / 1000).toInt()
            is Overlay.Silent -> ((System.currentTimeMillis() - ov.startedAt) / 1000).toInt()
            else -> 0
        }
        when (ov) {
            is Overlay.Breath -> Store.addPractice(ov.patternId, Breathing.byId(ov.patternId)?.title ?: ov.patternId, secs, completed)
            is Overlay.Steps -> Store.addPractice(ov.exerciseId, Guided.byId(ov.exerciseId)?.title ?: ov.exerciseId, 0, completed)
            is Overlay.Silent -> Store.addPractice("silent_timer", ov.label, secs, completed)
            null -> {}
        }
    }

    private fun sendResult(id: String, result: String, isError: Boolean) {
        ws?.send(buildJsonObject {
            put("type", "client_tool_result"); put("tool_call_id", id); put("result", result); put("is_error", isError)
        }.toString())
    }

    /** Called by the screen when the breathing circle finished all cycles. */
    fun breathingFinished() {
        val ov = _state.value.overlay as? Overlay.Breath ?: return
        recordOverlayPractice(ov, true)
        _state.update { it.copy(overlay = null) }
        contextual("De ademcirkel op het scherm heeft alle cycli afgerond.")
    }

    /** Called by the screen when the silent timer ran out (the bell has rung). */
    fun silentTimerFinished() {
        val ov = _state.value.overlay as? Overlay.Silent ?: return
        recordOverlayPractice(ov, true)
        _state.update { it.copy(overlay = null) }
        sendText("[De stille meditatietimer is net afgelopen.]", show = false)
    }

    /** The user closed the overlay themselves. */
    fun closeOverlay() {
        recordOverlayPractice(_state.value.overlay, false)
        _state.update { it.copy(overlay = null) }
        contextual("De gebruiker heeft de oefening op het scherm zelf gesloten.")
    }

    fun sendText(text: String, show: Boolean = true) {
        if (text.isBlank()) return
        if (show) say(false, text)
        ws?.send(buildJsonObject { put("type", "user_message"); put("text", text) }.toString())
    }

    private fun contextual(text: String) {
        ws?.send(buildJsonObject { put("type", "contextual_update"); put("text", text) }.toString())
    }

    private fun startMic() {
        val m = MicRecorder { chunk ->
            ws?.send("""{"user_audio_chunk":"${Base64.encodeToString(chunk, Base64.NO_WRAP)}"}""")
        }
        if (!m.start()) { fail("De microfoon kon niet gestart worden."); return }
        mic = m
    }

    /** Tracks speaking/listening and, without headphones, mutes the mic while Dr. Lotte speaks. */
    private fun startMonitor() {
        monitor = scope.launch {
            while (isActive) {
                val speaking = player?.speaking == true
                val muteForEcho = speaking && !Store.data.value.headphones && !MicRecorder.echoCancelAvailable()
                mic?.muted = muteForEcho
                pendingLaunch?.let { l ->
                    val now = System.currentTimeMillis()
                    if (speaking) quietSince = 0L else if (quietSince == 0L) quietSince = now
                    val quietLongEnough = quietSince != 0L && now - quietSince >= 900
                    if ((quietLongEnough && now - pendingSince >= 1_500) || now - pendingSince >= 15_000) {
                        pendingLaunch = null
                        _state.update { it.copy(launch = l) }
                    }
                }
                _state.update {
                    if (it.status == Talk.ENDED || it.status == Talk.ERROR) it
                    else it.copy(status = if (speaking) Talk.SPEAKING else Talk.LISTENING, micMuted = muteForEcho)
                }
                delay(120)
            }
        }
    }

    private fun say(fromLotte: Boolean, text: String) {
        val shown = if (fromLotte) stripVoiceTags(text) else text
        if (shown.isNotEmpty()) _state.update { it.copy(lines = it.lines + Line(fromLotte, shown)) }
    }

    private fun fail(msg: String) {
        _state.update { it.copy(status = Talk.ERROR, error = msg) }
        shutdown()
    }

    private fun end() {
        _state.update { it.copy(status = Talk.ENDED) }
        shutdown()
    }

    fun stop() {
        closedByUs = true
        recordOverlayPractice(_state.value.overlay, false)
        _state.update { it.copy(status = Talk.ENDED, overlay = null) }
        shutdown()
        scope.cancel()
    }

    private fun shutdown() {
        monitor?.cancel(); monitor = null
        mic?.stop(); mic = null
        ws?.close(1000, null); ws = null
        player?.release(); player = null
    }

    private fun JsonObject.str(k: String) = this[k]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
    private fun JsonObject.obj(k: String) = this[k]?.let { runCatching { it.jsonObject }.getOrNull() }
}

/** Voice direction tags such as "[warm]" or "[softly]" are for the voice, not for the screen. */
fun stripVoiceTags(text: String): String =
    text.replace(Regex("""\[[^\]\n]{1,40}]\s*"""), "").replace(Regex("[ \t]+\n"), "\n").trim()
