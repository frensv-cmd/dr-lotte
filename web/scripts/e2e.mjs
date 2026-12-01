// End-to-end check in Chromium with iPhone emulation: screens, a full voice-guided
// breathing session with real clips and timing, and (with --live) a real conversation
// with the ElevenLabs agent in which Dr. Lotte starts an exercise herself.
// Usage: npm run build && node scripts/e2e.mjs [--live]
import { createRequire } from 'node:module'
import { spawn } from 'node:child_process'
import { mkdirSync } from 'node:fs'

const { chromium, devices } = createRequire(import.meta.url)('playwright')
const live = process.argv.includes('--live')
const port = 4173
const base = `http://localhost:${port}`
mkdirSync('screenshots', { recursive: true })

const server = spawn('npx', ['vite', 'preview', '--port', String(port), '--strictPort'], { stdio: 'ignore' })
await new Promise((r) => setTimeout(r, 2500))

const browser = await chromium.launch({
  args: ['--autoplay-policy=no-user-gesture-required', '--use-fake-ui-for-media-stream', '--use-fake-device-for-media-stream'],
})
const failures = []
const check = (ok, msg) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${msg}`); if (!ok) failures.push(msg) }

try {
  const ctx = await browser.newContext({ ...devices['iPhone 13'], locale: 'nl-NL', permissions: ['microphone'] })
  const page = await ctx.newPage()
  const errors = []
  page.on('pageerror', (e) => errors.push(e.message))
  page.on('console', (m) => { if (m.type() === 'error') errors.push(m.text()) })
  const shot = (name) => page.screenshot({ path: `screenshots/${name}.png` })

  await page.goto(base)
  await page.getByText('Dag, ik ben Lotte').waitFor()
  await shot('01-onboarding')
  await page.getByPlaceholder('Je voornaam').fill('Sam')
  await page.getByRole('button', { name: 'Maak kennis met Dr. Lotte' }).click()
  await page.getByRole('heading', { name: /, Sam$/ }).waitFor()
  await shot('02-vandaag')
  for (const [tab, name] of [['Oefenen', '03-oefenen'], ['Vipassana', '04-vipassana'], ['Dagboek', '05-dagboek']]) {
    await page.locator('nav.tabbar').getByRole('button', { name: tab }).click()
    await page.waitForTimeout(200)
    await shot(name)
  }
  await page.getByRole('button', { name: 'Instellingen' }).click()
  await page.getByText('App-icoon').waitFor()
  await shot('06-instellingen')
  const settingsText = await page.locator('body').innerText()
  const inputs = await page.locator('input').evaluateAll((els) => els.map((e) => e.value).join(' '))
  check(!/agent_|ElevenLabs|Agent-ID|standaard-agent/i.test(settingsText + ' ' + inputs), 'settings show no voice agent or agent ID')
  await page.getByRole('button', { name: 'Terug' }).click()

  // A full voice-guided session: box breathing, 3 cycles, first time (with purpose).
  await page.locator('nav.tabbar').getByRole('button', { name: 'Oefenen' }).click()
  await page.getByRole('button', { name: /Box-ademhaling/ }).click()
  await page.getByText('Eerste keer: Dr. Lotte legt eerst uit').waitFor()
  await page.getByLabel('Aantal ademhalingen').fill('3')
  await shot('07-sessie-voorbeeld')
  await page.evaluate(() => {
    window.__spoken = []
    window.addEventListener('drlotte:speak', (e) => window.__spoken.push({ ...e.detail, t: performance.now() }))
  })
  await page.getByRole('button', { name: 'Start met Dr. Lotte' }).click()
  await page.locator('.night').waitFor()
  await page.waitForTimeout(1500)
  await shot('08-sessie-intro')
  await page.getByText('Stilte').or(page.getByText('Dr. Lotte spreekt')).first().waitFor({ timeout: 60_000 })
  await page.waitForFunction(() => window.__spoken.some((s) => s.phase === 'PRACTICING'), null, { timeout: 90_000 })
  await page.waitForTimeout(2000)
  await shot('09-sessie-ademcirkel')
  await page.getByText('Goed gedaan.').waitFor({ timeout: 180_000 })
  await shot('10-sessie-klaar')
  const spoken = await page.evaluate(() => window.__spoken)
  const keys = spoken.map((s) => s.key)
  check(keys[0] === 'box_intro' && keys[1] === 'box_purpose', `intro then purpose: ${keys.slice(0, 2).join(', ')}`)
  check(keys[keys.length - 1] === 'box_outro', 'ends with the outro')
  const cues = spoken.filter((s) => s.key.startsWith('cue_'))
  check(cues.length === 12, `12 breath cues (got ${cues.length})`)
  const t0 = cues[0]?.t ?? 0
  const drift = cues.map((c, i) => Math.round(c.t - t0 - i * 4000))
  check(drift.every((d) => Math.abs(d) <= 250), `cues on the 4 s rhythm in real time, drift ms: ${drift.join(' ')}`)
  const log = await page.evaluate(() => JSON.parse(localStorage.getItem('drlotte.v3')).practices)
  check(log.length === 1 && log[0].completed && log[0].exerciseId === 'box', 'session saved as completed')

  // Second time: no purpose line.
  await page.getByRole('button', { name: 'Terug' }).click()
  await page.getByRole('button', { name: /Box-ademhaling/ }).click()
  await page.getByText('Je deed deze oefening al 1 keer').waitFor()
  await page.getByRole('button', { name: 'Terug' }).click()

  // Dark mode and the one-tap start screen after a reload.
  await page.emulateMedia({ colorScheme: 'dark' })
  await page.reload()
  await page.getByText('Tik om met Dr. Lotte te praten').waitFor()
  await shot('11-starttik-donker')
  await page.getByRole('button', { name: 'Naar het overzicht' }).click()
  await page.getByRole('heading', { name: /, Sam$/ }).waitFor()
  await shot('12-vandaag-donker')
  await page.emulateMedia({ colorScheme: 'light' })

  if (live) {
    // Real conversation: Dr. Lotte should start the STOP exercise with start_guided_session.
    await page.addInitScript(() => {
      const W = window.WebSocket
      window.__sockets = []
      const Hooked = function (...a) { const w = new W(...a); window.__sockets.push(w); return w }
      Hooked.prototype = W.prototype
      Object.assign(Hooked, { CONNECTING: 0, OPEN: 1, CLOSING: 2, CLOSED: 3 })
      window.WebSocket = Hooked
    })
    await page.reload()
    await page.getByText('Tik om met Dr. Lotte te praten').click()
    await page.getByText('Microfoon toestaan en beginnen').click()
    await page.getByText(/Dr\. Lotte (luistert|spreekt)/).waitFor({ timeout: 20_000 })
    await page.locator('.bubble').first().waitFor({ timeout: 20_000 })
    await shot('13-gesprek')
    check(true, `Lotte says: ${(await page.locator('.bubble').first().innerText()).slice(0, 120)}`)
    await page.evaluate(() => { window.__spoken = []; window.addEventListener('drlotte:speak', (e) => window.__spoken.push(e.detail)) })
    // Speak to her by text (the fake microphone only beeps), once her greeting is under way.
    await page.waitForTimeout(6000)
    await page.evaluate(() => {
      const ws = [...(window.__sockets ?? [])].pop()
      ws?.send(JSON.stringify({ type: 'user_message', text: 'Ik heb maar twee minuten. Start meteen de STOP-oefening voor me, zonder verdere uitleg.' }))
    })
    await page.waitForFunction(() => window.__spoken.length > 0, null, { timeout: 60_000 })
    const first = await page.evaluate(() => window.__spoken[0].key)
    check(first.startsWith('stop_'), `Lotte started the exercise herself: first line ${first}`)
    await shot('14-handsfree-sessie')
    await page.getByRole('button', { name: 'Stoppen' }).click()
  }

  check(errors.length === 0, `no page errors ${errors.join(' | ')}`)
} finally {
  await browser.close()
  server.kill()
}
if (failures.length) { console.error(`${failures.length} failed`); process.exit(1) }
console.log('all passed')
