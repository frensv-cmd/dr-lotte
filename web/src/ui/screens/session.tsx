import { useEffect, useState } from 'preact/hooks'
import type { Nav } from '../../app'
import { breathById, cycleSeconds } from '../../content/breathing'
import { kindLabel, programById, purposeFor } from '../../content/programs'
import { addPractice, completedCount, useData } from '../../data/store'
import { unlockAudio } from '../../session/audio'
import { mmss } from '../../session/sequencer'
import { isActive, pauseSession, resetSession, resumeSession, startSession, stopSession, useSession, type SessionState } from '../../session/session'
import { keepAwake, releaseAwake } from '../../session/wake'
import { Entries } from '../../voice/conversation'
import { BackBar, BreathingCircle, Disclaimer, LotteFace, Ring, SyncedBreathCircle, usePulse } from '../components'

/** Every exercise: a calm preview, then Dr. Lotte guides it by voice in a dark, low-stimulus view. */
export function SessionScreen({ id, autoStart, nav }: { id: string; autoStart: boolean; nav: Nav }) {
  const program = programById(id)
  const st = useSession()
  const data = useData()
  const pattern = breathById(id)
  const [cycles, setCycles] = useState(pattern?.defaultCycles ?? 0)
  const [minutes, setMinutes] = useState(5)
  useEffect(() => { if (!program) nav.pop() }, [])
  if (!program) return null
  const mine = st.exerciseId === program.id
  const done = completedCount(program.id, data)
  const purpose = purposeFor(done)

  if (mine && isActive(st)) return <PracticeView st={st} />
  if (mine && st.phase === 'COMPLETED') return <Completed st={st} title={program.title} autoCheckIn={data.autoCheckIn} nav={nav} />
  if (autoStart) return <div class="night" />

  const start = () => {
    unlockAudio()
    void startSession(program.id, { cycles: pattern ? cycles : undefined, minutes: program.kind === 'SILENT' ? minutes : undefined })
  }

  return (
    <div class="screen">
      <BackBar title={program.title} onBack={() => nav.pop()} />
      <div class="scroll"><div class="wrap col" style={{ gap: 14 }}>
        <div class="row">
          <LotteFace size={56} sun />
          <div class="col">
            <p style={{ color: 'var(--secondary)', fontWeight: 800 }}>{kindLabel[program.kind]}</p>
            <p class="muted">Dr. Lotte begeleidt je met haar stem</p>
          </div>
        </div>
        <p style={{ fontSize: 17 }}>{program.description}</p>
        <div class="card mint">
          {purpose === 'FULL' ? 'Eerste keer: Dr. Lotte legt eerst uit wat het doel van deze oefening is.'
            : purpose === 'REMINDER' ? `Je deed deze oefening al ${done} keer. Dr. Lotte herinnert je vandaag kort aan het doel.`
              : `Je deed deze oefening al ${done} keer. Na elke vijf sessies herinnert Dr. Lotte je aan het doel.`}
        </div>
        {pattern && <div>
          <h3>{cycles} ademhalingen · ongeveer {Math.floor((cycleSeconds(pattern) * cycles) / 60 + 1)} min</h3>
          <input type="range" min="3" max="15" step="1" value={cycles} aria-label="Aantal ademhalingen" onInput={(e) => setCycles(Number((e.target as HTMLInputElement).value))} />
        </div>}
        {program.kind === 'SILENT' && <div>
          <h3>{minutes} minuten stilte</h3>
          <input type="range" min="1" max="30" step="1" value={minutes} aria-label="Minuten stilte" onInput={(e) => setMinutes(Number((e.target as HTMLInputElement).value))} />
        </div>}
        <div class="card">
          <h3>Sluit gerust je ogen</h3>
          <p class="muted" style={{ marginTop: 4 }}>
            Je hoeft niet naar het scherm te kijken. Dr. Lotte zegt telkens wat je doet, en laat stiltes waar dat hoort.
            Het scherm blijft aan en wordt donker; vergrendel je iPhone niet, want dan pauzeert de oefening.
          </p>
        </div>
        <button class="btn block" onClick={start}>Start met Dr. Lotte</button>
        {pattern && <button class="btn text" onClick={() => nav.push({ name: 'breathing', id: pattern.id })}>Liever zonder stem, alleen de cirkel</button>}
        {isActive(st) && !mine && <p class="small muted">Er loopt al een andere oefening; die wordt dan gestopt.</p>}
      </div></div>
      <Disclaimer />
    </div>
  )
}

