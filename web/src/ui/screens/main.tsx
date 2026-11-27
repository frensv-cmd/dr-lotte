import { Fragment } from 'preact'
import { useState } from 'preact/hooks'
import type { Nav } from '../../app'
import { programs, type Kind } from '../../content/programs'
import { greeting, suggestionForNow } from '../../content/suggestions'
import { levelLabel, vipassana } from '../../content/vipassana'
import { addMood, dayKey, daysPracticedLast7, update, useData, type AppData } from '../../data/store'
import { Entries } from '../../voice/conversation'
import { unlockAudio } from '../../session/audio'
import { Disclaimer, Icon, ListRow, LotteFace, Sheet, fmtDay } from '../components'

export type Tab = 'today' | 'practice' | 'vipassana' | 'journal'
const tabs: { id: Tab; label: string; icon: string }[] = [
  { id: 'today', label: 'Vandaag', icon: 'home' },
  { id: 'practice', label: 'Oefenen', icon: 'heart' },
  { id: 'vipassana', label: 'Vipassana', icon: 'lotus' },
  { id: 'journal', label: 'Dagboek', icon: 'calendar' },
]

export function OnboardingScreen() {
  const [name, setName] = useState('')
  return (
    <div class="screen">
      <div class="scroll wrap" style={{ justifyContent: 'safe center', padding: 24 }}>
        <LotteFace size={96} sun />
        <h1>Dag, ik ben Dr. Lotte</h1>
        <p class="muted" style={{ fontSize: 17 }}>
          Ik neem je bij de hand. Je mag je ogen sluiten: ik begeleid elke oefening met mijn stem, van ademhaling tot stille meditatie. Bij een nieuwe oefening leg ik eerst uit waarom we ze doen.
        </p>
        <h3 style={{ marginTop: 14 }}>Hoe mag ik je noemen?</h3>
        <input class="field" placeholder="Je voornaam" autocapitalize="words" autocomplete="given-name" value={name}
          onInput={(e) => setName((e.target as HTMLInputElement).value)} />
        <button class="btn block" onClick={() => { unlockAudio(); update((d) => ({ ...d, userName: name.trim(), onboarded: true })) }}>
          Maak kennis met Dr. Lotte
        </button>
        <Disclaimer />
      </div>
    </div>
  )
}

export function MainScreen({ tab, nav }: { tab: Tab; nav: Nav }) {
  const data = useData()
  return (
    <div class="screen">
      <div class="topbar">
        <h2>Dr. Lotte</h2>
        <button class="iconbtn" aria-label="Instellingen" onClick={() => nav.push({ name: 'settings' })}><Icon name="settings" /></button>
      </div>
      <div class="scroll"><div class="wrap col" style={{ gap: 14 }}>
        {tab === 'today' && <TodayTab data={data} nav={nav} />}
        {tab === 'practice' && <PracticeTab nav={nav} />}
        {tab === 'vipassana' && <VipassanaTab data={data} nav={nav} />}
        {tab === 'journal' && <JournalTab data={data} />}
      </div></div>
      <Disclaimer />
      <nav class="tabbar">
        {tabs.map((t) => (
          <button key={t.id} class={`tab ${t.id === tab ? 'on' : ''}`} onClick={() => nav.tab(t.id)} aria-current={t.id === tab ? 'page' : undefined}>
            <span class="ind"><Icon name={t.icon} /></span>{t.label}
          </button>
        ))}
      </nav>
    </div>
  )
}

const isIos = () => /iP(hone|ad|od)/.test(navigator.userAgent) || (navigator.userAgent.includes('Mac') && navigator.maxTouchPoints > 1)
const isStandalone = () => window.matchMedia('(display-mode: standalone)').matches || (navigator as Navigator & { standalone?: boolean }).standalone === true

