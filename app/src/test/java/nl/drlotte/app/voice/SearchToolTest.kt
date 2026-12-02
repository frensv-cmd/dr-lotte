package nl.drlotte.app.voice

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Same checks as web/test/search-tool.test.ts: the Tavily search runs in ElevenLabs, not in the app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchToolTest {
    private val tool = "zoek_kennis_en_retraites"
    private val root = listOf(File(".."), File(".")).first { File(it, "docs/elevenlabs-agent.md").exists() }
    private val doc = File(root, "docs/elevenlabs-agent.md").readText()
    private val prompt = doc.substringAfter("**Agent › System Prompt:**").substringAfter("```text\n").substringBefore("\n```")

    @Test fun promptUsesTheToolOnlyOnTheUsersOwnQuestion() {
        assertTrue(doc.contains("Webhook-tool `$tool`"))
        assertTrue(doc.contains("https://api.tavily.com/search"))
        assertTrue(prompt.contains("ACHTERGRONDINFORMATIE OPZOEKEN ($tool)"))
        assertTrue(prompt.contains("alleen als de gebruiker zelf vraagt"))
        assertTrue(prompt.contains("Vertel nooit uit jezelf dat je dingen kan opzoeken en bied het nooit aan"))
        assertTrue(prompt.contains("hoogstens drie heldere zinnen"))
        assertTrue(prompt.contains("nooit \"dr. Lotte\""))
    }

    @Test fun tavilyKeyIsNotInTheRepository() {
        val text = setOf("kt", "kts", "ts", "tsx", "js", "mjs", "json", "md", "xml", "html", "txt", "properties")
        val skip = setOf("node_modules", "dist", "build", ".git")
        val files = listOf("docs", "app/src", "web/src", "README.md", "LEESMIJ.md").map { File(root, it) }
            .flatMap { start -> start.walkTopDown().onEnter { it.name !in skip }.filter { it.isFile && it.extension in text }.toList() }
        assertTrue(files.size > 50)
        val key = Regex("tvly-[A-Za-z0-9_-]{12,}")
        assertEquals(emptyList<String>(), files.filter { key.containsMatchIn(it.readText()) }.map { it.path })
    }

    @Test fun ignoresTheEventsOfAToolThatElevenLabsRunsItself() {
        val c = LotteConversation(EntryPoint("x"), textOnly = true)
        val handle = LotteConversation::class.java.getDeclaredMethod("handle", JsonObject::class.java).apply { isAccessible = true }
        fun send(s: String) { handle.invoke(c, Json.parseToJsonElement(s).jsonObject) }
        val before = c.state.value
        send("""{"type":"agent_tool_request","agent_tool_request":{"tool_name":"$tool","tool_call_id":"t1","tool_type":"webhook"}}""")
        send("""{"type":"agent_tool_response","agent_tool_response":{"tool_name":"$tool","tool_call_id":"t1","tool_type":"webhook","is_error":false}}""")
        assertSame(before, c.state.value)
        send("""{"type":"agent_response","agent_response_event":{"agent_response":"In Dhamma Pajjota in Dilsen-Stokkem zijn er cursussen van tien dagen."}}""")
        assertEquals(listOf(Line(true, "In Dhamma Pajjota in Dilsen-Stokkem zijn er cursussen van tien dagen.")), c.state.value.lines)
        assertNull(c.state.value.error)
    }
}
