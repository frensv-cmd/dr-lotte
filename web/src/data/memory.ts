import { timeOfDay } from '../content/suggestions'

/**
 * Lotte's local session memory (same as data/SessionMemory.kt on Android). After each conversation
 * or finished exercise the device keeps one short summary; the next conversation passes it to the
 * agent as {{laatste_sessie}} so she can open personally. Nothing leaves the device otherwise.
 */
export const SUMMARY_KEY = 'last_session_summary'
const FORM_KEY = 'last_opening_form'
export const FIRST_SESSION = 'Dit is het allereerste gesprek met deze gebruiker.'
export const MAX_SUMMARY = 250
const MAX_QUOTE = 90

type KeyValue = Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>
const storage = (): KeyValue | null => { try { return globalThis.localStorage ?? null } catch { return null } }
const read = (k: string) => { try { return storage()?.getItem(k) ?? null } catch { return null } }
const write = (k: string, v: string) => { try { storage()?.setItem(k, v) } catch { /* storage full or blocked */ } }

export const momentVanDeDag = (now = new Date()) => timeOfDay(now.getHours())

const pad = (n: number) => String(n).padStart(2, '0')
/** "30-11-2026 avond": date and part of the day, on the device's own clock. */
export const dateLabel = (at: Date) => `${pad(at.getDate())}-${pad(at.getMonth() + 1)}-${at.getFullYear()} ${momentVanDeDag(at)}`

// Words that carry no content on their own ("ja, graag", "oké, begin maar").
const FILLER = new Set(('ja jaja jawel nee neen nou oké oke ok okay goed prima mooi fijn top super dank dankjewel dankje bedankt ' +
  'je jij u wel graag hm hmm uh eh euh ehm mm oh ah hoi hallo hey hé dag doei tot ziens straks begin begint beginnen start ' +
  'starten maar zeker klopt precies inderdaad even nog eens is dat het dit dus toch al zo en ook lekker gewoon ik we wij ' +
  'laten gaan kunnen mag doen hoor hè joh').split(' '))

