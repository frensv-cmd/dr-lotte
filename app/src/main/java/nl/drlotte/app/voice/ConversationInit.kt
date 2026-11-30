package nl.drlotte.app.voice

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import nl.drlotte.app.content.Suggestions
import nl.drlotte.app.data.AppData
import nl.drlotte.app.data.SessionMemory
import nl.drlotte.app.data.Store
import java.util.Calendar

/** Where the conversation was opened from; passed to the agent as {{entry_point}}. [exercise]: title, for a check-in after it. */
data class EntryPoint(val key: String, val exercise: String? = null)

/**
 * The first message on the ElevenLabs socket (same as web/src/voice/init.ts). The agent's own
 * first message is switched off: Lotte opens with her own words after [openingFor].
 */
fun initMessage(entry: EntryPoint, textOnly: Boolean, d: AppData, now: Long = System.currentTimeMillis()): JsonObject {
    val recent = d.moods.takeLast(3).joinToString(", ") { "${it.feeling} (${it.score}/10)" }.ifBlank { "onbekend" }
    val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
    return buildJsonObject {
        put("type", "conversation_initiation_client_data")
        putJsonObject("dynamic_variables") {
            put("user_name", d.userName.ifBlank { "daar" })
            put("time_of_day", Suggestions.timeOfDay(hour))
            put("recent_mood", recent)
            put("days_practiced", Store.daysPracticedLast7(d))
            put("last_exercise", d.practices.lastOrNull()?.title ?: "onbekend")
            put("entry_point", entry.key)
            put("sessions_done", d.practices.filter { it.completed }.groupingBy { it.exerciseId }.eachCount()
                .entries.joinToString(", ") { "${it.key}: ${it.value}x" }.ifBlank { "nog geen" })
            SessionMemory.variables(now).forEach { (k, v) -> put(k, v) }
        }
        putJsonObject("conversation_config_override") {
            putJsonObject("agent") { put("first_message", "") }
            if (textOnly) putJsonObject("conversation") { put("text_only", true) }
        }
    }
}

/** The opening request that goes with [initMessage]. */
fun openingFor(entry: EntryPoint, d: AppData, now: Long = System.currentTimeMillis()): String =
    SessionMemory.openingTrigger(entry.key, entry.exercise, SessionMemory.variables(now).getValue("laatste_sessie"), d.userName)
