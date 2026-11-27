// Dr. Lotte service worker: offline use of the app and its voice clips.
const STATIC = 'drlotte-static-v1'
const AUDIO = 'drlotte-audio-v1'

self.addEventListener('install', (e) => {
  e.waitUntil(caches.open(STATIC).then((c) => c.addAll(['/', '/manifest.webmanifest', '/icons/classic-180.png'])).then(() => self.skipWaiting()))
})

self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys().then((keys) => Promise.all(keys.filter((k) => k !== STATIC && k !== AUDIO).map((k) => caches.delete(k)))).then(() => self.clients.claim()))
})

const cacheFirst = async (req, name) => {
  const cache = await caches.open(name)
  const hit = await cache.match(req)
  if (hit) return hit
  const res = await fetch(req)
  if (res.ok && res.status === 200) cache.put(req, res.clone())
  return res
}

const networkFirst = async (req) => {
  const cache = await caches.open(STATIC)
  try {
    const res = await fetch(req)
    if (res.ok) cache.put(req, res.clone())
    return res
  } catch {
    return (await cache.match(req)) || (req.mode === 'navigate' ? cache.match('/') : Response.error())
  }
}

self.addEventListener('fetch', (e) => {
  const req = e.request
  const url = new URL(req.url)
  if (req.method !== 'GET' || url.origin !== self.location.origin) return
  if (req.headers.has('range')) return
  if (url.pathname.startsWith('/audio/')) return e.respondWith(cacheFirst(req, AUDIO))
  if (/^\/(assets|fonts|icons)\//.test(url.pathname)) return e.respondWith(cacheFirst(req, STATIC))
  e.respondWith(networkFirst(req))
})