function InstallHint() {
  const [hidden, setHidden] = useState(() => { try { return localStorage.getItem('drlotte.hideInstall') === '1' } catch { return false } })
  if (hidden || isStandalone() || !isIos()) return null
  return (
    <div class="card mint">
      <div class="row" style={{ alignItems: 'flex-start' }}>
        <div class="grow col">
          <h3>Zet Dr. Lotte op je beginscherm</h3>
          <p>Tik onderaan in Safari op <b>Deel</b> <span style={{ display: 'inline-block', width: 18, verticalAlign: '-3px' }}><Icon name="share" /></span> en kies <b>Zet op beginscherm</b>. Dan opent ze als een app, schermvullend.</p>
        </div>
        <button class="iconbtn" aria-label="Verbergen" onClick={() => { try { localStorage.setItem('drlotte.hideInstall', '1') } catch { /* ok */ } setHidden(true) }}><Icon name="close" /></button>
      </div>
    </div>
  )
}

function TodayTab({ data, nav }: { data: AppData; nav: Nav }) {
  const [checkIn, setCheckIn] = useState(false)
  const s = suggestionForNow()
  const days = daysPracticedLast7(data)
  const last = data.moods[data.moods.length - 1]
  return (
    <>
      <h1>{greeting()}{data.userName ? `, ${data.userName}` : ''}</h1>
      <InstallHint />
      <div class="card blue">
        <div class="row">
          <div class="grow col">
            <h2 style={{ color: '#fff' }}>Praat met Dr. Lotte</h2>
            <p style={{ opacity: 0.9 }}>Sluit je ogen. Ze vraagt hoe het gaat, kiest samen met jou een oefening en begeleidt je met haar stem.</p>
          </div>
          <LotteFace size={72} sun />
        </div>
        <button class="btn white" style={{ marginTop: 14 }} onClick={() => { unlockAudio(); nav.push({ name: 'conversation', entry: Entries.home }) }}>Start met Dr. Lotte</button>
      </div>
      <button class="card sun" onClick={() => nav.push({ name: 'session', id: s.target })}>
        <p class="label">{s.moment}</p>
        <h2>{s.title}</h2>
        <p style={{ opacity: 0.85, marginTop: 4 }}>{s.text}</p>
      </button>
      <div class="card">
        <h3>Jouw week</h3>
        <p class="muted" style={{ marginTop: 4 }}>
          {days === 0 ? 'Nog geen oefening de afgelopen zeven dagen. Elk moment is een goed moment om te beginnen.'
            : days === 1 ? 'Eén dag geoefend de afgelopen week. Mooi begin.'
              : `${days} dagen geoefend de afgelopen week. Vriendelijk volgehouden.`}
        </p>
        <WeekDots data={data} />
      </div>
      <div class="card">
        <h3>Hoe voel je je nu?</h3>
        <p class="muted" style={{ margin: '4px 0 10px' }}>
          {last ? `Laatste check-in: ${last.feeling} (${last.score}/10), ${fmtDay(last.timestamp)}` : 'Even stilstaan bij hoe het met je gaat. Zonder oordeel: elk gevoel mag er zijn.'}
        </p>
        <button class="btn outline" onClick={() => setCheckIn(true)}>Check-in</button>
      </div>
      {checkIn && <CheckInSheet onClose={() => setCheckIn(false)} />}
    </>
  )
}

function WeekDots({ data }: { data: AppData }) {
  const practiced = new Set(data.practices.map((p) => dayKey(p.timestamp)))
  const short = ['zo', 'ma', 'di', 'wo', 'do', 'vr', 'za']
  const now = Date.now()
  return (
    <div class="week">
      {[6, 5, 4, 3, 2, 1, 0].map((i) => {
        const ts = now - i * 86_400_000
        return <div key={i}><span class={`dot ${practiced.has(dayKey(ts)) ? 'on' : ''}`} />{short[new Date(ts).getDay()]}</div>
      })}
    </div>
  )
}

