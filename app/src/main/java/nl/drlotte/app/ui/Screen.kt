package nl.drlotte.app.ui

import nl.drlotte.app.voice.EntryPoint

enum class Tab(val label: String) { TODAY("Vandaag"), PRACTICE("Oefenen"), VIPASSANA("Vipassana"), JOURNAL("Dagboek") }

sealed interface Screen {
    data class Main(val tab: Tab) : Screen
    /** Any voice-guided exercise: preview, practice and completion. */
    data class Session(val exerciseId: String, val autoStart: Boolean = false) : Screen
    /** Breathing circle without voice (as in Rustpunt 2.0's "Ademen zonder stem"). */
    data class Breathing(val patternId: String) : Screen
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
        when {
            id.startsWith("anapana") -> "Welkom terug uit de stilte. Hoe voelde het om vandaag gewoon bij je natuurlijke ademhaling te blijven?"
            id.startsWith("metta") -> "Welkom terug uit de stilte. Merkte je verschil tussen het begin en het einde van de sessie?"
            else -> "Welkom terug. Neem rustig de tijd. Wat merk je nu op?"
        },
    )
}
