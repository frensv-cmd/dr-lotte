import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { beforeEach, describe, expect, it } from 'vitest'
import {
  buildSummary, FIRST_SESSION, MAX_SUMMARY, meaningful, memoryVariables, openingTrigger, relativeLabel,
  rememberConversation, rememberPractice, SUMMARY_KEY,
} from '../src/data/memory'
import type { AppData } from '../src/data/store'
import { initMessage, openingFor } from '../src/voice/init'

/** localStorage as Safari has it, for Node. */
class MemoryStorage {
  private m = new Map<string, string>()
  getItem(k: string) { return this.m.has(k) ? this.m.get(k)! : null }
  setItem(k: string, v: string) { this.m.set(k, String(v)) }
  removeItem(k: string) { this.m.delete(k) }
  clear() { this.m.clear() }
}

const data: AppData = {
  schemaVersion: 4, userName: 'Sam', onboarded: true, moods: [], practices: [], reminderHour: 19,
  agentId: 'agent', headphones: false, seenAnapanaGuide: false, autoTalk: true, autoCheckIn: true, appIcon: 'CLASSIC', micGranted: true,
}
const vars = (m: ReturnType<typeof initMessage>) => m.dynamic_variables as Record<string, unknown>

describe('session memory', () => {
  beforeEach(() => { (globalThis as { localStorage?: unknown }).localStorage = new MemoryStorage() })

  it('passes the first-conversation fallback when nothing is stored yet', () => {
    const msg = initMessage({ key: 'algemeen gesprek vanaf het startscherm' }, false, data, new Date(2026, 10, 30, 8, 15))
    expect(vars(msg).laatste_sessie).toBe(FIRST_SESSION)
    expect(vars(msg).moment_van_de_dag).toBe('ochtend')
    expect(msg.conversation_config_override).toEqual({ agent: { first_message: '' } })
  })

  it('saves a summary after a conversation, reads it back and passes it as {{laatste_sessie}}', () => {
    const said = ['Ja.', 'Ik slaap slecht de laatste tijd.', 'Oké, begin maar.', 'Mijn werk is heel druk en ik pieker veel.']
    rememberConversation(said, { id: 'box', title: 'Boxademhaling' }, undefined, new Date(2026, 10, 29, 21, 5))
    const stored = localStorage.getItem(SUMMARY_KEY)
    expect(stored).toBe('29-11-2026 avond · koos Boxademhaling · zei: "Ik slaap slecht de laatste tijd." / "Mijn werk is heel druk en ik pieker veel."')

    const msg = initMessage({ key: 'algemeen gesprek vanaf het startscherm' }, true, data, new Date(2026, 10, 30, 14, 0))
    expect(vars(msg).laatste_sessie).toBe(stored!.replace('29-11-2026 avond', '29-11-2026 avond (gisteravond)'))
    expect(vars(msg).moment_van_de_dag).toBe('middag')
    expect(vars(msg).user_name).toBe('Sam')
    expect(msg.conversation_config_override).toEqual({ agent: { first_message: '' }, conversation: { text_only: true } })
  })

  it('keeps what was said before an exercise when it is finished', () => {
    rememberConversation(['Mijn schouders zitten vast'], { id: 'body_scan', title: 'Bodyscan' }, undefined, new Date(2026, 10, 30, 13, 0))
    rememberPractice('body_scan', 'Bodyscan', new Date(2026, 10, 30, 13, 12))
    expect(localStorage.getItem(SUMMARY_KEY)).toBe('30-11-2026 middag · Bodyscan afgerond · zei: "Mijn schouders zitten vast"')
    rememberConversation(['Rustiger dan daarnet'], undefined, 'Bodyscan', new Date(2026, 10, 30, 13, 15))
    expect(localStorage.getItem(SUMMARY_KEY)).toBe('30-11-2026 middag · nagesprek na Bodyscan · zei: "Rustiger dan daarnet"')
  })

  it('does not overwrite the memory with a conversation in which nothing was said', () => {
    rememberConversation(['Goed geslapen'], undefined, undefined, new Date(2026, 10, 30, 7, 0))
    rememberConversation([], undefined, undefined, new Date(2026, 10, 30, 7, 5))
    expect(localStorage.getItem(SUMMARY_KEY)).toBe('30-11-2026 ochtend · gesprek · zei: "Goed geslapen"')
  })

  it('stays within 250 characters and keeps the last lines that say something', () => {
    const long = Array.from({ length: 6 }, (_, i) => `Zin ${i + 1}: ${'ik merk dat ik veel spanning voel in mijn lijf '.repeat(3)}`)
    const s = buildSummary(new Date(2026, 10, 30, 22, 0), 'koos Stille zit', long)
    expect(s.length).toBeLessThanOrEqual(MAX_SUMMARY)
    expect(s).toContain('Zin 6')
    expect(s).not.toContain('Zin 1')
    expect(meaningful(['ja', 'Oké.', '[De stille meditatietimer is net afgelopen.]', 'Laten we beginnen', 'Ik ben moe'])).toEqual(['Ik ben moe'])
  })

  it('labels the last session relative to now', () => {
    const now = new Date(2026, 10, 30, 9, 0)
    expect(relativeLabel('30-11-2026 ochtend · gesprek', now)).toBe('vanochtend')
    expect(relativeLabel('29-11-2026 avond · gesprek', now)).toBe('gisteravond')
    expect(relativeLabel('28-11-2026 middag · gesprek', now)).toBe('eergisteren')
    expect(relativeLabel('20-11-2026 middag · gesprek', now)).toBe('vorige week')
    expect(memoryVariables(now).laatste_sessie).toBe(FIRST_SESSION)
  })

  it('sends every {{variable}} the live prompt in docs/elevenlabs-agent.md uses', () => {
    const doc = readFileSync(join(__dirname, '..', '..', 'docs', 'elevenlabs-agent.md'), 'utf8')
    const prompt = doc.split('**Agent › System Prompt:**')[1].split('```text\n')[1].split('\n```')[0]
    const needed = new Set([...prompt.matchAll(/\{\{(\w+)\}\}/g)].map((m) => m[1]))
    expect([...needed].sort()).toEqual(['days_practiced', 'entry_point', 'laatste_sessie', 'last_exercise', 'moment_van_de_dag', 'recent_mood', 'sessions_done', 'user_name'])
    const sent = vars(initMessage({ key: 'x' }, false, data, new Date(2026, 10, 30, 9, 0)))
    expect([...needed].filter((k) => !(k in sent))).toEqual([])
    expect(sent.sessions_done).toBe('nog geen')
  })

  it('asks Lotte to open differently each time, and to introduce herself only the first time', () => {
    const first = openingFor({ key: 'algemeen gesprek vanaf het startscherm' }, data)
    expect(first).toMatch(/^\[gesprek gestart\. Inhoud: dit is jullie eerste gesprek; stel je kort voor als Lotte/)
    const forms = Array.from({ length: 12 }, () => /Vorm: (.*)\.\]$/.exec(openingTrigger({ key: 'x' }, 'iets', 'Sam'))![1])
    forms.slice(1).forEach((f, i) => expect(f).not.toBe(forms[i]))
    expect(openingTrigger({ key: 'nagesprek na Metta', exercise: 'Metta' }, 'iets', '', () => 0.99)).toContain('welkom terug uit de oefening Metta')
    expect(openingTrigger({ key: 'x' }, 'iets', '', () => 0.99)).not.toContain('naam')
    expect(openingTrigger({ key: 'uitleg_anapana' }, 'iets', 'Sam')).toContain('hoe Anapana werkt')
  })
})
