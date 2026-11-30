import { timeOfDay } from '../content/suggestions'
import { memoryVariables, openingTrigger } from '../data/memory'
import { daysPracticedLast7, type AppData } from '../data/store'

/** Where the conversation was opened from; passed to the agent as {{entry_point}}. */
export interface EntryPoint {
  key: string
  /** For a check-in after an exercise: its title. */
  exercise?: string
}

/**
 * The first message on the ElevenLabs socket (same as voice/ConversationInit.kt). The agent's own
 * first message is switched off: Lotte opens with her own words after [openingTrigger].
 */
export function initMessage(entry: EntryPoint, textOnly: boolean, d: AppData, now = new Date()) {
  const recent = d.moods.slice(-3).map((m) => `${m.feeling} (${m.score}/10)`).join(', ') || 'onbekend'
  const counts: Record<string, number> = {}
  d.practices.filter((p) => p.completed).forEach((p) => { counts[p.exerciseId] = (counts[p.exerciseId] ?? 0) + 1 })
  const override: Record<string, unknown> = { agent: { first_message: '' } }
  if (textOnly) override.conversation = { text_only: true }
  return {
    type: 'conversation_initiation_client_data',
    dynamic_variables: {
      user_name: d.userName || 'daar',
      time_of_day: timeOfDay(now.getHours()),
      recent_mood: recent,
      days_practiced: daysPracticedLast7(d),
      last_exercise: d.practices[d.practices.length - 1]?.title ?? 'onbekend',
      entry_point: entry.key,
      sessions_done: Object.entries(counts).map(([k, v]) => `${k}: ${v}x`).join(', ') || 'nog geen',
      ...memoryVariables(now),
    },
    conversation_config_override: override,
  }
}

/** The opening request that goes with [initMessage]. */
export const openingFor = (entry: EntryPoint, d: AppData, now = new Date()) =>
  openingTrigger(entry, memoryVariables(now).laatste_sessie, d.userName)
