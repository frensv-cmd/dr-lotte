package nl.drlotte.app.session

import nl.drlotte.app.content.Breathing
import nl.drlotte.app.content.Guided
import nl.drlotte.app.content.Programs
import nl.drlotte.app.content.Purpose
import nl.drlotte.app.content.Scripts
import nl.drlotte.app.content.Vipassana
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SequencerTest {
    private val vip = Vipassana.parse(File("src/main/assets/exercises_vipassana.json").readText())
    private val voice = Programs.parseVoice(File("src/main/assets/voice_lines.json").readText())

    /** Real clip lengths (ffprobe-free: read from the mp3 frame count is overkill; use a fixed model). */
    private val speechMs = 12_000L
    private val scripts = Scripts(voice) { if (it.key.startsWith("cue_") || it.key.startsWith("enc_") || it.key.startsWith("cnt_")) 900L else speechMs }

    private data class Spoken(val key: String, val atPracticeMs: Long, val atElapsedMs: Long)

    /** Runs a script with a fake clock and player: every utterance lasts its scripted duration. */
    private fun run(script: Script, durOf: (Utterance) -> Long = { u -> if (u.key.startsWith("cue_") || u.key.startsWith("enc_") || u.key.startsWith("cnt_")) 900L else speechMs }, tick: Long = 100): Pair<Sequencer, List<Spoken>> {
        val seq = Sequencer(script, durOf)
        val spoken = mutableListOf<Spoken>()
        var left = 0L
        fun handle(a: List<SeqAction>) = a.forEach {
            if (it is SeqAction.Speak) { spoken += Spoken(it.utterance.key, seq.practiceMs, seq.elapsedMs); left = durOf(it.utterance) }
        }
        handle(seq.start())
        var guard = 0
        while (seq.phase != Phase.COMPLETED && guard++ < 1_000_000) {
            val was = seq.speaking != null
            handle(seq.advance(tick))
            if (was) { left -= tick; if (left <= 0) handle(seq.onSpeechFinished()) }
        }
        assertEquals(Phase.COMPLETED, seq.phase)
        return seq to spoken
    }

    private fun mini() = vip.exercises.first { it.id == "anapana_mini_10" }

    @Test fun parsesAllThreeSessions() {
        assertEquals(listOf("anapana_mini_10", "anapana_deep_20", "metta_closing_10"), vip.exercises.map { it.id })
        assertEquals("none", vip.category.uiSettings.backgroundAudio)
        assertTrue(vip.category.uiSettings.requireWakeLock)
    }

    @Test fun vipassanaCuesFireExactlyOnTheirSecond() {
        val (_, spoken) = run(scripts.vipassana(mini(), Purpose.NONE))
        assertEquals(
            listOf("anapana_mini_10_intro", "anapana_mini_10_cue1", "anapana_mini_10_cue2",
                "anapana_mini_10_cue3", "anapana_mini_10_cue4", "anapana_mini_10_outro"),
            spoken.map { it.key },
        )
        assertEquals(listOf(0L, 165_000L, 360_000L, 555_000L), spoken.filter { "_cue" in it.key }.map { it.atPracticeMs })
        // last cue at 555 s + 12 s speech + 45 s silence
        assertEquals(555_000L + speechMs + 45_000L, spoken.last().atPracticeMs)
    }

    @Test fun firstSessionExplainsPurposeAfterIntro() {
        val (_, spoken) = run(scripts.vipassana(mini(), Purpose.FULL))
        assertEquals(listOf("anapana_mini_10_intro", "anapana_mini_10_purpose", "anapana_mini_10_cue1"), spoken.take(3).map { it.key })
        val (_, again) = run(scripts.vipassana(mini(), Purpose.REMINDER))
        assertEquals("anapana_mini_10_reminder", again[1].key)
    }

    @Test fun purposeRuleFirstThenEveryFiveSessions() {
        assertEquals(Purpose.FULL, Programs.purposeFor(0))
        assertEquals((1..4).map { Purpose.NONE }, (1..4).map { Programs.purposeFor(it) })
        assertEquals(Purpose.REMINDER, Programs.purposeFor(5))
        assertEquals(Purpose.NONE, Programs.purposeFor(6))
        assertEquals(Purpose.REMINDER, Programs.purposeFor(10))
    }

    @Test fun totalMatchesPlanIncludingGaps() {
        val (seq, _) = run(scripts.vipassana(vip.exercises.first { it.id == "anapana_deep_20" }, Purpose.FULL))
        // within one tick per transition
        assertTrue(kotlin.math.abs(seq.plannedTotalMs - seq.elapsedMs) <= 600)
    }

    @Test fun breathCuesLandOnEveryPhaseStart() {
        val box = Breathing.byId("box")!!
        val script = scripts.breath(box, 6, Purpose.NONE)
        val (_, spoken) = run(script)
        val phaseCues = spoken.filter { it.key.startsWith("cue_") }
        assertEquals(6 * 4, phaseCues.size)
        phaseCues.forEachIndexed { i, s -> assertEquals("phase $i", i * 4_000L, s.atPracticeMs) }
        assertEquals(listOf("cue_in_a", "cue_hold", "cue_out_a", "cue_wait"), phaseCues.take(4).map { it.key })
        // "nog twee keer" and "laatste keer" are said before the last two cycles
        assertTrue(spoken.any { it.key == "cnt_two" && it.atPracticeMs in 3 * 16_000L until 4 * 16_000L })
        assertTrue(spoken.any { it.key == "cnt_last" && it.atPracticeMs in 4 * 16_000L until 5 * 16_000L })
    }

    /** Clips are 64 kbps CBR mono, so the file size gives the real length. */
    private fun realDur(u: Utterance): Long = File("src/main/assets/audio/${u.key}.mp3").let { if (it.exists()) it.length() * 8 / 64 else speechMs }

    @Test fun breathExtrasNeverDelayTheRhythm() {
        val real = Scripts(voice, ::realDur)
        for (p in Breathing.patterns) {
            val script = real.breath(p, 10, Purpose.FULL)
            val (_, spoken) = run(script, durOf = ::realDur)
            val phaseStarts = buildList {
                var t = 0L
                repeat(10) { p.steps.forEach { s -> add(t); t += (s.seconds * 1000).toLong() } }
            }
            val cueTimes = spoken.filter { it.key.startsWith("cue_") }.map { it.atPracticeMs }
            assertEquals(p.id, phaseStarts, cueTimes)
        }
    }

    @Test fun guidedStepsAreSpokenWithSilenceInBetween() {
        val bs = Guided.byId("body_scan")!!
        val (_, spoken) = run(scripts.guided(bs, Purpose.NONE))
        val steps = spoken.filter { "_step" in it.key }
        assertEquals(5, steps.size)
        val sil = voice.guided_silence_seconds.getValue("body_scan")
        for (i in 1 until steps.size) assertEquals(steps[i - 1].atPracticeMs + speechMs + sil[i - 1] * 1000L, steps[i].atPracticeMs)
    }

    @Test fun silentSittingEndsWithBellThenOutro() {
        val (_, spoken) = run(scripts.silent(2, Purpose.FULL), durOf = { if (it.key == "bell") 4_200 else speechMs })
        assertEquals(listOf("silent_intro", "silent_purpose", "bell", "silent_outro"), spoken.map { it.key })
        assertEquals(120_000L, spoken[2].atPracticeMs)
    }

    @Test fun everyScriptedLineHasTextAndAClip() {
        val audio = File("src/main/assets/audio")
        val keys = buildSet {
            for (p in Breathing.patterns) for (pp in Purpose.entries) scripts.breath(p, 10, pp).allKeys().forEach(::add)
            for (g in Guided.exercises) for (pp in Purpose.entries) scripts.guided(g, pp).allKeys().forEach(::add)
            for (pp in Purpose.entries) scripts.silent(5, pp).allKeys().forEach(::add)
            for (v in vip.exercises) for (pp in Purpose.entries) scripts.vipassana(v, pp).allKeys().forEach(::add)
        } - "bell"
        val missing = keys.filter { !File(audio, "$it.mp3").exists() }
        assertTrue("missing clips: $missing", missing.isEmpty())
    }

    private fun Script.allKeys() = intro.map { it.key } + cues.map { it.utterance.key } + outro.map { it.key }
}
