# Dr. Lotte 3.1

Ademhalings- en meditatie-app voor Android en iPhone, opvolger van **Rustpunt 2.0**.

Nieuw in dit project? Begin bij [`LEESMIJ.md`](LEESMIJ.md).

## Nieuw in 3.1

- **Ogen dicht, alleen stem.** Dr. Lotte begeleidt élke oefening met haar stem: de vijf ademritmes
  , de zeven korte oefeningen, de stille
  zit (met slotklank) en Vipassana & Anapana.
- **Doel uitleggen.** Bij de eerste sessie van een oefening legt ze het doel uit; 
- **Hands-free.** De app opent in een gesprek; Dr. Lotte kiest samen met je een oefening en start ze
  zelf. Na afloop komt ze terug voor een kort nagesprek.
- **Vormgeving en icoon: het v2-kleurenpalet (crème, marineblauw, koningsblauw,
  mint, zon), donkere modus in nachtblauw, Nunito. App-icoon kiesbaar in Instellingen: Klassiek (v2),
  Nacht of Rustig (3.0).

> Dr. Lotte is een digitale coach voor ademhalings- en aandachtsoefeningen en vervangt geen medisch advies.

## Installeren

Download de APK van de laatste release (of uit `releases/`) op je Android-toestel en sta
"installeren uit onbekende bronnen" toe. Versie 3.1 installeert als update over 3.0; Rustpunt 2.0
(`be.rustpunt`) blijft daarnaast bestaan.

## iPhone

Dr. Lotte draait op de iPhone als web-app: **https://dr-lotte.netlify.app**

1. Open het adres in **Safari**.
2. Tik op **Deel** en kies **Zet op beginscherm**. Dr. Lotte opent dan als een app, schermvullend.
3. Geef de microfoon toestemming bij het eerste gesprek.

Zelfde stem, clips, oefeningen, doel-uitleg en agent als op Android. 
Verschillen met Android, door wat iOS een web-app toestaat:

- Bij openen is één tik nodig voor geluid en microfoon (iOS-regel). Daarna gaat alles met de stem.
- Tijdens een oefening blijft het scherm aan en donker; vergrendelen pauzeert de oefening
  (één tik om verder te gaan).
- De dagelijkse herinnering gaat via een agenda-afspraak (`.ics`) in plaats van een melding.
- Gegevens staan alleen in de app op de iPhone; in Instellingen kan je een kopie bewaren en terugzetten.
- Het app-icoon geldt zoals gekozen op het moment van "Zet op beginscherm".

## Wat zit erin

- **Vandaag**: begroeting, gesprek met Dr. Lotte, voorstel per dagdeel, weekoverzicht, check-in.
- **Ademhaling**: de vijf ademritmes uit v2 met ademcirkel, zeven korte oefeningen, stille timer.
- **Vipassana & Anapana** (nieuw): Mini-Anapana 10 min, Anapana Verdieping 20 min, Metta 10 min.
-  Dr. Lotte spreekt alles in het Nederlands;
  geen muziek, geen externe Goenka-audio. Banner "Eerste keer Anapana?" opent een uitleggesprek,
  na afloop kan een kort nagesprek.
- **Dagboek**: stemmings-check-ins (ook die Dr. Lotte tijdens een gesprek noteert) en geoefende sessies.
- **Gesprek met Dr. Lotte**: realtime spraak (of typen) (ademcirkel, oefenstappen, stille timer, stemming noteren).


## Versies

| | Rustpunt 2.0 | Dr. Lotte 3.0 |
|---|---|---|
| applicationId | `be.rustpunt` | `nl.drlotte.app` (naast elkaar installeerbaar) |
| versionCode / Name | 2 / 2.0.0 | 3 / 3.0.0 → 4 / 3.1.0 → 5 / 3.1.1 → 6 / 3.2.0 |
| APK | `releases/rustpunt-v2.0.apk` | `releases/dr-lotte-v3.0.apk`, `releases/dr-lotte-v3.1.apk`, `releases/dr-lotte-v3.1.1.apk`, `releases/dr-lotte-v3.2.0.apk` |
| Git-tag | `v2.0.0` | `v3.0.0`, `v3.1.0`, `v3.2.0` |

Android-app heeft een eigen afgeschermde
opslag, en v2 heeft geen exportfunctie. 
