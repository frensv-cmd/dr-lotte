import { useState } from 'preact/hooks'
import type { Nav } from '../../app'
import clips from '../../generated/clips.json'
import { DEFAULT_AGENT_ID, exportJson, importJson, update, useData } from '../../data/store'
import { BackBar, Disclaimer, ToggleRow } from '../components'

export const APP_ICONS = [
  { id: 'CLASSIC', label: 'Klassiek', description: 'Het icoon van Rustpunt 2.0: zon en een rustig gezichtje.' },
  { id: 'NIGHT', label: 'Nacht', description: 'Hetzelfde gezichtje, met de maan op een nachtblauwe lucht.' },
  { id: 'CALM', label: 'Rustig', description: 'De groene ademcirkel van Dr. Lotte 3.0.' },
]

export const iconFile = (id: string) => `/icons/${id.toLowerCase()}-180.png`

/** iOS takes the icon from the page when you add it to the home screen. */
export function applyIcon(id: string) {
  document.querySelectorAll('link[rel="apple-touch-icon"]').forEach((l) => l.setAttribute('href', iconFile(id)))
}

export const AUDIO_CACHE = 'drlotte-audio-v1'

function download(name: string, type: string, text: string) {
  const a = document.createElement('a')
  a.href = URL.createObjectURL(new Blob([text], { type }))
  a.download = name
  document.body.appendChild(a)
  a.click()
  setTimeout(() => { URL.revokeObjectURL(a.href); a.remove() }, 2_000)
}

/** A daily calendar event with an alert: iPhone web apps cannot schedule notifications themselves. */
export function reminderIcs(hour: number, url: string, now = new Date()): string {
  const pad = (n: number) => String(n).padStart(2, '0')
  const start = new Date(now.getFullYear(), now.getMonth(), now.getDate() + (now.getHours() >= hour ? 1 : 0), hour, 0)
  const local = `${start.getFullYear()}${pad(start.getMonth() + 1)}${pad(start.getDate())}T${pad(hour)}0000`
  const stamp = now.toISOString().replace(/[-:]/g, '').replace(/\.\d+/, '')
  return [
    'BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//Dr. Lotte//Herinnering//NL', 'CALSCALE:GREGORIAN',
    'BEGIN:VEVENT', `UID:drlotte-herinnering-${hour}@drlotte`, `DTSTAMP:${stamp}`, `DTSTART:${local}`, 'DURATION:PT10M',
    'RRULE:FREQ=DAILY', 'SUMMARY:Even oefenen met Dr. Lotte',
    `DESCRIPTION:Een paar minuten voor jezelf. Open Dr. Lotte: ${url}`, `URL:${url}`,
    'BEGIN:VALARM', 'ACTION:DISPLAY', 'DESCRIPTION:Even oefenen met Dr. Lotte', 'TRIGGER:PT0M', 'END:VALARM',
    'END:VEVENT', 'END:VCALENDAR', '',
  ].join('\r\n')
}

