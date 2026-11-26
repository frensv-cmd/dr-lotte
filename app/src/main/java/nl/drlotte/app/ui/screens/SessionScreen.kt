package nl.drlotte.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import nl.drlotte.app.Nav
import nl.drlotte.app.content.Breathing
import nl.drlotte.app.content.Kind
import nl.drlotte.app.content.Programs
import nl.drlotte.app.content.Purpose
import nl.drlotte.app.data.Store
import nl.drlotte.app.session.Phase
import nl.drlotte.app.session.SessionController
import nl.drlotte.app.session.SessionService
import nl.drlotte.app.session.SessionUiState
import nl.drlotte.app.ui.Entries
import nl.drlotte.app.ui.Screen
import nl.drlotte.app.ui.components.DisclaimerFooter
import nl.drlotte.app.ui.components.LotteFace
import nl.drlotte.app.ui.components.SoftCard
import nl.drlotte.app.ui.components.SyncedBreathCircle
import nl.drlotte.app.ui.theme.Muted
import nl.drlotte.app.ui.theme.Night
import nl.drlotte.app.ui.theme.V2

/** Every exercise: a calm preview, then Dr. Lotte guides it by voice in a dark, low-stimulus view. */
@Composable
fun SessionScreen(exerciseId: String, autoStart: Boolean, nav: Nav) {
    val ctx = LocalContext.current
    val program = remember { Programs.byId(ctx, exerciseId) } ?: return nav.pop()
    val st by SessionController.state.collectAsStateWithLifecycle()
    val data by Store.data.collectAsStateWithLifecycle()
    val mine = st.exerciseId == program.id
    val pattern = Breathing.byId(program.id)
    var cycles by remember { mutableIntStateOf(pattern?.defaultCycles ?: 0) }
    var minutes by remember { mutableIntStateOf(5) }
    val done = Store.completedCount(program.id, data)
    val purpose = Programs.purposeFor(done)

    fun go() = SessionController.start(
        ctx, program.id,
        cycles = pattern?.let { cycles }, minutes = minutes.takeIf { program.kind == Kind.SILENT }, handsFree = autoStart,
    )
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { go() }
    fun start() {
        if (Build.VERSION.SDK_INT >= 33 && !autoStart) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) else go()
    }
    // autoStart: the session was already started by Dr. Lotte from the conversation.

    when {
        mine && st.active -> PracticeView(st, onPause = { SessionController.pause(ctx) },
            onResume = { SessionController.resume(ctx) }, onStop = { SessionController.stop(ctx) })
        mine && st.phase == Phase.COMPLETED -> Completed(st, program.title, data.autoCheckIn, nav)
        autoStart -> Box(Modifier.fillMaxSize().background(Night.bg))
        else -> Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            BackBar(program.title, nav)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LotteFace(56.dp, withSun = true)
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text(program.kind.label, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
                        Text("Dr. Lotte begeleidt je met haar stem", color = Muted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(program.description, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(14.dp))
                SoftCard(container = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        when (purpose) {
                            Purpose.FULL -> "Eerste keer: Dr. Lotte legt eerst uit wat het doel van deze oefening is."
                            Purpose.REMINDER -> "Je deed deze oefening al $done keer. Dr. Lotte herinnert je vandaag kort aan het doel."
                            Purpose.NONE -> "Je deed deze oefening al $done keer. Na elke vijf sessies herinnert Dr. Lotte je aan het doel."
                        },
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Spacer(Modifier.height(14.dp))
                if (pattern != null) {
                    Text("$cycles ademhalingen · ongeveer ${((pattern.cycleSeconds * cycles) / 60f + 1).toInt()} min", style = MaterialTheme.typography.titleMedium)
                    Slider(cycles.toFloat(), { cycles = it.toInt() }, valueRange = 3f..15f, steps = 11)
                }
                if (program.kind == Kind.SILENT) {
                    Text("$minutes minuten stilte", style = MaterialTheme.typography.titleMedium)
                    Slider(minutes.toFloat(), { minutes = it.toInt() }, valueRange = 1f..30f, steps = 28)
                }
                SoftCard {
                    Column {
                        Text("Sluit gerust je ogen", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Je hoeft niet naar het scherm te kijken. Dr. Lotte zegt telkens wat je doet, en laat stiltes waar dat hoort. Je mag je scherm vergrendelen: de begeleiding loopt door.",
                            color = Muted,
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = ::start, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text("Start met Dr. Lotte") }
                if (pattern != null) TextButton(onClick = { nav.push(Screen.Breathing(pattern.id)) }) { Text("Liever zonder stem, alleen de cirkel") }
                if (st.active && !mine) Text("Er loopt al een andere oefening; die wordt dan gestopt.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            DisclaimerFooter()
        }
    }
}

@Composable
private fun Completed(st: SessionUiState, title: String, autoCheckIn: Boolean, nav: Nav) {
    val goBackToLotte = st.handsFree && autoCheckIn && !st.stoppedEarly
    LaunchedEffect(goBackToLotte) {
        if (goBackToLotte) {
            delay(2_500)
            SessionController.reset()
            nav.replace(Screen.Conversation(Entries.afterSession(st.exerciseId.orEmpty(), title)))
        }
    }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LotteFace(120.dp, withSun = true)
        Spacer(Modifier.height(20.dp))
        Text(if (st.stoppedEarly) "Je hebt de oefening gestopt." else "Goed gedaan.", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                goBackToLotte -> "Dr. Lotte komt zo bij je terug voor een kort nagesprek."
                st.stoppedEarly -> "Ook een korte oefening telt. Morgen kan je gewoon opnieuw beginnen."
                else -> "$title · ${SessionService.mmss(st.elapsedMs)}. Neem nog even de tijd om na te voelen."
            },
            color = Muted, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        if (!goBackToLotte) {
            Button(onClick = {
                SessionController.reset()
                nav.replace(Screen.Conversation(Entries.afterSession(st.exerciseId.orEmpty(), title)))
            }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Kort nagesprek met Dr. Lotte") }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { SessionController.reset(); nav.pop() }, modifier = Modifier.fillMaxWidth()) { Text("Terug") }
        }
    }
}

@Composable
private fun PracticeView(st: SessionUiState, onPause: () -> Unit, onResume: () -> Unit, onStop: () -> Unit) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? android.app.Activity)?.window
        val ctl = window?.let { WindowCompat.getInsetsController(it, view) }
        ctl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(WindowInsetsCompat.Type.systemBars())
        val wasLight = ctl?.isAppearanceLightStatusBars
        ctl?.isAppearanceLightStatusBars = false
        onDispose { ctl?.show(WindowInsetsCompat.Type.systemBars()); if (wasLight != null) ctl.isAppearanceLightStatusBars = wasLight }
    }
    val pulse = rememberInfiniteTransition(label = "glow")
    val glow by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g")
    val pattern = st.breath?.let { Breathing.byId(it.patternId) }

    Box(Modifier.fillMaxSize().background(Night.bg).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(240.dp)) {
                    val stroke = 3.dp.toPx()
                    drawArc(Night.faint, -90f, 360f, false, style = Stroke(stroke))
                    drawArc(Night.accent.copy(alpha = 0.7f), -90f, 360f * st.progress, false, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                if (pattern != null && st.phase == Phase.PRACTICING) {
                    SyncedBreathCircle(pattern, st.practiceMs, 190.dp, V2.Mint.copy(alpha = 0.55f), Night.faint.copy(alpha = 0.5f), showLabel = false)
                } else {
                    LotteFace(130.dp, Modifier.padding(4.dp), breath = if (st.paused) 0f else glow, talking = st.speaking)
                }
            }
            Spacer(Modifier.height(28.dp))
            AnimatedContent(
                targetState = when {
                    st.paused -> "Gepauzeerd"
                    st.phase == Phase.INTRO -> "Dr. Lotte leidt je in"
                    st.phase == Phase.OUTRO -> "Afronding"
                    st.speaking -> "Dr. Lotte spreekt"
                    else -> "Stilte"
                },
                transitionSpec = { fadeIn(tween(1200)) togetherWith fadeOut(tween(1200)) }, label = "phase",
            ) { Text(it, color = Night.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
            Spacer(Modifier.height(6.dp))
            Text("${SessionService.mmss(st.elapsedMs)} / ${SessionService.mmss(st.totalMs)}",
                color = Night.text.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(44.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(
                    onClick = if (st.paused) onResume else onPause,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Night.text),
                    border = BorderStroke(1.dp, Night.faint),
                ) { Text(if (st.paused) "Hervatten" else "Pauzeren") }
                TextButton(onClick = onStop, colors = ButtonDefaults.textButtonColors(contentColor = Night.text.copy(alpha = 0.7f))) { Text("Stoppen") }
            }
        }
        Text(st.title, color = Night.text.copy(alpha = 0.4f), style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp))
        DisclaimerFooter(Modifier.align(Alignment.BottomCenter), color = Color(0xFF3B4A66))
    }
}
