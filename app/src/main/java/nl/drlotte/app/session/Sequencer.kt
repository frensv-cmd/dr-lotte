package nl.drlotte.app.session

import nl.drlotte.app.content.VipassanaExercise

enum class Phase { IDLE, INTRO, PRACTICING, OUTRO, COMPLETED }

/** One thing Dr. Lotte says. [key] is the clip name in assets/audio (without .mp3). */
data class Utterance(val key: String, val text: String)

sealed interface SeqAction {
    data class Speak(val utterance: Utterance) : SeqAction
    data class PhaseChanged(val phase: Phase) : SeqAction
}

/**
 * Deterministic timeline for a spoken-and-silent session.
 *
 * The practice clock starts at 0 when the intro has been spoken. Cue i is spoken when the
 * clock reaches its at_second (or right after the previous cue if that one ran long).
 * After the last cue the session stays silent for its silence_after_seconds, then the
 * outro follows. All silence is kept here, never inside the TTS audio, so pause, resume
 * and the progress bar stay exact.
 *
 * The caller drives it: [advance] with the active (not paused) time that passed, and
 * [onSpeechFinished] when the current utterance has finished playing.
 */
class Sequencer(
    private val exercise: VipassanaExercise,
    /** Real clip length if known; otherwise the estimate from the script is used. */
    private val clipDurationMs: (String) -> Long? = { null },
) {
    private val cues = exercise.phases.practiceCues.sortedBy { it.atSecond }

    var phase: Phase = Phase.IDLE
        private set
    var speaking: Utterance? = null
        private set
    /** Active time since start, excluding pauses. */
    var elapsedMs: Long = 0
        private set
    /** Practice clock (0 at the end of the intro). */
    var practiceMs: Long = 0
        private set

    private var nextCue = 0
    private var practiceEndMs: Long? = null

    fun introUtterance() = Utterance("${exercise.id}_intro", exercise.phases.intro.spokenTextNl)
    fun cueUtterance(i: Int) = Utterance("${exercise.id}_cue${i + 1}", cues[i].spokenTextNl)
    fun outroUtterance() = Utterance("${exercise.id}_outro", exercise.phases.outro.spokenTextNl)

    /** Planned total length, used for the progress bar. */
    val plannedTotalMs: Long
        get() {
            val intro = clipDurationMs(introUtterance().key) ?: exercise.phases.intro.estimatedSeconds * 1000L
            val outro = clipDurationMs(outroUtterance().key) ?: exercise.phases.outro.estimatedSeconds * 1000L
            return intro + plannedPracticeMs + outro
        }

    val plannedPracticeMs: Long
        get() {
            if (cues.isEmpty()) return 0
            val last = cues.lastIndex
            val lastSpeech = clipDurationMs(cueUtterance(last).key) ?: estimateSpeechMs(cues[last].spokenTextNl)
            return cues[last].atSecond * 1000L + lastSpeech + cues[last].silenceAfterSeconds * 1000L
        }

    fun start(): List<SeqAction> {
        check(phase == Phase.IDLE) { "already started" }
        phase = Phase.INTRO
        return listOf(SeqAction.PhaseChanged(Phase.INTRO), speak(introUtterance()))
    }

    fun advance(dtMs: Long): List<SeqAction> {
        if (phase == Phase.IDLE || phase == Phase.COMPLETED || dtMs <= 0) return emptyList()
        elapsedMs += dtMs
        if (phase != Phase.PRACTICING) return emptyList()
        practiceMs += dtMs
        return checkPractice()
    }

    fun onSpeechFinished(): List<SeqAction> {
        speaking ?: return emptyList()
        speaking = null
        return when (phase) {
            Phase.INTRO -> {
                phase = Phase.PRACTICING
                practiceMs = 0
                listOf<SeqAction>(SeqAction.PhaseChanged(Phase.PRACTICING)) + checkPractice()
            }
            Phase.PRACTICING -> {
                if (nextCue >= cues.size && practiceEndMs == null) {
                    practiceEndMs = practiceMs + cues.last().silenceAfterSeconds * 1000L
                }
                checkPractice()
            }
            Phase.OUTRO -> {
                phase = Phase.COMPLETED
                listOf(SeqAction.PhaseChanged(Phase.COMPLETED))
            }
            else -> emptyList()
        }
    }

    private fun checkPractice(): List<SeqAction> {
        if (speaking != null) return emptyList()
        if (nextCue < cues.size) {
            if (practiceMs >= cues[nextCue].atSecond * 1000L) {
                val u = cueUtterance(nextCue)
                nextCue++
                return listOf(speak(u))
            }
            return emptyList()
        }
        val end = practiceEndMs ?: run {
            // No cues at all: go straight to the outro.
            if (cues.isEmpty()) 0L else return emptyList()
        }
        if (practiceMs >= end) {
            phase = Phase.OUTRO
            return listOf(SeqAction.PhaseChanged(Phase.OUTRO), speak(outroUtterance()))
        }
        return emptyList()
    }

    private fun speak(u: Utterance): SeqAction {
        speaking = u
        return SeqAction.Speak(u)
    }

    /** Seconds of silence until the next spoken cue (for a calm "next cue" hint), or null. */
    fun msUntilNextCue(): Long? =
        if (phase == Phase.PRACTICING && nextCue < cues.size && speaking == null)
            (cues[nextCue].atSecond * 1000L - practiceMs).coerceAtLeast(0) else null

    companion object {
        /** Rough Dutch speaking rate for calm guidance (~12.5 characters per second). */
        fun estimateSpeechMs(text: String): Long = (text.length * 80L).coerceAtLeast(2000)
    }
}
