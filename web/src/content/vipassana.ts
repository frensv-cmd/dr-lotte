import raw from '../generated/exercises_vipassana.json'

/** Model of exercises_vipassana.json (schema from the v3 handover), shared with Android. */
export interface SpokenPhase { estimated_seconds: number; spoken_text_nl: string }
export interface PracticeCue { at_second: number; spoken_text_nl: string; silence_after_seconds: number }
export interface VipassanaExercise {
  id: string
  title: string
  level: string
  duration_minutes: number
  voice_mode: string
  summary: string
  phases: { intro: SpokenPhase; practice_cues: PracticeCue[]; outro: SpokenPhase }
}
export interface VipassanaFile {
  category: {
    id: string
    title: string
    subtitle: string
    description: string
    tradition_reference: { source: string; url: string; note: string }
    ui_settings: { theme_mode: string; require_wake_lock: boolean; background_audio: string; show_beginner_guide_banner: boolean }
  }
  exercises: VipassanaExercise[]
}

export const vipassana = raw as VipassanaFile

export const levelLabel = (level: string) =>
  level === 'beginner' ? 'Beginner' : level === 'intermediate' ? 'Gevorderd' : 'Voor iedereen'