function PracticeTab({ nav }: { nav: Nav }) {
  const groups: [Kind, string][] = [['BREATH', 'Ademhaling'], ['GUIDED', 'Korte oefeningen'], ['SILENT', 'Stilte']]
  return (
    <>
      <h1>Oefenen</h1>
      <p class="muted">Elke oefening begeleidt Dr. Lotte met haar stem. Je mag je ogen sluiten.</p>
      {groups.map(([kind, title]) => (
        <Fragment key={kind}>
          <p class="section">{title}</p>
          {programs.filter((p) => p.kind === kind).map((p) => (
            <ListRow key={p.id} title={p.title} subtitle={p.description} meta={`${p.minutes} min`} onClick={() => nav.push({ name: 'session', id: p.id })} />
          ))}
        </Fragment>
      ))}
    </>
  )
}

function VipassanaTab({ data, nav }: { data: AppData; nav: Nav }) {
  const cat = vipassana.category
  return (
    <>
      <div class="col">
        <h1>{cat.title}</h1>
        <p style={{ color: 'var(--secondary)', fontWeight: 700 }}>{cat.subtitle}</p>
        <p class="muted" style={{ marginTop: 6 }}>{cat.description}</p>
      </div>
      {cat.ui_settings.show_beginner_guide_banner && (
        <button class="card sun" onClick={() => {
          unlockAudio()
          update((d) => ({ ...d, seenAnapanaGuide: true }))
          nav.push({ name: 'conversation', entry: Entries.anapanaGuide(data.userName) })
        }}>
          <div class="row">
            <LotteFace size={44} />
            <div class="col"><h3>{data.seenAnapanaGuide ? 'Nog eens uitleg nodig?' : 'Eerste keer Anapana?'}</h3><p style={{ opacity: 0.85 }}>Laat Dr. Lotte het uitleggen</p></div>
          </div>
        </button>
      )}
      {vipassana.exercises.map((ex) => (
        <button key={ex.id} class="card" onClick={() => nav.push({ name: 'session', id: ex.id })}>
          <div class="row"><h3 class="grow">{ex.title}</h3><span style={{ color: 'var(--primary)', fontWeight: 700, fontSize: 13 }}>{ex.duration_minutes} min</span></div>
          <p class="small" style={{ color: 'var(--secondary)', fontWeight: 700 }}>{levelLabel(ex.level)}</p>
          <p class="muted" style={{ marginTop: 4 }}>{ex.summary}</p>
        </button>
      ))}
      <div class="col small muted" style={{ gap: 6 }}>
        <p>Alleen Anapana en Metta, zoals het VRI ze openbaar aanbiedt. De volledige Vipassana-techniek leer je enkel tijdens een begeleide 10-daagse cursus.</p>
        <p>{cat.tradition_reference.note}</p>
        <a href={cat.tradition_reference.url} target="_blank" rel="noopener" style={{ color: 'var(--primary)', fontWeight: 800 }}>Bron: {cat.tradition_reference.source}</a>
      </div>
    </>
  )
}

function JournalTab({ data }: { data: AppData }) {
  const [checkIn, setCheckIn] = useState(false)
  return (
    <>
      <div class="row"><h1 class="grow">Dagboek</h1><button class="btn" onClick={() => setCheckIn(true)}>Check-in</button></div>
      <div class="card">
        <h3>Stemming</h3>
        {data.moods.length < 2 ? <p class="muted">Na een paar check-ins zie je hier hoe je stemming beweegt.</p> : <MoodChart scores={data.moods.slice(-20).map((m) => m.score)} />}
      </div>
      <p class="section">Eerdere check-ins</p>
      {data.moods.length === 0 && <p class="muted">Nog niets genoteerd. Ook Dr. Lotte noteert je check-ins tijdens een gesprek.</p>}
      {[...data.moods].reverse().map((m) => (
        <div class="card" key={m.timestamp}>
          <div class="row"><h3 class="grow" style={{ fontSize: 15 }}>{m.feeling} · {m.score}/10</h3><span class="small muted">{fmtDay(m.timestamp)}</span></div>
          {m.note && <p class="muted">{m.note}</p>}
          {m.source === 'lotte' && <p class="small" style={{ color: 'var(--secondary)', fontWeight: 700 }}>via Dr. Lotte</p>}
        </div>
      ))}
      {data.practices.length > 0 && <>
        <p class="section">Geoefend</p>
        {[...data.practices].reverse().slice(0, 30).map((p) => (
          <div class="row" key={`p${p.timestamp}`} style={{ padding: '2px 4px' }}>
            <span class="grow">{p.title}{p.completed ? '' : ' (gestopt)'}</span><span class="small muted">{fmtDay(p.timestamp)}</span>
          </div>
        ))}
      </>}
      {checkIn && <CheckInSheet onClose={() => setCheckIn(false)} />}
    </>
  )
}

