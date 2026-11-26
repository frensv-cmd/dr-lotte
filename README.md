# Dr. Lotte 3.1

Ademhalings- en meditatie-app voor Android, opvolger van **Rustpunt 2.0**.

## Nieuw in 3.1

- **Ogen dicht, alleen stem.** Dr. Lotte begeleidt élke oefening met haar stem: de vijf ademritmes
  (aanwijzing op elk faseritme, "nog twee keer", "laatste keer"), de zeven korte oefeningen, de stille
  zit (met slotklank) en Vipassana & Anapana.
- **Doel uitleggen.** Bij de eerste sessie van een oefening legt ze het doel uit; na elke vijf
  afgeronde sessies volgt een korte herinnering (`Programs.purposeFor`).
- **Hands-free.** De app opent in een gesprek; Dr. Lotte kiest samen met je een oefening en start ze
  zelf (`start_guided_session`). Na afloop komt ze terug voor een kort nagesprek.
- **Vormgeving en icoon van Rustpunt 2.0**: het v2-kleurenpalet (crème, marineblauw, koningsblauw,
  mint, zon), donkere modus in nachtblauw, Nunito. App-icoon kiesbaar in Instellingen: Klassiek (v2),
  Nacht of Rustig (3.0).
- Alle gesproken tekst staat in `tools/voice_lines.py` → `assets/voice_lines.json`; clips in
  `assets/audio/<key>.mp3`.

> Dr. Lotte is een digitale coach voor ademhalings- en aandachtsoefeningen en vervangt geen medisch advies.

## Installeren

Download de APK van de laatste release (of uit `releases/`) op je Android-toestel en sta
"installeren uit onbekende bronnen" toe. Versie 3.1 installeert als update over 3.0; Rustpunt 2.0
(`be.rustpunt`) blijft daarnaast bestaan.

## Wat zit erin

- **Vandaag**: begroeting, gesprek met Dr. Lotte, voorstel per dagdeel, weekoverzicht, check-in.
- **Ademhaling**: de vijf ademritmes uit v2 met ademcirkel, zeven korte oefeningen, stille timer.
- **Vipassana & Anapana** (nieuw): Mini-Anapana 10 min, Anapana Verdieping 20 min, Metta 10 min,
  volgens `app/src/main/assets/exercises_vipassana.json`. Dr. Lotte spreekt alles in het Nederlands;
  geen muziek, geen externe Goenka-audio. Banner "Eerste keer Anapana?" opent een uitleggesprek,
  na afloop kan een kort nagesprek.
- **Dagboek**: stemmings-check-ins (ook die Dr. Lotte tijdens een gesprek noteert) en geoefende sessies.
- **Gesprek met Dr. Lotte**: realtime spraak (of typen) via ElevenLabs Conversational AI, met dezelfde
  client tools als v2 (ademcirkel, oefenstappen, stille timer, stemming noteren).

## Architectuur Vipassana-sessies

- `session/Sequencer.kt` – deterministische tijdlijn `idle → intro → practicing → outro → completed`.
  Aanwijzingen vallen op `at_second` van de oefenklok; na de laatste volgt `silence_after_seconds`
  stilte. Stiltes zitten in de timer, nooit in de audio, dus pauze/hervat en de voortgang kloppen.
- `session/SessionService.kt` – foreground service (`mediaPlayback`) met **partial wake lock** tijdens
  intro, oefenen en afronding, audiofocus en een melding met Pauzeren/Stoppen.
- `session/ClipPlayer.kt` – speelt `assets/audio/<oefening>_<intro|cueN|outro>.mp3`
  (ElevenLabs, stem "Cristina", dezelfde stem als de coach). Ontbreekt een clip, dan valt hij terug op
  de Nederlandse Android-TTS.
- Tijdens `practicing`: donker, prikkelarm scherm met alleen voortgangsring en Pauzeren/Stoppen.

Audio opnieuw maken na een tekstwijziging in de JSON: genereer per tekst een clip met dezelfde stem
(`okbmjAK8NioUeD7rgItA`, model `eleven_v4`) en zet hem als 64 kbps mono mp3 onder dezelfde naam.

## ElevenLabs

Standaard-agent: `agent_7401m8cjtjfye7z85jfzvmekh0ck` ("Dr. Lotte v3 – ademhaling, Anapana & Metta"),
een kopie van de v2-agent met de v3-systeemprompt uit het handover-document (incl. disclaimer).
De app geeft `entry_point` mee: `uitleg_anapana`, `nagesprek na <sessie>` of het startscherm.
Agent-ID en API-sleutel staan in Instellingen.

**Authenticatie staat aan** op deze agent (en op de oude Rustpunt-agent): een gesprek start alleen
met een ondertekende sessie. Maak in ElevenLabs een API-sleutel met alleen leesrechten op Agents en
vul die in de app in onder Instellingen → ElevenLabs-verbinding → API-sleutel. Zonder sleutel werkt
het gesprek met Dr. Lotte niet; de gesproken oefeningen wel (die gebruiken de ingebouwde clips).
De sleutel blijft op het toestel en hoort nooit in deze repository.

## Bouwen

```bash
./gradlew testDebugUnitTest assembleRelease
```

Vereist JDK 17+ en Android SDK 36. Release-signing leest `keystore.properties` (niet in git):

```
storeFile=dr-lotte-release.jks
storePassword=…
keyAlias=drlotte
keyPassword=…
```

Bewaar die keystore goed: zonder dezelfde sleutel kan een latere 3.x de geïnstalleerde app niet bijwerken.

## Versies

| | Rustpunt 2.0 | Dr. Lotte 3.0 |
|---|---|---|
| applicationId | `be.rustpunt` | `nl.drlotte.app` (naast elkaar installeerbaar) |
| versionCode / Name | 2 / 2.0.0 | 3 / 3.0.0 → 4 / 3.1.0 |
| APK | `releases/rustpunt-v2.0.apk` | `releases/dr-lotte-v3.0.apk`, `releases/dr-lotte-v3.1.apk` |
| Git-tag | `v2.0.0` | `v3.0.0`, `v3.1.0` |

Gegevens uit Rustpunt 2.0 worden niet overgenomen: elke Android-app heeft een eigen afgeschermde
opslag, en v2 heeft geen exportfunctie. Zie `docs/rustpunt-v2-inventaris.md`.
