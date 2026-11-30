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

/** Lotte words every opening herself (see voice/ConversationInit.kt). */
object Entries {
    val home = EntryPoint("algemeen gesprek vanaf het startscherm")
    val anapanaGuide = EntryPoint("uitleg_anapana")
    fun afterSession(title: String) = EntryPoint("nagesprek na $title", exercise = title)
}
