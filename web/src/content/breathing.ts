/** Breathing rhythms, identical to the Android app (content/Breathing.kt). */
export type BreathKind = 'IN' | 'HOLD_IN' | 'OUT' | 'HOLD_OUT' | 'TOP_UP'

export interface BreathStep { kind: BreathKind; seconds: number; label: string }

export interface BreathingPattern {
  id: string
  title: string
  description: string
  steps: BreathStep[]
  defaultCycles: number
}

export const cycleSeconds = (p: BreathingPattern) => p.steps.reduce((a, s) => a + s.seconds, 0)

const s = (kind: BreathKind, seconds: number, label: string): BreathStep => ({ kind, seconds, label })

export const patterns: BreathingPattern[] = [
  {
    id: 'box', title: 'Box-ademhaling',
    description: 'Vier tellen in, vasthouden, uit en rust. Helpt bij spanning en focus.',
    steps: [s('IN', 4, 'Adem in'), s('HOLD_IN', 4, 'Vasthouden'), s('OUT', 4, 'Adem uit'), s('HOLD_OUT', 4, 'Rust')],
    defaultCycles: 6,
  },
  {
    id: 'relax_478', title: '4-7-8-ademhaling',
    description: 'Diep ontspannend, fijn voor het slapengaan.',
    steps: [s('IN', 4, 'Adem in'), s('HOLD_IN', 7, 'Vasthouden'), s('OUT', 8, 'Lang uit')],
    defaultCycles: 4,
  },
  {
    id: 'coherent', title: 'Coherent ademen',
    description: 'Rustig en gelijkmatig, ongeveer zes ademhalingen per minuut.',
    steps: [s('IN', 5.5, 'Adem in'), s('OUT', 5.5, 'Adem uit')],
    defaultCycles: 10,
  },
  {
    id: 'physiological_sigh', title: 'Fysiologische zucht',
    description: 'Twee korte inademingen en een lange zucht uit. Snel tot rust komen.',
    steps: [s('IN', 2, 'Adem in'), s('TOP_UP', 1, 'Nog een beetje'), s('OUT', 6, 'Lang uit')],
    defaultCycles: 5,
  },
  {
    id: 'extended_exhale', title: 'Verlengde uitademing',
    description: 'Een langere uitademing activeert je kalmeringssysteem.',
    steps: [s('IN', 4, 'Adem in'), s('OUT', 6, 'Adem uit')],
    defaultCycles: 8,
  },
]

export const breathById = (id: string) => patterns.find((p) => p.id === id)

/** Circle scale (0.45..1) and phase label for a pattern at [tMs] on the practice clock. */
export function breathScaleAt(p: BreathingPattern, tMs: number): [number, string] {
  const cycleMs = Math.round(cycleSeconds(p) * 1000)
  if (tMs < 0 || cycleMs <= 0) return [0.45, '']
  let t = tMs % cycleMs
  let scale = 0.45
  const topUp = p.steps.some((x) => x.kind === 'TOP_UP')
  const inTop = topUp ? 0.85 : 1
  for (const step of p.steps) {
    const ms = Math.round(step.seconds * 1000)
    const f = t < ms ? t / ms : 1
    let next = scale
    if (step.kind === 'IN') next = 0.45 + (inTop - 0.45) * f
    else if (step.kind === 'TOP_UP') next = inTop + (1 - inTop) * f
    else if (step.kind === 'OUT') next = 1 - 0.55 * f
    if (t < ms) return [next, step.label]
    if (step.kind === 'IN') scale = inTop
    else if (step.kind === 'TOP_UP') scale = 1
    else if (step.kind === 'OUT') scale = 0.45
    t -= ms
  }
  return [scale, '']
}
