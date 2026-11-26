package nl.drlotte.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.drlotte.app.R
import nl.drlotte.app.content.BreathKind
import nl.drlotte.app.content.BreathingPattern
import nl.drlotte.app.ui.theme.Muted
import nl.drlotte.app.ui.theme.Sage
import nl.drlotte.app.ui.theme.SageLight

/** Fixed medical disclaimer shown in the footer of the app (required because of "Dr."). */
@Composable
fun DisclaimerFooter(modifier: Modifier = Modifier, color: Color = Muted) {
    Text(
        stringResource(R.string.disclaimer),
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelSmall,
        color = color.copy(alpha = 0.85f),
        textAlign = TextAlign.Center,
    )
}

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val m = modifier.fillMaxWidth()
    val colors = CardDefaults.cardColors(containerColor = container)
    val shape = RoundedCornerShape(22.dp)
    if (onClick != null) Card(onClick = onClick, modifier = m, shape = shape, colors = colors) { Box(Modifier.padding(18.dp)) { content() } }
    else Card(modifier = m, shape = shape, colors = colors) { Box(Modifier.padding(18.dp)) { content() } }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(top = 8.dp, bottom = 4.dp))

@Composable
fun ListRow(title: String, subtitle: String, meta: String? = null, onClick: () -> Unit) {
    SoftCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Muted)
            }
            if (meta != null) {
                Spacer(Modifier.width(12.dp))
                Text(meta, style = MaterialTheme.typography.labelMedium, color = Sage)
            }
        }
    }
}

/**
 * Breathing circle that grows and shrinks in exactly the pattern's rhythm.
 * Calls [onFinished] after [cycles] cycles.
 */
@Composable
fun BreathingCircle(
    pattern: BreathingPattern,
    cycles: Int,
    size: Dp = 260.dp,
    running: Boolean = true,
    onFinished: () -> Unit = {},
) {
    val scale = remember { Animatable(0.45f) }
    var label by remember { mutableStateOf("Maak je klaar") }
    var cycle by remember { mutableIntStateOf(0) }
    LaunchedEffect(pattern.id, cycles, running) {
        if (!running) return@LaunchedEffect
        kotlinx.coroutines.delay(1200)
        for (c in 1..cycles) {
            cycle = c
            for (step in pattern.steps) {
                label = step.label
                val target = when (step.kind) {
                    BreathKind.IN -> if (pattern.steps.any { it.kind == BreathKind.TOP_UP }) 0.85f else 1f
                    BreathKind.TOP_UP -> 1f
                    BreathKind.OUT -> 0.45f
                    BreathKind.HOLD_IN, BreathKind.HOLD_OUT -> scale.value
                }
                scale.animateTo(target, tween((step.seconds * 1000).toInt(), easing = LinearEasing))
            }
        }
        label = "Klaar"
        onFinished()
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(size)) {
                val r = this.size.minDimension / 2
                drawCircle(SageLight.copy(alpha = 0.55f), radius = r)
                drawCircle(
                    Brush.radialGradient(listOf(Sage.copy(alpha = 0.55f), Sage.copy(alpha = 0.9f)), radius = r * scale.value),
                    radius = r * scale.value,
                )
            }
            Text(label, style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
        Spacer(Modifier.height(16.dp))
        Text(if (cycle == 0) "$cycles cycli" else "Cyclus $cycle van $cycles", color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) Sage else MaterialTheme.colorScheme.surface
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    Box(
        Modifier.padding(end = 8.dp, bottom = 8.dp)
            .background(bg, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, color = fg, style = MaterialTheme.typography.labelLarge) }
}

