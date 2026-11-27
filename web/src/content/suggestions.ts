/** Time-of-day suggestion on the home screen (from v2, same as Android). */
export interface Suggestion { moment: string; title: string; text: string; target: string }

export function timeOfDay(hour = new Date().getHours()) {
  if (hour >= 5 && hour <= 11) return 'ochtend'
  if (hour >= 12 && hour <= 17) return 'middag'
  if (hour >= 18 && hour <= 22) return 'avond'
  return 'nacht'
}

export function suggestionForNow(hour = new Date().getHours()): Suggestion {
  switch (timeOfDay(hour)) {
    case 'ochtend':
      return { moment: 'Voor vanochtend', title: 'Begin je dag bewust', target: 'breathing_space',
        text: 'Een ademruimte van drie minuten om te landen en een intentie te kiezen voor vandaag.' }
    case 'middag':
      return { moment: 'Voor vanmiddag', title: 'Spanning van de dag?', target: 'box',
        text: 'Met box-ademhaling breng je je zenuwstelsel weer wat meer in balans.' }
    case 'avond':
      return { moment: 'Voor vanavond', title: 'Laat de dag los', target: 'anapana_mini_10',
        text: 'Tien minuten Mini-Anapana: alleen de natuurlijke adem bij de neusgaten, met Dr. Lotte en veel stilte.' }
    default:
      return { moment: 'Voor vannacht', title: 'Tot rust komen', target: 'relax_478',
        text: 'De 4-7-8-ademhaling en een korte bodyscan helpen je lichaam richting slaap.' }
  }
}

export function greeting(hour = new Date().getHours()) {
  switch (timeOfDay(hour)) {
    case 'ochtend': return 'Goedemorgen'
    case 'middag': return 'Goedemiddag'
    case 'avond': return 'Goedenavond'
    default: return 'Fijn dat je er bent'
  }
}
