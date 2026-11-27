import { useEffect, useState } from 'preact/hooks'
import { programs } from '../content/programs'
import { timeOfDay } from '../content/suggestions'
import { addMood, daysPracticedLast7, getData } from '../data/store'
import { audioContext, setAudioSession } from '../session/audio'
import { keepAwake, releaseAwake } from '../session/wake'
import { stripVoiceTags } from './text'

/**
 * Port of voice/LotteConversation.kt: real-time conversation with Dr. Lotte on ElevenLabs
 * Conversational AI over the same WebSocket protocol and client tools as the Android app.
 */
export type Talk = 'CONNECTING' | 'LISTENING' | 'SPEAKING' | 'ENDED' | 'ERROR'
export interface Line { fromLotte: boolean; text: string }
export interface Launch { programId: string; cycles?: number; minutes?: number }
export interface TalkState { status: Talk; lines: Line[]; error?: string; micMuted: boolean; launch?: Launch }
/** Where the conversation was opened from; passed to the agent as {{entry_point}}. */
export interface EntryPoint { key: string; firstMessage?: string }

const programIds = new Set(programs.map((p) => p.id))

export class LotteConversation {
  state: TalkState = { status: 'CONNECTING', lines: [], micMuted: false }
  private listeners = new Set<(s: TalkState) => void>()
  private ws: WebSocket | null = null
  private ready = false
  private closedByUs = false
  private stream: MediaStream | null = null
  private micNodes: AudioNode[] = []
  private micBuffer: number[] = []
  private inRate = 16_000
  private outRate = 16_000
  private outUlaw = false
  private playHead = 0
  private sources = new Set<AudioBufferSourceNode>()
  private monitor: number | null = null
  private pendingLaunch: Launch | null = null
  private pendingSince = 0
  private quietSince = 0
  private echoCancel = false

  constructor(private readonly entry: EntryPoint, private readonly textOnly: boolean) {}

  subscribe(l: (s: TalkState) => void) { this.listeners.add(l); return () => { this.listeners.delete(l) } }
  private set(patch: Partial<TalkState>) { this.state = { ...this.state, ...patch }; this.listeners.forEach((l) => l(this.state)) }

