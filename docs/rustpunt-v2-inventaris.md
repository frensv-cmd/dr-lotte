# Rustpunt 2.0 – inventaris (gearchiveerd)

De broncode van Rustpunt 2.0 zat niet in deze repository. Dit archief bevat alleen de
gebouwde app `releases/rustpunt-v2.0.apk` (uit Google Drive, laatst gewijzigd 22-11-2026).
Onderstaande gegevens komen uit die APK en uit de ElevenLabs-agent van v2.

| Eigenschap | Waarde |
|---|---|
| Package / applicationId | `be.rustpunt` |
| versionCode / versionName | 2 / 2.0.0 |
| Techniek | Kotlin Multiplatform + Compose (Android + desktop-JVM), AGP 8.13, Kotlin 2.2.20 |
| Opslag | `rustpunt.json` in de app-sandbox (naam, stemmingen, oefeningen, herinnering) |
| Stem / coach | ElevenLabs Conversational AI, agent `agent_5501m4gtzj09f6t8p4c8yfcf2748` ("Rustpunt – Lotte"), stem "Cristina" (Vlaams) |
| Client tools | `start_breathing_exercise`, `show_exercise`, `start_silent_timer`, `log_mood`, `end_exercise` (+ `end_call`, `skip_turn`) |
| Ademritmes | box, 4-7-8, coherent, fysiologische zucht, verlengde uitademing |
| Begeleide oefeningen | ademruimte 3 min, STOP, bodyscan, 5-4-3-2-1, RAIN, zelfcompassiepauze, liefdevolle vriendelijkheid |
| Overig | stemmings-check-ins + grafiek, weekoverzicht, dagelijkse herinnering (WorkManager), stille timer met klank |

Rustpunt 2.0 en zijn agent blijven ongewijzigd. Dr. Lotte 3.0 gebruikt een eigen kopie van de agent.
