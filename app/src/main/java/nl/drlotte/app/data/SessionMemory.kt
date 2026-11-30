package nl.drlotte.app.data

import android.content.Context
import android.content.SharedPreferences
import nl.drlotte.app.content.Suggestions
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Lotte's local session memory (same as web/src/data/memory.ts). After each conversation or
 * finished exercise the device keeps one short summary in SharedPreferences; the next
 * conversation passes it to the agent as {{laatste_sessie}} so she can open personally.
 */
object SessionMemory {
    const val SUMMARY_KEY = "last_session_summary"
    private const val FORM_KEY = "last_opening_form"
    const val FIRST_SESSION = "Dit is het allereerste gesprek met deze gebruiker."
    const val MAX_SUMMARY = 250
    private const val MAX_QUOTE = 90

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences("drlotte_memory", Context.MODE_PRIVATE)
    }

    private fun cal(now: Long) = Calendar.getInstance().apply { timeInMillis = now }

    fun momentVanDeDag(now: Long = System.currentTimeMillis()): String = Suggestions.timeOfDay(cal(now).get(Calendar.HOUR_OF_DAY))

    /** "30-11-2026 avond": date and part of the day, on the device's own clock. */
    fun dateLabel(at: Long): String {
        val c = cal(at)
        return String.format(Locale.ROOT, "%02d-%02d-%04d %s", c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR), momentVanDeDag(at))
    }

    // Words that carry no content on their own ("ja, graag", "oké, begin maar").
    private val FILLER = ("ja jaja jawel nee neen nou oké oke ok okay goed prima mooi fijn top super dank dankjewel dankje bedankt " +
        "je jij u wel graag hm hmm uh eh euh ehm mm oh ah hoi hallo hey hé dag doei tot ziens straks begin begint beginnen start " +
        "starten maar zeker klopt precies inderdaad even nog eens is dat het dit dus toch al zo en ook lekker gewoon ik we wij " +
        "laten gaan kunnen mag doen hoor hè joh").split(" ").toSet()

    /** The user's last 2 to 3 lines that say something, without app messages and filler. */
    fun meaningful(lines: List<String>): List<String> {
        val out = mutableListOf<String>()
        for (raw in lines) {
            val t = raw.replace(Regex("\\s+"), " ").trim()
            if (t.isEmpty() || Regex("^\\[.*]$").matches(t)) continue
            val words = t.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s'-]"), " ").split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty() || words.all { it in FILLER }) continue
            if (out.lastOrNull() != t) out += t
        }
        return out.takeLast(3)
    }

    private fun clip(t: String, n: Int) = if (t.length <= n) t else t.take(n - 1).trimEnd() + "…"

    /** "30-11-2026 avond · koos Boxademhaling · zei: "…" / "…"", at most 250 characters. */
    fun buildSummary(at: Long, activity: String, said: List<String>): String {
        val head = clip("${dateLabel(at)} · $activity", MAX_SUMMARY)
        fun make(qs: List<String>) = if (qs.isEmpty()) head else "$head · zei: " + qs.joinToString(" / ") { "\"$it\"" }
        var quotes = meaningful(said).map { clip(it, MAX_QUOTE) }
        while (quotes.size > 1 && make(quotes).length > MAX_SUMMARY) quotes = quotes.drop(1)
        if (quotes.size == 1 && make(quotes).length > MAX_SUMMARY) {
            val room = MAX_SUMMARY - make(listOf("")).length
            quotes = if (room >= 20) listOf(clip(quotes[0], room)) else emptyList()
        }
        return make(quotes)
    }

    fun loadSummary(): String? = prefs?.getString(SUMMARY_KEY, null)?.takeIf { it.isNotBlank() }
    fun saveSummary(summary: String) { prefs?.edit()?.putString(SUMMARY_KEY, summary)?.apply() }

    /** "gisteravond", "vorige week": so Lotte need not work out dates herself. */
    fun relativeLabel(summary: String, now: Long = System.currentTimeMillis()): String? {
        val m = Regex("^(\\d{2})-(\\d{2})-(\\d{4}) (ochtend|middag|avond|nacht)").find(summary) ?: return null
        val (d, mo, y, part) = m.destructured
        fun midnight(c: Calendar) = c.apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val then = midnight(Calendar.getInstance().apply { set(y.toInt(), mo.toInt() - 1, d.toInt()) })
        val today = midnight(cal(now))
        val days = ((today - then) / 86_400_000.0).roundToLong()
        return when {
            days < 0 -> null
            days == 0L -> when (part) {
                "nacht" -> if (momentVanDeDag(now) == "nacht") "eerder vannacht" else "afgelopen nacht"
                "ochtend" -> "vanochtend"
                "middag" -> "vanmiddag"
                else -> "eerder vanavond"
            }
            days == 1L -> if (part == "nacht") "afgelopen nacht" else "gister$part"
            days == 2L -> "eergisteren"
            days < 7 -> "$days dagen geleden"
            days < 14 -> "vorige week"
            days < 60 -> "${days / 7} weken geleden"
            else -> "een hele tijd geleden"
        }
    }

    /** {{laatste_sessie}} and {{moment_van_de_dag}} for the start of a conversation. */
    fun variables(now: Long = System.currentTimeMillis()): Map<String, String> {
        val s = loadSummary()
        val rel = s?.let { relativeLabel(it, now) }
        val laatste = when {
            s == null -> FIRST_SESSION
            rel != null -> s.replaceFirst(Regex("^(\\S+ \\S+)"), "$1 ($rel)")
            else -> s
        }
        return mapOf("laatste_sessie" to laatste, "moment_van_de_dag" to momentVanDeDag(now))
    }

    // ---- Saving ----------------------------------------------------------------------------

    /** What the user said in the conversation that started an exercise, kept until that exercise ends. */
    private var handoff: Pair<String, List<String>>? = null

    /**
     * A conversation ended. [chosenId]/[chosenTitle] is the exercise Lotte started, [after] the
     * exercise this was the check-in for. Nothing is saved when the user said nothing and no
     * exercise was chosen.
     */
    fun rememberConversation(said: List<String>, chosenId: String?, chosenTitle: String?, after: String?, now: Long = System.currentTimeMillis()) {
        handoff = chosenId?.let { it to said }
        if (chosenId == null && said.isEmpty()) return
        val activity = when {
            chosenId != null -> "koos ${chosenTitle ?: chosenId}"
            after != null -> "nagesprek na $after"
            else -> "gesprek"
        }
        saveSummary(buildSummary(now, activity, said))
    }

    /** A voice-guided exercise ran to the end. */
    fun rememberPractice(id: String, title: String, now: Long = System.currentTimeMillis()) {
        val said = handoff?.takeIf { it.first == id }?.second.orEmpty()
        handoff = null
        saveSummary(buildSummary(now, "$title afgerond", said))
    }

    // ---- Opening ---------------------------------------------------------------------------

    val OPENING_FORMS = listOf(
        "begin met een zachte begroeting die past bij het moment van de dag",
        "begin zonder begroeting, meteen met de inhoud",
        "begin met een korte uitnodiging om even te landen",
        "begin met de naam van de gebruiker",
    )

    /**
     * The app's first message to the agent. Lotte words the opening herself; the app only picks what
     * it is about and, at random, how it starts, never the same way twice in a row.
     */
    fun openingTrigger(entryKey: String, exercise: String?, laatsteSessie: String, userName: String, random: Random = Random.Default): String {
        val inhoud = when {
            entryKey == "uitleg_anapana" -> "vraag of je eerst kort mag uitleggen hoe Anapana werkt"
            exercise != null -> "heet de gebruiker welkom terug uit de oefening $exercise en vraag wat hij of zij nu opmerkt"
            laatsteSessie == FIRST_SESSION -> "dit is jullie eerste gesprek; stel je kort voor als Lotte en vraag hoe het gaat"
            else -> "knoop kort aan bij de laatste sessie en vraag hoe het daar nu mee gaat"
        }
        val last = prefs?.getInt(FORM_KEY, -1) ?: -1
        val options = OPENING_FORMS.indices.filter { i ->
            i != last && !(i == 3 && userName.isBlank()) && !(i == 0 && exercise != null)
        }
        val form = options[random.nextInt(options.size)]
        prefs?.edit()?.putInt(FORM_KEY, form)?.apply()
        return "[gesprek gestart. Inhoud: $inhoud. Vorm: ${OPENING_FORMS[form]}.]"
    }
}
