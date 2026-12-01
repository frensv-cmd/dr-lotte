package nl.drlotte.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Calendar

/**
 * Local, private storage in drlotte.json (the v2 app used rustpunt.json inside its own
 * sandbox, which a different application id cannot read).
 */
object Store {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }
    private lateinit var file: File
    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data.asStateFlow()

    fun init(context: Context) {
        if (::file.isInitialized) return
        file = File(context.filesDir, "drlotte.json")
        _data.value = load(file)
    }

    /** Keys that older versions stored but that are no longer settings (the voice agent is fixed now). */
    private val LEGACY_KEYS = listOf("agentId", "apiKey")

    /** Reads [f]; a file that still holds [LEGACY_KEYS] is written back without them. */
    internal fun load(f: File): AppData {
        val raw = runCatching { if (f.exists()) f.readText() else null }.getOrNull() ?: return AppData()
        val d = runCatching { json.decodeFromString(AppData.serializer(), raw) }.getOrNull() ?: return AppData()
        if (LEGACY_KEYS.any { "\"$it\"" in raw }) runCatching { write(f, d) }
        return d
    }

    fun update(block: (AppData) -> AppData) {
        _data.update(block)
        persist(_data.value)
    }

    private fun persist(d: AppData) = write(file, d)

    @Synchronized
    private fun write(f: File, d: AppData) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(json.encodeToString(AppData.serializer(), d))
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    fun addMood(score: Int, feeling: String, note: String = "", source: String = "app") = update {
        it.copy(moods = it.moods + MoodEntry(System.currentTimeMillis(), score.coerceIn(1, 10), feeling.trim(), note.trim(), source))
    }

    fun addPractice(id: String, title: String, durationSec: Int, completed: Boolean) = update {
        it.copy(practices = it.practices + PracticeEntry(System.currentTimeMillis(), id, title, durationSec, completed))
    }

    /** Finished sessions of one exercise; drives the purpose explanation and reminders. */
    fun completedCount(id: String, d: AppData = data.value): Int = d.practices.count { it.exerciseId == id && it.completed }

    fun daysPracticedLast7(d: AppData = data.value): Int {
        val since = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
        return d.practices.filter { it.timestamp >= since }.map { dayKey(it.timestamp) }.toSet().size
    }

    fun practicedToday(d: AppData = data.value): Boolean {
        val today = dayKey(System.currentTimeMillis())
        return d.practices.any { dayKey(it.timestamp) == today }
    }

    fun dayKey(ts: Long): Int {
        val c = Calendar.getInstance().apply { timeInMillis = ts }
        return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
    }
}
