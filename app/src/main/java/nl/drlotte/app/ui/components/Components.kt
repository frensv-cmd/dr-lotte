package nl.drlotte.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.drlotte.app.R
import nl.drlotte.app.content.BreathKind
import nl.drlotte.app.content.BreathingPattern
import nl.drlotte.app.ui.theme.Muted
import nl.drlotte.app.ui.theme.V2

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

/**
 * Dr. Lotte's face from the Rustpunt 2.0 icon: a mint circle with a smile. Her eyes are closed
 * while she is quiet and open while she speaks ([talking]). [breath] 0..1 lets her grow gently.
 */
@Composable
fun LotteFace(size: Dp, modifier: Modifier = Modifier, breath: Float = 0f, talking: Boolean = false, withSun: Boolean = false) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val c = Offset(this.size.width / 2, this.size.height / 2)
        val r = s * 0.40f * (0.92f + 0.08f * breath)
        if (withSun) drawCircle(V2.Sun, radius = s * 0.12f, center = Offset(c.x + s * 0.30f, c.y - s * 0.32f))
        drawCircle(V2.Mint.copy(alpha = 0.25f), radius = r * 1.18f, center = c)
        drawCircle(V2.Mint, radius = r, center = c)
        val stroke = Stroke(width = s * 0.035f, cap = StrokeCap.Round)
        val eyeY = c.y - r * 0.12f
        fun eye(cx: Float) = Path().apply {
            moveTo(cx - r * 0.14f, eyeY); quadraticTo(cx, eyeY + r * 0.16f, cx + r * 0.14f, eyeY)
        }
        if (withSun) drawCircle(V2.Blue, radius = s * 0.045f, center = Offset(c.x - s * 0.37f, c.y + s * 0.35f))
        if (talking) {
            drawCircle(V2.Navy, radius = r * 0.075f, center = Offset(c.x - r * 0.30f, eyeY + r * 0.02f))
            drawCircle(V2.Navy, radius = r * 0.075f, center = Offset(c.x + r * 0.30f, eyeY + r * 0.02f))
        } else {
            drawPath(eye(c.x - r * 0.30f), V2.Navy, style = stroke)
            drawPath(eye(c.x + r * 0.30f), V2.Navy, style = stroke)
        }
        val my = c.y + r * 0.28f
        val open = if (talking) r * 0.22f else r * 0.16f
        drawPath(Path().apply { moveTo(c.x - r * 0.18f, my); quadraticTo(c.x, my + open, c.x + r * 0.18f, my) }, V2.Navy, style = stroke)
    }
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
    val shape = RoundedCornerShape(24.dp)
    val border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    if (onClick != null) Card(onClick = onClick, modifier = m, shape = shape, colors = colors, border = border) { Box(Modifier.padding(18.dp)) { content() } }
    else Card(modifier = m, shape = shape, colors = colors, border = border) { Box(Modifier.padding(18.dp)) { content() } }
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
                Box(
                    Modifier.background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) { Text(meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer) }
            }
        }
    }
}

/** Circle scale (0.45..1) for a breathing pattern at [tMs] on the practice clock. */
fun breathScaleAt(pattern: BreathingPattern, tMs: Long): Pair<Float, String> {
    val cycleMs = (pattern.cycleSeconds * 1000).toLong()
    if (tMs < 0 || cycleMs <= 0) return 0.45f to ""
    var t = tMs % cycleMs
    var scale = 0.45f
    val topUp = pattern.steps.any { it.kind == BreathKind.TOP_UP }
    for (step in pattern.steps) {
        val ms = (step.seconds * 1000).toLong()
        val f = if (t < ms) t.toFloat() / ms else 1f
        val inTop = if (topUp) 0.85f else 1f
        val next = when (step.kind) {
            BreathKind.IN -> 0.45f + (inTop - 0.45f) * f
            BreathKind.TOP_UP -> inTop + (1f - inTop) * f
            BreathKind.OUT -> 1f - 0.55f * f
            BreathKind.HOLD_IN, BreathKind.HOLD_OUT -> scale
        }
        if (t < ms) return next to step.label
        scale = when (step.kind) { BreathKind.IN -> inTop; BreathKind.TOP_UP -> 1f; BreathKind.OUT -> 0.45f; else -> scale }
        t -= ms
    }
    return scale to ""
}

/** Breathing circle drawn from an external clock (the voice-guided session). */
@Composable
fun SyncedBreathCircle(pattern: BreathingPattern, practiceMs: Long, size: Dp, color: Color, track: Color, showLabel: Boolean = true) {
    val (target, label) = breathScaleAt(pattern, practiceMs)
    val scale by animateFloatAsState(target, tween(220, easing = LinearEasing), label = "breath")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension / 2
            drawCircle(track, radius = r)
            drawCircle(color, radius = r * scale)
        }
        if (showLabel && label.isNotEmpty()) Text(label, style = MaterialTheme.typography.titleLarge, color = V2.Navy)
    }
}

/** Self-running breathing circle for "zonder stem" practice. */
@Composable
fun BreathingCircle(pattern: BreathingPattern, cycles: Int, size: Dp = 260.dp, onFinished: () -> Unit = {}) {
    val clock = remember { Animatable(0f) }
    var done by remember { mutableStateOf(false) }
    val totalMs = (pattern.cycleSeconds * 1000 * cycles).toLong()
    LaunchedEffect(pattern.id, cycles) {
        kotlinx.coroutines.delay(1200)
        clock.animateTo(totalMs.toFloat(), tween(totalMs.toInt(), easing = LinearEasing))
        done = true
        onFinished()
    }
    val t = clock.value.toLong()
    val cycle = if (done) cycles else (t / (pattern.cycleSeconds * 1000).toLong() + 1).toInt().coerceAtMost(cycles)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        SyncedBreathCircle(pattern, if (done) totalMs - 1 else t, size, V2.Mint, V2.Mint.copy(alpha = 0.25f))
        Spacer(Modifier.height(16.dp))
        Text(if (done) "Klaar" else "Cyclus $cycle van $cycles", color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(
        Modifier.padding(end = 8.dp, bottom = 8.dp)
            .background(bg, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, color = fg, style = MaterialTheme.typography.labelLarge) }
}