function Completed({ st, title, autoCheckIn, nav }: { st: SessionState; title: string; autoCheckIn: boolean; nav: Nav }) {
  const back = st.handsFree && autoCheckIn && !st.stoppedEarly
  useEffect(() => {
    if (!back) return
    const t = window.setTimeout(() => { resetSession(); nav.replace({ name: 'conversation', entry: Entries.afterSession(st.exerciseId ?? '', title) }) }, 2_500)
    return () => clearTimeout(t)
  }, [back])
  return (
    <div class="screen" style={{ justifyContent: 'center', alignItems: 'center', padding: 24, textAlign: 'center', gap: 10 }}>
      <LotteFace size={120} sun />
      <h1 style={{ marginTop: 12 }}>{st.stoppedEarly ? 'Je hebt de oefening gestopt.' : 'Goed gedaan.'}</h1>
      <p class="muted" style={{ maxWidth: 360 }}>
        {back ? 'Dr. Lotte komt zo bij je terug voor een kort nagesprek.'
          : st.stoppedEarly ? 'Ook een korte oefening telt. Morgen kan je gewoon opnieuw beginnen.'
            : `${title} · ${mmss(st.elapsedMs)}. Neem nog even de tijd om na te voelen.`}
      </p>
      {!back && <div class="col wrap" style={{ gap: 10, marginTop: 18, maxWidth: 400 }}>
        <button class="btn block" onClick={() => { unlockAudio(); resetSession(); nav.replace({ name: 'conversation', entry: Entries.afterSession(st.exerciseId ?? '', title) }) }}>Kort nagesprek met Dr. Lotte</button>
        <button class="btn outline block" onClick={() => { resetSession(); nav.pop() }}>Terug</button>
      </div>}
    </div>
  )
}

function PracticeView({ st }: { st: SessionState }) {
  const glow = usePulse(12_000, !st.paused)
  const pattern = st.breath ? breathById(st.breath.patternId) : undefined
  const progress = st.totalMs > 0 ? st.elapsedMs / st.totalMs : 0
  useEffect(() => {
    const meta = document.querySelector('meta[name="theme-color"]')
    const old = meta?.getAttribute('content')
    meta?.setAttribute('content', '#081226')
    return () => { if (old) meta?.setAttribute('content', old) }
  }, [])
  const status = st.loading ? 'Dr. Lotte maakt zich klaar' : st.paused ? 'Gepauzeerd' : st.phase === 'INTRO' ? 'Dr. Lotte leidt je in'
    : st.phase === 'OUTRO' ? 'Afronding' : st.speaking ? 'Dr. Lotte spreekt' : 'Stilte'
  return (
    <div class="night">
      <p class="title">{st.title}</p>
      <Ring size={240} progress={progress}>
        {pattern && st.phase === 'PRACTICING'
          ? <SyncedBreathCircle pattern={pattern} practiceMs={st.practiceMs} size={190} color="rgba(127,227,196,.55)" track="rgba(28,48,88,.5)" label={false} />
          : <LotteFace size={130} breath={st.paused ? 0 : glow} talking={st.speaking} />}
      </Ring>
      <p key={status} class="fade" style={{ marginTop: 28, fontSize: 17 }}>{status}</p>
      <p class="small" style={{ opacity: 0.6, marginTop: 6 }}>{mmss(st.elapsedMs)} / {mmss(st.totalMs)}</p>
      <div class="row" style={{ marginTop: 44, gap: 16 }}>
        <button class="btn outline" disabled={st.loading} onClick={() => (st.paused ? resumeSession() : pauseSession())}>{st.paused ? 'Hervatten' : 'Pauzeren'}</button>
        <button class="btn text" onClick={() => stopSession()}>Stoppen</button>
      </div>
      <Disclaimer />
      {st.interrupted && (
        <button class="gate" style={{ background: 'var(--night-deep)', color: 'var(--night-text)' }} onClick={() => resumeSession()}>
          <LotteFace size={110} />
          <h2 style={{ color: '#EAF0FF' }}>Tik om verder te gaan</h2>
          <p style={{ maxWidth: 320 }}>De oefening pauzeerde toen het scherm uitging. Dr. Lotte gaat verder waar je was.</p>
        </button>
      )}
    </div>
  )
}

/** "Ademen zonder stem": only the circle, as in Rustpunt 2.0. */
export function BreathingScreen({ id, nav }: { id: string; nav: Nav }) {
  const p = breathById(id)
  const [cycles, setCycles] = useState(p?.defaultCycles ?? 6)
  const [running, setRunning] = useState(false)
  const [done, setDone] = useState(false)
  useEffect(() => { if (running) { void keepAwake(); return () => releaseAwake() } }, [running])
  if (!p) return null
  return (
    <div class="screen">
      <BackBar title={`${p.title} · zonder stem`} onBack={() => nav.pop()} />
      <div class="scroll" style={{ alignItems: 'center', justifyContent: 'safe center', textAlign: 'center' }}>
        <div class="wrap col" style={{ alignItems: 'center', gap: 16 }}>
          {done ? <>
            <h2>Klaar. Neem nog even de tijd om na te voelen.</h2>
            <button class="btn" onClick={() => nav.pop()}>Terug</button>
          </> : running ? (
            <BreathingCircle pattern={p} cycles={cycles} onFinished={() => {
              addPractice(p.id, p.title, Math.round(cycleSeconds(p) * cycles), true)
              setRunning(false); setDone(true)
            }} />
          ) : <>
            <p class="muted" style={{ fontSize: 17 }}>Adem mee met de cirkel. Laat je adem het werk doen.</p>
            <h3>{cycles} cycli · ongeveer {((cycleSeconds(p) * cycles) / 60).toFixed(1).replace('.', ',')} min</h3>
            <input type="range" min="3" max="15" step="1" value={cycles} aria-label="Aantal cycli" onInput={(e) => setCycles(Number((e.target as HTMLInputElement).value))} />
            <button class="btn block" onClick={() => setRunning(true)}>Start</button>
          </>}
        </div>
      </div>
      <Disclaimer />
    </div>
  )
}
