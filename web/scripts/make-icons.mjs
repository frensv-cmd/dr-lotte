// Renders the three launcher icons of the Android app (res/drawable/ic_*) to PNG for iOS.
// Run once with the preinstalled Playwright: node scripts/make-icons.mjs
import { createRequire } from 'node:module'
const { chromium } = createRequire(import.meta.url)('playwright')
import { mkdirSync } from 'node:fs'

const face = `<path fill="#7FE3C4" d="M54,56m-25,0a25,25 0,1 1,50 0a25,25 0,1 1,-50 0"/>
  <path fill="none" stroke="#12284C" stroke-width="2.3" stroke-linecap="round" d="M43,53q3.5,3.5 7,0M58,53q3.5,3.5 7,0M49.5,63q4.5,4 9,0"/>`
const wave = (c) => `<path fill="${c}" d="M0,84C20,66 44,64 62,76C78,86 94,82 108,72V108H0z"/>`
const icons = {
  classic: `<path fill="#2D5BE3" d="M0,0h108v108h-108z"/>${wave('#19B58A')}
    <path fill="#FFD04A" d="M73,35m-8,0a8,8 0,1 1,16 0a8,8 0,1 1,-16 0"/>${face}`,
  night: `<path fill="#0B1730" d="M0,0h108v108h-108z"/>${wave('#1F3F9F')}
    <path fill="#FFE9A6" d="M73,27a8,8 0,1 0,8 11a6.5,6.5 0,1 1,-8 -11z"/>${face}`,
  calm: `<path fill="#2F4A3D" d="M0,0h108v108h-108z"/>
    <path fill="#33F6F1EA" d="M54,24a30,30 0 1,0 0.01,0z"/><path fill="#66F6F1EA" d="M54,32a22,22 0 1,0 0.01,0z"/>
    <path fill="#FFF6F1EA" d="M54,40a14,14 0 1,0 0.01,0z"/>
    <path fill="#FF2F4A3D" d="M54,47c-2.8,3.2 -4.2,5.8 -4.2,7.8c0,2.4 1.9,4.2 4.2,4.2s4.2,-1.8 4.2,-4.2c0,-2 -1.4,-4.6 -4.2,-7.8z"/>`,
}
// Android colours are #AARRGGBB; SVG wants #RRGGBBAA.
const fix = (s) => s.replace(/#([0-9A-F]{2})([0-9A-F]{6})"/g, (_, a, rgb) => `#${rgb}${a}"`)

mkdirSync('public/icons', { recursive: true })
const browser = await chromium.launch()
const page = await browser.newPage()
const jobs = []
for (const [name, body] of Object.entries(icons)) {
  for (const size of [180, 192, 512]) jobs.push({ file: `${name}-${size}.png`, size, box: '18 18 72 72', body })
}
jobs.push({ file: 'classic-maskable-512.png', size: 512, box: '0 0 108 108', body: icons.classic })
for (const j of jobs) {
  await page.setViewportSize({ width: j.size, height: j.size })
  await page.setContent(`<html><body style="margin:0"><svg xmlns="http://www.w3.org/2000/svg" width="${j.size}" height="${j.size}" viewBox="${j.box}">${fix(j.body)}</svg></body></html>`)
  await page.screenshot({ path: `public/icons/${j.file}`, omitBackground: false })
}
await browser.close()
console.log(`${jobs.length} icons`)
