import type { ComponentChildren } from 'preact'
import { useEffect, useRef, useState } from 'preact/hooks'
import { breathScaleAt, cycleSeconds, type BreathingPattern } from '../content/breathing'

export const DISCLAIMER = 'Dr. Lotte is een digitale coach voor ademhalings- en aandachtsoefeningen en vervangt geen medisch advies.'

export const Disclaimer = ({ class: cls = '' }: { class?: string }) => <p class={`disclaimer ${cls}`}>{DISCLAIMER}</p>

/**
 * Dr. Lotte's face from the Rustpunt 2.0 icon: a mint circle with a smile. Her eyes are closed
 * while she is quiet and open while she speaks ([talking]). [breath] 0..1 lets her grow gently.
 */
export function LotteFace({ size, breath = 0, talking = false, sun = false }: { size: number; breath?: number; talking?: boolean; sun?: boolean }) {
  const s = 100, c = 50
  const r = s * 0.4 * (0.92 + 0.08 * breath)
  const eyeY = c - r * 0.12
  const eye = (cx: number) => `M${cx - r * 0.14},${eyeY} Q${cx},${eyeY + r * 0.16} ${cx + r * 0.14},${eyeY}`
  const my = c + r * 0.28
  const open = talking ? r * 0.22 : r * 0.16
  const stroke = { stroke: '#12284C', 'stroke-width': s * 0.035, 'stroke-linecap': 'round' as const, fill: 'none' }
  return (
    <svg width={size} height={size} viewBox="0 0 100 100" aria-hidden="true" style={{ flex: 'none' }}>
      {sun && <circle cx={c + s * 0.3} cy={c - s * 0.32} r={s * 0.12} fill="#FFD04A" />}
      <circle cx={c} cy={c} r={r * 1.18} fill="#7FE3C4" fill-opacity="0.25" />
      <circle cx={c} cy={c} r={r} fill="#7FE3C4" />
      {sun && <circle cx={c - s * 0.37} cy={c + s * 0.35} r={s * 0.045} fill="#2D5BE3" />}
      {talking ? <>
        <circle cx={c - r * 0.3} cy={eyeY + r * 0.02} r={r * 0.075} fill="#12284C" />
        <circle cx={c + r * 0.3} cy={eyeY + r * 0.02} r={r * 0.075} fill="#12284C" />
      </> : <>
        <path d={eye(c - r * 0.3)} {...stroke} />
        <path d={eye(c + r * 0.3)} {...stroke} />
      </>}
      <path d={`M${c - r * 0.18},${my} Q${c},${my + open} ${c + r * 0.18},${my}`} {...stroke} />
    </svg>
  )
}

/** Gentle 0..1..0 pulse over [periodMs]. */
export function usePulse(periodMs: number, on = true) {
  const [v, set] = useState(0)
  useEffect(() => {
    if (!on) { set(0); return }
    let raf = 0
    const t0 = performance.now()
    const f = (t: number) => { set((1 - Math.cos(((t - t0) / periodMs) * Math.PI * 2)) / 2); raf = requestAnimationFrame(f) }
    raf = requestAnimationFrame(f)
    return () => cancelAnimationFrame(raf)
  }, [periodMs, on])
  return v
}

/** Breathing circle drawn from an external clock (the voice-guided session). */
export function SyncedBreathCircle({ pattern, practiceMs, size, color, track, label = true }:
  { pattern: BreathingPattern; practiceMs: number; size: number; color: string; track: string; label?: boolean }) {
  const [scale, text] = breathScaleAt(pattern, practiceMs)
  return (
    <div style={{ width: size, height: size, position: 'relative', display: 'grid', placeItems: 'center' }}>
      <div style={{ position: 'absolute', inset: 0, borderRadius: '50%', background: track }} />
      <div style={{ position: 'absolute', width: size, height: size, borderRadius: '50%', background: color, transform: `scale(${scale})`, transition: 'transform 220ms linear' }} />
      {label && text && <span style={{ position: 'relative', fontSize: 22, fontWeight: 800, color: '#12284C' }}>{text}</span>}
    </div>
  )
}

/** Self-running breathing circle for "zonder stem" practice. */
export function BreathingCircle({ pattern, cycles, size = 260, onFinished }: { pattern: BreathingPattern; cycles: number; size?: number; onFinished: () => void }) {
  const totalMs = Math.round(cycleSeconds(pattern) * 1000 * cycles)
  const [t, setT] = useState(0)
  const done = useRef(false)
  useEffect(() => {
    let raf = 0
    const start = performance.now() + 1200
    const f = (now: number) => {
      const el = Math.max(0, now - start)
      if (el >= totalMs) { setT(totalMs - 1); if (!done.current) { done.current = true; onFinished() } return }
      setT(el)
      raf = requestAnimationFrame(f)
    }
    raf = requestAnimationFrame(f)
    return () => cancelAnimationFrame(raf)
  }, [pattern.id, cycles])
  const cycle = Math.min(cycles, Math.floor(t / (cycleSeconds(pattern) * 1000)) + 1)
  return (
    <div class="col" style={{ alignItems: 'center', gap: 16 }}>
      <SyncedBreathCircle pattern={pattern} practiceMs={t} size={size} color="#7FE3C4" track="rgba(127,227,196,.25)" />
      <p class="muted">Cyclus {cycle} van {cycles}</p>
    </div>
  )
}

