package nl.drlotte.app.content

import android.content.Context
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Model of assets/exercises_vipassana.json (schema from the v3 handover). */
@Serializable
data class VipassanaFile(val category: VipassanaCategory, val exercises: List<VipassanaExercise>)

@Serializable
data class VipassanaCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    @SerialName("tradition_reference") val traditionReference: TraditionReference,
    @SerialName("ui_settings") val uiSettings: UiSettings,
)

@Serializable
data class TraditionReference(val source: String, val url: String, val note: String)

@Serializable
data class UiSettings(
    @SerialName("theme_mode") val themeMode: String,
    @SerialName("require_wake_lock") val requireWakeLock: Boolean,
    @SerialName("background_audio") val backgroundAudio: String,
    @SerialName("show_beginner_guide_banner") val showBeginnerGuideBanner: Boolean,
)

@Serializable
data class VipassanaExercise(
    val id: String,
    val title: String,
    val level: String,
    @SerialName("duration_minutes") val durationMinutes: Int,
    @SerialName("voice_mode") val voiceMode: String,
    val summary: String,
    val phases: Phases,
)

@Serializable
data class Phases(
    val intro: SpokenPhase,
    @SerialName("practice_cues") val practiceCues: List<PracticeCue>,
    val outro: SpokenPhase,
)

@Serializable
data class SpokenPhase(
    @SerialName("estimated_seconds") val estimatedSeconds: Int,
    @SerialName("spoken_text_nl") val spokenTextNl: String,
)

@Serializable
data class PracticeCue(
    @SerialName("at_second") val atSecond: Int,
    @SerialName("spoken_text_nl") val spokenTextNl: String,
    @SerialName("silence_after_seconds") val silenceAfterSeconds: Int,
)

object Vipassana {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var cached: VipassanaFile? = null

    fun parse(text: String): VipassanaFile = json.decodeFromString(VipassanaFile.serializer(), text)

    fun load(context: Context): VipassanaFile = cached ?: synchronized(this) {
        cached ?: parse(context.assets.open("exercises_vipassana.json").bufferedReader().use { it.readText() })
            .also { cached = it }
    }

    fun levelLabel(level: String) = when (level) {
        "beginner" -> "Beginner"
        "intermediate" -> "Gevorderd"
        else -> "Voor iedereen"
    }
}
