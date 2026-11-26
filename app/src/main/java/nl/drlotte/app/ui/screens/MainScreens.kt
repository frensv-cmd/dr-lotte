package nl.drlotte.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.drlotte.app.Nav
import nl.drlotte.app.R
import nl.drlotte.app.content.Breathing
import nl.drlotte.app.content.Guided
import nl.drlotte.app.content.Suggestions
import nl.drlotte.app.content.Target
import nl.drlotte.app.content.Vipassana
import nl.drlotte.app.data.AppData
import nl.drlotte.app.data.Store
import nl.drlotte.app.ui.Entries
import nl.drlotte.app.ui.Screen
import nl.drlotte.app.ui.Tab
import nl.drlotte.app.ui.components.DisclaimerFooter
import nl.drlotte.app.ui.components.ListRow
import nl.drlotte.app.ui.components.SectionTitle
import nl.drlotte.app.ui.components.SoftCard
import nl.drlotte.app.ui.theme.Clay
import nl.drlotte.app.ui.theme.Muted
import nl.drlotte.app.ui.theme.Sage
import nl.drlotte.app.ui.theme.SageLight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OnboardingScreen() {
    var name by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Dag, ik ben Dr. Lotte", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            "In Dr. Lotte oefen je ademhaling en aandacht met mij. Ik luister, stel voor wat bij jouw moment past en begeleid je stap voor stap. Nieuw: stille Anapana- en Metta-meditaties, volledig in het Nederlands.",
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
            modifier = Modifier.fillMaxWidth().height(52.dp),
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
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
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
                            colors = NavigationBarItemDefaults.colors(indicatorColor = SageLight),
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        val mod = Modifier.padding(pad)
        when (tab) {
            Tab.TODAY -> TodayTab(data, nav, mod)
            Tab.PRACTICE -> PracticeTab(nav, mod)
            Tab.VIPASSANA -> VipassanaTab(data, nav, mod)
            Tab.JOURNAL -> JournalTab(data, mod)
        }
    }
}

