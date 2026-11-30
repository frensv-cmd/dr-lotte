package nl.drlotte.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.drlotte.app.Nav
import nl.drlotte.app.R
import nl.drlotte.app.content.Kind
import nl.drlotte.app.content.Programs
import nl.drlotte.app.content.Suggestions
import nl.drlotte.app.content.Target
import nl.drlotte.app.content.Vipassana
import nl.drlotte.app.data.AppData
import nl.drlotte.app.data.Store
import nl.drlotte.app.ui.Entries
import nl.drlotte.app.ui.Screen
import nl.drlotte.app.ui.Tab
import nl.drlotte.app.ui.components.UpdateBanner
import nl.drlotte.app.ui.components.Chip
import nl.drlotte.app.ui.components.DisclaimerFooter
import nl.drlotte.app.ui.components.ListRow
import nl.drlotte.app.ui.components.LotteFace
import nl.drlotte.app.ui.components.SectionTitle
import nl.drlotte.app.ui.components.SoftCard
import nl.drlotte.app.ui.theme.Muted
import nl.drlotte.app.ui.theme.V2
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun OnboardingScreen() {
    var name by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
    ) {
        LotteFace(96.dp, withSun = true)
        Spacer(Modifier.height(16.dp))
        Text("Dag, ik ben Lotte", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            "Ik neem je bij de hand. Je mag je ogen sluiten: ik begeleid elke oefening met mijn stem, van ademhaling tot stille meditatie. Bij een nieuwe oefening leg ik eerst uit waarom we ze doen.",
            style = MaterialTheme.typography.bodyLarge, color = Muted,
        )
        Spacer(Modifier.height(28.dp))
        Text("Hoe mag ik je noemen?", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            name, { name = it }, label = { Text("Je voornaam") }, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { Store.update { it.copy(userName = name.trim(), onboarded = true) } },
            modifier = Modifier.fillMaxWidth().height(54.dp),
        ) { Text("Maak kennis met Dr. Lotte") }
        Spacer(Modifier.height(24.dp))
        DisclaimerFooter()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(tab: Tab, nav: Nav) {
    val data by Store.data.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dr. Lotte", style = MaterialTheme.typography.titleLarge) },
                actions = { IconButton(onClick = { nav.push(Screen.Settings) }) { Icon(Icons.Default.Settings, "Instellingen") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Column {
                DisclaimerFooter(Modifier.padding(top = 2.dp))
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = t == tab, onClick = { nav.tab(t) },
                            icon = {
                                when (t) {
                                    Tab.TODAY -> Icon(Icons.Default.Home, null)
                                    Tab.PRACTICE -> Icon(Icons.Default.Favorite, null)
                                    Tab.VIPASSANA -> Icon(painterResource(R.drawable.ic_stat_lotte), null)
                                    Tab.JOURNAL -> Icon(Icons.Default.DateRange, null)
                                }
                            },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        Column(Modifier.padding(pad)) {
            UpdateBanner()
            val mod = Modifier.weight(1f)
            when (tab) {
                Tab.TODAY -> TodayTab(data, nav, mod)
                Tab.PRACTICE -> PracticeTab(nav, mod)
                Tab.VIPASSANA -> VipassanaTab(data, nav, mod)
                Tab.JOURNAL -> JournalTab(data, mod)
            }
        }
    }
}

private fun open(nav: Nav, t: Target) = when (t) {
    is Target.Guided -> nav.push(Screen.Session(t.id))
    is Target.Breath -> nav.push(Screen.Session(t.id))
    is Target.Vipassana -> nav.push(Screen.Session(t.id))
}

@Composable
private fun TodayTab(data: AppData, nav: Nav, modifier: Modifier) {
    var checkIn by remember { mutableStateOf(false) }
    val s = Suggestions.forNow()
    val days = Store.daysPracticedLast7(data)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text(
                "${Suggestions.greeting()}${if (data.userName.isBlank()) "" else ", ${data.userName}"}",
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        item {
            SoftCard(container = V2.Blue) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Praat met Dr. Lotte", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Sluit je ogen. Ze vraagt hoe het gaat, kiest samen met jou een oefening en begeleidt je met haar stem.",
                                color = Color.White.copy(alpha = 0.9f),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        LotteFace(72.dp, withSun = true)
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { nav.push(Screen.Conversation(Entries.home)) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = V2.Blue),
                    ) { Text("Start met Dr. Lotte") }
                }
            }
        }
        item {
            SoftCard(onClick = { open(nav, s.target) }, container = MaterialTheme.colorScheme.tertiaryContainer) {
                Column {
                    Text(s.moment.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    Text(s.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(Modifier.height(4.dp))
                    Text(s.text, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f))
                }
            }
        }
        item {
            SoftCard {
                Column {
                    Text("Jouw week", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when (days) {
                            0 -> "Nog geen oefening de afgelopen zeven dagen. Elk moment is een goed moment om te beginnen."
                            1 -> "Eén dag geoefend de afgelopen week. Mooi begin."
                            else -> "$days dagen geoefend de afgelopen week. Vriendelijk volgehouden."
                        },
                        color = Muted,
                    )
                    WeekDots(data)
                }
            }
        }
        item {
            SoftCard {
                Column {
                    val last = data.moods.lastOrNull()
                    Text("Hoe voel je je nu?", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (last == null) "Even stilstaan bij hoe het met je gaat. Zonder oordeel: elk gevoel mag er zijn."
                        else "Laatste check-in: ${last.feeling} (${last.score}/10), ${fmtDay(last.timestamp)}",
                        color = Muted,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { checkIn = true }) { Text("Check-in") }
                }
            }
        }
    }
    if (checkIn) CheckInDialog(onDismiss = { checkIn = false })
}

@Composable
private fun WeekDots(data: AppData) {
    val dayMs = 24 * 3600 * 1000L
    val now = System.currentTimeMillis()
    val practiced = data.practices.map { Store.dayKey(it.timestamp) }.toSet()
    val short = arrayOf("zo", "ma", "di", "wo", "do", "vr", "za")
    val on = MaterialTheme.colorScheme.secondary
    val off = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        for (i in 6 downTo 0) {
            val ts = now - i * dayMs
            val did = Store.dayKey(ts) in practiced
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(22.dp)) {
                    if (did) drawCircle(on) else drawCircle(off, style = Stroke(width = 2.dp.toPx()))
                }
                val dow = Calendar.getInstance().apply { timeInMillis = ts }.get(Calendar.DAY_OF_WEEK)
                Text(short[dow - 1], style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
    }
}

@Composable
private fun PracticeTab(nav: Nav, modifier: Modifier) {
    val ctx = LocalContext.current
    val programs = remember { Programs.all(ctx) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Oefenen", style = MaterialTheme.typography.headlineMedium) }
        item { Text("Elke oefening begeleidt Dr. Lotte met haar stem. Je mag je ogen sluiten.", color = Muted) }
        for ((kind, title) in listOf(Kind.BREATH to "Ademhaling", Kind.GUIDED to "Korte oefeningen", Kind.SILENT to "Stilte")) {
            item { SectionTitle(title, Modifier.padding(top = 8.dp)) }
            items(programs.filter { it.kind == kind }, key = { it.id }) { p ->
                ListRow(p.title, p.description, "${p.minutes} min") { nav.push(Screen.Session(p.id)) }
            }
        }
    }
}

@Composable
private fun VipassanaTab(data: AppData, nav: Nav, modifier: Modifier) {
    val ctx = LocalContext.current
    val file = remember { Vipassana.load(ctx) }
    val cat = file.category
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column {
                Text(cat.title, style = MaterialTheme.typography.headlineMedium)
                Text(cat.subtitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(6.dp))
                Text(cat.description, color = Muted)
            }
        }
        if (cat.uiSettings.showBeginnerGuideBanner) item {
            SoftCard(container = MaterialTheme.colorScheme.tertiaryContainer, onClick = {
                Store.update { it.copy(seenAnapanaGuide = true) }
                nav.push(Screen.Conversation(Entries.anapanaGuide))
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LotteFace(44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(if (data.seenAnapanaGuide) "Nog eens uitleg nodig?" else "Eerste keer Anapana?",
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Text("Laat Dr. Lotte het uitleggen", color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f))
                    }
                }
            }
        }
        items(file.exercises, key = { it.id }) { ex ->
            SoftCard(onClick = { nav.push(Screen.Session(ex.id)) }) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ex.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("${ex.durationMinutes} min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(Vipassana.levelLabel(ex.level), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(4.dp))
                    Text(ex.summary, color = Muted)
                }
            }
        }
        item {
            Column(Modifier.padding(top = 6.dp)) {
                Text(
                    "Alleen Anapana en Metta, zoals het VRI ze openbaar aanbiedt. De volledige Vipassana-techniek leer je enkel tijdens een begeleide 10-daagse cursus.",
                    style = MaterialTheme.typography.bodySmall, color = Muted,
                )
                Spacer(Modifier.height(6.dp))
                Text(cat.traditionReference.note, style = MaterialTheme.typography.bodySmall, color = Muted)
                TextButton(onClick = {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(cat.traditionReference.url))) }
                }) { Text("Bron: ${cat.traditionReference.source}") }
            }
        }
    }
}

