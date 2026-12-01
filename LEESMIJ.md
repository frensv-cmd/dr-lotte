# Dr. Lotte – LEESMIJ

**Wat en voor wie.** Nederlandstalige ademhalings- en meditatiecoach voor wie met de ogen dicht wil oefenen. Je praat met Lotte; zij kiest een oefening en begeleidt die volledig met haar stem. Opvolger van Rustpunt 2.0; Android en iPhone; versie 3.2.0. Altijd in beeld: *Dr. Lotte is een digitale coach voor ademhalings- en aandachtsoefeningen en vervangt geen medisch advies.*

## Bestanden

| Pad | Waarvoor |
|---|---|
| `app/` | Android-app (Kotlin, Compose): `content/` oefeningen, `session/` tijdlijn, `voice/` gesprek, `ui/` schermen |
| `app/src/main/assets/` | Gedeelde inhoud: teksten en 119 clips in `audio/`; bron van de teksten is `tools/voice_lines.py` |
| `web/` | iPhone-web-app (Preact, TypeScript); gebruikt bij het bouwen de inhoud uit `app/` |
| `releases/` | Getekende APK's per versie |
| `docs/` | `STATUS.md` (detail), `elevenlabs-agent.md` (prompt en instellingen agent), opdracht v3, inventaris Rustpunt 2.0 |
| *niet in git* | Signing key `dr-lotte-release.jks` + `keystore.properties`: Google Drive, map Mindfulness |

Diensten: GitHub `frensv-cmd/dr-lotte` · Netlify `dr-lotte` (gekoppeld aan `main`) · ElevenLabs-agent `agent_7401m8cjtjfye7z85jfzvmekh0ck`, stem Cristina, client tools `start_guided_session` en `log_mood`.

## Vaste werkwijze

- Nederlands en bondig, zonder inleidende of afsluitende zinnen. Android en web lopen gelijk: wijzig altijd beide.
- Tekst wijzigen in `tools/voice_lines.py`, daarna die clip opnieuw maken (ElevenLabs `eleven_v4`, stem Cristina, MP3 64 kbps mono).
- Eerst testen, dan pushen: `./gradlew testDebugUnitTest assembleRelease` en `cd web && npm test`.
- Nieuwe versie: `versionCode` +1 (`app/build.gradle.kts`, `web/package.json`), APK in `releases/`, notitie in `docs/STATUS.md`.
- Commits met het GitHub-noreply-adres, nooit sleutels of wachtwoorden. Push naar `main` publiceert de web-app; een GitHub-release maakt de eigenaar zelf.

## Startzin

> Lees `LEESMIJ.md` en `docs/STATUS.md` en werk verder aan Dr. Lotte volgens de vaste werkwijze. Zeg eerst in twee zinnen welke versie er staat en wat er openstaat.

## Terugzetten in een nieuw project

1. `git clone https://github.com/frensv-cmd/dr-lotte.git`, of kies de repo bij een nieuwe Claude Code-sessie.
2. Zet de signing key uit Drive (map Mindfulness) in de hoofdmap; zonder sleutel geen updates.
3. Bouwen: Android met JDK 17+ en SDK 36 via `./gradlew assembleRelease`; web met Node 22 via `cd web && npm install && npm run build`.
4. Nieuw Netlify-project: koppel de repo met basismap `web` en zet de bezoekersbeveiliging uit.
5. Nieuwe agent: dupliceer de bestaande in ElevenLabs en vervang `AGENT_ID` in `voice/Agent.kt` (app) en `web/src/voice/agent.ts`.
6. Controle: installeer de APK, open de web-app en voer één gesprek met Lotte.