private fun open(nav: Nav, t: Target) = when (t) {
    is Target.Guided -> nav.push(Screen.Guided(t.id))
    is Target.Breath -> nav.push(Screen.Breathing(t.id))
    is Target.Vipassana -> nav.tab(Tab.VIPASSANA)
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
            SoftCard(container = Sage) {
                Column {
                    Text("Praat met Dr. Lotte", style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Ze vraagt hoe het met je gaat en zoekt samen met jou een oefening die past.",
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f),
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { nav.push(Screen.Conversation(Entries.home)) },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color.White, contentColor = Sage),
                    ) { Text("Start met Dr. Lotte") }
                }
            }
        }
        item {
            SoftCard(onClick = { open(nav, s.target) }) {
                Column {
                    Text(s.moment.uppercase(), style = MaterialTheme.typography.labelMedium, color = Clay)
                    Text(s.title, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(s.text, color = Muted)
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
    val short = arrayOf("zo", "ma", "di", "wo", "do", "vr", "za") // Calendar.DAY_OF_WEEK - 1
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        for (i in 6 downTo 0) {
            val ts = now - i * dayMs
            val on = Store.dayKey(ts) in practiced
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(22.dp)) {
                    if (on) drawCircle(Sage) else drawCircle(SageLight, style = Stroke(width = 2.dp.toPx()))
                }
                val dow = java.util.Calendar.getInstance().apply { timeInMillis = ts }.get(java.util.Calendar.DAY_OF_WEEK)
                Text(short[dow - 1], style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
    }
}

@Composable
private fun PracticeTab(nav: Nav, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Ademhaling", style = MaterialTheme.typography.headlineMedium) }
        item { Text("Adem mee met de cirkel. Laat je adem het werk doen.", color = Muted) }
        items(Breathing.patterns, key = { it.id }) { p ->
            val secs = (p.cycleSeconds * p.defaultCycles).toInt()
            ListRow(p.title, p.description, "${(secs + 30) / 60} min") { nav.push(Screen.Breathing(p.id)) }
        }
        item { SectionTitle("Korte oefeningen", Modifier.padding(top = 12.dp)) }
        items(Guided.exercises, key = { it.id }) { e ->
            ListRow(e.title, e.description, "${e.minutes} min") { nav.push(Screen.Guided(e.id)) }
        }
        item { SectionTitle("Stilte", Modifier.padding(top = 12.dp)) }
        item { ListRow("Stille timer", "Zitten in stilte, met een zachte klank aan het einde.", null) { nav.push(Screen.Silent) } }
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
                Text(cat.subtitle, style = MaterialTheme.typography.titleSmall, color = Clay)
                Spacer(Modifier.height(6.dp))
                Text(cat.description, color = Muted)
            }
        }
        if (cat.uiSettings.showBeginnerGuideBanner) item {
            SoftCard(container = MaterialTheme.colorScheme.secondaryContainer, onClick = {
                Store.update { it.copy(seenAnapanaGuide = true) }
                nav.push(Screen.Conversation(Entries.anapanaGuide(data.userName)))
            }) {
                Column {
                    Text(
                        if (data.seenAnapanaGuide) "Nog eens uitleg nodig?" else "Eerste keer Anapana?",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text("Laat Dr. Lotte het uitleggen", color = Muted)
                }
            }
        }
        items(file.exercises, key = { it.id }) { ex ->
            SoftCard(onClick = { nav.push(Screen.Session(ex.id)) }) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ex.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("${ex.durationMinutes} min", style = MaterialTheme.typography.labelMedium, color = Sage)
                    }
                    Text(Vipassana.levelLabel(ex.level), style = MaterialTheme.typography.labelSmall, color = Clay)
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
                    if (m.source == "lotte") Text("via Dr. Lotte", style = MaterialTheme.typography.labelSmall, color = Clay)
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
    Canvas(Modifier.fillMaxWidth().height(120.dp).padding(top = 12.dp)) {
        val w = size.width; val h = size.height
        val step = if (scores.size > 1) w / (scores.size - 1) else w
        fun pt(i: Int) = Offset(i * step, h - (scores[i] - 1) / 9f * h)
        for (g in listOf(1, 5, 10)) {
            val y = h - (g - 1) / 9f * h
            drawLine(SageLight, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        val path = Path().apply { moveTo(pt(0).x, pt(0).y); for (i in 1 until scores.size) lineTo(pt(i).x, pt(i).y) }
        drawPath(path, Sage, style = Stroke(width = 3.dp.toPx()))
        scores.indices.forEach { drawCircle(Sage, 4.dp.toPx(), pt(it)) }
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
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (saved) "Bewaard" else "Hoe voel je je nu?") },
        text = {
            if (saved) Text("Dank je om even stil te staan.")
            else Column {
                Text("Alles wat je voelt, mag er zijn.", color = Muted)
                Spacer(Modifier.height(10.dp))
                Text("${score.toInt()} / 10", style = MaterialTheme.typography.titleMedium)
                androidx.compose.material3.Slider(score, { score = it }, valueRange = 1f..10f, steps = 8)
                androidx.compose.foundation.layout.FlowRow {
                    feelings.forEach { f -> nl.drlotte.app.ui.components.Chip(f, feeling == f) { feeling = f } }
                }
                OutlinedTextField(feeling, { feeling = it }, label = { Text("Gevoel in één woord") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(note, { note = it }, label = { Text("Wat speelt er? (optioneel)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            if (saved) TextButton(onClick = onDismiss) { Text("Sluiten") }
            else TextButton(enabled = feeling.isNotBlank(), onClick = {
                Store.addMood(score.toInt(), feeling, note); saved = true
            }) { Text("Bewaren") }
        },
        dismissButton = { if (!saved) TextButton(onClick = onDismiss) { Text("Annuleren") } },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

