package nl.drlotte.app.content

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nl.drlotte.app.session.BreathInfo
import nl.drlotte.app.session.Script
import nl.drlotte.app.session.TimedCue
import nl.drlotte.app.session.Utterance

enum class Kind(val label: String) { BREATH("Ademhaling"), GUIDED("Korte oefening"), SILENT("Stilte"), VIPASSANA("Vipassana & Anapana") }

/** Every exercise in the app; all of them are fully guided by Dr. Lotte's voice. */
data class Program(val id: String, val title: String, val description: String, val kind: Kind, val minutes: Int)

/** What Dr. Lotte says in a session, from assets/voice_lines.json (source: tools/voice_lines.py). */
@Serializable
data class VoiceLines(val lines: Map<String, String>, val guided_silence_seconds: Map<String, List<Int>>) {
    fun text(key: String) = lines[key].orEmpty()
}

enum class Purpose { FULL, REMINDER, NONE }

object Programs {
    const val SILENT_ID = "silent_timer"
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var voice: VoiceLines? = null

    fun parseVoice(text: String): VoiceLines = json.decodeFromString(VoiceLines.serializer(), text)

    fun voice(context: Context): VoiceLines = voice ?: synchronized(this) {
        voice ?: parseVoice(context.assets.open("voice_lines.json").bufferedReader().use { it.readText() }).also { voice = it }
    }

    fun all(context: Context): List<Program> = buildList {
        Breathing.patterns.forEach {
            add(Program(it.id, it.title, it.description, Kind.BREATH, ((it.cycleSeconds * it.defaultCycles) / 60f + 1.5f).toInt().coerceAtLeast(2)))
        }
        Guided.exercises.forEach { add(Program(it.id, it.title, it.description, Kind.GUIDED, it.minutes)) }
        add(Program(SILENT_ID, "Stille zit", "Zitten in stilte. Dr. Lotte leidt in en een zachte klank geeft het einde aan.", Kind.SILENT, 5))
        Vipassana.load(context).exercises.forEach { add(Program(it.id, it.title, it.summary, Kind.VIPASSANA, it.durationMinutes)) }
    }

    fun byId(context: Context, id: String) = all(context).firstOrNull { it.id == id }

    /** First session: explain the purpose. After every 5 finished sessions: a short reminder. */
    fun purposeFor(completedBefore: Int): Purpose = when {
        completedBefore == 0 -> Purpose.FULL
        completedBefore % 5 == 0 -> Purpose.REMINDER
        else -> Purpose.NONE
    }
}

/** Turns exercises into voice-guided [Script]s. [dur] returns a clip's length in ms. */
class Scripts(private val voice: VoiceLines, private val dur: (Utterance) -> Long) {
    private fun u(key: String) = Utterance(key, voice.text(key))

    private fun purpose(prefix: String, p: Purpose) = when (p) {
        Purpose.FULL -> listOf(u("${prefix}_purpose"))
        Purpose.REMINDER -> listOf(u("${prefix}_reminder"))
        Purpose.NONE -> emptyList()
    }

    fun vipassana(ex: VipassanaExercise, p: Purpose): Script {
        val intro = Utterance("${ex.id}_intro", ex.phases.intro.spokenTextNl)
        val outro = Utterance("${ex.id}_outro", ex.phases.outro.spokenTextNl)
        val sorted = ex.phases.practiceCues.sortedBy { it.atSecond }
        val cues = sorted.mapIndexed { i, c -> TimedCue(c.atSecond * 1000L, Utterance("${ex.id}_cue${i + 1}", c.spokenTextNl)) }
        val last = sorted.last()
        val end = last.atSecond * 1000L + dur(cues.last().utterance) + last.silenceAfterSeconds * 1000L
        return Script(ex.id, ex.title, listOf(intro) + purpose(ex.id, p), cues, end, listOf(outro))
    }

    fun guided(ex: GuidedExercise, p: Purpose): Script {
        val silences = voice.guided_silence_seconds[ex.id] ?: List(ex.steps.size) { 30 }
        var t = 0L
        val cues = silences.indices.map { i ->
            val c = TimedCue(t, u("${ex.id}_step${i + 1}"))
            t += dur(c.utterance) + silences[i] * 1000L
            c
        }
        return Script(ex.id, ex.title, listOf(u("${ex.id}_intro")) + purpose(ex.id, p), cues, t, listOf(u("${ex.id}_outro")))
    }

    fun silent(minutes: Int, p: Purpose): Script = Script(
        Programs.SILENT_ID, "Stille zit",
        listOf(u("silent_intro")) + purpose("silent", p),
        emptyList(), minutes.coerceIn(1, 60) * 60_000L,
        listOf(Utterance(BELL, ""), u("silent_outro")),
    )

    /**
     * Breathing: a short spoken cue at the start of every phase, exactly on the rhythm, plus
     * optional encouragement or "nog twee keer" / "laatste keer" in the longest phase when it fits.
     */
    fun breath(pattern: BreathingPattern, cycles: Int, p: Purpose): Script {
        val n = cycles.coerceIn(1, 30)
        val cues = mutableListOf<TimedCue>()
        val longest = pattern.steps.indices.maxBy { pattern.steps[it].seconds + it * 0.001f }
        val hasTopUp = pattern.steps.any { it.kind == BreathKind.TOP_UP }
        val longOut = pattern.steps.firstOrNull { it.kind == BreathKind.OUT }?.let { it.seconds >= 6f && hasTopUp || it.seconds >= 8f } ?: false
        var encIdx = 0
        var t = 0L
        for (c in 0 until n) {
            pattern.steps.forEachIndexed { si, step ->
                val stepMs = (step.seconds * 1000).toLong()
                val key = when (step.kind) {
                    BreathKind.IN -> if (c == 0 || c % 2 == 0) "cue_in_a" else "cue_in_b"
                    BreathKind.TOP_UP -> "cue_topup"
                    BreathKind.HOLD_IN -> "cue_hold"
                    BreathKind.HOLD_OUT -> "cue_wait"
                    BreathKind.OUT -> if (longOut) "cue_out_long" else if (c % 2 == 0) "cue_out_a" else "cue_out_b"
                }
                val cue = u(key)
                cues += TimedCue(t, cue)
                if (si == longest) {
                    val extraKey = when {
                        n >= 4 && c == n - 3 -> "cnt_two"
                        n >= 3 && c == n - 2 -> "cnt_last"
                        c % 3 == 1 -> ENCOURAGEMENTS[encIdx++ % ENCOURAGEMENTS.size]
                        else -> null
                    }
                    if (extraKey != null) {
                        val extra = u(extraKey)
                        val at = t + dur(cue) + 400
                        if (at + dur(extra) <= t + stepMs - 300) cues += TimedCue(at, extra, droppable = true)
                    }
                }
                t += stepMs
            }
        }
        return Script(
            pattern.id, pattern.title, listOf(u("${pattern.id}_intro")) + purpose(pattern.id, p),
            cues, t, listOf(u("${pattern.id}_outro")), BreathInfo(pattern.id, n),
        )
    }

    companion object {
        const val BELL = "bell"
        val ENCOURAGEMENTS = listOf("enc_1", "enc_3", "enc_4", "enc_2")
    }
}
