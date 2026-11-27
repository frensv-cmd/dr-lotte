import voiceRaw from '../generated/voice_lines.json'
import { breathById, cycleSeconds, patterns, type BreathingPattern } from './breathing'
import { guided, guidedById, type GuidedExercise } from './guided'
import { vipassana, type VipassanaExercise } from './vipassana'
import type { Script, TimedCue, Utterance } from '../session/sequencer'

/** Port of content/Programs.kt: the catalogue and the script builder. */
export type Kind = 'BREATH' | 'GUIDED' | 'SILENT' | 'VIPASSANA'
export const kindLabel: Record<Kind, string> = {
  BREATH: 'Ademhaling', GUIDED: 'Korte oefening', SILENT: 'Stilte', VIPASSANA: 'Vipassana & Anapana',
}

export interface Program { id: string; title: string; description: string; kind: Kind; minutes: number }

export interface VoiceLines { lines: Record<string, string>; guided_silence_seconds: Record<string, number[]> }
export const voice = voiceRaw as VoiceLines

export type Purpose = 'FULL' | 'REMINDER' | 'NONE'

export const SILENT_ID = 'silent_timer'
export const BELL = 'bell'
export const BELL_MS = 4_200
export const ENCOURAGEMENTS = ['enc_1', 'enc_3', 'enc_4', 'enc_2']

export const programs: Program[] = [
  ...patterns.map((p) => ({
    id: p.id, title: p.title, description: p.description, kind: 'BREATH' as Kind,
    minutes: Math.max(2, Math.floor((cycleSeconds(p) * p.defaultCycles) / 60 + 1.5)),
  })),
  ...guided.map((g) => ({ id: g.id, title: g.title, description: g.description, kind: 'GUIDED' as Kind, minutes: g.minutes })),
  { id: SILENT_ID, title: 'Stille zit', description: 'Zitten in stilte. Dr. Lotte leidt in en een zachte klank geeft het einde aan.', kind: 'SILENT', minutes: 5 },
  ...vipassana.exercises.map((v) => ({ id: v.id, title: v.title, description: v.summary, kind: 'VIPASSANA' as Kind, minutes: v.duration_minutes })),
]

export const programById = (id: string) => programs.find((p) => p.id === id)

/** First session: explain the purpose. After every 5 finished sessions: a short reminder. */
export function purposeFor(completedBefore: number): Purpose {
  if (completedBefore === 0) return 'FULL'
  if (completedBefore % 5 === 0) return 'REMINDER'
  return 'NONE'
}

/** Turns exercises into voice-guided scripts. [dur] returns a clip's length in ms. */
export class Scripts {
  constructor(private readonly v: VoiceLines, private readonly dur: (u: Utterance) => number) {}

  private u(key: string): Utterance { return { key, text: this.v.lines[key] ?? '' } }

  private purpose(prefix: string, p: Purpose): Utterance[] {
    if (p === 'FULL') return [this.u(`${prefix}_purpose`)]
    if (p === 'REMINDER') return [this.u(`${prefix}_reminder`)]
    return []
  }

  vipassana(ex: VipassanaExercise, p: Purpose): Script {
    const intro = { key: `${ex.id}_intro`, text: ex.phases.intro.spoken_text_nl }
    const outro = { key: `${ex.id}_outro`, text: ex.phases.outro.spoken_text_nl }
    const sorted = [...ex.phases.practice_cues].sort((a, b) => a.at_second - b.at_second)
    const cues: TimedCue[] = sorted.map((c, i) => ({ atMs: c.at_second * 1000, utterance: { key: `${ex.id}_cue${i + 1}`, text: c.spoken_text_nl } }))
    const last = sorted[sorted.length - 1]
    const end = last.at_second * 1000 + this.dur(cues[cues.length - 1].utterance) + last.silence_after_seconds * 1000
    return { id: ex.id, title: ex.title, intro: [intro, ...this.purpose(ex.id, p)], cues, practiceEndMs: end, outro: [outro] }
  }

