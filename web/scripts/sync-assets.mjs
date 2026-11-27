// Copies Dr. Lotte's shared content from the Android app (single source of truth)
// into the web app: clips to public/audio, JSON + clip lengths to src/generated.
import { copyFileSync, mkdirSync, readdirSync, statSync, writeFileSync, readFileSync, existsSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = join(dirname(fileURLToPath(import.meta.url)), '..')
const assets = join(root, '..', 'app', 'src', 'main', 'assets')
const audioOut = join(root, 'public', 'audio')
const gen = join(root, 'src', 'generated')
mkdirSync(audioOut, { recursive: true })
mkdirSync(gen, { recursive: true })

const clips = {}
for (const f of readdirSync(join(assets, 'audio')).filter((f) => f.endsWith('.mp3')).sort()) {
  const src = join(assets, 'audio', f)
  const dst = join(audioOut, f)
  const size = statSync(src).size
  if (!existsSync(dst) || statSync(dst).size !== size) copyFileSync(src, dst)
  // Clips are 64 kbps CBR mono, so the file size gives the length in ms.
  clips[f.replace(/\.mp3$/, '')] = Math.round((size * 8) / 64)
}
writeFileSync(join(gen, 'clips.json'), JSON.stringify(clips, null, 1) + '\n')
for (const f of ['voice_lines.json', 'exercises_vipassana.json']) {
  writeFileSync(join(gen, f), readFileSync(join(assets, f)))
}
console.log(`sync-assets: ${Object.keys(clips).length} clips`)
