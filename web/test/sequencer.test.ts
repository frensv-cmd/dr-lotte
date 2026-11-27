import { describe, expect, it } from 'vitest'
import { existsSync } from 'node:fs'
import { join } from 'node:path'
import clips from '../src/generated/clips.json'
import { breathById, patterns } from '../src/content/breathing'
import { guided, guidedById } from '../src/content/guided'
import { vipassana } from '../src/content/vipassana'
import { allKeys, programs, purposeFor, Scripts, voice, type Purpose } from '../src/content/programs'
import { Sequencer, type Script, type Utterance } from '../src/session/sequencer'

// Same checks as the Android SequencerTest, on the same shared content.
const speechMs = 12_000
const shortKey = (k: string) => k.startsWith('cue_') || k.startsWith('enc_') || k.startsWith('cnt_')
const fixedDur = (u: Utterance) => (shortKey(u.key) ? 900 : speechMs)
const realDur = (u: Utterance) => (clips as Record<string, number>)[u.key] ?? speechMs
const scripts = new Scripts(voice, fixedDur)
const purposes: Purpose[] = ['FULL', 'REMINDER', 'NONE']

interface Spoken { key: string; atPracticeMs: number; atElapsedMs: number }

function run(script: Script, durOf: (u: Utterance) => number = fixedDur, tick = 100) {
  const seq = new Sequencer(script, durOf)
  const spoken: Spoken[] = []
  let left = 0
  const handle = (a: ReturnType<Sequencer['start']>) => a.forEach((x) => {
    if (x.type === 'speak') { spoken.push({ key: x.utterance.key, atPracticeMs: seq.practiceMs, atElapsedMs: seq.elapsedMs }); left = durOf(x.utterance) }
  })
  handle(seq.start())
  let guard = 0
  while (seq.phase !== 'COMPLETED' && guard++ < 1_000_000) {
    const was = seq.speaking !== null
    handle(seq.advance(tick))
    if (was) { left -= tick; if (left <= 0) handle(seq.onSpeechFinished()) }
  }
  expect(seq.phase).toBe('COMPLETED')
  return { seq, spoken }
}

const mini = () => vipassana.exercises.find((e) => e.id === 'anapana_mini_10')!

