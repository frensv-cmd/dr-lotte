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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import nl.drlotte.app.Nav
import nl.drlotte.app.content.Breathing
import nl.drlotte.app.data.Store
import nl.drlotte.app.ui.components.BreathingCircle
import nl.drlotte.app.ui.components.DisclaimerFooter
import nl.drlotte.app.ui.theme.Muted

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

/** "Ademen zonder stem": only the circle, as in Rustpunt 2.0. */
@Composable
fun BreathingScreen(patternId: String, nav: Nav) {
    val p = Breathing.byId(patternId) ?: return nav.pop()
    var cycles by remember { mutableIntStateOf(p.defaultCycles) }
    var running by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    if (running) KeepScreenOn()
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar("${p.title} · zonder stem", nav)
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            when {
                done -> {
                    Text("Klaar. Neem nog even de tijd om na te voelen.", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = { nav.pop() }) { Text("Terug") }
                }
                running -> BreathingCircle(p, cycles) {
                    Store.addPractice(p.id, p.title, (p.cycleSeconds * cycles).toInt(), true)
                    running = false; done = true
                }
                else -> {
                    Text("Adem mee met de cirkel. Laat je adem het werk doen.", style = MaterialTheme.typography.bodyLarge, color = Muted, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(24.dp))
                    Text("$cycles cycli · ongeveer ${"%.1f".format((p.cycleSeconds * cycles) / 60f)} min", style = MaterialTheme.typography.titleMedium)
                    Slider(cycles.toFloat(), { cycles = it.toInt() }, valueRange = 3f..15f, steps = 11)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { running = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Start") }
                }
            }
        }
        DisclaimerFooter()
    }
}
