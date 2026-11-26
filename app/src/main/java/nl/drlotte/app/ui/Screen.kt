package nl.drlotte.app.ui

import nl.drlotte.app.voice.EntryPoint

enum class Tab(val label: String) { TODAY("Vandaag"), PRACTICE("Ademhaling"), VIPASSANA("Vipassana"), JOURNAL("Dagboek") }

sealed interface Screen {
    data class Main(val tab: Tab) : Screen
    data class Breathing(val patternId: String) : Screen
    data class Guided(val exerciseId: String) : Screen
    data object Silent : Screen
    data class Session(val exerciseId: String) : Screen
    data class Conversation(val entry: EntryPoint) : Screen
    data object Settings : Screen
}

object Entries {
    val home = EntryPoint("algemeen gesprek vanaf het startscherm")
    fun anapanaGuide(name: String) = EntryPoint(
        "uitleg_anapana",
        "Dag${if (name.isBlank()) "" else " $name"}. Fijn dat je Anapana wil leren kennen. Zal ik je eerst kort uitleggen hoe het werkt?",
    )
    fun afterSession(id: String, title: String) = EntryPoint(
        "nagesprek na $title",
        if (id.startsWith("metta")) "Welkom terug uit de stilte. Merkte je verschil tussen het begin en het einde van de sessie?"
        else "Welkom terug uit de stilte. Hoe voelde het om vandaag gewoon bij je natuurlijke ademhaling te blijven?",
    )
}
