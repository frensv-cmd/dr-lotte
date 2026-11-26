package nl.drlotte.app.session

enum class Phase { IDLE, INTRO, PRACTICING, OUTRO, COMPLETED }

/** One thing Dr. Lotte says. [key] is the clip name in assets/audio (without .mp3); "bell" is the closing bell. */
data class Utterance(val key: String, val text: String)

/** A cue on the practice clock. Droppable cues (encouragements) are skipped rather than delayed. */
data class TimedCue(val atMs: Long, val utterance: Utterance, val droppable: Boolean = false)

/** Breathing rhythm of a script, so the screen can draw the circle in sync with the voice. */
data class BreathInfo(val patternId: String, val cycles: Int)

/**
 * A fully voice-guided session: spoken intro (+ purpose), cues on a practice clock with
 * silence in between, and a spoken outro. Built by [nl.drlotte.app.content.Scripts].
 */
data class Script(
    val id: String,
    val title: String,
    val intro: List<Utterance>,
    val cues: List<TimedCue>,
    /** Practice ends here (silence after the last cue included). */
    val practiceEndMs: Long,
    val outro: List<Utterance>,
    val breath: BreathInfo? = null,
)

sealed interface SeqAction {
    data class Speak(val utterance: Utterance) : SeqAction
    data class PhaseChanged(val phase: Phase) : SeqAction
}

/**
 * Deterministic timeline. The caller drives it with [advance] (active time, pauses
 * excluded) and [onSpeechFinished]. All silence lives here, never inside the audio,
 * so pause, resume and the progress bar stay exact.
 */
class Sequencer(
    private val script: Script,
    private val clipDurationMs: (Utterance) -> Long = { estimateSpeechMs(it.text) },
) {
    private val cues = script.cues.sortedBy { it.atMs }

    var phase: Phase = Phase.IDLE
        private set
    var speaking: Utterance? = null
        private set
    var elapsedMs: Long = 0
        private set
    /** Practice clock (0 when the practice part starts). */
    var practiceMs: Long = 0
        private set
    /** Index of the last practice cue that was spoken (-1 before the first). */
    var lastCueIndex: Int = -1
        private set

    private var introIdx = 0
    private var outroIdx = 0
    private var nextCue = 0
    private var gapLeftMs = 0L
    private var afterGap: (() -> List<SeqAction>)? = null

    val plannedTotalMs: Long
        get() {
            fun spoken(list: List<Utterance>) =
                list.sumOf { clipDurationMs(it) } + GAP_MS * (list.size - 1).coerceAtLeast(0)
            val lead = if (script.intro.isNotEmpty()) LEAD_IN_MS else 0
            return spoken(script.intro) + lead + script.practiceEndMs + spoken(script.outro)
        }

    fun start(): List<SeqAction> {
        check(phase == Phase.IDLE) { "already started" }
        phase = Phase.INTRO
        val first = listOf<SeqAction>(SeqAction.PhaseChanged(Phase.INTRO))
        return if (script.intro.isEmpty()) first + beginPractice() else first + speak(script.intro[0])
    }

    fun advance(dtMs: Long): List<SeqAction> {
        if (phase == Phase.IDLE || phase == Phase.COMPLETED || dtMs <= 0) return emptyList()
        elapsedMs += dtMs
        if (afterGap != null && speaking == null) {
            gapLeftMs -= dtMs
            if (gapLeftMs <= 0) { val f = afterGap!!; afterGap = null; return f() }
            return emptyList()
        }
        if (phase != Phase.PRACTICING) return emptyList()
        practiceMs += dtMs
        return checkPractice()
    }

    fun onSpeechFinished(): List<SeqAction> {
        speaking ?: return emptyList()
        speaking = null
        return when (phase) {
            Phase.INTRO -> {
                introIdx++
                if (introIdx < script.intro.size) waitThen(GAP_MS) { listOf(speak(script.intro[introIdx])) }
                else waitThen(LEAD_IN_MS) { beginPractice() }
            }
            Phase.PRACTICING -> checkPractice()
            Phase.OUTRO -> {
                outroIdx++
                if (outroIdx < script.outro.size) waitThen(GAP_MS) { listOf(speak(script.outro[outroIdx])) }
                else { phase = Phase.COMPLETED; listOf(SeqAction.PhaseChanged(Phase.COMPLETED)) }
            }
            else -> emptyList()
        }
    }

    private fun waitThen(ms: Long, then: () -> List<SeqAction>): List<SeqAction> {
        gapLeftMs = ms
        afterGap = then
        return emptyList()
    }

    private fun beginPractice(): List<SeqAction> {
        phase = Phase.PRACTICING
        practiceMs = 0
        return listOf<SeqAction>(SeqAction.PhaseChanged(Phase.PRACTICING)) + checkPractice()
    }

    private fun checkPractice(): List<SeqAction> {
        if (speaking != null) return emptyList()
        // Skip optional cues whose moment has passed (e.g. after a long cue).
        while (nextCue < cues.size && cues[nextCue].droppable && practiceMs - cues[nextCue].atMs > DROP_LATE_MS) nextCue++
        if (nextCue < cues.size) {
            if (practiceMs >= cues[nextCue].atMs) {
                lastCueIndex = nextCue
                return listOf(speak(cues[nextCue++].utterance))
            }
            return emptyList()
        }
        if (practiceMs >= script.practiceEndMs) {
            phase = Phase.OUTRO
            val changed = listOf<SeqAction>(SeqAction.PhaseChanged(Phase.OUTRO))
            if (script.outro.isEmpty()) { phase = Phase.COMPLETED; return listOf(SeqAction.PhaseChanged(Phase.COMPLETED)) }
            return changed + speak(script.outro[0])
        }
        return emptyList()
    }

    private fun speak(u: Utterance): SeqAction {
        speaking = u
        return SeqAction.Speak(u)
    }

    /** Silence left until the next spoken cue, or null. */
    fun msUntilNextCue(): Long? =
        if (phase == Phase.PRACTICING && nextCue < cues.size && speaking == null)
            (cues[nextCue].atMs - practiceMs).coerceAtLeast(0) else null

    companion object {
        const val GAP_MS = 900L
        const val LEAD_IN_MS = 2_000L
        const val DROP_LATE_MS = 700L
        /** Rough Dutch speaking rate for calm guidance (~12.5 characters per second). */
        fun estimateSpeechMs(text: String): Long = if (text.isEmpty()) 4_200 else (text.length * 80L).coerceAtLeast(900)
    }
}
