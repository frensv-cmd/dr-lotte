import { useEffect, useMemo, useState } from 'preact/hooks'
import { useData } from './data/store'
import { isActive, useSession } from './session/session'
import { unlockAudio } from './session/audio'
import { Entries, type EntryPoint } from './voice/conversation'
import { LotteFace, Disclaimer } from './ui/components'
import { MainScreen, OnboardingScreen, type Tab } from './ui/screens/main'
import { BreathingScreen, SessionScreen } from './ui/screens/session'
import { ConversationScreen } from './ui/screens/conversation'
import { SettingsScreen } from './ui/screens/settings'

export type Screen =
  | { name: 'main'; tab: Tab }
  | { name: 'session'; id: string; autoStart?: boolean }
  | { name: 'breathing'; id: string }
  | { name: 'conversation'; entry: EntryPoint }
  | { name: 'settings' }

export interface Nav {
  push(s: Screen): void
  pop(): void
  replace(s: Screen): void
  tab(t: Tab): void
}

/** Auto-talk once per app start (iOS needs one tap before audio and microphone may start). */
let gateShown = false

export function App() {
  const data = useData()
  const session = useSession()
  const [stack, setStack] = useState<Screen[]>([{ name: 'main', tab: 'today' }])
  const [gate, setGate] = useState(() => !gateShown && data.onboarded && data.autoTalk)

  const nav = useMemo<Nav>(() => ({
    push: (s) => setStack((st) => [...st, s]),
    pop: () => setStack((st) => (st.length > 1 ? st.slice(0, -1) : st)),
    replace: (s) => setStack((st) => [...st.slice(0, -1), s]),
    tab: (t) => setStack([{ name: 'main', tab: t }]),
  }), [])

  // A running session always comes back to the front.
  useEffect(() => {
    const top = stack[stack.length - 1]
    if (isActive(session) && session.exerciseId && !(top.name === 'session' && top.id === session.exerciseId)) {
      nav.push({ name: 'session', id: session.exerciseId, autoStart: session.handsFree })
    }
  }, [session.phase, session.loading])

  useEffect(() => { window.scrollTo(0, 0) }, [stack.length])

  if (!data.onboarded) return <OnboardingScreen />

  if (gate) {
    const talk = () => { gateShown = true; unlockAudio(); setGate(false); nav.push({ name: 'conversation', entry: Entries.home }) }
    return (
      <div class="gate">
        <button class="gate-tap" onClick={talk}>
          <LotteFace size={150} sun breath={0.6} />
          <h1>Tik om met Dr. Lotte te praten</h1>
          <p class="muted" style={{ maxWidth: 340 }}>Eén tik, waar je maar wil. Daarna gaat alles met je stem en mag je je ogen sluiten.</p>
        </button>
        <button class="btn text" onClick={() => { gateShown = true; setGate(false) }}>Naar het overzicht</button>
        <Disclaimer />
      </div>
    )
  }

  const current = stack[stack.length - 1]
  switch (current.name) {
    case 'main': return <MainScreen tab={current.tab} nav={nav} />
    case 'session': return <SessionScreen key={current.id} id={current.id} autoStart={!!current.autoStart} nav={nav} />
    case 'breathing': return <BreathingScreen id={current.id} nav={nav} />
    case 'conversation': return <ConversationScreen key={current.entry.key + stack.length} entry={current.entry} nav={nav} />
    case 'settings': return <SettingsScreen nav={nav} />
  }
}
