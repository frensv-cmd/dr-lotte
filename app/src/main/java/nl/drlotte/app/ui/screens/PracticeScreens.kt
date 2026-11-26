package nl.drlotte.app.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import nl.drlotte.app.Nav
import nl.drlotte.app.content.Breathing
import nl.drlotte.app.content.Guided
import nl.drlotte.app.data.Store
import nl.drlotte.app.session.SessionService
import nl.drlotte.app.ui.components.BreathingCircle
import nl.drlotte.app.ui.components.DisclaimerFooter
import nl.drlotte.app.ui.components.SoftCard
import nl.drlotte.app.ui.theme.Muted
import nl.drlotte.app.ui.theme.Sage
import nl.drlotte.app.ui.theme.SageLight
import nl.drlotte.app.voice.Bell

@Composable
fun KeepScreenOn() {
    val act = LocalContext.current as? Activity
    DisposableEffect(Unit) {
        act?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { act?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

@Composable
fun BackBar(title: String, nav: Nav) {
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Terug") }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun BreathingScreen(patternId: String, nav: Nav) {
    val p = Breathing.byId(patternId) ?: return nav.pop()
    var cycles by remember { mutableIntStateOf(p.defaultCycles) }
    var running by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    if (running) KeepScreenOn()
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar(p.title, nav)
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            when {
                done -> {
                    Text("Klaar. Neem nog even de tijd om na te voelen.", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = { nav.pop() }) { Text("Terug naar vandaag") }
                }
                running -> BreathingCircle(p, cycles) {
                    Store.addPractice(p.id, p.title, (p.cycleSeconds * cycles).toInt(), true)
                    running = false; done = true
                }
                else -> {
                    Text(p.description, style = MaterialTheme.typography.bodyLarge, color = Muted, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(24.dp))
                    Text("$cycles cycli · ongeveer ${((p.cycleSeconds * cycles) / 60f).let { "%.1f".format(it) }} min", style = MaterialTheme.typography.titleMedium)
                    Slider(cycles.toFloat(), { cycles = it.toInt() }, valueRange = 3f..15f, steps = 11)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { running = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Start") }
                }
            }
        }
        DisclaimerFooter()
    }
}

@Composable
fun GuidedScreen(exerciseId: String, nav: Nav) {
    val e = Guided.byId(exerciseId) ?: return nav.pop()
    var step by remember { mutableIntStateOf(0) }
    val started = remember { System.currentTimeMillis() }
    val finished = step >= e.steps.size
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar(e.title, nav)
        Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.Center) {
            if (finished) {
                Text("Mooi dat je de tijd nam voor jezelf.", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(20.dp))
                Button(onClick = { nav.pop() }) { Text("Terug") }
            } else {
                Text("Stap ${step + 1} van ${e.steps.size}", color = Muted, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                SoftCard { Text(e.steps[step], style = MaterialTheme.typography.headlineSmall) }
                Spacer(Modifier.height(10.dp))
                Text("Neem er rustig de tijd voor. Ga verder wanneer je wil.", color = Muted)
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (step > 0) OutlinedButton(onClick = { step-- }) { Text("Vorige") }
                    Button(onClick = {
                        step++
                        if (step >= e.steps.size) Store.addPractice(e.id, e.title, ((System.currentTimeMillis() - started) / 1000).toInt(), true)
                    }) { Text(if (step == e.steps.lastIndex) "Afronden" else "Volgende") }
                }
            }
        }
        DisclaimerFooter()
    }
}

@Composable
fun SilentTimerScreen(nav: Nav) {
    var minutes by remember { mutableFloatStateOf(5f) }
    var endAt by remember { mutableLongStateOf(0L) }
    var left by remember { mutableLongStateOf(0L) }
    var done by remember { mutableStateOf(false) }
    if (endAt > 0) KeepScreenOn()
    LaunchedEffect(endAt) {
        if (endAt == 0L) return@LaunchedEffect
        while (true) {
            left = (endAt - System.currentTimeMillis()).coerceAtLeast(0)
            if (left == 0L) break
            delay(250)
        }
        Bell.ring()
        Store.addPractice("silent_timer", "Stille timer", (minutes * 60).toInt(), true)
        endAt = 0; done = true
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar("Stille timer", nav)
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            when {
                done -> {
                    Text("Klaar. Neem nog even de tijd om na te voelen.", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp)); Button(onClick = { nav.pop() }) { Text("Terug") }
                }
                endAt > 0 -> {
                    val total = minutes * 60_000
                    CircularProgressIndicator(
                        progress = { 1f - left / total }, modifier = Modifier.size(220.dp),
                        color = Sage, trackColor = SageLight, strokeWidth = 6.dp,
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(SessionService.mmss(left), style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(20.dp))
                    OutlinedButton(onClick = { endAt = 0 }) { Text("Stoppen") }
                }
                else -> {
                    Text("Een zachte klank geeft het einde aan.", color = Muted)
                    Spacer(Modifier.height(20.dp))
                    Text("${minutes.toInt()} minuten", style = MaterialTheme.typography.headlineSmall)
                    Slider(minutes, { minutes = it }, valueRange = 1f..30f, steps = 28)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { done = false; endAt = System.currentTimeMillis() + (minutes.toInt() * 60_000L) },
                        modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Start") }
                }
            }
        }
        DisclaimerFooter()
    }
}
