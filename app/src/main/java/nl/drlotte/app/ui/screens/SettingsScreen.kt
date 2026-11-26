package nl.drlotte.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import nl.drlotte.app.AppIcon
import nl.drlotte.app.Nav
import nl.drlotte.app.data.DEFAULT_AGENT_ID
import nl.drlotte.app.data.Store
import nl.drlotte.app.reminder.Reminders
import nl.drlotte.app.ui.components.DisclaimerFooter
import nl.drlotte.app.ui.components.SectionTitle
import nl.drlotte.app.ui.components.SoftCard
import nl.drlotte.app.ui.theme.Muted

@Composable
fun SettingsScreen(nav: Nav) {
    val ctx = LocalContext.current
    val data by Store.data.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf(data.userName) }
    var agent by remember { mutableStateOf(data.agentId) }
    var key by remember { mutableStateOf(data.apiKey) }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun setReminder(enabled: Boolean, hour: Int) {
        Store.update { it.copy(reminderEnabled = enabled, reminderHour = hour) }
        Reminders.sync(ctx, Store.data.value)
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        BackBar("Instellingen", nav)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("Over jou")
            OutlinedTextField(name, { name = it; Store.update { d -> d.copy(userName = it.trim()) } },
                label = { Text("Hoe mag Dr. Lotte je noemen?") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            SectionTitle("Ogen dicht")
            SoftCard {
                Column {
                    ToggleRow(
                        "Bij openen meteen met Dr. Lotte praten",
                        "De app opent in een gesprek. Je zegt wat je nodig hebt en Dr. Lotte kiest en begeleidt de oefening.",
                        data.autoTalk,
                    ) { v -> Store.update { it.copy(autoTalk = v) } }
                    Spacer(Modifier.height(12.dp))
                    ToggleRow(
                        "Na de oefening terug naar Dr. Lotte",
                        "Als Dr. Lotte de oefening startte, praat ze daarna kort met je na.",
                        data.autoCheckIn,
                    ) { v -> Store.update { it.copy(autoCheckIn = v) } }
                }
            }

            SectionTitle("App-icoon")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon.entries.forEach { icon ->
                    val selected = data.appIcon == icon.name
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                            .border(if (selected) 2.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(18.dp))
                            .clickable {
                                Store.update { it.copy(appIcon = icon.name) }
                                AppIcon.apply(ctx, icon)
                            }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))) {
                            Image(painterResource(icon.background), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                            Image(painterResource(icon.foreground), icon.label, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(icon.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Text(AppIcon.byName(data.appIcon).description + " Het nieuwe icoon kan na enkele seconden verschijnen.",
                color = Muted, style = MaterialTheme.typography.bodySmall)

            SectionTitle("Herinnering")
            SoftCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Dagelijkse herinnering", style = MaterialTheme.typography.titleSmall)
                            Text("Een zachte melding met een voorstel dat bij het moment past, enkel als je nog niet geoefend hebt.",
                                color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(data.reminderEnabled, { on ->
                            if (on && Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                            setReminder(on, data.reminderHour)
                        })
                    }
                    if (data.reminderEnabled) {
                        Spacer(Modifier.height(8.dp))
                        Text("Om ${data.reminderHour}:00", style = MaterialTheme.typography.titleSmall)
                        Slider(data.reminderHour.toFloat(), { setReminder(true, it.toInt()) }, valueRange = 6f..22f, steps = 15)
                    }
                }
            }

            SectionTitle("Gesprek")
            SoftCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ik gebruik een koptelefoon", style = MaterialTheme.typography.titleSmall)
                        Text("Zonder koptelefoon zet Dr. Lotte je microfoon even stil terwijl ze spreekt, op toestellen zonder echo-onderdrukking.",
                            color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(data.headphones, { v -> Store.update { it.copy(headphones = v) } })
                }
            }

            SectionTitle("ElevenLabs-verbinding")
            Text("Dr. Lotte draait als agent op ElevenLabs. De standaard-agent is al ingevuld.", color = Muted, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(agent, { agent = it; Store.update { d -> d.copy(agentId = it.trim()) } },
                label = { Text("Agent-ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (agent != DEFAULT_AGENT_ID) TextButton(onClick = { agent = DEFAULT_AGENT_ID; Store.update { it.copy(agentId = DEFAULT_AGENT_ID) } }) {
                Text("Standaard-agent herstellen")
            }
            OutlinedTextField(key, { key = it; Store.update { d -> d.copy(apiKey = it.trim()) } },
                label = { Text("API-sleutel (optioneel)") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            Text("Alleen nodig als je de agent privé hebt gezet op ElevenLabs.", color = Muted, style = MaterialTheme.typography.bodySmall)

            SectionTitle("Over Dr. Lotte")
            val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
            Text("Versie $version · opvolger van Rustpunt 2.0", color = Muted)
            Text(
                "Dr. Lotte begeleidt elke oefening met haar stem. Bij je eerste sessie van een oefening legt ze het doel uit, en na elke vijf sessies herinnert ze je eraan.",
                color = Muted, style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "De categorie Vipassana & Anapana is vrij naar de openbare Mini-Anapana- en Metta-sessies van het Vipassana Research Institute (vridhamma.org), volledig in het Nederlands uitgesproken door Dr. Lotte. Er wordt geen externe audio afgespeeld.",
                color = Muted, style = MaterialTheme.typography.bodySmall,
            )
        }
        DisclaimerFooter()
    }
}

@Composable
private fun ToggleRow(title: String, text: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.size(8.dp))
        Switch(value, onChange)
    }
}
