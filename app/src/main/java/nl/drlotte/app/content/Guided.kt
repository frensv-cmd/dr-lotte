package nl.drlotte.app.content

/** Step-by-step exercises from v2 (also shown when the agent calls show_exercise). */
data class GuidedExercise(
    val id: String,
    val title: String,
    val description: String,
    val minutes: Int,
    val steps: List<String>,
)

object Guided {
    val exercises = listOf(
        GuidedExercise(
            "breathing_space", "Ademruimte van 3 minuten",
            "Een ademruimte van drie minuten om te landen en een intentie te kiezen voor vandaag.", 3,
            listOf(
                "Opmerken: wat is er nu, in gedachten, gevoel en lichaam?",
                "Verzamelen: breng je aandacht naar de adem in je buik.",
                "Verruimen: laat je aandacht uitdijen naar je hele lichaam.",
            ),
        ),
        GuidedExercise(
            "stop", "STOP-oefening",
            "Stop tussen het doen door. De STOP-oefening brengt je in twee minuten terug naar het nu.", 2,
            listOf(
                "Stop: onderbreek even wat je aan het doen bent.",
                "Take a breath: neem één bewuste ademhaling.",
                "Observeer: wat merk je op in lichaam, gevoel en gedachten?",
                "Proceed: ga verder, met wat meer aandacht.",
            ),
        ),
        GuidedExercise(
            "body_scan", "Bodyscan",
            "Een zachte bodyscan om de dag uit je lichaam te laten zakken.", 10,
            listOf(
                "Breng je aandacht naar je voeten en tenen.",
                "Laat de aandacht langzaam omhoog gaan: benen, bekken, buik.",
                "Borst, rug en schouders. Merk op zonder iets te veranderen.",
                "Armen en handen, nek, gezicht en hoofd.",
                "Voel je lichaam als één geheel, zoals het hier nu is.",
            ),
        ),
        GuidedExercise(
            "grounding_54321", "5-4-3-2-1 grounding",
            "Kom terug in het hier en nu via je zintuigen. Met open ogen.", 3,
            listOf(
                "Benoem vijf dingen die je ziet.",
                "Vier dingen die je voelt.",
                "Drie dingen die je hoort.",
                "Twee dingen die je ruikt.",
                "Eén ding dat je proeft.",
            ),
        ),
        GuidedExercise(
            "rain", "RAIN",
            "Even stilstaan bij hoe het met je gaat. Zonder oordeel: elk gevoel mag er zijn.", 5,
            listOf(
                "Herkennen: wat gebeurt er nu in jou?",
                "Toelaten: laat het er even mogen zijn.",
                "Onderzoeken: waar voel je het in je lichaam? Wat heeft het nodig?",
                "Koesteren: geef jezelf de vriendelijkheid die je nu nodig hebt.",
            ),
        ),
        GuidedExercise(
            "self_compassion_break", "Even zacht voor jezelf",
            "Een korte zelfcompassiepauze kan wat ruimte geven.", 3,
            listOf(
                "Dit is een moment van lijden. Erken wat je voelt.",
                "Lijden hoort bij het leven. Je bent hierin niet alleen.",
                "Leg een hand op je hart. Mag ik vriendelijk zijn voor mezelf?",
            ),
        ),
        GuidedExercise(
            "loving_kindness", "Liefdevolle vriendelijkheid",
            "Wensen van welzijn, voor jezelf en voor anderen.", 8,
            listOf(
                "Wens jezelf toe: mag ik veilig zijn, mag ik gezond zijn, mag ik met rust zijn.",
                "Breng iemand voor de geest die je dierbaar is.",
                "Wens het iemand neutraal toe.",
                "Wens het, als dat lukt, iemand toe met wie het moeilijk loopt.",
                "Wens het alle levende wezens toe.",
            ),
        ),
    )

    fun byId(id: String) = exercises.firstOrNull { it.id == id }
}
