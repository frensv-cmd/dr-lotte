import clipLengths from '../generated/clips.json'

/**
 * One shared Web Audio context for the whole app (clips, bell and Dr. Lotte's live voice).
 * iOS only lets audio start from a tap, so [unlock] must run inside a tap handler once;
 * after that sessions and conversations can start on their own.
 */
type AnyWindow = Window & { webkitAudioContext?: typeof AudioContext }
let ctx: AudioContext | null = null
let keepAlive: HTMLAudioElement | null = null

export function audioContext(): AudioContext {
  if (!ctx) {
    const C = window.AudioContext ?? (window as AnyWindow).webkitAudioContext!
    ctx = new C({ latencyHint: 'playback' })
  }
  return ctx
}

/** Call from a tap. Plays a silent sound so iOS treats the page as a media player. */
export function unlockAudio() {
  const nav = navigator as Navigator & { audioSession?: { type: string } }
  try { if (nav.audioSession) nav.audioSession.type = 'playback' } catch { /* older iOS */ }
  const c = audioContext()
  if (c.state !== 'running') void c.resume()
  const b = c.createBuffer(1, 1, c.sampleRate)
  const src = c.createBufferSource()
  src.buffer = b
  src.connect(c.destination)
  src.start()
  // A silent HTML audio element moves iOS to the "playback" audio category, so the
  // ring/silent switch does not mute Dr. Lotte (needed before iOS 17).
  if (!keepAlive) {
    keepAlive = new Audio(silentWavUrl())
    keepAlive.loop = true
    keepAlive.setAttribute('playsinline', '')
  }
  void keepAlive.play().catch(() => {})
}

export function setAudioSession(type: 'playback' | 'play-and-record') {
  const nav = navigator as Navigator & { audioSession?: { type: string } }
  try { if (nav.audioSession) nav.audioSession.type = type } catch { /* not supported */ }
}

function silentWavUrl(): string {
  const rate = 8000, n = 800
  const buf = new ArrayBuffer(44 + n * 2)
  const v = new DataView(buf)
  const w = (o: number, s: string) => { for (let i = 0; i < s.length; i++) v.setUint8(o + i, s.charCodeAt(i)) }
  w(0, 'RIFF'); v.setUint32(4, 36 + n * 2, true); w(8, 'WAVE'); w(12, 'fmt ')
  v.setUint32(16, 16, true); v.setUint16(20, 1, true); v.setUint16(22, 1, true)
  v.setUint32(24, rate, true); v.setUint32(28, rate * 2, true); v.setUint16(32, 2, true); v.setUint16(34, 16, true)
  w(36, 'data'); v.setUint32(40, n * 2, true)
  return URL.createObjectURL(new Blob([buf], { type: 'audio/wav' }))
}

const buffers = new Map<string, AudioBuffer>()

function decode(c: AudioContext, data: ArrayBuffer): Promise<AudioBuffer> {
  return new Promise((resolve, reject) => {
    const p = c.decodeAudioData(data, resolve, reject)
    if (p && typeof p.then === 'function') p.then(resolve, reject)
  })
}

/** Fetches and decodes the clips; missing ones fall back to the device voice. */
export async function preload(keys: string[], onProgress?: (done: number, total: number) => void) {
  const c = audioContext()
  const todo = [...new Set(keys)].filter((k) => k !== 'bell' && !buffers.has(k))
  let done = 0
  await Promise.all(todo.map(async (k) => {
    try {
      const r = await fetch(`/audio/${k}.mp3`)
      if (r.ok) buffers.set(k, await decode(c, await r.arrayBuffer()))
    } catch { /* offline or missing: TTS fallback */ }
    onProgress?.(++done, todo.length)
  }))
}

export const BELL_MS = 4_200

/** Length of what will be played for a key: decoded clip, bell, file-size estimate or TTS estimate. */
export function clipMs(key: string, text: string): number {
  if (key === 'bell') return BELL_MS
  const b = buffers.get(key)
  if (b) return Math.round(b.duration * 1000)
  const known = (clipLengths as Record<string, number>)[key]
  if (known) return known
  return text.length === 0 ? 4_200 : Math.max(900, text.length * 80)
}

let bellBuffer: AudioBuffer | null = null

/** The same soft synthesized bell as on Android (no audio file, no music). */
function bell(c: AudioContext): AudioBuffer {
  if (bellBuffer && bellBuffer.sampleRate === c.sampleRate) return bellBuffer
  const seconds = 4, rate = c.sampleRate, n = Math.floor(rate * seconds)
  const b = c.createBuffer(1, n, rate)
  const d = b.getChannelData(0)
  for (let i = 0; i < n; i++) {
    const t = i / rate
    const env = Math.exp(-t * 1.3) * Math.min(1, t * 200)
    const v = 0.55 * Math.sin(2 * Math.PI * 528 * t) + 0.25 * Math.sin(2 * Math.PI * 1056 * t) + 0.12 * Math.sin(2 * Math.PI * 1584.7 * t)
    d[i] = v * env * 0.35
  }
  bellBuffer = b
  return b
}

/** Plays one utterance at a time; pause/resume suspend the whole audio context. */
export class ClipPlayer {
  private source: AudioBufferSourceNode | null = null
  private timer: number | null = null
  private ttsActive = false
  private token = 0

  play(key: string, text: string, onDone: () => void) {
    this.stop()
    const my = ++this.token
    const done = () => { if (my === this.token) { this.source = null; onDone() } }
    const c = audioContext()
    if (key === 'bell') {
      this.startBuffer(c, bell(c), () => {})
      // The bell rings out longer than its buffer; continue after BELL_MS of audio time.
      this.waitAudioTime(c, BELL_MS, done)
      return
    }
    const b = buffers.get(key)
    if (b) { this.startBuffer(c, b, done); return }
    this.speakTts(text, done)
  }

  private startBuffer(c: AudioContext, b: AudioBuffer, done: () => void) {
    const s = c.createBufferSource()
    s.buffer = b
    s.connect(c.destination)
    s.onended = done
    s.start()
    this.source = s
  }

  /** Waits [ms] of audio-clock time, so a paused (suspended) context also pauses the wait. */
  private waitAudioTime(c: AudioContext, ms: number, done: () => void) {
    const end = c.currentTime + ms / 1000
    const check = () => {
      if (c.currentTime >= end) { this.timer = null; done() } else this.timer = window.setTimeout(check, 50)
    }
    this.timer = window.setTimeout(check, 50)
  }

  private speakTts(text: string, done: () => void) {
    const synth = window.speechSynthesis
    if (!synth || !text) { window.setTimeout(done, 300); return }
    const u = new SpeechSynthesisUtterance(text)
    u.lang = 'nl-NL'
    u.rate = 0.85
    const nl = synth.getVoices().find((v) => v.lang.toLowerCase().startsWith('nl'))
    if (nl) u.voice = nl
    u.onend = () => { this.ttsActive = false; done() }
    u.onerror = () => { this.ttsActive = false; done() }
    this.ttsActive = true
    synth.speak(u)
  }

  pause() {
    void audioContext().suspend()
    if (this.ttsActive) window.speechSynthesis.pause()
  }

  resume() {
    void audioContext().resume()
    if (this.ttsActive) window.speechSynthesis.resume()
  }

  stop() {
    this.token++
    if (this.timer !== null) { clearTimeout(this.timer); this.timer = null }
    if (this.source) {
      this.source.onended = null
      try { this.source.stop() } catch { /* already stopped */ }
      this.source = null
    }
    if (this.ttsActive) { window.speechSynthesis.cancel(); this.ttsActive = false }
  }
}
