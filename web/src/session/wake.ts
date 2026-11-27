/**
 * Keeps the iPhone screen on during a session or conversation: iOS stops a web app's audio
 * when the screen locks. Uses the Screen Wake Lock API (iOS 16.4+, home-screen apps 18.4+)
 * and falls back to a tiny muted looping video on older systems.
 */
type WakeLockSentinelLike = { release: () => Promise<void>; addEventListener: (t: string, f: () => void) => void }
let sentinel: WakeLockSentinelLike | null = null
let video: HTMLVideoElement | null = null
let wanted = 0

export async function keepAwake() {
  wanted++
  const nav = navigator as Navigator & { wakeLock?: { request: (t: 'screen') => Promise<WakeLockSentinelLike> } }
  if (nav.wakeLock && document.visibilityState === 'visible') {
    try {
      if (!sentinel) {
        sentinel = await nav.wakeLock.request('screen')
        sentinel.addEventListener('release', () => { sentinel = null })
      }
      return
    } catch { /* not allowed (e.g. older home-screen app): use the video */ }
  }
  if (!video) {
    video = document.createElement('video')
    video.src = '/keepawake.mp4'
    video.muted = true
    video.loop = true
    video.setAttribute('playsinline', '')
    video.setAttribute('aria-hidden', 'true')
    Object.assign(video.style, { position: 'fixed', width: '1px', height: '1px', opacity: '0.01', pointerEvents: 'none', left: '0', top: '0' })
    document.body.appendChild(video)
  }
  void video.play().catch(() => {})
}

export function releaseAwake() {
  wanted = 0
  if (sentinel) { void sentinel.release().catch(() => {}); sentinel = null }
  if (video) video.pause()
}

document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'visible' && wanted > 0 && !sentinel) void keepAwake()
})
