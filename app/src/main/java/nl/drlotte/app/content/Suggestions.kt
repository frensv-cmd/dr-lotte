package nl.drlotte.app.content

import java.util.Calendar

/** Time-of-day suggestion on the home screen and in the daily reminder (from v2). */
data class Suggestion(val moment: String, val title: String, val text: String, val target: Target)

sealed interface Target {
    data class Guided(val id: String) : Target
    data class Breath(val id: String) : Target
    data class Vipassana(val id: String) : Target
}

object Suggestions {
    fun timeOfDay(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) = when (hour) {
        in 5..11 -> "ochtend"
        in 12..17 -> "middag"
        in 18..22 -> "avond"
        else -> "nacht"
    }

    fun forNow(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Suggestion = when (timeOfDay(hour)) {
        "ochtend" -> Suggestion("Voor vanochtend", "Begin je dag bewust",
            "Een ademruimte van drie minuten om te landen en een intentie te kiezen voor vandaag.",
            Target.Guided("breathing_space"))
        "middag" -> Suggestion("Voor vanmiddag", "Spanning van de dag?",
            "Met box-ademhaling breng je je zenuwstelsel weer wat meer in balans.",
            Target.Breath("box"))
        "avond" -> Suggestion("Voor vanavond", "Laat de dag los",
            "Tien minuten Mini-Anapana: alleen de natuurlijke adem bij de neusgaten, met Dr. Lotte en veel stilte.",
            Target.Vipassana("anapana_mini_10"))
        else -> Suggestion("Voor vannacht", "Tot rust komen",
            "De 4-7-8-ademhaling en een korte bodyscan helpen je lichaam richting slaap.",
            Target.Breath("relax_478"))
    }

    fun greeting(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) = when (timeOfDay(hour)) {
        "ochtend" -> "Goedemorgen"
        "middag" -> "Goedemiddag"
        "avond" -> "Goedenavond"
        else -> "Fijn dat je er bent"
    }
}
