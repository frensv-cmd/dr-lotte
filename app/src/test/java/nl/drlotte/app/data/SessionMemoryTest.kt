package nl.drlotte.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import nl.drlotte.app.voice.EntryPoint
import nl.drlotte.app.voice.initMessage
import nl.drlotte.app.voice.openingFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar
import kotlin.random.Random

/** Same checks as web/test/memory.test.ts: saved in SharedPreferences, read back, passed to the agent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SessionMemoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs get() = context.getSharedPreferences("drlotte_memory", Context.MODE_PRIVATE)
    private val home = EntryPoint("algemeen gesprek vanaf het startscherm")
    private val data = AppData(userName = "Sam")

    private fun at(day: Int, hour: Int, minute: Int = 0) =
        Calendar.getInstance().apply { clear(); set(2026, Calendar.NOVEMBER, day, hour, minute) }.timeInMillis

    private fun vars(entry: EntryPoint, textOnly: Boolean, now: Long) =
        initMessage(entry, textOnly, data, now)["dynamic_variables"]!!.jsonObject.mapValues { it.value.jsonPrimitive.content }

    @Before fun fresh() {
        prefs.edit().clear().commit()
        SessionMemory.init(context)
    }

    @Test fun firstConversationGetsTheFallback() {
        val msg = initMessage(home, false, data, at(30, 8, 15))
        val v = vars(home, false, at(30, 8, 15))
        assertEquals(SessionMemory.FIRST_SESSION, v["laatste_sessie"])
        assertEquals("ochtend", v["moment_van_de_dag"])
        assertEquals("", msg["conversation_config_override"]!!.jsonObject["agent"]!!.jsonObject["first_message"]!!.jsonPrimitive.content)
    }

    @Test fun summaryIsSavedReadBackAndPassedAsDynamicVariable() {
        val said = listOf("Ja.", "Ik slaap slecht de laatste tijd.", "Oké, begin maar.", "Mijn werk is heel druk en ik pieker veel.")
        SessionMemory.rememberConversation(said, "box", "Boxademhaling", null, at(29, 21, 5))
        val stored = prefs.getString(SessionMemory.SUMMARY_KEY, null)
        assertEquals("29-11-2026 avond · koos Boxademhaling · zei: \"Ik slaap slecht de laatste tijd.\" / \"Mijn werk is heel druk en ik pieker veel.\"", stored)

        SessionMemory.init(context) // as after a restart of the app
        val v = vars(home, true, at(30, 14))
        assertEquals(stored!!.replace("29-11-2026 avond", "29-11-2026 avond (gisteravond)"), v["laatste_sessie"])
        assertEquals("middag", v["moment_van_de_dag"])
        assertEquals("Sam", v["user_name"])
    }

    @Test fun finishedExerciseKeepsWhatWasSaidBefore() {
        SessionMemory.rememberConversation(listOf("Mijn schouders zitten vast"), "body_scan", "Bodyscan", null, at(30, 13))
        SessionMemory.rememberPractice("body_scan", "Bodyscan", at(30, 13, 12))
        assertEquals("30-11-2026 middag · Bodyscan afgerond · zei: \"Mijn schouders zitten vast\"", SessionMemory.loadSummary())
        SessionMemory.rememberConversation(listOf("Rustiger dan daarnet"), null, null, "Bodyscan", at(30, 13, 15))
        assertEquals("30-11-2026 middag · nagesprek na Bodyscan · zei: \"Rustiger dan daarnet\"", SessionMemory.loadSummary())
    }

    @Test fun silentConversationDoesNotOverwriteTheMemory() {
        SessionMemory.rememberConversation(listOf("Goed geslapen"), null, null, null, at(30, 7))
        SessionMemory.rememberConversation(emptyList(), null, null, null, at(30, 7, 5))
        assertEquals("30-11-2026 ochtend · gesprek · zei: \"Goed geslapen\"", SessionMemory.loadSummary())
    }

    @Test fun staysWithin250CharactersAndFiltersFiller() {
        val long = (1..6).map { "Zin $it: " + "ik merk dat ik veel spanning voel in mijn lijf ".repeat(3) }
        val s = SessionMemory.buildSummary(at(30, 22), "koos Stille zit", long)
        assertTrue(s.length <= SessionMemory.MAX_SUMMARY)
        assertTrue(s.contains("Zin 6"))
        assertFalse(s.contains("Zin 1"))
        assertEquals(listOf("Ik ben moe"),
            SessionMemory.meaningful(listOf("ja", "Oké.", "[De stille meditatietimer is net afgelopen.]", "Laten we beginnen", "Ik ben moe")))
    }

    @Test fun relativeLabels() {
        val now = at(30, 9)
        assertEquals("vanochtend", SessionMemory.relativeLabel("30-11-2026 ochtend · gesprek", now))
        assertEquals("gisteravond", SessionMemory.relativeLabel("29-11-2026 avond · gesprek", now))
        assertEquals("eergisteren", SessionMemory.relativeLabel("28-11-2026 middag · gesprek", now))
        assertEquals("vorige week", SessionMemory.relativeLabel("20-11-2026 middag · gesprek", now))
    }

    /** The live agent's prompt is kept in docs/elevenlabs-agent.md: every {{variable}} in it must be sent. */
    @Test fun sendsEveryVariableThePromptUses() {
        val doc = listOf(File("../docs/elevenlabs-agent.md"), File("docs/elevenlabs-agent.md")).first { it.exists() }.readText()
        val prompt = doc.substringAfter("**Agent › System Prompt:**").substringAfter("```text\n").substringBeforeLast("\n```")
        val needed = Regex("\\{\\{(\\w+)}}").findAll(prompt).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("laatste_sessie", "moment_van_de_dag", "sessions_done", "user_name", "recent_mood", "days_practiced", "last_exercise", "entry_point"), needed)
        val sent = vars(home, false, at(30, 9))
        assertTrue("niet meegestuurd: ${needed - sent.keys}", sent.keys.containsAll(needed))
        assertEquals("nog geen", sent["sessions_done"])
    }

    @Test fun openingVariesAndIntroducesOnlyTheFirstTime() {
        assertTrue(openingFor(home, data, at(30, 9)).startsWith("[gesprek gestart. Inhoud: dit is jullie eerste gesprek; stel je kort voor als Lotte"))
        val forms = (1..12).map { Regex("Vorm: (.*)\\.]$").find(SessionMemory.openingTrigger("x", null, "iets", "Sam"))!!.groupValues[1] }
        forms.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b) }
        assertTrue(SessionMemory.openingTrigger("nagesprek na Metta", "Metta", "iets", "").contains("welkom terug uit de oefening Metta"))
        repeat(10) { assertFalse(SessionMemory.openingTrigger("x", null, "iets", "", Random(it)).contains("naam")) }
        assertTrue(SessionMemory.openingTrigger("uitleg_anapana", null, "iets", "Sam").contains("hoe Anapana werkt"))
    }
}