/** Thin progress ring around the face or circle on the practicing screen. */
export function Ring({ size, progress, children }: { size: number; progress: number; children: ComponentChildren }) {
  const r = size / 2 - 3
  const len = 2 * Math.PI * r
  return (
    <div style={{ width: size, height: size, position: 'relative', display: 'grid', placeItems: 'center' }}>
      <svg width={size} height={size} style={{ position: 'absolute', inset: 0, transform: 'rotate(-90deg)' }} aria-hidden="true">
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="#1C3058" stroke-width="3" />
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="rgba(95,217,179,.7)" stroke-width="3" stroke-linecap="round"
          stroke-dasharray={`${len * Math.min(1, Math.max(0, progress))} ${len}`} />
      </svg>
      {children}
    </div>
  )
}

export function Switch({ checked, onChange, label }: { checked: boolean; onChange: (v: boolean) => void; label: string }) {
  return (
    <label class="switch">
      <input type="checkbox" role="switch" aria-label={label} checked={checked} onChange={(e) => onChange((e.target as HTMLInputElement).checked)} />
      <span />
    </label>
  )
}

export function ToggleRow({ title, text, checked, onChange }: { title: string; text: string; checked: boolean; onChange: (v: boolean) => void }) {
  return (
    <div class="row">
      <div class="grow col"><h3 style={{ fontSize: 15 }}>{title}</h3><p class="muted small">{text}</p></div>
      <Switch checked={checked} onChange={onChange} label={title} />
    </div>
  )
}

export function ListRow({ title, subtitle, meta, onClick }: { title: string; subtitle: string; meta?: string; onClick: () => void }) {
  return (
    <button class="card" onClick={onClick}>
      <div class="row">
        <div class="grow col"><h3>{title}</h3><p class="muted">{subtitle}</p></div>
        {meta && <span class="pill">{meta}</span>}
      </div>
    </button>
  )
}

export function BackBar({ title, onBack, right }: { title: string; onBack: () => void; right?: ComponentChildren }) {
  return (
    <div class="topbar">
      <button class="iconbtn" onClick={onBack} aria-label="Terug" style={{ marginLeft: -8 }}><Icon name="back" /></button>
      <h2>{title}</h2>
      {right}
    </div>
  )
}

const paths: Record<string, string> = {
  back: 'M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z',
  settings: 'M19.14 12.94c.04-.3.06-.61.06-.94s-.02-.64-.07-.94l2.03-1.58a.49.49 0 0 0 .12-.61l-1.92-3.32a.49.49 0 0 0-.59-.22l-2.39.96a7.03 7.03 0 0 0-1.62-.94l-.36-2.54a.48.48 0 0 0-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96a.49.49 0 0 0-.59.22L2.74 8.87a.48.48 0 0 0 .12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58a.49.49 0 0 0-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32a.48.48 0 0 0-.12-.61l-2.01-1.58zM12 15.6A3.6 3.6 0 1 1 12 8.4a3.6 3.6 0 0 1 0 7.2z',
  home: 'M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z',
  heart: 'M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z',
  calendar: 'M19 4h-1V2h-2v2H8V2H6v2H5c-1.11 0-2 .9-2 2v14a2 2 0 0 0 2 2h14c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 16H5V9h14v11zM7 11h5v5H7z',
  lotus: 'M12 3c-2 2.6-3 5-3 7.2 0 1.7 1.3 3 3 3s3-1.3 3-3C15 8 14 5.6 12 3zm-7.5 6.5c.4 3.9 2.7 7 6.5 8.1-1.8-1.5-3-3.6-3.3-6.1-1-.9-2.1-1.5-3.2-2zm15 0c-1.1.5-2.2 1.1-3.2 2-.3 2.5-1.5 4.6-3.3 6.1 3.8-1.1 6.1-4.2 6.5-8.1zM3 19c2.5 1.3 5.7 2 9 2s6.5-.7 9-2c-2.6.2-6-.5-9-.5S5.6 19.2 3 19z',
  send: 'M2.01 21 23 12 2.01 3 2 10l15 2-15 2z',
  close: 'M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z',
  share: 'M16 5l-1.42 1.42-1.59-1.59V16h-1.98V4.83L9.42 6.42 8 5l4-4 4 4zm4 5v11c0 1.1-.9 2-2 2H6a2 2 0 0 1-2-2V10c0-1.11.89-2 2-2h3v2H6v11h12V10h-3V8h3a2 2 0 0 1 2 2z',
}

export const Icon = ({ name }: { name: keyof typeof paths | string }) => (
  <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d={paths[name]} /></svg>
)

export function Sheet({ onClose, children }: { onClose: () => void; children: ComponentChildren }) {
  return (
    <div class="sheet-bg" onClick={(e) => { if (e.target === e.currentTarget) onClose() }}>
      <div class="sheet" role="dialog" aria-modal="true">{children}</div>
    </div>
  )
}

const fmt = new Intl.DateTimeFormat('nl-NL', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })
export const fmtDay = (ts: number) => fmt.format(new Date(ts))
