package nl.drlotte.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import nl.drlotte.app.voice.AGENT_ID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun dropsAnAgentIdSavedByAnOlderVersion() {
        val f = File(context.filesDir, "legacy-drlotte.json")
        f.writeText("""{"schemaVersion":4,"userName":"Sam","onboarded":true,"agentId":"agent_eigen","apiKey":"geheim","headphones":true}""")
        val d = Store.load(f)
        assertEquals("Sam", d.userName)
        assertEquals(true, d.headphones)
        val saved = f.readText()
        assertFalse(saved, saved.contains("agentId"))
        assertFalse(saved, saved.contains("apiKey"))
        assertFalse(saved, saved.contains("agent_"))
    }

    @Test fun keepsAFileWithoutLegacyKeysAsItIs() {
        val f = File(context.filesDir, "clean-drlotte.json")
        f.writeText("""{"userName":"Sam"}""")
        assertEquals("Sam", Store.load(f).userName)
        assertEquals("""{"userName":"Sam"}""", f.readText())
        assertEquals(AppData(), Store.load(File(context.filesDir, "missing.json")))
    }

    @Test fun conversationsUseTheFixedAgent() = assertEquals("agent_7401m8cjtjfye7z85jfzvmekh0ck", AGENT_ID)
}