  /** Call from a tap when possible (microphone permission and audio unlock). */
  async start() {
    const agentId = getData().agentId.trim()
    if (!agentId) return this.fail('Er is nog geen ElevenLabs agent-ID ingesteld.')
    void keepAwake()
    if (!this.textOnly) {
      try {
        setAudioSession('play-and-record')
        this.stream = await navigator.mediaDevices.getUserMedia({
          audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true, channelCount: 1 },
        })
        this.echoCancel = this.stream.getAudioTracks()[0]?.getSettings().echoCancellation === true
      } catch {
        return this.fail('Dr. Lotte kan je niet horen: de microfoon is niet toegestaan. Zet hem aan via Instellingen › Safari › Microfoon, of kies typen.')
      }
    }
    if (this.closedByUs) return this.releaseMic()
    const ws = new WebSocket(`wss://api.elevenlabs.io/v1/convai/conversation?agent_id=${encodeURIComponent(agentId)}`)
    this.ws = ws
    ws.onopen = () => ws.send(this.initMessage())
    ws.onmessage = (e) => { try { this.handle(JSON.parse(e.data as string)) } catch { /* ignore malformed */ } }
    ws.onerror = () => { if (!this.closedByUs) this.fail(this.ready ? 'De verbinding met Dr. Lotte werd onderbroken.' : 'Geen verbinding met ElevenLabs. Controleer je internetverbinding.') }
    ws.onclose = (e) => {
      if (this.closedByUs || this.state.status === 'ERROR') return
      if (!this.ready && e.code >= 4000) this.fail('ElevenLabs weigerde de sessie. Controleer de agent-ID in Instellingen.')
      else this.end()
    }
  }

  private initMessage(): string {
    const d = getData()
    const recent = d.moods.slice(-3).map((m) => `${m.feeling} (${m.score}/10)`).join(', ') || 'onbekend'
    const counts: Record<string, number> = {}
    d.practices.filter((p) => p.completed).forEach((p) => { counts[p.exerciseId] = (counts[p.exerciseId] ?? 0) + 1 })
    const override: Record<string, unknown> = {}
    if (this.entry.firstMessage) override.agent = { first_message: this.entry.firstMessage }
    if (this.textOnly) override.conversation = { text_only: true }
    return JSON.stringify({
      type: 'conversation_initiation_client_data',
      dynamic_variables: {
        user_name: d.userName || 'daar',
        time_of_day: timeOfDay(),
        recent_mood: recent,
        days_practiced: daysPracticedLast7(d),
        last_exercise: d.practices[d.practices.length - 1]?.title ?? 'onbekend',
        entry_point: this.entry.key,
        sessions_done: Object.entries(counts).map(([k, v]) => `${k}: ${v}x`).join(', ') || 'nog geen',
      },
      conversation_config_override: override,
    })
  }

  private handle(m: Record<string, any>) {
    switch (m.type) {
      case 'conversation_initiation_metadata': {
        const meta = m.conversation_initiation_metadata_event ?? {}
        this.outUlaw = String(meta.agent_output_audio_format ?? '').startsWith('ulaw')
        this.outRate = rateOf(meta.agent_output_audio_format, this.outUlaw ? 8_000 : 16_000)
        this.inRate = rateOf(meta.user_input_audio_format, 16_000)
        this.ready = true
        this.set({ status: 'LISTENING' })
        if (!this.textOnly) void this.startMic()
        this.startMonitor()
        break
      }
      case 'audio': {
        const b64 = m.audio_event?.audio_base_64
        if (b64) this.playChunk(b64)
        break
      }
      case 'agent_response': {
        const t = m.agent_response_event?.agent_response
        if (t) this.say(true, t)
        break
      }
      case 'agent_response_correction': {
        const fixed = m.agent_response_correction_event?.corrected_agent_response
        if (fixed) {
          const lines = [...this.state.lines]
          for (let i = lines.length - 1; i >= 0; i--) if (lines[i].fromLotte) { lines[i] = { fromLotte: true, text: stripVoiceTags(fixed) }; break }
          this.set({ lines })
        }
        break
      }
      case 'user_transcript': {
        const t = m.user_transcription_event?.user_transcript
        if (t && t.trim()) this.say(false, t)
        break
      }
      case 'interruption':
        this.flushAudio()
        break
      case 'ping': {
        const id = m.ping_event?.event_id
        if (id === undefined) return
        window.setTimeout(() => this.send({ type: 'pong', event_id: id }), Number(m.ping_event?.ping_ms ?? 0))
        break
      }
      case 'client_tool_call':
        if (m.client_tool_call) this.toolCall(m.client_tool_call)
        break
    }
  }

  private toolCall(c: { tool_name?: string; tool_call_id?: string; parameters?: Record<string, unknown> }) {
    const id = c.tool_call_id
    if (!id) return
    const p = c.parameters ?? {}
    const result = (text: string, isError = false) => this.send({ type: 'client_tool_result', tool_call_id: id, result: text, is_error: isError })
    switch (c.tool_name) {
      case 'start_guided_session': {
        const sid = String(p.session ?? '').trim()
        if (!programIds.has(sid)) return result(`Onbekende oefening. Kies uit: ${[...programIds].join(', ')}`, true)
        const cycles = num(p.cycles)
        const minutes = num(p.minutes)
        this.pendingLaunch = {
          programId: sid,
          cycles: cycles === undefined ? undefined : Math.min(20, Math.max(3, Math.round(cycles))),
          minutes: minutes === undefined ? undefined : Math.min(30, Math.max(1, Math.floor(minutes))),
        }
        this.pendingSince = Date.now()
        this.quietSince = 0
        return result('De app start de oefening zodra je zin af is. Jouw stem begeleidt de oefening; daarna kom je terug voor een kort nagesprek.')
      }
      case 'log_mood': {
        const score = num(p.score)
        const feeling = typeof p.feeling === 'string' ? p.feeling : ''
        if (score === undefined || !feeling.trim()) return result('score en feeling zijn nodig', true)
        addMood(score, feeling, typeof p.note === 'string' ? p.note : '', 'lotte')
        return result('Bewaard.')
      }
      default:
        return result(`Deze tool is niet beschikbaar in de iPhone-app: ${c.tool_name}`, true)
    }
  }

  sendText(text: string) {
    if (!text.trim()) return
    this.say(false, text)
    this.send({ type: 'user_message', text })
  }

  private send(o: unknown) { if (this.ws?.readyState === WebSocket.OPEN) this.ws.send(JSON.stringify(o)) }

  // ---- Dr. Lotte's voice -------------------------------------------------------------

  private playChunk(b64: string) {
    const bytes = Uint8Array.from(atob(b64), (ch) => ch.charCodeAt(0))
    let pcm: Float32Array
    if (this.outUlaw) {
      pcm = new Float32Array(bytes.length)
      for (let i = 0; i < bytes.length; i++) pcm[i] = ulawToLinear(bytes[i]) / 32768
    } else {
      const n = bytes.length >> 1
      const v = new DataView(bytes.buffer, bytes.byteOffset, n * 2)
      pcm = new Float32Array(n)
      for (let i = 0; i < n; i++) pcm[i] = v.getInt16(i * 2, true) / 32768
    }
    const c = audioContext()
    if (c.state !== 'running') void c.resume()
    const out = resample(pcm, this.outRate, c.sampleRate)
    if (out.length === 0) return
    const buf = c.createBuffer(1, out.length, c.sampleRate)
    buf.getChannelData(0).set(out)
    const src = c.createBufferSource()
    src.buffer = buf
    src.connect(c.destination)
    const at = Math.max(c.currentTime + 0.03, this.playHead)
    src.start(at)
    this.playHead = at + buf.duration
    this.sources.add(src)
    src.onended = () => this.sources.delete(src)
  }

  private flushAudio() {
    this.sources.forEach((s) => { try { s.stop() } catch { /* done */ } })
    this.sources.clear()
    this.playHead = 0
  }

  private get speaking() { return audioContext().currentTime < this.playHead - 0.05 }

  // ---- Microphone ----------------------------------------------------------------------

  private async startMic() {
    const c = audioContext()
    if (!this.stream) return
    const src = c.createMediaStreamSource(this.stream)
    const sink = c.createGain()
    sink.gain.value = 0
    sink.connect(c.destination)
    const onFrame = (f: Float32Array) => this.onMicFrame(f, c.sampleRate)
    try {
      await c.audioWorklet.addModule('/mic-worklet.js')
      const node = new AudioWorkletNode(c, 'mic-capture')
      node.port.onmessage = (e) => onFrame(e.data as Float32Array)
      src.connect(node).connect(sink)
      this.micNodes = [src, node, sink]
    } catch {
      // Older Safari without AudioWorklet.
      const sp = c.createScriptProcessor(2048, 1, 1)
      sp.onaudioprocess = (e) => onFrame(new Float32Array(e.inputBuffer.getChannelData(0)))
      src.connect(sp).connect(sink)
      this.micNodes = [src, sp, sink]
    }
  }

  private onMicFrame(frame: Float32Array, rate: number) {
    if (!this.ready || this.closedByUs) return
    const muted = this.state.micMuted
    const r = resample(frame, rate, this.inRate)
    for (let i = 0; i < r.length; i++) this.micBuffer.push(muted ? 0 : r[i])
    const chunk = Math.round(this.inRate / 10) // 100 ms, as on Android
    while (this.micBuffer.length >= chunk) {
      const part = this.micBuffer.splice(0, chunk)
      const bytes = new Uint8Array(chunk * 2)
      const v = new DataView(bytes.buffer)
      for (let i = 0; i < chunk; i++) v.setInt16(i * 2, Math.max(-1, Math.min(1, part[i])) * 0x7fff, true)
      let bin = ''
      for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i])
      this.send({ user_audio_chunk: btoa(bin) })
    }
  }

  /** Tracks speaking/listening and, without headphones or echo cancellation, mutes the mic while Dr. Lotte speaks. */
  private startMonitor() {
    this.monitor = window.setInterval(() => {
      const speaking = this.speaking
      const micMuted = speaking && !getData().headphones && !this.echoCancel
      const l = this.pendingLaunch
      if (l) {
        const now = Date.now()
        if (speaking) this.quietSince = 0
        else if (this.quietSince === 0) this.quietSince = now
        const quiet = this.quietSince !== 0 && now - this.quietSince >= 900
        if ((quiet && now - this.pendingSince >= 1_500) || now - this.pendingSince >= 15_000) {
          this.pendingLaunch = null
          this.set({ launch: l })
        }
      }
      if (this.state.status === 'ENDED' || this.state.status === 'ERROR') return
      const status: Talk = speaking ? 'SPEAKING' : 'LISTENING'
      if (status !== this.state.status || micMuted !== this.state.micMuted) this.set({ status, micMuted })
    }, 120)
  }

  private say(fromLotte: boolean, text: string) {
    const shown = fromLotte ? stripVoiceTags(text) : text
    if (shown) this.set({ lines: [...this.state.lines, { fromLotte, text: shown }] })
  }

  private fail(error: string) { this.set({ status: 'ERROR', error }); this.shutdown() }
  private end() { this.set({ status: 'ENDED' }); this.shutdown() }

  stop() {
    this.closedByUs = true
    if (this.state.status !== 'ERROR') this.set({ status: 'ENDED' })
    this.shutdown()
  }

  private releaseMic() {
    this.micNodes.forEach((n) => { try { n.disconnect() } catch { /* gone */ } })
    this.micNodes = []
    this.stream?.getTracks().forEach((t) => t.stop())
    this.stream = null
    setAudioSession('playback')
  }

  private shutdown() {
    if (this.monitor !== null) { clearInterval(this.monitor); this.monitor = null }
    this.releaseMic()
    if (this.ws) { this.ws.onclose = null; this.ws.onerror = null; try { this.ws.close(1000) } catch { /* closed */ } this.ws = null }
    this.flushAudio()
    releaseAwake()
  }
}