export function SettingsScreen({ nav }: { nav: Nav }) {
  const data = useData()
  const [offline, setOffline] = useState<string | null>(null)
  const [importMsg, setImportMsg] = useState<string | null>(null)
  const icon = APP_ICONS.find((i) => i.id === data.appIcon) ?? APP_ICONS[0]

  async function saveOffline() {
    if (!('caches' in window)) { setOffline('Deze browser kan de oefeningen niet bewaren.'); return }
    const keys = Object.keys(clips)
    try {
      const cache = await caches.open(AUDIO_CACHE)
      let done = 0
      for (const k of keys) {
        const url = `/audio/${k}.mp3`
        if (!(await cache.match(url))) { const r = await fetch(url); if (r.ok) await cache.put(url, r) }
        setOffline(`Bezig: ${++done} van ${keys.length}`)
      }
      setOffline('Alle oefeningen staan op deze iPhone. Ze werken nu ook zonder internet; alleen het gesprek met Dr. Lotte heeft internet nodig.')
    } catch {
      setOffline('Niet gelukt. Probeer het opnieuw met een internetverbinding.')
    }
  }

  return (
    <div class="screen">
      <BackBar title="Instellingen" onBack={() => nav.pop()} />
      <div class="scroll"><div class="wrap col" style={{ gap: 12 }}>
        <p class="section">Over jou</p>
        <input class="field" aria-label="Hoe mag Dr. Lotte je noemen?" placeholder="Hoe mag Dr. Lotte je noemen?" value={data.userName}
          onInput={(e) => { const v = (e.target as HTMLInputElement).value; update((d) => ({ ...d, userName: v.trim() })) }} />

        <p class="section">Ogen dicht</p>
        <div class="card col" style={{ gap: 12 }}>
          <ToggleRow title="Bij openen meteen met Dr. Lotte praten" checked={data.autoTalk}
            text="De app opent met één grote knop: tik ergens op het scherm en je praat met Dr. Lotte. Zij kiest en begeleidt de oefening."
            onChange={(v) => update((d) => ({ ...d, autoTalk: v }))} />
          <ToggleRow title="Na de oefening terug naar Dr. Lotte" checked={data.autoCheckIn}
            text="Als Dr. Lotte de oefening startte, praat ze daarna kort met je na."
            onChange={(v) => update((d) => ({ ...d, autoCheckIn: v }))} />
        </div>

        <p class="section">App-icoon</p>
        <div class="icons">
          {APP_ICONS.map((i) => (
            <button key={i.id} class={`iconopt ${i.id === data.appIcon ? 'on' : ''}`} aria-pressed={i.id === data.appIcon}
              onClick={() => { update((d) => ({ ...d, appIcon: i.id })); applyIcon(i.id) }}>
              <img src={iconFile(i.id)} alt="" />{i.label}
            </button>
          ))}
        </div>
        <p class="muted small">{icon.description} Op de iPhone geldt het icoon dat gekozen is op het moment dat je Dr. Lotte op je beginscherm zet. Wil je een ander icoon, verwijder dan het oude en zet haar opnieuw op je beginscherm.</p>

        <p class="section">Herinnering</p>
        <div class="card col" style={{ gap: 8 }}>
          <h3 style={{ fontSize: 15 }}>Dagelijkse herinnering om {data.reminderHour}:00</h3>
          <input type="range" min="6" max="22" step="1" value={data.reminderHour} aria-label="Uur van de herinnering"
            onInput={(e) => { const h = Number((e.target as HTMLInputElement).value); update((d) => ({ ...d, reminderHour: h })) }} />
          <p class="muted small">Een web-app op de iPhone kan zelf geen meldingen plannen. Daarom zet je de herinnering in je agenda: je krijgt elke dag een melding van Agenda, met een link naar Dr. Lotte.</p>
          <button class="btn outline" onClick={() => download('dr-lotte-herinnering.ics', 'text/calendar', reminderIcs(data.reminderHour, location.origin + '/'))}>Zet in mijn agenda</button>
        </div>

        <p class="section">Gesprek</p>
        <div class="card">
          <ToggleRow title="Ik gebruik een koptelefoon" checked={data.headphones}
            text="Zonder koptelefoon en zonder echo-onderdrukking zet Dr. Lotte je microfoon even stil terwijl ze spreekt."
            onChange={(v) => update((d) => ({ ...d, headphones: v }))} />
        </div>

        <p class="section">Zonder internet</p>
        <div class="card col" style={{ gap: 8 }}>
          <p class="muted small">Bewaar alle stembegeleidingen (ongeveer 10 MB) op deze iPhone, zodat de oefeningen ook werken zonder verbinding.</p>
          <button class="btn outline" onClick={() => void saveOffline()}>Bewaar alle oefeningen</button>
          {offline && <p class="small">{offline}</p>}
        </div>

        <p class="section">Je gegevens</p>
        <div class="card col" style={{ gap: 8 }}>
          <p class="muted small">Je dagboek en je oefeningen staan alleen op dit toestel, in deze app. Bewaar af en toe een kopie, bijvoorbeeld in Bestanden.</p>
          <div class="row" style={{ flexWrap: 'wrap', gap: 8 }}>
            <button class="btn outline" onClick={() => download(`dr-lotte-${new Date().toISOString().slice(0, 10)}.json`, 'application/json', exportJson())}>Kopie bewaren</button>
            <label class="btn outline">
              Kopie terugzetten
              <input type="file" accept="application/json,.json" style={{ display: 'none' }} onChange={async (e) => {
                const f = (e.target as HTMLInputElement).files?.[0]
                if (f) setImportMsg(importJson(await f.text()) ? 'Je gegevens zijn teruggezet.' : 'Dit bestand is geen kopie van Dr. Lotte.')
              }} />
            </label>
          </div>
          {importMsg && <p class="small">{importMsg}</p>}
        </div>

        <p class="section">ElevenLabs-verbinding</p>
        <p class="muted small">Dr. Lotte draait als agent op ElevenLabs. De standaard-agent is al ingevuld.</p>
        <input class="field" aria-label="Agent-ID" value={data.agentId}
          onInput={(e) => { const v = (e.target as HTMLInputElement).value; update((d) => ({ ...d, agentId: v.trim() })) }} />
        {data.agentId !== DEFAULT_AGENT_ID && <button class="btn text" onClick={() => update((d) => ({ ...d, agentId: DEFAULT_AGENT_ID }))}>Standaard-agent herstellen</button>}

        <p class="section">Over Dr. Lotte</p>
        <p class="muted">Versie {__APP_VERSION__} voor iPhone · opvolger van Rustpunt 2.0</p>
        <p class="muted small">Dr. Lotte begeleidt elke oefening met haar stem. Bij je eerste sessie van een oefening legt ze het doel uit, en na elke vijf sessies herinnert ze je eraan.</p>
        <p class="muted small">De categorie Vipassana &amp; Anapana is vrij naar de openbare Mini-Anapana- en Metta-sessies van het Vipassana Research Institute (vridhamma.org), volledig in het Nederlands uitgesproken door Dr. Lotte. Er wordt geen externe audio afgespeeld.</p>
      </div></div>
      <Disclaimer />
    </div>
  )
}
