package nl.drlotte.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.drlotte.app.update.UpdateState
import nl.drlotte.app.update.Updater

/** A quiet card at the top of the main screen when a newer Dr. Lotte is on GitHub. */
@Composable
fun UpdateBanner(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val st by Updater.state.collectAsStateWithLifecycle()
    AnimatedVisibility(st != UpdateState.None, modifier) {
        SoftCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), container = MaterialTheme.colorScheme.primaryContainer) {
            Column {
                val s = st
                val title = when (s) {
                    is UpdateState.Available -> "Er is een update voor Dr. Lotte beschikbaar (v${s.info.version})"
                    is UpdateState.NeedsPermission -> "Nog één stap voor de update"
                    is UpdateState.Downloading -> "Update v${s.info.version} downloaden" + (s.progress?.let { " · ${(it * 100).toInt()}%" } ?: "…")
                    is UpdateState.Ready -> "Update v${s.info.version} is gedownload"
                    is UpdateState.Failed -> "De update kon niet worden gedownload"
                    UpdateState.None -> ""
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                val body = when (s) {
                    is UpdateState.Available -> "Je gegevens blijven gewoon bewaard."
                    is UpdateState.NeedsPermission -> "Android vraagt één keer of Dr. Lotte apps mag installeren. " +
                        "Zet in het volgende scherm \"Toestaan van deze bron\" aan en kom daarna terug; de update gaat dan vanzelf verder."
                    is UpdateState.Ready -> "Het installatiescherm van Android is geopend. Niet gezien? Tik op Installeren."
                    is UpdateState.Failed -> "Controleer je internetverbinding en probeer het opnieuw."
                    else -> null
                }
                body?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f))
                }
                if (s is UpdateState.Downloading) {
                    Spacer(Modifier.height(12.dp))
                    val p = s.progress
                    if (p != null) LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { Updater.later(ctx) }) { Text(if (s is UpdateState.Downloading) "Annuleren" else "Later") }
                    when (s) {
                        is UpdateState.Available -> Button(onClick = { Updater.updateNow(ctx) }) { Text("Nu bijwerken") }
                        is UpdateState.NeedsPermission -> Button(onClick = { Updater.openPermissionSettings(ctx) }) { Text("Naar instellingen") }
                        is UpdateState.Ready -> Button(onClick = { Updater.updateNow(ctx) }) { Text("Installeren") }
                        is UpdateState.Failed -> Button(onClick = { Updater.updateNow(ctx) }) { Text("Opnieuw") }
                        else -> {}
                    }
                }
            }
        }
    }
}