export function useTalk(c: LotteConversation | null): TalkState | null {
  const [s, set] = useState(c?.state ?? null)
  useEffect(() => { if (!c) return; set(c.state); return c.subscribe(set) }, [c])
  return s
}

const num = (v: unknown): number | undefined => {
  const n = typeof v === 'number' ? v : typeof v === 'string' ? Number(v) : NaN
  return Number.isFinite(n) ? n : undefined
}

const rateOf = (format: unknown, fallback: number) => {
  const m = /_(\d+)$/.exec(String(format ?? ''))
  return m ? Number(m[1]) : fallback
}

/** Linear resampling; good enough for speech. */
export function resample(input: Float32Array, from: number, to: number): Float32Array {
  if (from === to) return input
  const n = Math.floor((input.length * to) / from)
  const out = new Float32Array(n)
  const ratio = from / to
  for (let i = 0; i < n; i++) {
    const x = i * ratio
    const i0 = Math.floor(x)
    const i1 = Math.min(i0 + 1, input.length - 1)
    const f = x - i0
    out[i] = input[i0] * (1 - f) + input[i1] * f
  }
  return out
}

function ulawToLinear(u: number): number {
  u = ~u & 0xff
  const sign = u & 0x80, exponent = (u >> 4) & 0x07, mantissa = u & 0x0f
  const sample = (((mantissa << 3) + 0x84) << exponent) - 0x84
  return sign ? -sample : sample
}

/** Entry points, identical to the Android app (ui/Screen.kt). */
export const Entries = {
  home: { key: 'algemeen gesprek vanaf het startscherm' } as EntryPoint,
  anapanaGuide: (name: string): EntryPoint => ({
    key: 'uitleg_anapana',
    firstMessage: `Dag${name ? ` ${name}` : ''}. Fijn dat je Anapana wil leren kennen. Zal ik je eerst kort uitleggen hoe het werkt?`,
  }),
  afterSession: (id: string, title: string): EntryPoint => ({
    key: `nagesprek na ${title}`,
    firstMessage: id.startsWith('anapana')
      ? 'Welkom terug uit de stilte. Hoe voelde het om vandaag gewoon bij je natuurlijke ademhaling te blijven?'
      : id.startsWith('metta')
        ? 'Welkom terug uit de stilte. Merkte je verschil tussen het begin en het einde van de sessie?'
        : 'Welkom terug. Neem rustig de tijd. Wat merk je nu op?',
  }),
}
