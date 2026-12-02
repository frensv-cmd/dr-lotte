package nl.drlotte.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Same checks as web/test/prompt.test.ts: the System Prompt in docs/elevenlabs-agent.md that is pasted into ElevenLabs. */
class PromptRulesTest {
    private val doc = listOf(File("../docs/elevenlabs-agent.md"), File("docs/elevenlabs-agent.md")).first { it.exists() }.readText()
    private val prompt = doc.substringAfter("**Agent › System Prompt:**").substringAfter("```text\n").substringBefore("\n```")

    @Test fun keepsEverySectionInOrder() {
        val heading = Regex("^[A-ZËÏ][A-ZËÏ ,&'-]+(?: \\(.*\\))?:$")
        assertEquals(
            listOf(
                "JE ROL EN IDENTITEIT:", "OPENING VAN ELK GESPREK (BELANGRIJK):", "ALLEEN VERBAAL CONTACT (BELANGRIJK):",
                "OEFENINGEN DIE JE KAN STARTEN (session):", "MEDISCHE DISCLAIMER (altijd geldig):", "TOON EN AANSPREEKVORM:",
                "AFSLUITEND BEDANKJE (STRIKT, GAAT VOOR ALLE ANDERE REGELS):", "KERNPRINCIPES BIJ ANAPANA (STRIKT NALEVEN):",
                "CONTEXT VAN DEZE GEBRUIKER (door de app aangeleverd):", "STEMMING NOTEREN:",
                "ACHTERGRONDINFORMATIE OPZOEKEN (zoek_kennis_en_retraites):", "GRENZEN EN VEILIGHEID:",
            ),
            prompt.lines().filter { heading.matches(it) },
        )
        assertTrue(prompt.contains("Noem jezelf altijd 'Lotte', nooit 'dr. Lotte'."))
    }

    @Test fun closingThankYouGetsGraagGedaanAndNothingAfterIt() {
        assertTrue(prompt.contains("antwoord je uitsluitend met \"Graag gedaan.\" (of hooguit \"Graag gedaan, tot de volgende keer.\")."))
        assertTrue(prompt.contains("Stel hierna geen vervolgvraag, geen check-in (\"En hoe gaat het nu met je?\")"))
        // in the general style, after an exercise, after a search and at the end of a conversation
        assertTrue(prompt.contains("Na een afsluitend bedankje van de gebruiker zeg je alleen \"Graag gedaan.\" en stel je geen vraag meer"))
        assertTrue(prompt.contains("Bied eventueel een volgende oefening aan, maar nooit na een afsluitend bedankje"))
        assertTrue(prompt.contains("Bedankt de gebruiker voor je antwoord, zeg dan alleen \"Graag gedaan.\" en stel geen vervolgvraag."))
        assertTrue(prompt.contains("Na een afsluitend bedankje van de gebruiker zeg je alleen \"Graag gedaan.\". Gebruik end_call pas"))
        assertFalse(prompt.contains("- Sluit af met iets bemoedigends."))
    }
}
