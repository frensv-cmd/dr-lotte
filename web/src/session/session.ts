import { useEffect, useState } from 'preact/hooks'
import { allKeys, purposeFor, Scripts, voice } from '../content/programs'
import { rememberPractice } from '../data/memory'
import { addPractice, completedCount } from '../data/store'
import { ClipPlayer, clipMs, preload } from './audio'
import { keepAwake, releaseAwake } from './wake'
import { Sequencer, type BreathInfo, type Phase, type Script, type SeqAction } from './sequencer'

/** Port of SessionService + SessionController: runs one voice-guided session in the page. */
export interface SessionState {
  exerciseId: string | null
  title: string
  phase: Phase
  loading: boolean
  paused: boolean
  /** Paused because the page went to the background (screen locked or app switched). */
  interrupted: boolean
  speaking: boolean
  elapsedMs: number
  totalMs: number
  practiceMs: number
  breath?: BreathInfo
  handsFree: boolean
  stoppedEarly: boolean
}

const idle: SessionState = {
  exerciseId: null, title: '', phase: 'IDLE', loading: false, paused: false, interrupted: false, speaking: false,
  elapsedMs: 0, totalMs: 0, practiceMs: 0, handsFree: false, stoppedEarly: false,
}

let state: SessionState = idle
const listeners = new Set<(s: SessionState) => void>()
const set = (patch: Partial<SessionState>) => { state = { ...state, ...patch }; listeners.forEach((l) => l(state)) }

export const sessionState = () => state
export const isActive = (s = state) => s.phase === 'INTRO' || s.phase === 'PRACTICING' || s.phase === 'OUTRO' || s.loading

export function useSession(): SessionState {
  const [s, setS] = useState(state)
  useEffect(() => { listeners.add(setS); setS(state); return () => { listeners.delete(setS) } }, [])
  return s
}

const TICK_MS = 50
/** A tick that arrives much later than planned means the page was frozen: do not jump ahead. */
const MAX_STEP_MS = 400

let seq: Sequencer | null = null
let script: Script | null = null
let player = new ClipPlayer()
let loop: number | null = null
let last = 0
let run = 0

export function buildScript(id: string, opts: { cycles?: number; minutes?: number } = {}): Script | null {
  return new Scripts(voice, (u) => clipMs(u.key, u.text)).forProgram(id, purposeFor(completedCount(id)), opts)
}

export async function startSession(id: string, opts: { cycles?: number; minutes?: number; handsFree?: boolean } = {}) {
  teardown()
  const my = ++run
  const first = buildScript(id, opts)
  if (!first) return
  set({ ...idle, exerciseId: id, title: first.title, loading: true, handsFree: !!opts.handsFree })
  void keepAwake()
  await preload(allKeys(first))
  if (my !== run) return
  // Rebuild with the real decoded clip lengths, so breathing cues stay on the rhythm.
  script = buildScript(id, opts)!
  const s = new Sequencer(script, (u) => clipMs(u.key, u.text))
  seq = s
  set({ loading: false, totalMs: s.plannedTotalMs, breath: script.breath })
  handle(s.start())
  last = performance.now()
  loop = window.setInterval(() => {
    const now = performance.now()
    const dt = Math.min(now - last, MAX_STEP_MS)
    last = now
    if (!state.paused) handle(s.advance(dt))
    publish()
  }, TICK_MS)
  document.addEventListener('visibilitychange', onVisibility)
}

function handle(actions: SeqAction[]) {
  const s = seq
  if (!s) return
  for (const a of actions) {
    if (a.type === 'speak') {
      window.dispatchEvent(new CustomEvent('drlotte:speak', { detail: { key: a.utterance.key, practiceMs: s.practiceMs, phase: s.phase } }))
      player.play(a.utterance.key, a.utterance.text, () => { if (seq === s) handle(s.onSpeechFinished()) })
    } else if (a.phase === 'COMPLETED') {
      finish(false)
      return
    }
  }
  publish()
}

function publish() {
  const s = seq
  if (!s || !script) return
  set({
    phase: s.phase, speaking: s.speaking !== null, elapsedMs: s.elapsedMs,
    totalMs: Math.max(s.plannedTotalMs, s.elapsedMs), practiceMs: s.practiceMs,
  })
}

function onVisibility() {
  // iOS stops audio when the screen locks: pause cleanly and wait for a tap to go on.
  if (document.visibilityState === 'hidden' && seq && !state.paused) {
    player.pause()
    set({ paused: true, interrupted: true })
  } else if (document.visibilityState === 'visible' && seq) {
    void keepAwake()
  }
}

export function pauseSession() {
  if (!seq || state.paused) return
  player.pause()
  set({ paused: true })
}

/** Must run from a tap (iOS resumes audio only then). */
export function resumeSession() {
  if (!seq || !state.paused) return
  player.resume()
  last = performance.now()
  set({ paused: false, interrupted: false })
  void keepAwake()
}

export function stopSession() { if (seq || state.loading) finish(true) }

function finish(stoppedEarly: boolean) {
  const s = seq
  const sc = script
  if (s && sc) {
    const sec = Math.round(s.elapsedMs / 1000)
    if (!stoppedEarly || sec >= 60) addPractice(sc.id, sc.title, sec, !stoppedEarly)
    if (!stoppedEarly) rememberPractice(sc.id, sc.title)
  }
  const elapsed = s?.elapsedMs ?? 0
  teardown()
  set({ phase: 'COMPLETED', loading: false, paused: false, interrupted: false, speaking: false, stoppedEarly, elapsedMs: elapsed })
}

function teardown() {
  run++
  if (loop !== null) { clearInterval(loop); loop = null }
  document.removeEventListener('visibilitychange', onVisibility)
  player.stop()
  player.resume()
  player = new ClipPlayer()
  seq = null
  script = null
  releaseAwake()
}

/** Leaves the completed/stopped screen. */
export function resetSession() { if (!isActive()) set(idle) }