describe('sequencer', () => {
  it('parses all three Vipassana sessions', () => {
    expect(vipassana.exercises.map((e) => e.id)).toEqual(['anapana_mini_10', 'anapana_deep_20', 'metta_closing_10'])
    expect(vipassana.category.ui_settings.background_audio).toBe('none')
  })

  it('fires Vipassana cues exactly on their second', () => {
    const { spoken } = run(scripts.vipassana(mini(), 'NONE'))
    expect(spoken.map((s) => s.key)).toEqual([
      'anapana_mini_10_intro', 'anapana_mini_10_cue1', 'anapana_mini_10_cue2',
      'anapana_mini_10_cue3', 'anapana_mini_10_cue4', 'anapana_mini_10_outro',
    ])
    expect(spoken.filter((s) => s.key.includes('_cue')).map((s) => s.atPracticeMs)).toEqual([0, 165_000, 360_000, 555_000])
    expect(spoken[spoken.length - 1].atPracticeMs).toBe(555_000 + speechMs + 45_000)
  })

  it('explains the purpose after the intro on the first session', () => {
    expect(run(scripts.vipassana(mini(), 'FULL')).spoken.slice(0, 3).map((s) => s.key))
      .toEqual(['anapana_mini_10_intro', 'anapana_mini_10_purpose', 'anapana_mini_10_cue1'])
    expect(run(scripts.vipassana(mini(), 'REMINDER')).spoken[1].key).toBe('anapana_mini_10_reminder')
  })

  it('applies the purpose rule: first time, then every five sessions', () => {
    expect(purposeFor(0)).toBe('FULL')
    expect([1, 2, 3, 4].map(purposeFor)).toEqual(['NONE', 'NONE', 'NONE', 'NONE'])
    expect(purposeFor(5)).toBe('REMINDER')
    expect(purposeFor(6)).toBe('NONE')
    expect(purposeFor(10)).toBe('REMINDER')
  })

  it('matches the planned total including gaps', () => {
    const { seq } = run(scripts.vipassana(vipassana.exercises.find((e) => e.id === 'anapana_deep_20')!, 'FULL'))
    expect(Math.abs(seq.plannedTotalMs - seq.elapsedMs)).toBeLessThanOrEqual(600)
  })

  it('lands breath cues on every phase start', () => {
    const { spoken } = run(scripts.breath(breathById('box')!, 6, 'NONE'))
    const phaseCues = spoken.filter((s) => s.key.startsWith('cue_'))
    expect(phaseCues.length).toBe(24)
    phaseCues.forEach((s, i) => expect(s.atPracticeMs).toBe(i * 4_000))
    expect(phaseCues.slice(0, 4).map((s) => s.key)).toEqual(['cue_in_a', 'cue_hold', 'cue_out_a', 'cue_wait'])
    expect(spoken.some((s) => s.key === 'cnt_two' && s.atPracticeMs >= 3 * 16_000 && s.atPracticeMs < 4 * 16_000)).toBe(true)
    expect(spoken.some((s) => s.key === 'cnt_last' && s.atPracticeMs >= 4 * 16_000 && s.atPracticeMs < 5 * 16_000)).toBe(true)
  })

  it('never lets breath extras delay the rhythm (real clip lengths)', () => {
    const real = new Scripts(voice, realDur)
    for (const p of patterns) {
      const { spoken } = run(real.breath(p, 10, 'FULL'), realDur)
      const starts: number[] = []
      let t = 0
      for (let c = 0; c < 10; c++) for (const s of p.steps) { starts.push(t); t += Math.round(s.seconds * 1000) }
      expect(spoken.filter((s) => s.key.startsWith('cue_')).map((s) => s.atPracticeMs), p.id).toEqual(starts)
    }
  })

  it('speaks guided steps with silence in between', () => {
    const { spoken } = run(scripts.guided(guidedById('body_scan')!, 'NONE'))
    const steps = spoken.filter((s) => s.key.includes('_step'))
    expect(steps.length).toBe(5)
    const sil = voice.guided_silence_seconds.body_scan
    for (let i = 1; i < steps.length; i++) expect(steps[i].atPracticeMs).toBe(steps[i - 1].atPracticeMs + speechMs + sil[i - 1] * 1000)
  })

  it('ends silent sitting with the bell, then the outro', () => {
    const { spoken } = run(scripts.silent(2, 'FULL'), (u) => (u.key === 'bell' ? 4_200 : speechMs))
    expect(spoken.map((s) => s.key)).toEqual(['silent_intro', 'silent_purpose', 'bell', 'silent_outro'])
    expect(spoken[2].atPracticeMs).toBe(120_000)
  })

  it('has text and a clip for every scripted line', () => {
    const keys = new Set<string>()
    for (const pr of programs) for (const pp of purposes) allKeys(scripts.forProgram(pr.id, pp, { cycles: 10 })!).forEach((k) => keys.add(k))
    keys.delete('bell')
    const missing = [...keys].filter((k) => !existsSync(join(__dirname, '..', 'public', 'audio', `${k}.mp3`)))
    expect(missing).toEqual([])
    expect(programs.length).toBe(patterns.length + guided.length + 1 + vipassana.exercises.length)
  })
})

import { stripVoiceTags } from '../src/voice/text'

describe('conversation text', () => {
  it('hides voice direction tags from what is shown on screen', () => {
    expect(stripVoiceTags('[warm] Goed idee. [softly] Ik begeleid je nu.')).toBe('Goed idee. Ik begeleid je nu.')
    expect(stripVoiceTags('Gewoon een zin.')).toBe('Gewoon een zin.')
  })
})