/** The user's last 2 to 3 lines that say something, without app messages and filler. */
export function meaningful(lines: string[]): string[] {
  const out: string[] = []
  for (const raw of lines) {
    const t = raw.replace(/\s+/g, ' ').trim()
    if (!t || /^\[.*\]$/.test(t)) continue
    const words = t.toLowerCase().replace(/[^\p{L}\p{N}\s'-]/gu, ' ').split(/\s+/).filter(Boolean)
    if (words.length === 0 || words.every((w) => FILLER.has(w))) continue
    if (out[out.length - 1] !== t) out.push(t)
  }
  return out.slice(-3)
}

const clip = (t: string, n: number) => (t.length <= n ? t : `${t.slice(0, n - 1).trimEnd()}…`)

/** "30-11-2026 avond · koos Boxademhaling · zei: "…" / "…"", at most 250 characters. */
export function buildSummary(at: Date, activity: string, said: string[]): string {
  const head = clip(`${dateLabel(at)} · ${activity}`, MAX_SUMMARY)
  const make = (qs: string[]) => (qs.length ? `${head} · zei: ${qs.map((q) => `"${q}"`).join(' / ')}` : head)
  let quotes = meaningful(said).map((q) => clip(q, MAX_QUOTE))
  while (quotes.length > 1 && make(quotes).length > MAX_SUMMARY) quotes = quotes.slice(1)
  if (quotes.length === 1 && make(quotes).length > MAX_SUMMARY) {
    const room = MAX_SUMMARY - make(['']).length
    quotes = room >= 20 ? [clip(quotes[0], room)] : []
  }
  return make(quotes)
}

export const loadSummary = () => read(SUMMARY_KEY)
export const saveSummary = (summary: string) => write(SUMMARY_KEY, summary)

/** "gisteravond", "vorige week": so Lotte need not work out dates herself. */
export function relativeLabel(summary: string, now = new Date()): string | null {
  const m = /^(\d{2})-(\d{2})-(\d{4}) (ochtend|middag|avond|nacht)/.exec(summary)
  if (!m) return null
  const then = new Date(Number(m[3]), Number(m[2]) - 1, Number(m[1]))
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate())
  const days = Math.round((today.getTime() - then.getTime()) / 86_400_000)
  const part = m[4]
  if (days < 0) return null
  if (days === 0) {
    if (part === 'nacht') return momentVanDeDag(now) === 'nacht' ? 'eerder vannacht' : 'afgelopen nacht'
    return part === 'ochtend' ? 'vanochtend' : part === 'middag' ? 'vanmiddag' : 'eerder vanavond'
  }
  if (days === 1) return part === 'nacht' ? 'afgelopen nacht' : `gister${part}`
  if (days === 2) return 'eergisteren'
  if (days < 7) return `${days} dagen geleden`
  if (days < 14) return 'vorige week'
  if (days < 60) return `${Math.floor(days / 7)} weken geleden`
  return 'een hele tijd geleden'
}

/** {{laatste_sessie}} and {{moment_van_de_dag}} for the start of a conversation. */
export function memoryVariables(now = new Date()) {
  const s = loadSummary()
  const rel = s ? relativeLabel(s, now) : null
  return {
    laatste_sessie: !s ? FIRST_SESSION : rel ? s.replace(/^(\S+ \S+)/, `$1 (${rel})`) : s,
    moment_van_de_dag: momentVanDeDag(now),
  }
}

// ---- Saving ----------------------------------------------------------------------------

/** What the user said in the conversation that started an exercise, kept until that exercise ends. */
let handoff: { programId: string; said: string[] } | null = null

/**
 * A conversation ended. [chosen] is the exercise Lotte started, [after] the exercise this was
 * the check-in for. Nothing is saved when the user said nothing and no exercise was chosen.
 */
export function rememberConversation(said: string[], chosen?: { id: string; title: string }, after?: string, now = new Date()) {
  handoff = chosen ? { programId: chosen.id, said } : null
  if (!chosen && said.length === 0) return
  const activity = chosen ? `koos ${chosen.title}` : after ? `nagesprek na ${after}` : 'gesprek'
  saveSummary(buildSummary(now, activity, said))
}

/** A voice-guided exercise ran to the end. */
export function rememberPractice(id: string, title: string, now = new Date()) {
  const said = handoff?.programId === id ? handoff.said : []
  handoff = null
  saveSummary(buildSummary(now, `${title} afgerond`, said))
}

// ---- Opening ---------------------------------------------------------------------------

export const OPENING_FORMS = [
  'begin met een zachte begroeting die past bij het moment van de dag',
  'begin zonder begroeting, meteen met de inhoud',
  'begin met een korte uitnodiging om even te landen',
  'begin met de naam van de gebruiker',
]

/**
 * The app's first message to the agent. Lotte words the opening herself; the app only picks what it
 * is about and, at random, how it starts, never the same way twice in a row.
 */
export function openingTrigger(entry: { key: string; exercise?: string }, laatsteSessie: string, userName: string, random = Math.random): string {
  const inhoud = entry.key === 'uitleg_anapana' ? 'vraag of je eerst kort mag uitleggen hoe Anapana werkt'
    : entry.exercise ? `heet de gebruiker welkom terug uit de oefening ${entry.exercise} en vraag wat hij of zij nu opmerkt`
      : laatsteSessie === FIRST_SESSION ? 'dit is jullie eerste gesprek; stel je kort voor als Lotte en vraag hoe het gaat'
        : 'knoop kort aan bij de laatste sessie en vraag hoe het daar nu mee gaat'
  const last = Number(read(FORM_KEY) ?? -1)
  const options = OPENING_FORMS.map((_, i) => i).filter((i) =>
    i !== last && !(i === 3 && !userName.trim()) && !(i === 0 && entry.exercise))
  const form = options[Math.min(options.length - 1, Math.floor(random() * options.length))]
  write(FORM_KEY, String(form))
  return `[gesprek gestart. Inhoud: ${inhoud}. Vorm: ${OPENING_FORMS[form]}.]`
}
