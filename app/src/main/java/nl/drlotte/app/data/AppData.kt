package nl.drlotte.app.data

import kotlinx.serialization.Serializable

/** Agent on ElevenLabs that speaks as Dr. Lotte (v3 prompt incl. Anapana/Metta rules). */
const val DEFAULT_AGENT_ID = "agent_7401m8cjtjfye7z85jfzvmekh0ck"

@Serializable
data class AppData(
    val schemaVersion: Int = 4,
    val userName: String = "",
    val onboarded: Boolean = false,
    val moods: List<MoodEntry> = emptyList(),
    val practices: List<PracticeEntry> = emptyList(),
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val agentId: String = DEFAULT_AGENT_ID,
    val apiKey: String = "",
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
