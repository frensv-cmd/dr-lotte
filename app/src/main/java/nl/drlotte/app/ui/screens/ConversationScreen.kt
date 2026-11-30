package nl.drlotte.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import nl.drlotte.app.Nav
import nl.drlotte.app.content.Breathing
import nl.drlotte.app.content.Guided
import nl.drlotte.app.content.Programs
import nl.drlotte.app.data.Store
import nl.drlotte.app.session.SessionController
import nl.drlotte.app.session.SessionService
import nl.drlotte.app.ui.Screen
import nl.drlotte.app.ui.components.BreathingCircle
import nl.drlotte.app.ui.components.DisclaimerFooter
import nl.drlotte.app.ui.components.LotteFace
import nl.drlotte.app.ui.components.SoftCard
import nl.drlotte.app.ui.theme.Muted
import nl.drlotte.app.voice.Bell
import nl.drlotte.app.voice.EntryPoint
import nl.drlotte.app.voice.LotteConversation
import nl.drlotte.app.voice.Overlay
import nl.drlotte.app.voice.Talk

@Composable
fun ConversationScreen(entry: EntryPoint, nav: Nav) {
    val ctx = LocalContext.current
    val data by Store.data.collectAsStateWithLifecycle()
    var typing by remember { mutableStateOf(false) }
    var micAllowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    // With the microphone already allowed, go straight into the spoken conversation (eyes closed).
    var started by remember { mutableStateOf(micAllowed) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> micAllowed = ok; if (!ok) typing = true; started = true }

    if (!started) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.Center) {
            LotteFace(96.dp, withSun = true)
            Spacer(Modifier.height(16.dp))
            Text("Gesprek met Dr. Lotte", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "Om met Dr. Lotte te praten heeft de app je microfoon nodig. Daarna gaat alles met je stem: je mag je ogen sluiten.",
                color = Muted,
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ik gebruik een koptelefoon", style = MaterialTheme.typography.titleSmall)
                    Text("Dan kan je Dr. Lotte altijd onderbreken.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                Switch(data.headphones, { v -> Store.update { it.copy(headphones = v) } })
            }
            Spacer(Modifier.height(24.dp))
            Button(onClick = { typing = false; askMic.launch(Manifest.permission.RECORD_AUDIO) },
                modifier = Modifier.fillMaxWidth().height(54.dp)) { Text("Microfoon toestaan en beginnen") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { typing = true; started = true }, modifier = Modifier.fillMaxWidth()) { Text("Typen in plaats van spreken") }
            TextButton(onClick = { nav.pop() }) { Text("Terug") }
            Spacer(Modifier.height(16.dp))
            DisclaimerFooter()
        }
        return
    }

    val programs = remember { Programs.all(ctx).associate { it.id to it.title } }
    val convo = remember { LotteConversation(entry, textOnly = typing, programs = programs) }
    DisposableEffect(convo) { convo.start(); onDispose { convo.stop() } }
    val st by convo.state.collectAsStateWithLifecycle()
    KeepScreenOn()

    // Dr. Lotte started an exercise: hand over to the voice-guided session.
    LaunchedEffect(st.launch) {
        val l = st.launch ?: return@LaunchedEffect
        convo.stop()
        SessionController.start(ctx, l.programId, cycles = l.cycles, minutes = l.minutes, handsFree = true)
        nav.replace(Screen.Session(l.programId, autoStart = true))
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Dr. Lotte", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(start = 8.dp))
            TextButton(onClick = { convo.stop(); nav.pop() }) { Text("Gesprek beëindigen") }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            when (val ov = st.overlay) {
                null -> Orb(st.status)
                is Overlay.Breath -> OverlayCard(onClose = convo::closeOverlay) {
                    val p = Breathing.byId(ov.patternId)!!
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(p.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        BreathingCircle(p, ov.cycles, size = 200.dp, onFinished = convo::breathingFinished)
                    }
                }
                is Overlay.Steps -> OverlayCard(onClose = convo::closeOverlay) {
                    val e = Guided.byId(ov.exerciseId)!!
                    Column {
                        Text(e.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        e.steps.forEachIndexed { i, s ->
                            val current = i + 1 == ov.step
                            Text("${i + 1}. $s",
                                color = if (current) MaterialTheme.colorScheme.onSurface else Muted.copy(alpha = 0.7f),
                                style = if (current) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 3.dp))
                        }
                    }
                }
                is Overlay.Silent -> OverlayCard(onClose = convo::closeOverlay) {
                    var left by remember(ov) { mutableLongStateOf((ov.minutes * 60_000).toLong()) }
                    LaunchedEffect(ov) {
                        val end = ov.startedAt + (ov.minutes * 60_000).toLong()
                        while (System.currentTimeMillis() < end) { left = end - System.currentTimeMillis(); delay(250) }
                        Bell.ring(); convo.silentTimerFinished()
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(ov.label, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(SessionService.mmss(left), style = MaterialTheme.typography.headlineMedium)
                        Text("Een zachte klank geeft het einde aan.", color = Muted)
                    }
                }
            }
        }
        val list = rememberLazyListState()
        LaunchedEffect(st.lines.size) { if (st.lines.isNotEmpty()) list.animateScrollToItem(st.lines.lastIndex) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(st.lines) { l ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (l.fromLotte) Arrangement.Start else Arrangement.End) {
                    Text(
                        l.text,
                        modifier = Modifier.widthIn(max = 300.dp)
                            .background(
                                if (l.fromLotte) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer,
                                RoundedCornerShape(18.dp),
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (st.status == Talk.ERROR) item {
                Text(st.error ?: "Er ging iets mis.", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            if (st.status == Talk.ENDED) item {
                Text("Het gesprek is afgelopen.", color = Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        if (typing && (st.status == Talk.LISTENING || st.status == Talk.SPEAKING)) {
            var text by remember { mutableStateOf("") }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(text, { text = it }, placeholder = { Text("Schrijf iets aan Dr. Lotte") }, modifier = Modifier.weight(1f))
                IconButton(onClick = { convo.sendText(text.trim()); text = "" }, enabled = text.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Verstuur")
                }
            }
        }
        DisclaimerFooter()
    }
}

@Composable
private fun OverlayCard(onClose: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.padding(horizontal = 16.dp)) {
        SoftCard { Box(Modifier.fillMaxWidth()) { content() } }
        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd)) { Icon(Icons.Default.Close, "Oefening sluiten") }
    }
}

@Composable
private fun Orb(status: Talk) {
    val t = rememberInfiniteTransition(label = "orb")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(if (status == Talk.SPEAKING) 700 else 2600), RepeatMode.Reverse), label = "p")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LotteFace(170.dp, breath = if (status == Talk.LISTENING || status == Talk.SPEAKING) pulse else 0f, talking = status == Talk.SPEAKING)
        Spacer(Modifier.height(8.dp))
        Text(
            when (status) {
                Talk.CONNECTING -> "Dr. Lotte komt eraan"
                Talk.LISTENING -> "Dr. Lotte luistert"
                Talk.SPEAKING -> "Dr. Lotte spreekt"
                Talk.ENDED -> "Dr. Lotte is even stil"
                Talk.ERROR -> "Geen verbinding"
            },
            color = Muted,
        )
    }
}
