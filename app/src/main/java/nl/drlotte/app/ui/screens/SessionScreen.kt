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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.drlotte.app.Nav
import nl.drlotte.app.content.Vipassana
import nl.drlotte.app.session.Phase
import nl.drlotte.app.session.SessionController
import nl.drlotte.app.session.SessionService
import nl.drlotte.app.ui.Entries
import nl.drlotte.app.ui.Screen
import nl.drlotte.app.ui.components.DisclaimerFooter
import nl.drlotte.app.ui.components.SoftCard
import nl.drlotte.app.ui.theme.Muted
import nl.drlotte.app.ui.theme.Night
import nl.drlotte.app.ui.theme.Sage

/** Vipassana & Anapana player: a calm preview, then a dark, low-stimulus practice view. */
@Composable
fun SessionScreen(exerciseId: String, nav: Nav) {
    val ctx = LocalContext.current
    val ex = remember { Vipassana.load(ctx).exercises.firstOrNull { it.id == exerciseId } } ?: return nav.pop()
    val st by SessionController.state.collectAsStateWithLifecycle()
    val mine = st.exerciseId == ex.id
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        SessionController.start(ctx, ex.id)
    }
    fun start() {
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else SessionController.start(ctx, ex.id)
    }

    when {
        mine && st.active -> PracticeView(st.title, st.phase, st.paused, st.speaking, st.progress, st.elapsedMs, st.totalMs,
            onPause = { SessionController.pause(ctx) }, onResume = { SessionController.resume(ctx) },
            onStop = { SessionController.stop(ctx) })
        mine && st.phase == Phase.COMPLETED -> Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(if (st.stoppedEarly) "Je hebt de sessie gestopt." else "Goed gedaan.", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                if (st.stoppedEarly) "Ook een korte zit telt. Morgen kan je gewoon opnieuw beginnen."
                else "${ex.title} · ${SessionService.mmss(st.elapsedMs)}. Neem nog even de tijd om na te voelen.",
                color = Muted,
            )
            Spacer(Modifier.height(28.dp))
            Button(onClick = {
                SessionController.reset()
                nav.replace(Screen.Conversation(Entries.afterSession(ex.id, ex.title)))
            }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Kort nagesprek met Dr. Lotte") }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { SessionController.reset(); nav.pop() }, modifier = Modifier.fillMaxWidth()) { Text("Terug") }
        }
        else -> Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            BackBar(ex.title, nav)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text("${ex.durationMinutes} minuten · ${Vipassana.levelLabel(ex.level)}", color = Sage, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Text(ex.summary, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                SoftCard {
                    Column {
                        Text("Maak je klaar", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Zoek een rustige plek en een stabiele, rechte zithouding. Dr. Lotte spreekt korte aanwijzingen in het Nederlands; daartussen is het stil. Geen muziek, niets aan je adem veranderen. Je mag je scherm vergrendelen: de sessie loopt door.",
                            color = Muted,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Button(onClick = ::start, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Start sessie") }
                if (st.active && !mine) {
                    Spacer(Modifier.height(8.dp))
                    Text("Er loopt al een andere sessie; die wordt dan gestopt.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            DisclaimerFooter()
        }
    }
}

@Composable
private fun PracticeView(
    title: String, phase: Phase, paused: Boolean, speaking: Boolean, progress: Float, elapsedMs: Long, totalMs: Long,
    onPause: () -> Unit, onResume: () -> Unit, onStop: () -> Unit,
) {
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? android.app.Activity)?.window
        val ctl = window?.let { WindowCompat.getInsetsController(it, view) }
        ctl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(WindowInsetsCompat.Type.systemBars())
        ctl?.isAppearanceLightStatusBars = false
        onDispose { ctl?.show(WindowInsetsCompat.Type.systemBars()); ctl?.isAppearanceLightStatusBars = true }
    }
    val breathe = rememberInfiniteTransition(label = "glow")
    val glow by breathe.animateFloat(0.35f, 0.6f, infiniteRepeatable(tween(6000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g")

    Box(Modifier.fillMaxSize().background(Night.bg).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(220.dp)) {
                    val stroke = 3.dp.toPx()
                    drawArc(Night.faint, -90f, 360f, false, style = Stroke(stroke))
                    drawArc(Night.accent.copy(alpha = 0.8f), -90f, 360f * progress, false, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawCircle(Night.accent.copy(alpha = if (paused) 0.15f else glow * 0.35f), radius = size.minDimension * 0.18f)
                }
            }
            Spacer(Modifier.height(28.dp))
            AnimatedContent(
                targetState = when {
                    paused -> "Gepauzeerd"
                    phase == Phase.INTRO -> "Dr. Lotte leidt je in"
                    phase == Phase.OUTRO -> "Afronding"
                    speaking -> "Dr. Lotte spreekt"
                    else -> "Stilte"
                },
                transitionSpec = { fadeIn(tween(1500)) togetherWith fadeOut(tween(1500)) }, label = "phase",
            ) { Text(it, color = Night.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
            Spacer(Modifier.height(6.dp))
            Text(
                "${SessionService.mmss(elapsedMs)} / ${SessionService.mmss(totalMs)}",
                color = Night.text.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(48.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(
                    onClick = if (paused) onResume else onPause,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Night.text),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Night.faint),
                ) { Text(if (paused) "Hervatten" else "Pauzeren") }
                TextButton(onClick = onStop, colors = ButtonDefaults.textButtonColors(contentColor = Night.text.copy(alpha = 0.7f))) { Text("Stoppen") }
            }
        }
        Text(title, color = Night.text.copy(alpha = 0.35f), style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp))
        DisclaimerFooter(Modifier.align(Alignment.BottomCenter), color = Color(0xFF3A4540))
    }
}
