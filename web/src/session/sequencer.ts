/** Port of session/Sequencer.kt: the deterministic timeline of a voice-guided session. */
export type Phase = 'IDLE' | 'INTRO' | 'PRACTICING' | 'OUTRO' | 'COMPLETED'

/** One thing Dr. Lotte says. [key] is the clip name in /audio (without .mp3); "bell" is the closing bell. */
export interface Utterance { key: string; text: string }

/** A cue on the practice clock. Droppable cues (encouragements) are skipped rather than delayed. */
export interface TimedCue { atMs: number; utterance: Utterance; droppable?: boolean }

export interface BreathInfo { patternId: string; cycles: number }

export interface Script {
  id: string
  title: string
  intro: Utterance[]
  cues: TimedCue[]
  /** Practice ends here (silence after the last cue included). */
  practiceEndMs: number
  outro: Utterance[]
  breath?: BreathInfo
}

export type SeqAction = { type: 'speak'; utterance: Utterance } | { type: 'phase'; phase: Phase }

export const GAP_MS = 900
export const LEAD_IN_MS = 2_000
export const DROP_LATE_MS = 700

/** Rough Dutch speaking rate for calm guidance (~12.5 characters per second). */
export const estimateSpeechMs = (text: string) => (text.length === 0 ? 4_200 : Math.max(900, text.length * 80))

/**
 * The caller drives it with advance() (active time, pauses excluded) and onSpeechFinished().
 * All silence lives here, never inside the audio, so pause, resume and progress stay exact.
 */
export class Sequencer {
  phase: Phase = 'IDLE'
  speaking: Utterance | null = null
  elapsedMs = 0
  /** Practice clock (0 when the practice part starts). */
  practiceMs = 0
  lastCueIndex = -1

  private readonly cues: TimedCue[]
  private introIdx = 0
  private outroIdx = 0
  private nextCue = 0
  private gapLeftMs = 0
  private afterGap: (() => SeqAction[]) | null = null

  constructor(
    private readonly script: Script,
    private readonly clipDurationMs: (u: Utterance) => number = (u) => estimateSpeechMs(u.text),
  ) {
    this.cues = [...script.cues].sort((a, b) => a.atMs - b.atMs)
  }

  get plannedTotalMs(): number {
    const spoken = (list: Utterance[]) =>
      list.reduce((a, u) => a + this.clipDurationMs(u), 0) + GAP_MS * Math.max(0, list.length - 1)
    const lead = this.script.intro.length > 0 ? LEAD_IN_MS : 0
    return spoken(this.script.intro) + lead + this.script.practiceEndMs + spoken(this.script.outro)
  }

  start(): SeqAction[] {
    if (this.phase !== 'IDLE') throw new Error('already started')
    this.phase = 'INTRO'
    const first: SeqAction[] = [{ type: 'phase', phase: 'INTRO' }]
    return this.script.intro.length === 0 ? [...first, ...this.beginPractice()] : [...first, this.speak(this.script.intro[0])]
  }

  advance(dtMs: number): SeqAction[] {
    if (this.phase === 'IDLE' || this.phase === 'COMPLETED' || dtMs <= 0) return []
    this.elapsedMs += dtMs
    if (this.afterGap && !this.speaking) {
      this.gapLeftMs -= dtMs
      if (this.gapLeftMs <= 0) {
        const f = this.afterGap
        this.afterGap = null
        return f()
      }
      return []
    }
    if (this.phase !== 'PRACTICING') return []
    this.practiceMs += dtMs
    return this.checkPractice()
  }

  onSpeechFinished(): SeqAction[] {
    if (!this.speaking) return []
    this.speaking = null
    switch (this.phase) {
      case 'INTRO':
        this.introIdx++
        if (this.introIdx < this.script.intro.length) return this.waitThen(GAP_MS, () => [this.speak(this.script.intro[this.introIdx])])
        return this.waitThen(LEAD_IN_MS, () => this.beginPractice())
      case 'PRACTICING':
        return this.checkPractice()
      case 'OUTRO':
        this.outroIdx++
        if (this.outroIdx < this.script.outro.length) return this.waitThen(GAP_MS, () => [this.speak(this.script.outro[this.outroIdx])])
        this.phase = 'COMPLETED'
        return [{ type: 'phase', phase: 'COMPLETED' }]
      default:
        return []
    }
  }

  /** Silence left until the next spoken cue, or null. */
  msUntilNextCue(): number | null {
    if (this.phase === 'PRACTICING' && this.nextCue < this.cues.length && !this.speaking)
      return Math.max(0, this.cues[this.nextCue].atMs - this.practiceMs)
    return null
  }

  private waitThen(ms: number, then: () => SeqAction[]): SeqAction[] {
    this.gapLeftMs = ms
    this.afterGap = then
    return []
  }

  private beginPractice(): SeqAction[] {
    this.phase = 'PRACTICING'
    this.practiceMs = 0
    return [{ type: 'phase', phase: 'PRACTICING' }, ...this.checkPractice()]
  }

  private checkPractice(): SeqAction[] {
    if (this.speaking) return []
    // Skip optional cues whose moment has passed (e.g. after a long cue).
    while (
      this.nextCue < this.cues.length &&
      this.cues[this.nextCue].droppable &&
      this.practiceMs - this.cues[this.nextCue].atMs > DROP_LATE_MS
    ) this.nextCue++
    if (this.nextCue < this.cues.length) {
      if (this.practiceMs >= this.cues[this.nextCue].atMs) {
        this.lastCueIndex = this.nextCue
        return [this.speak(this.cues[this.nextCue++].utterance)]
      }
      return []
    }
    if (this.practiceMs >= this.script.practiceEndMs) {
      this.phase = 'OUTRO'
      if (this.script.outro.length === 0) {
        this.phase = 'COMPLETED'
        return [{ type: 'phase', phase: 'COMPLETED' }]
      }
      return [{ type: 'phase', phase: 'OUTRO' }, this.speak(this.script.outro[0])]
    }
    return []
  }

  private speak(u: Utterance): SeqAction {
    this.speaking = u
    return { type: 'speak', utterance: u }
  }
}

export const mmss = (ms: number) => {
  const s = Math.floor(ms / 1000)
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`
}
