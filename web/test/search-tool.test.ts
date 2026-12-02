import { readdirSync, readFileSync, statSync } from 'node:fs'
import { extname, join } from 'node:path'
import { describe, expect, it } from 'vitest'

/** Same checks as SearchToolTest.kt: the Tavily search runs in ElevenLabs, not in the app. */
const root = join(__dirname, '..', '..')
const doc = readFileSync(join(root, 'docs', 'elevenlabs-agent.md'), 'utf8')
const prompt = doc.split('**Agent › System Prompt:**')[1].split('```text\n')[1].split('\n```')[0]
const TOOL = 'zoek_kennis_en_retraites'

const TEXT = new Set(['.kt', '.kts', '.ts', '.tsx', '.js', '.mjs', '.json', '.md', '.xml', '.html', '.txt', '.properties'])
function textFiles(p: string): string[] {
  const st = statSync(p, { throwIfNoEntry: false })
  if (!st) return []
  if (st.isFile()) return TEXT.has(extname(p)) ? [p] : []
  return readdirSync(p).filter((n) => !['node_modules', 'dist', 'build', '.git'].includes(n)).flatMap((n) => textFiles(join(p, n)))
}

describe('search tool (ElevenLabs webhook to Tavily)', () => {
  it('is in the prompt, only on the user\'s own question and never offered', () => {
    expect(doc).toContain(`Webhook-tool \`${TOOL}\``)
    expect(doc).toContain('`POST`')
    expect(doc).toContain('https://api.tavily.com/search')
    expect(prompt).toContain(`ACHTERGRONDINFORMATIE OPZOEKEN (${TOOL})`)
    expect(prompt).toContain('alleen als de gebruiker zelf vraagt')
    expect(prompt).toContain('Vertel nooit uit jezelf dat je dingen kan opzoeken en bied het nooit aan')
    expect(prompt).toContain('hoogstens drie heldere zinnen')
    expect(prompt).toContain('nooit "dr. Lotte"')
  })

  it('keeps the Tavily key out of the repository', () => {
    const files = [join(root, 'docs'), join(root, 'app', 'src'), join(root, 'web', 'src'), join(root, 'README.md'), join(root, 'LEESMIJ.md')].flatMap(textFiles)
    expect(files.length).toBeGreaterThan(50)
    const withKey = files.filter((f) => /tvly-[A-Za-z0-9_-]{12,}/.test(readFileSync(f, 'utf8')))
    expect(withKey).toEqual([])
  })

  it('ignores the events of a tool that ElevenLabs runs itself and carries on', async () => {
    // session/wake.ts listens to the page at load; Node has no page.
    const g = globalThis as { document?: unknown }
    g.document ??= { addEventListener() {}, visibilityState: 'visible' }
    const { LotteConversation } = await import('../src/voice/conversation')
    const c = new LotteConversation({ key: 'x' }, true)
    const handle = (m: Record<string, unknown>) => (c as unknown as { handle(m: Record<string, unknown>): void }).handle(m)
    const before = c.state
    handle({ type: 'agent_tool_request', agent_tool_request: { tool_name: TOOL, tool_call_id: 't1', tool_type: 'webhook' } })
    handle({ type: 'agent_tool_response', agent_tool_response: { tool_name: TOOL, tool_call_id: 't1', tool_type: 'webhook', is_error: false } })
    expect(c.state).toBe(before)
    handle({ type: 'agent_response', agent_response_event: { agent_response: 'In Dhamma Pajjota in Dilsen-Stokkem zijn er cursussen van tien dagen.' } })
    expect(c.state.lines).toEqual([{ fromLotte: true, text: 'In Dhamma Pajjota in Dilsen-Stokkem zijn er cursussen van tien dagen.' }])
    expect(c.state.error).toBeUndefined()
  })
})