function MoodChart({ scores }: { scores: number[] }) {
  const w = 300, h = 120
  const step = scores.length > 1 ? w / (scores.length - 1) : w
  const pt = (i: number) => [i * step, h - ((scores[i] - 1) / 9) * h] as const
  const d = scores.map((_, i) => `${i ? 'L' : 'M'}${pt(i)[0]},${pt(i)[1]}`).join(' ')
  return (
    <svg viewBox={`-6 -6 ${w + 12} ${h + 12}`} style={{ width: '100%', height: 132, marginTop: 12 }} aria-label="Verloop van je stemming">
      {[1, 5, 10].map((g) => <line key={g} x1="0" x2={w} y1={h - ((g - 1) / 9) * h} y2={h - ((g - 1) / 9) * h} stroke="var(--outline-v)" stroke-width="1" />)}
      <path d={d} fill="none" stroke="var(--primary)" stroke-width="3" stroke-linejoin="round" />
      {scores.map((_, i) => <circle key={i} cx={pt(i)[0]} cy={pt(i)[1]} r="4" fill="var(--primary)" />)}
    </svg>
  )
}

export function CheckInSheet({ onClose }: { onClose: () => void }) {
  const [score, setScore] = useState(6)
  const [feeling, setFeeling] = useState('')
  const [note, setNote] = useState('')
  const [saved, setSaved] = useState(false)
  const feelings = ['kalm', 'moe', 'onrustig', 'gespannen', 'content', 'blij', 'verdrietig', 'dankbaar']
  if (saved) return (
    <Sheet onClose={onClose}>
      <h2>Bewaard</h2><p>Dank je om even stil te staan.</p>
      <button class="btn block" onClick={onClose}>Sluiten</button>
    </Sheet>
  )
  return (
    <Sheet onClose={onClose}>
      <h2>Hoe voel je je nu?</h2>
      <p class="muted">Alles wat je voelt, mag er zijn.</p>
      <h3>{score} / 10</h3>
      <input type="range" min="1" max="10" step="1" value={score} aria-label="Score" onInput={(e) => setScore(Number((e.target as HTMLInputElement).value))} />
      <div class="chips">{feelings.map((f) => <button key={f} class={`chip ${feeling === f ? 'on' : ''}`} onClick={() => setFeeling(f)}>{f}</button>)}</div>
      <input class="field" placeholder="Gevoel in één woord" value={feeling} onInput={(e) => setFeeling((e.target as HTMLInputElement).value)} />
      <textarea class="field" rows={2} placeholder="Wat speelt er? (optioneel)" value={note} onInput={(e) => setNote((e.target as HTMLTextAreaElement).value)} />
      <div class="row" style={{ justifyContent: 'flex-end' }}>
        <button class="btn text" onClick={onClose}>Annuleren</button>
        <button class="btn" disabled={!feeling.trim()} onClick={() => { addMood(score, feeling, note); setSaved(true) }}>Bewaren</button>
      </div>
    </Sheet>
  )
}
