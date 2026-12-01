package nl.drlotte.app.data

import kotlinx.serialization.Serializable

@Serializable
data class AppData(
    val schemaVersion: Int = 4,
    val userName: String = "",
    val onboarded: Boolean = false,
    val moods: List<MoodEntry> = emptyList(),
    val practices: List<PracticeEntry> = emptyList(),
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val headphones: Boolean = false,
    val seenAnapanaGuide: Boolean = false,
    /** Open straight into a spoken conversation with Dr. Lotte when the app starts. */
    val autoTalk: Boolean = true,
    /** After a session started from a conversation, return to Dr. Lotte for a short check-in. */
    val autoCheckIn: Boolean = true,
    val appIcon: String = "CLASSIC",
)

@Serializable
data class MoodEntry(
    val timestamp: Long,
    val score: Int,
    val feeling: String,
    val note: String = "",
    /** "app" when typed in the journal, "lotte" when logged during a conversation. */
    val source: String = "app",
)

@Serializable
data class PracticeEntry(
    val timestamp: Long,
    val exerciseId: String,
    val title: String,
    val durationSec: Int,
    val completed: Boolean,
)
