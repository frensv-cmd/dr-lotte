package nl.drlotte.app.session

import nl.drlotte.app.content.Vipassana
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SequencerTest {
    private val file = Vipassana.parse(File("src/main/assets/exercises_vipassana.json").readText())

    /** Speech durations used by the fake player. */
    private val speechMs = 12_000L

    private data class Spoken(val key: String, val atPracticeMs: Long, val atElapsedMs: Long)

    /** Runs a session with a fake clock: every utterance takes [speechMs]; ticks are 100 ms. */
    private fun run(id: String): Pair<Sequencer, List<Spoken>> {
        val ex = file.exercises.first { it.id == id }
        val seq = Sequencer(ex) { speechMs }
        val spoken = mutableListOf<Spoken>()
        var speechLeft = 0L
        fun handle(actions: List<SeqAction>) = actions.forEach {
            if (it is SeqAction.Speak) { spoken += Spoken(it.utterance.key, seq.practiceMs, seq.elapsedMs); speechLeft = speechMs }
        }
        handle(seq.start())
        var guard = 0
        while (seq.phase != Phase.COMPLETED && guard++ < 200_000) {
            // Clock and playback advance together; speech started during this tick
            // only starts counting from the next one.
            val wasSpeaking = seq.speaking != null
            handle(seq.advance(100))
            if (wasSpeaking) {
                speechLeft -= 100
                if (speechLeft <= 0) handle(seq.onSpeechFinished())
            }
        }
        return seq to spoken
    }

    @Test fun parsesAllThreeSessions() {
        assertEquals(listOf("anapana_mini_10", "anapana_deep_20", "metta_closing_10"), file.exercises.map { it.id })
        assertEquals("none", file.category.uiSettings.backgroundAudio)
        assertTrue(file.category.uiSettings.requireWakeLock)
    }

    @Test fun cuesFireExactlyOnTheirSecond() {
        val (seq, spoken) = run("anapana_mini_10")
        assertEquals(Phase.COMPLETED, seq.phase)
        assertEquals(
            listOf("anapana_mini_10_intro", "anapana_mini_10_cue1", "anapana_mini_10_cue2",
                "anapana_mini_10_cue3", "anapana_mini_10_cue4", "anapana_mini_10_outro"),
            spoken.map { it.key },
        )
        val cueTimes = spoken.drop(1).dropLast(1).map { it.atPracticeMs }
        assertEquals(listOf(0L, 165_000L, 360_000L, 555_000L), cueTimes)
    }

    @Test fun lastSilenceIsKeptBeforeOutro() {
        val (_, spoken) = run("anapana_mini_10")
        val outro = spoken.last()
        // last cue at 555 s + 12 s speech + 45 s silence
        assertEquals(555_000L + speechMs + 45_000L, outro.atPracticeMs)
    }

    @Test fun totalMatchesPlan() {
        val (seq, _) = run("anapana_deep_20")
        assertEquals(seq.plannedTotalMs, seq.elapsedMs)
    }

    @Test fun mettaCuesFollowScript() {
        val (_, spoken) = run("metta_closing_10")
        val cues = spoken.filter { "_cue" in it.key }.map { it.atPracticeMs }
        assertEquals(listOf(0L, 98_000L, 260_000L, 452_000L), cues)
    }

    @Test fun longSpeechPushesNextCueInsteadOfOverlapping() {
        val ex = file.exercises.first { it.id == "metta_closing_10" }
        val seq = Sequencer(ex) { 200_000L } // absurdly long clips
        val starts = mutableListOf<Long>()
        var left = 0L
        fun h(a: List<SeqAction>) = a.forEach { if (it is SeqAction.Speak) { starts += seq.practiceMs; left = 200_000L } }
        h(seq.start())
        var g = 0
        while (seq.phase != Phase.COMPLETED && g++ < 100_000) {
            val was = seq.speaking != null
            h(seq.advance(1000))
            if (was) { left -= 1000; if (left <= 0) h(seq.onSpeechFinished()) }
        }
        // cue2 (98 s) must wait until cue1 (200 s of speech) has finished
        assertEquals(200_000L, starts[2])
    }
}
