package nl.drlotte.app.content

/** Breathing rhythms, identical to the ones the agent can start with start_breathing_exercise. */
enum class BreathKind { IN, HOLD_IN, OUT, HOLD_OUT, TOP_UP }

data class BreathStep(val kind: BreathKind, val seconds: Float, val label: String)

data class BreathingPattern(
    val id: String,
    val title: String,
    val description: String,
    val steps: List<BreathStep>,
    val defaultCycles: Int,
) {
    val cycleSeconds: Float get() = steps.sumOf { it.seconds.toDouble() }.toFloat()
}

object Breathing {
    val patterns = listOf(
        BreathingPattern(
            "box", "Box-ademhaling",
            "Vier tellen in, vasthouden, uit en rust. Helpt bij spanning en focus.",
            listOf(
                BreathStep(BreathKind.IN, 4f, "Adem in"),
                BreathStep(BreathKind.HOLD_IN, 4f, "Vasthouden"),
                BreathStep(BreathKind.OUT, 4f, "Adem uit"),
                BreathStep(BreathKind.HOLD_OUT, 4f, "Rust"),
            ), 6,
        ),
        BreathingPattern(
            "relax_478", "4-7-8-ademhaling",
            "Diep ontspannend, fijn voor het slapengaan.",
            listOf(
                BreathStep(BreathKind.IN, 4f, "Adem in"),
                BreathStep(BreathKind.HOLD_IN, 7f, "Vasthouden"),
                BreathStep(BreathKind.OUT, 8f, "Lang uit"),
            ), 4,
        ),
        BreathingPattern(
            "coherent", "Coherent ademen",
            "Rustig en gelijkmatig, ongeveer zes ademhalingen per minuut.",
            listOf(
                BreathStep(BreathKind.IN, 5.5f, "Adem in"),
                BreathStep(BreathKind.OUT, 5.5f, "Adem uit"),
            ), 10,
        ),
        BreathingPattern(
            "physiological_sigh", "Fysiologische zucht",
            "Twee korte inademingen en een lange zucht uit. Snel tot rust komen.",
            listOf(
                BreathStep(BreathKind.IN, 2f, "Adem in"),
                BreathStep(BreathKind.TOP_UP, 1f, "Nog een beetje"),
                BreathStep(BreathKind.OUT, 6f, "Lang uit"),
            ), 5,
        ),
        BreathingPattern(
            "extended_exhale", "Verlengde uitademing",
            "Een langere uitademing activeert je kalmeringssysteem.",
            listOf(
                BreathStep(BreathKind.IN, 4f, "Adem in"),
                BreathStep(BreathKind.OUT, 6f, "Adem uit"),
            ), 8,
        ),
    )

    fun byId(id: String) = patterns.firstOrNull { it.id == id }
}