@Composable
private fun JournalTab(data: AppData, modifier: Modifier) {
    var checkIn by remember { mutableStateOf(false) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Dagboek", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                Button(onClick = { checkIn = true }) { Text("Check-in") }
            }
        }
        item {
            SoftCard {
                Column {
                    Text("Stemming", style = MaterialTheme.typography.titleMedium)
                    if (data.moods.size < 2) Text("Na een paar check-ins zie je hier hoe je stemming beweegt.", color = Muted)
                    else MoodChart(data.moods.takeLast(20).map { it.score })
                }
            }
        }
        item { SectionTitle("Eerdere check-ins") }
        if (data.moods.isEmpty()) item {
            Text("Nog niets genoteerd. Ook Dr. Lotte noteert je check-ins tijdens een gesprek.", color = Muted)
        }
        items(data.moods.asReversed(), key = { it.timestamp }) { m ->
            SoftCard {
                Column {
                    Row {
                        Text("${m.feeling} · ${m.score}/10", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(fmtDay(m.timestamp), style = MaterialTheme.typography.labelSmall, color = Muted)
                    }
                    if (m.note.isNotBlank()) Text(m.note, color = Muted)
                    if (m.source == "lotte") Text("via Dr. Lotte", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
        if (data.practices.isNotEmpty()) {
            item { SectionTitle("Geoefend", Modifier.padding(top = 8.dp)) }
            items(data.practices.asReversed().take(30), key = { "p${it.timestamp}" }) { p ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
                    Text(p.title + if (!p.completed) " (gestopt)" else "", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(fmtDay(p.timestamp), style = MaterialTheme.typography.labelSmall, color = Muted)
                }
            }
        }
    }
    if (checkIn) CheckInDialog(onDismiss = { checkIn = false })
}

@Composable
private fun MoodChart(scores: List<Int>) {
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(120.dp).padding(top = 12.dp)) {
        val w = size.width; val h = size.height
        val step = if (scores.size > 1) w / (scores.size - 1) else w
        fun pt(i: Int) = Offset(i * step, h - (scores[i] - 1) / 9f * h)
        for (g in listOf(1, 5, 10)) {
            val y = h - (g - 1) / 9f * h
            drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        val path = Path().apply { moveTo(pt(0).x, pt(0).y); for (i in 1 until scores.size) lineTo(pt(i).x, pt(i).y) }
        drawPath(path, line, style = Stroke(width = 3.dp.toPx()))
        scores.indices.forEach { drawCircle(line, 4.dp.toPx(), pt(it)) }
    }
}

fun fmtDay(ts: Long): String = SimpleDateFormat("d MMM, HH:mm", Locale.forLanguageTag("nl")).format(Date(ts))

@Composable
fun CheckInDialog(onDismiss: () -> Unit) {
    var score by remember { mutableStateOf(6f) }
    var feeling by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    val feelings = listOf("kalm", "moe", "onrustig", "gespannen", "content", "blij", "verdrietig", "dankbaar")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (saved) "Bewaard" else "Hoe voel je je nu?") },
        text = {
            if (saved) Text("Dank je om even stil te staan.")
            else Column {
                Text("Alles wat je voelt, mag er zijn.", color = Muted)
                Spacer(Modifier.height(10.dp))
                Text("${score.toInt()} / 10", style = MaterialTheme.typography.titleMedium)
                Slider(score, { score = it }, valueRange = 1f..10f, steps = 8)
                FlowRow { feelings.forEach { f -> Chip(f, feeling == f) { feeling = f } } }
                OutlinedTextField(feeling, { feeling = it }, label = { Text("Gevoel in één woord") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(note, { note = it }, label = { Text("Wat speelt er? (optioneel)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            if (saved) TextButton(onClick = onDismiss) { Text("Sluiten") }
            else TextButton(enabled = feeling.isNotBlank(), onClick = { Store.addMood(score.toInt(), feeling, note); saved = true }) { Text("Bewaren") }
        },
        dismissButton = { if (!saved) TextButton(onClick = onDismiss) { Text("Annuleren") } },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
