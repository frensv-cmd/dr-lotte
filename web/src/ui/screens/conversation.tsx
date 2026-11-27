import { useEffect, useRef, useState } from 'preact/hooks'
import type { Nav } from '../../app'
import { update, useData } from '../../data/store'
import { unlockAudio } from '../../session/audio'
import { startSession } from '../../session/session'
import { LotteConversation, useTalk, type EntryPoint, type Talk } from '../../voice/conversation'
import { Disclaimer, Icon, LotteFace, Switch, usePulse } from '../components'

export function ConversationScreen({ entry, nav }: { entry: EntryPoint; nav: Nav }) {
  const data = useData()
  // With the microphone allowed before, go straight into the spoken conversation (eyes closed).
  const [mode, setMode] = useState<'ask' | 'voice' | 'text'>(data.micGranted ? 'voice' : 'ask')
  const [round, setRound] = useState(0)
  const [convo, setConvo] = useState<LotteConversation | null>(null)
  const st = useTalk(convo)

  useEffect(() => {
    if (mode === 'ask') return
    const c = new LotteConversation(entry, mode === 'text')
    setConvo(c)
    void c.start()
    const onHide = () => { if (document.visibilityState === 'hidden') c.stop() }
    document.addEventListener('visibilitychange', onHide)
    return () => { document.removeEventListener('visibilitychange', onHide); c.stop() }
  }, [mode, round])

  useEffect(() => {
    if (st && mode === 'voice' && (st.status === 'LISTENING' || st.status === 'SPEAKING') && !data.micGranted) update((d) => ({ ...d, micGranted: true }))
  }, [st?.status])

  // Dr. Lotte started an exercise: hand over to the voice-guided session.
  useEffect(() => {
    const l = st?.launch
    if (!l || !convo) return
    convo.stop()
    void startSession(l.programId, { cycles: l.cycles, minutes: l.minutes, handsFree: true })
    nav.replace({ name: 'session', id: l.programId, autoStart: true })
  }, [st?.launch])

  const list = useRef<HTMLDivElement>(null)
  useEffect(() => { list.current?.scrollTo({ top: list.current.scrollHeight, behavior: 'smooth' }) }, [st?.lines.length])

  if (mode === 'ask') {
    return (
      <div class="screen"><div class="scroll wrap" style={{ justifyContent: 'center', padding: 24 }}>
        <LotteFace size={96} sun />
        <h1>Gesprek met Dr. Lotte</h1>
        <p class="muted">Om met Dr. Lotte te praten heeft de app je microfoon nodig. Daarna gaat alles met je stem: je mag je ogen sluiten.</p>
        <div class="row" style={{ marginTop: 8 }}>
          <div class="grow col"><h3 style={{ fontSize: 15 }}>Ik gebruik een koptelefoon</h3><p class="muted small">Dan kan je Dr. Lotte altijd onderbreken.</p></div>
          <Switch checked={data.headphones} label="Ik gebruik een koptelefoon" onChange={(v) => update((d) => ({ ...d, headphones: v }))} />
        </div>
        <button class="btn block" style={{ marginTop: 12 }} onClick={() => { unlockAudio(); setMode('voice') }}>Microfoon toestaan en beginnen</button>
        <button class="btn outline block" onClick={() => { unlockAudio(); setMode('text') }}>Typen in plaats van spreken</button>
        <button class="btn text" onClick={() => nav.pop()}>Terug</button>
        <Disclaimer />
      </div></div>
    )
  }

  const status: Talk = st?.status ?? 'CONNECTING'
  const live = status === 'LISTENING' || status === 'SPEAKING'
  return (
    <div class="screen" style={{ height: '100dvh' }}>
      <div class="topbar">
        <h2>Dr. Lotte</h2>
        <button class="btn text" onClick={() => { convo?.stop(); nav.pop() }}>Gesprek beëindigen</button>
      </div>
      <Orb status={status} muted={!!st?.micMuted} />
      <div ref={list} class="scroll" style={{ gap: 8 }}>
        <div class="wrap col" style={{ gap: 8 }}>
          {st?.lines.map((l, i) => <p key={i} class={`bubble ${l.fromLotte ? '' : 'me'}`}>{l.text}</p>)}
          {status === 'ERROR' && <>
            <p style={{ color: 'var(--error)', textAlign: 'center' }}>{st?.error ?? 'Er ging iets mis.'}</p>
            <div class="row" style={{ justifyContent: 'center' }}>
              <button class="btn" onClick={() => { unlockAudio(); setRound((r) => r + 1) }}>Opnieuw</button>
              {mode === 'voice' && <button class="btn outline" onClick={() => setMode('text')}>Typen</button>}
            </div>
          </>}
          {status === 'ENDED' && <>
            <p class="muted" style={{ textAlign: 'center' }}>Het gesprek is afgelopen.</p>
            <div class="row" style={{ justifyContent: 'center' }}>
              <button class="btn" onClick={() => { unlockAudio(); setRound((r) => r + 1) }}>Opnieuw praten</button>
            </div>
          </>}
        </div>
      </div>
      {mode === 'text' && live && <TextInput onSend={(t) => convo?.sendText(t)} />}
      <Disclaimer />
    </div>
  )
}

function TextInput({ onSend }: { onSend: (t: string) => void }) {
  const [text, setText] = useState('')
  const send = () => { if (text.trim()) { onSend(text.trim()); setText('') } }
  return (
    <form class="row wrap" style={{ padding: '8px 12px' }} onSubmit={(e) => { e.preventDefault(); send() }}>
      <input class="field grow" placeholder="Schrijf iets aan Dr. Lotte" value={text} enterkeyhint="send" onInput={(e) => setText((e.target as HTMLInputElement).value)} />
      <button class="iconbtn" type="submit" aria-label="Verstuur" disabled={!text.trim()} style={{ color: 'var(--primary)' }}><Icon name="send" /></button>
    </form>
  )
}

function Orb({ status, muted }: { status: Talk; muted: boolean }) {
  const pulse = usePulse(status === 'SPEAKING' ? 1_400 : 5_200, status === 'LISTENING' || status === 'SPEAKING')
  const text = status === 'CONNECTING' ? 'Dr. Lotte komt eraan' : status === 'LISTENING' ? 'Dr. Lotte luistert'
    : status === 'SPEAKING' ? 'Dr. Lotte spreekt' : status === 'ENDED' ? 'Dr. Lotte is even stil' : 'Geen verbinding'
  return (
    <div class="col" style={{ alignItems: 'center', padding: '4px 0 8px' }}>
      <LotteFace size={170} breath={pulse} talking={status === 'SPEAKING'} />
      <p class="muted" aria-live="polite">{text}{muted ? ' · microfoon even stil' : ''}</p>
    </div>
  )
}
