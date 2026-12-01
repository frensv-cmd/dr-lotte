import { beforeEach, describe, expect, it, vi } from 'vitest'

/** localStorage as Safari has it, for Node. */
class MemoryStorage {
  m = new Map<string, string>()
  getItem(k: string) { return this.m.has(k) ? this.m.get(k)! : null }
  setItem(k: string, v: string) { this.m.set(k, String(v)) }
  removeItem(k: string) { this.m.delete(k) }
}

const legacy = { schemaVersion: 4, userName: 'Sam', onboarded: true, moods: [], practices: [], agentId: 'agent_eigen', apiKey: 'geheim' }

describe('store', () => {
  beforeEach(() => { vi.resetModules() })

  it('drops an agent ID saved by an older version when the app starts', async () => {
    const ls = new MemoryStorage()
    ls.setItem('drlotte.v3', JSON.stringify(legacy))
    ;(globalThis as { localStorage?: unknown }).localStorage = ls
    const store = await import('../src/data/store')
    expect(store.getData().userName).toBe('Sam')
    expect('agentId' in store.getData()).toBe(false)
    const saved = JSON.parse(ls.getItem('drlotte.v3')!)
    expect(saved.agentId).toBeUndefined()
    expect(saved.apiKey).toBeUndefined()
    expect(store.exportJson()).not.toMatch(/agent/i)
  })

  it('ignores an agent ID in an imported copy', async () => {
    ;(globalThis as { localStorage?: unknown }).localStorage = new MemoryStorage()
    const store = await import('../src/data/store')
    expect(store.importJson(JSON.stringify(legacy))).toBe(true)
    expect('agentId' in store.getData()).toBe(false)
    expect(store.exportJson()).not.toMatch(/agent/i)
  })

  it('connects to the fixed agent, whatever was stored', async () => {
    const { AGENT_ID } = await import('../src/voice/agent')
    expect(AGENT_ID).toBe('agent_7401m8cjtjfye7z85jfzvmekh0ck')
  })
})
