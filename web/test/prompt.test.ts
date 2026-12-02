import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { describe, expect, it } from 'vitest'

/** Same checks as PromptRulesTest.kt: the System Prompt in docs/elevenlabs-agent.md that is pasted into ElevenLabs. */
const doc = readFileSync(join(__dirname, '..', '..', 'docs', 'elevenlabs-agent.md'), 'utf8')
const prompt = doc.split('**Agent › System Prompt:**')[1].split('```text\n')[1].split('\n```')[0]

describe('system prompt', () => {
  it('keeps every section, in order', () => {
    const headings = prompt.split('\n').filter((l) => /^[A-ZËÏ][A-ZËÏ ,&'-]+(?: \(.*\))?:$/.test(l))
    expect(headings).toEqual([
      'JE ROL EN IDENTITEIT:', 'OPENING VAN ELK GESPREK (BELANGRIJK):', 'ALLEEN VERBAAL CONTACT (BELANGRIJK):',
      'OEFENINGEN DIE JE KAN STARTEN (session):', 'MEDISCHE DISCLAIMER (altijd geldig):', 'TOON EN AANSPREEKVORM:',
      'AFSLUITEND BEDANKJE (STRIKT, GAAT VOOR ALLE ANDERE REGELS):', 'KERNPRINCIPES BIJ ANAPANA (STRIKT NALEVEN):',
      'CONTEXT VAN DEZE GEBRUIKER (door de app aangeleverd):', 'STEMMING NOTEREN:',
      'ACHTERGRONDINFORMATIE OPZOEKEN (zoek_kennis_en_retraites):', 'GRENZEN EN VEILIGHEID:',
    ])
    expect(prompt).toContain("Noem jezelf altijd 'Lotte', nooit 'dr. Lotte'.")
  })

  it('answers a closing thank-you with "Graag gedaan." and nothing after it', () => {
    expect(prompt).toContain('antwoord je uitsluitend met "Graag gedaan." (of hooguit "Graag gedaan, tot de volgende keer.").')
    expect(prompt).toContain('Stel hierna geen vervolgvraag, geen check-in ("En hoe gaat het nu met je?")')
    // in the general style, after an exercise, after a search and at the end of a conversation
    expect(prompt).toContain('Na een afsluitend bedankje van de gebruiker zeg je alleen "Graag gedaan." en stel je geen vraag meer')
    expect(prompt).toContain('Bied eventueel een volgende oefening aan, maar nooit na een afsluitend bedankje')
    expect(prompt).toContain('Bedankt de gebruiker voor je antwoord, zeg dan alleen "Graag gedaan." en stel geen vervolgvraag.')
    expect(prompt).toContain('Na een afsluitend bedankje van de gebruiker zeg je alleen "Graag gedaan.". Gebruik end_call pas')
    expect(prompt).not.toContain('- Sluit af met iets bemoedigends.')
  })
})