  guided(ex: GuidedExercise, p: Purpose): Script {
    const silences = this.v.guided_silence_seconds[ex.id] ?? ex.steps.map(() => 30)
    let t = 0
    const cues = silences.map((sil, i) => {
      const c: TimedCue = { atMs: t, utterance: this.u(`${ex.id}_step${i + 1}`) }
      t += this.dur(c.utterance) + sil * 1000
      return c
    })
    return { id: ex.id, title: ex.title, intro: [this.u(`${ex.id}_intro`), ...this.purpose(ex.id, p)], cues, practiceEndMs: t, outro: [this.u(`${ex.id}_outro`)] }
  }

  silent(minutes: number, p: Purpose): Script {
    return {
      id: SILENT_ID, title: 'Stille zit',
      intro: [this.u('silent_intro'), ...this.purpose('silent', p)],
      cues: [], practiceEndMs: Math.min(60, Math.max(1, minutes)) * 60_000,
      outro: [{ key: BELL, text: '' }, this.u('silent_outro')],
    }
  }

  /**
   * Breathing: a short spoken cue at the start of every phase, exactly on the rhythm, plus
   * optional encouragement or "nog twee keer" / "laatste keer" in the longest phase when it fits.
   */
  breath(pattern: BreathingPattern, cycles: number, p: Purpose): Script {
    const n = Math.min(30, Math.max(1, cycles))
    const cues: TimedCue[] = []
    let longest = 0
    pattern.steps.forEach((st, i) => {
      if (st.seconds + i * 0.001 > pattern.steps[longest].seconds + longest * 0.001) longest = i
    })
    const hasTopUp = pattern.steps.some((st) => st.kind === 'TOP_UP')
    const out = pattern.steps.find((st) => st.kind === 'OUT')
    const longOut = out ? (out.seconds >= 6 && hasTopUp) || out.seconds >= 8 : false
    let encIdx = 0
    let t = 0
    for (let c = 0; c < n; c++) {
      pattern.steps.forEach((step, si) => {
        const stepMs = Math.round(step.seconds * 1000)
        let key: string
        switch (step.kind) {
          case 'IN': key = c === 0 || c % 2 === 0 ? 'cue_in_a' : 'cue_in_b'; break
          case 'TOP_UP': key = 'cue_topup'; break
          case 'HOLD_IN': key = 'cue_hold'; break
          case 'HOLD_OUT': key = 'cue_wait'; break
          default: key = longOut ? 'cue_out_long' : c % 2 === 0 ? 'cue_out_a' : 'cue_out_b'
        }
        const cue = this.u(key)
        cues.push({ atMs: t, utterance: cue })
        if (si === longest) {
          let extraKey: string | null = null
          if (n >= 4 && c === n - 3) extraKey = 'cnt_two'
          else if (n >= 3 && c === n - 2) extraKey = 'cnt_last'
          else if (c % 3 === 1) extraKey = ENCOURAGEMENTS[encIdx++ % ENCOURAGEMENTS.length]
          if (extraKey) {
            const extra = this.u(extraKey)
            const at = t + this.dur(cue) + 400
            if (at + this.dur(extra) <= t + stepMs - 300) cues.push({ atMs: at, utterance: extra, droppable: true })
          }
        }
        t += stepMs
      })
    }
    return {
      id: pattern.id, title: pattern.title,
      intro: [this.u(`${pattern.id}_intro`), ...this.purpose(pattern.id, p)],
      cues, practiceEndMs: t, outro: [this.u(`${pattern.id}_outro`)],
      breath: { patternId: pattern.id, cycles: n },
    }
  }

  /** Script for any program id, or null. */
  forProgram(id: string, p: Purpose, opts: { cycles?: number; minutes?: number } = {}): Script | null {
    const b = breathById(id)
    if (b) return this.breath(b, opts.cycles ?? b.defaultCycles, p)
    const g = guidedById(id)
    if (g) return this.guided(g, p)
    if (id === SILENT_ID) return this.silent(opts.minutes ?? 5, p)
    const v = vipassana.exercises.find((e) => e.id === id)
    if (v) return this.vipassana(v, p)
    return null
  }
}

export const allKeys = (s: Script) => [...s.intro.map((u) => u.key), ...s.cues.map((c) => c.utterance.key), ...s.outro.map((u) => u.key)]
