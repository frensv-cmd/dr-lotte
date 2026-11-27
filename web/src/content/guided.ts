/** Step-by-step exercises, identical to the Android app (content/Guided.kt). */
export interface GuidedExercise { id: string; title: string; description: string; minutes: number; steps: string[] }

export const guided: GuidedExercise[] = [
  {
    id: 'breathing_space', title: 'Ademruimte van 3 minuten',
    description: 'Een ademruimte van drie minuten om te landen en een intentie te kiezen voor vandaag.', minutes: 3,
    steps: [
      'Opmerken: wat is er nu, in gedachten, gevoel en lichaam?',
      'Verzamelen: breng je aandacht naar de adem in je buik.',
      'Verruimen: laat je aandacht uitdijen naar je hele lichaam.',
    ],
  },
  {
    id: 'stop', title: 'STOP-oefening',
    description: 'Stop tussen het doen door. De STOP-oefening brengt je in twee minuten terug naar het nu.', minutes: 2,
    steps: [
      'Stop: onderbreek even wat je aan het doen bent.',
      'Take a breath: neem één bewuste ademhaling.',
      'Observeer: wat merk je op in lichaam, gevoel en gedachten?',
      'Proceed: ga verder, met wat meer aandacht.',
    ],
  },
  {
    id: 'body_scan', title: 'Bodyscan',
    description: 'Een zachte bodyscan om de dag uit je lichaam te laten zakken.', minutes: 10,
    steps: [
      'Breng je aandacht naar je voeten en tenen.',
      'Laat de aandacht langzaam omhoog gaan: benen, bekken, buik.',
      'Borst, rug en schouders. Merk op zonder iets te veranderen.',
      'Armen en handen, nek, gezicht en hoofd.',
      'Voel je lichaam als één geheel, zoals het hier nu is.',
    ],
  },
  {
    id: 'grounding_54321', title: '5-4-3-2-1 grounding',
    description: 'Kom terug in het hier en nu via je zintuigen. Met open ogen.', minutes: 3,
    steps: [
      'Benoem vijf dingen die je ziet.',
      'Vier dingen die je voelt.',
      'Drie dingen die je hoort.',
      'Twee dingen die je ruikt.',
      'Eén ding dat je proeft.',
    ],
  },
  {
    id: 'rain', title: 'RAIN',
    description: 'Even stilstaan bij hoe het met je gaat. Zonder oordeel: elk gevoel mag er zijn.', minutes: 5,
    steps: [
      'Herkennen: wat gebeurt er nu in jou?',
      'Toelaten: laat het er even mogen zijn.',
      'Onderzoeken: waar voel je het in je lichaam? Wat heeft het nodig?',
      'Koesteren: geef jezelf de vriendelijkheid die je nu nodig hebt.',
    ],
  },
  {
    id: 'self_compassion_break', title: 'Even zacht voor jezelf',
    description: 'Een korte zelfcompassiepauze kan wat ruimte geven.', minutes: 3,
    steps: [
      'Dit is een moment van lijden. Erken wat je voelt.',
      'Lijden hoort bij het leven. Je bent hierin niet alleen.',
      'Leg een hand op je hart. Mag ik vriendelijk zijn voor mezelf?',
    ],
  },
  {
    id: 'loving_kindness', title: 'Liefdevolle vriendelijkheid',
    description: 'Wensen van welzijn, voor jezelf en voor anderen.', minutes: 8,
    steps: [
      'Wens jezelf toe: mag ik veilig zijn, mag ik gezond zijn, mag ik met rust zijn.',
      'Breng iemand voor de geest die je dierbaar is.',
      'Wens het iemand neutraal toe.',
      'Wens het, als dat lukt, iemand toe met wie het moeilijk loopt.',
      'Wens het alle levende wezens toe.',
    ],
  },
]

export const guidedById = (id: string) => guided.find((g) => g.id === id)
