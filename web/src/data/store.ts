import { useEffect, useState } from 'preact/hooks'

export interface MoodEntry { timestamp: number; score: number; feeling: string; note: string; source: 'app' | 'lotte' }
export interface PracticeEntry { timestamp: number; exerciseId: string; title: string; durationSec: number; completed: boolean }

export interface AppData {
  schemaVersion: number
  userName: string
  onboarded: boolean
  moods: MoodEntry[]
  practices: PracticeEntry[]
  reminderHour: number
  headphones: boolean
  seenAnapanaGuide: boolean
  /** Open straight into a spoken conversation (one tap on iPhone). */
  autoTalk: boolean
  /** After a session started from a conversation, return to Dr. Lotte for a short check-in. */
  autoCheckIn: boolean
  appIcon: string
  /** The microphone worked before: start conversations without the permission screen. */
  micGranted: boolean
}

const defaults: AppData = {
  schemaVersion: 4, userName: '', onboarded: false, moods: [], practices: [], reminderHour: 19,
  headphones: false, seenAnapanaGuide: false, autoTalk: true, autoCheckIn: true, appIcon: 'CLASSIC', micGranted: false,
}

const KEY = 'drlotte.v3'

/** Keys that older versions stored but that are no longer settings (the voice agent is fixed now). */
const LEGACY_KEYS = ['agentId', 'apiKey']

/** Drops [LEGACY_KEYS]; true when there was something to drop. */
function withoutLegacy(o: Record<string, unknown>): boolean {
  let found = false
  for (const k of LEGACY_KEYS) if (k in o) { delete o[k]; found = true }
  return found
}

function read(): AppData {
  try {
    const raw = localStorage.getItem(KEY)
    if (raw) {
      const stored = JSON.parse(raw) as Record<string, unknown>
      const legacy = withoutLegacy(stored)
      const d = { ...defaults, ...stored } as AppData
      if (legacy) localStorage.setItem(KEY, JSON.stringify(d))
      return d
    }
  } catch { /* private mode or blocked storage: start fresh */ }
  return { ...defaults }
}

let data: AppData = read()
const listeners = new Set<(d: AppData) => void>()

export const getData = () => data

export function update(fn: (d: AppData) => AppData) {
  data = fn(data)
  try { localStorage.setItem(KEY, JSON.stringify(data)) } catch { /* storage full or blocked */ }
  listeners.forEach((l) => l(data))
}

export function useData(): AppData {
  const [d, set] = useState(data)
  useEffect(() => { listeners.add(set); set(data); return () => { listeners.delete(set) } }, [])
  return d
}

export function addMood(score: number, feeling: string, note = '', source: 'app' | 'lotte' = 'app') {
  update((d) => ({ ...d, moods: [...d.moods, { timestamp: Date.now(), score: Math.min(10, Math.max(1, Math.round(score))), feeling: feeling.trim(), note: note.trim(), source }] }))
}

export function addPractice(exerciseId: string, title: string, durationSec: number, completed: boolean) {
  update((d) => ({ ...d, practices: [...d.practices, { timestamp: Date.now(), exerciseId, title, durationSec, completed }] }))
}

/** Finished sessions of one exercise; drives the purpose explanation and reminders. */
export const completedCount = (id: string, d = data) => d.practices.filter((p) => p.exerciseId === id && p.completed).length

export const dayKey = (ts: number) => { const x = new Date(ts); return x.getFullYear() * 10_000 + (x.getMonth() + 1) * 100 + x.getDate() }

export function daysPracticedLast7(d = data) {
  const since = Date.now() - 7 * 86_400_000
  return new Set(d.practices.filter((p) => p.timestamp >= since).map((p) => dayKey(p.timestamp))).size
}

/** Everything as a file, so the journal can be kept or moved (no account, no server). */
export function exportJson() { return JSON.stringify(data, null, 2) }

export function importJson(text: string): boolean {
  try {
    const parsed = JSON.parse(text)
    if (typeof parsed !== 'object' || !Array.isArray(parsed.moods) || !Array.isArray(parsed.practices)) return false
    withoutLegacy(parsed)
    update(() => ({ ...defaults, ...parsed }))
    return true
  } catch { return false }
}
