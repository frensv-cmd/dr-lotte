import { render } from 'preact'
import { App } from './app'
import { getData } from './data/store'
import { applyIcon } from './ui/screens/settings'
import './ui/style.css'

applyIcon(getData().appIcon)
render(<App />, document.getElementById('app')!)

// Offline use and "add to home screen".
if ('serviceWorker' in navigator && import.meta.env.PROD) {
  window.addEventListener('load', () => { void navigator.serviceWorker.register('/sw.js') })
}
// Ask the browser to keep the journal (not evicted under storage pressure).
void navigator.storage?.persist?.().catch(() => {})
