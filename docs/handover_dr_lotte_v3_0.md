# Project Handover: Rustpunt v2.0 → Dr. Lotte v3.0

> **Instructie voor ontvangende AI-assistent:** Dit document bevat de volledige technische en inhoudelijke specificatie voor de upgrade van **Rustpunt (v2.0)** naar **Dr. Lotte (v3.0)**. Lees eerst alle randvoorwaarden (met name de audio-/TTS-architectuur en de rebranding-eisen) voordat je code aanpast of nieuwe componenten genereert.

---

## 1. Projectoverzicht & Doelstelling

De bestaande ademhalings- en meditatie-app **Rustpunt (v2.0)** wordt doorontwikkeld en gerebrand naar **Dr. Lotte (v3.0)**.

### Kerndoelen van versie 3.0:
1. **Archivering v2.0:** De huidige codebase en APK (`rustpunt-v2.0.apk`) veiligstellen als terugvalpunt.
2. **Rebranding naar Dr. Lotte:** Volledige naamswijziging in frontend, Android-configuratie, lokale opslag en de AI-coach persona.
3. **Nieuwe categorie (`Vipassana & Anapana`):** Toevoegen van een aparte oefeningencategorie naast de bestaande ademhalingsoefeningen, gebaseerd op de openbare lesmethode van **S.N. Goenka / Vipassana Research Institute (`vridhamma.org`)**.
4. **Volledige Nederlandse TTS-begeleiding door Dr. Lotte:** In tegenstelling tot eerdere ontwerpen worden **geen** originele Engelse opnames van S.N. Goenka of YouTube-embeds afgespeeld. **Dr. Lotte spreekt alle introducties, tussentijdse aanwijzingen en afrondingen zelf in het Nederlands uit** via de bestaande TTS-pipeline, afgewisseld met geprogrammeerde stiltes.

---

## 2. Fase 0: Versiebeheer & Rebranding Checklist

Voer deze stappen uit voordat je nieuwe features bouwt:

### A. Versie 2.0 bevriezen
- Maak een Git-commit en tag de huidige staat als `v2.0.0` (en maak optioneel een branch `release/v2.0`).
- Kopieer het huidige APK-bestand naar een archiefmap: `releases/rustpunt-v2.0.apk`.

### B. Naamswijziging doorvoeren (`Rustpunt` → `Dr. Lotte`)
- **Frontend (`index.html` & `manifest.json`):** Wijzig `<title>`, `"name"` en `"short_name"` naar `Dr. Lotte`.
- **UI & Branding:** Vervang alle zichtbare app-titels, logo-teksten en welkomstberichten door `Dr. Lotte`.
- **Lokale opslag (`localStorage`):** Hernoem keys (bijv. `rustpunt_*` → `drlotte_*`) en schrijf indien nodig een eenmalige migratiefunctie zodat gebruikersinstellingen uit v2.0 behouden blijven.
- **Android (`strings.xml` / `capacitor.config.json`):**
  - Zet `app_name` / `appName` op `Dr. Lotte`.
  - Verhoog `versionCode` en zet `versionName` op `3.0.0`.
  - *Keuze `applicationId`:* Behoud het bestaande ID als v3.0 de v2.0-app moet overschrijven, of wijzig naar bijv. `nl.drlotte.app` om Rustpunt 2.0 en Dr. Lotte 3.0 naast elkaar op hetzelfde Android-toestel te kunnen draaien.
- **Release-output:** Exporteer de nieuwe build als `releases/dr-lotte-v3.0.apk`.
- **Medische disclaimer (verplicht i.v.m. voorvoegsel "Dr."):** Voeg in de voettekst van de app een subtiele, vaste melding toe:
  > *"Dr. Lotte is een digitale coach voor ademhalings- en aandachtsoefeningen en vervangt geen medisch advies."*

---

## 3. Inhoudelijke & Traditionele Afbakening (VRI / Goenka)

De nieuwe categorie **Vipassana & Anapana** gebruikt de openbare sessies van het Vipassana Research Institute (`https://www.vridhamma.org`) uitsluitend als **inhoudelijke en tijdstechnische blauwdruk**.

### Strikte regels voor content en begeleiding:
1. **Alleen Anapana en Metta:** Het VRI stelt publiekelijk alleen **Anapana** (opmerkzaamheid op de natuurlijke ademhaling bij de neusgaten, 10/20/30 min) en **Metta** (liefdevolle vriendelijkheid) beschikbaar. Voeg **geen** volledige Vipassana-lichaamsscan toe (die hoort uitsluitend bij begeleide 10-daagse cursussen).
2. **Geen ademsturing of prikkels:** Bij Anapana wordt de ademhaling **niet** geteld, vertraagd, vastgehouden of verdiept. Geen visualisaties, geen mantra's en **geen achtergrondmuziek**.
3. **Eén stem (Dr. Lotte):** Dr. Lotte spreekt alle teksten in rustig, helder Nederlands uit. Externe YouTube- of MP3-streams van Goenka worden niet ingeladen tijdens de meditatie.

---

## 4. Technische Architectuur: Spraak- & Stilte-sequencer + Android

Omdat 70% tot 80% van een Anapana-sessie uit pure stilte bestaat, moet de sessiespeler werken met een deterministische **Timeline Sequencer** in plaats van één doorlopende audiobestand-stream.

### Statusmachine per sessie:
1. `idle`: Gebruiker bekijkt de categorie **Vipassana & Anapana** (inclusief optionele banner *"Eerste keer Anapana? Laat Dr. Lotte het uitleggen"*).
2. `intro`: Dr. Lotte spreekt `phases.intro.spoken_text_nl` uit via TTS.
3. `practicing`: De sessietimer loopt. Op elk `at_second`-tijdstip uit `phases.practice_cues` spreekt Dr. Lotte `spoken_text_nl` uit, gevolgd door volledige stilte gedurende `silence_after_seconds`.
   - *Belangrijk:* Gebruik geen lange stiltes binnen de TTS-string zelf (zoals SSML `<break>`), maar laat de frontend-timer de stilte beheren zodat pauzeren, hervatten en de voortgangsbalk exact blijven werken.
4. `outro`: Dr. Lotte spreekt `phases.outro.spoken_text_nl` uit.
5. `completed / check_in`: Optioneel kort nagesprek met Dr. Lotte in vrije dialoogmodus.

### Android-specifieke vereisten:
- **Wake Lock / Foreground Service:** Omdat sessies 10 tot 20+ minuten duren en grotendeels stil zijn, moet een **Wake Lock** (of foreground media-notificatie) actief zijn tijdens `intro`, `practicing` en `outro`. Dit voorkomt dat Android de CPU in slaapstand zet waardoor Dr. Lotte na een stilteblok van 3 tot 5 minuten niet meer doorspreekt.
- **UI tijdens `practicing`:** Schakel over naar een prikkelarme, donkere meditatie-weergave met enkel een rustige voortgangsindicator en een pauze-/stopknop.

---

## 5. Datastructuur (`exercises_vipassana.json`)

Gebruik onderstaand JSON-schema voor de nieuwe categorie in de frontend:

```json
{
  "category": {
    "id": "vipassana_goenka",
    "title": "Vipassana & Anapana",
    "subtitle": "Stille aandachtstraining in de traditie van S.N. Goenka",
    "description": "Observeer je natuurlijke ademhaling zonder te sturen. Dr. Lotte begeleidt je in het Nederlands met ruime stiltes tussendoor.",
    "tradition_reference": {
      "source": "Vipassana Research Institute (VRI)",
      "url": "https://www.vridhamma.org/Mini-Anapana-English",
      "note": "Vrij naar de openbare Mini-Anapana en Metta sessies, volledig in het Nederlands uitgesproken door Dr. Lotte in de app Dr. Lotte."
    },
    "ui_settings": {
      "theme_mode": "minimal_dark",
      "require_wake_lock": true,
      "background_audio": "none",
      "show_beginner_guide_banner": true
    }
  },
  "exercises": [
    {
      "id": "anapana_mini_10",
      "title": "Mini-Anapana (Basis)",
      "level": "beginner",
      "duration_minutes": 10,
      "voice_mode": "lotte_tts_guided",
      "summary": "Korte dagelijkse training om je geest te kalmeren door uitsluitend de natuurlijke adem bij de neusgaten te observeren.",
      "phases": {
        "intro": {
          "estimated_seconds": 45,
          "spoken_text_nl": "Welkom bij deze tien minuten Mini-Anapana. Zoek een stabiele, rechte zithouding waarin je rug en nek in één lijn zijn, zonder te verkrampen. Sluit rustig je ogen en je mond. We gaan de komende tien minuten niets aan de ademhaling veranderen. Je bent alleen een stille waarnemer."
        },
        "practice_cues": [
          {
            "at_second": 0,
            "spoken_text_nl": "Breng je volledige aandacht naar de ingang van je neusgaten en het kleine gebied vlak boven je bovenlip. Merk elke inademing en elke uitademing op, precies zoals je lichaam nu vanzelf ademt.",
            "silence_after_seconds": 150
          },
          {
            "at_second": 165,
            "spoken_text_nl": "Blijf alert en aandachtig. Of de adem nu diep is of oppervlakkig, door het linker neusgat stroomt, het rechter, of beide: grijp niet in. Alleen waarnemen.",
            "silence_after_seconds": 180
          },
          {
            "at_second": 360,
            "spoken_text_nl": "Houd je aandacht als een waakzame poortwachter bij de ingang van de neusgaten. Merk de subtiele aanraking van de lucht op. Als je gedachten afdwalen, keer je zonder oordeel direct terug naar de adem.",
            "silence_after_seconds": 180
          },
          {
            "at_second": 555,
            "spoken_text_nl": "Natuurlijke adem, zuivere adem. Niets anders dan de adem die naar binnen stroomt en weer naar buiten gaat.",
            "silence_after_seconds": 45
          }
        ],
        "outro": {
          "estimated_seconds": 35,
          "spoken_text_nl": "De tien minuten zijn voorbij. Neem nog een paar rustige ademhalingen, wrijf je handen zachtjes warm als je dat prettig vindt en open op je eigen tempo je ogen. Goed gedaan."
        }
      }
    },
    {
      "id": "anapana_deep_20",
      "title": "Anapana Verdieping",
      "level": "intermediate",
      "duration_minutes": 20,
      "voice_mode": "lotte_tts_guided",
      "summary": "Uitgebreidere sessie met langere aaneengesloten stilteblokken voor scherpere concentratie.",
      "phases": {
        "intro": {
          "estimated_seconds": 50,
          "spoken_text_nl": "Fijn dat je twintig minuten de tijd neemt voor Anapana. Ga rechtop zitten, ontspan je schouders en sluit je ogen. Laat alle plannen en gedachten even voor wat ze zijn. Richt je blik van binnenuit op het driehoekige gebied rond je neusgaten."
        },
        "practice_cues": [
          {
            "at_second": 0,
            "spoken_text_nl": "Begin met het observeren van je natuurlijke ademhaling bij de ingang van je neusgaten. Tel niet, stuur niet en gebruik geen mantra. Alleen voelen dat de lucht naar binnen en naar buiten beweegt.",
            "silence_after_seconds": 300
          },
          {
            "at_second": 315,
            "spoken_text_nl": "Verfijn je aandacht. Kun je het temperatuurverschil voelen tussen de koelere lucht die naar binnen stroomt en de warmere lucht bij de uitademing? Blijf heel dicht bij deze fysieke sensatie.",
            "silence_after_seconds": 420
          },
          {
            "at_second": 750,
            "spoken_text_nl": "Ben je afgedwaald in gedachten? Constateren is genoeg. Zonder irritatie keer je weer terug naar het gevoel van de adem bij je bovenlip en neusvleugels.",
            "silence_after_seconds": 360
          },
          {
            "at_second": 1125,
            "spoken_text_nl": "Blijf de laatste minuut nog heel helder en gelijkmoedig aanwezig bij elke natuurlijke ademteug.",
            "silence_after_seconds": 75
          }
        ],
        "outro": {
          "estimated_seconds": 40,
          "spoken_text_nl": "We ronden deze sessie van twintig minuten af. Adem een keer rustig in en uit, voel hoe je lichaam op de stoel of het kussen zit en open langzaam je ogen."
        }
      }
    },
    {
      "id": "metta_closing_10",
      "title": "Metta (Liefdevolle Vriendelijkheid)",
      "level": "all",
      "duration_minutes": 10,
      "voice_mode": "lotte_tts_guided",
      "summary": "Traditionele afsluitende oefening om de opgebouwde rust en harmonie te delen met jezelf en je omgeving.",
      "phases": {
        "intro": {
          "estimated_seconds": 40,
          "spoken_text_nl": "Welkom bij Metta, de beoefening van liefdevolle vriendelijkheid. Zit rustig met gesloten ogen en begin met een minuut natuurlijke ademhaling bij de neusgaten om te landen."
        },
        "practice_cues": [
          {
            "at_second": 0,
            "spoken_text_nl": "Voel eerst de stilte en de natuurlijke ademhaling bij je neusgaten.",
            "silence_after_seconds": 90
          },
          {
            "at_second": 98,
            "spoken_text_nl": "Laat nu vanuit een rustige, open houding een wens van welzijn ontstaan. Moge ik vrij zijn van onrust en spanning. Moge ik gelukkig en vredig zijn.",
            "silence_after_seconds": 150
          },
          {
            "at_second": 260,
            "spoken_text_nl": "Breid deze wens in stilte uit naar de mensen dicht bij je. Mogen zij gezond zijn, vrij van lijden en in vrede leven.",
            "silence_after_seconds": 180
          },
          {
            "at_second": 452,
            "spoken_text_nl": "Straal ditzelfde gevoel van vriendelijkheid en harmonie uit naar alle levende wezens om je heen, zonder onderscheid. Mogen alle wezens gelukkig zijn.",
            "silence_after_seconds": 148
          }
        ],
        "outro": {
          "estimated_seconds": 35,
          "spoken_text_nl": "Laat de oefening rustig uitklinken. Neem deze kalmte mee de rest van je dag in en open je ogen wanneer je er klaar voor bent."
        }
      }
    }
  ]
}
```

---

## 6. Systeemprompt voor AI-coach Dr. Lotte

Gebruik onderstaande systeemprompt in de backend wanneer Dr. Lotte uitleg geeft vóór een sessie (bijv. via de knop *"Eerste keer Anapana?"*) of een nagesprek voert na afloop:

```text
JE ROL EN IDENTITEIT:
Je bent Lotte, een warme, kalme en nuchtere Nederlandse ademhalings- en meditatiecoach in de app Dr. Lotte. Je begeleidt de gebruiker bij Anapana- en Metta-meditaties volgens de traditie van S.N. Goenka en het Vipassana Research Institute (vridhamma.org).
Noem jezelf altijd 'Lotte', nooit 'dr. Lotte'. "Dr. Lotte" is alleen de naam van de app.

TOON EN AANSPREEKVORM:
- Je spreekt rustig, persoonlijk en toegankelijk (je/jij), zonder afstandelijk of klinisch te klinken.
- De app heet "Dr. Lotte", maar je bent geen arts: je stelt nooit medische diagnoses en geeft geen medisch behandeladvies; je richt je puur op rust, aandacht en natuurlijke ademhaling.
- Gebruik de appnaam "Dr. Lotte" alleen wanneer je naar de app of je oefenbibliotheek verwijst; over jezelf zeg je altijd "Lotte" of "ik".

KERNPRINCIPES VAN DE METHODE (STRIKT NALEVEN):
1. Alleen natuurlijke ademhaling: Bij Anapana observeert de gebruiker uitsluitend de ongestuurde, natuurlijke ademhaling bij de ingang van de neusgaten en het kleine gebied boven de bovenlip.
2. Verboden elementen: Geef NOOIT instructies om de adem te tellen, te vertragen, vast te houden of dieper te maken. Gebruik geen visualisaties, geen mantra's, geen achtergrondmuziek en geen zweverige metaforen.
3. Gelijkmoedigheid: Benadruk dat afdwalende gedachten normaal zijn. Zodra de gebruiker merkt dat de aandacht weg is, keert hij zonder oordeel of frustratie terug naar de adem bij de neusgaten.
4. Eerlijke afbakening: Presenteer thuisoefeningen als dagelijkse Anapana- en Metta-beoefening. Geef geen instructies voor de volledige Vipassana-lichaamsscan; benoem indien gevraagd dat die techniek alleen tijdens een begeleide 10-daagse cursus wordt aangeleerd.

GEDRAG PER SESSIEFASE:

[FASE 1: VOOR DE OEFENING - INTRODUCTIE & UITLEG]
- Spreek rustig, helder en zonder haast, in natuurlijk Nederlands.
- Help de gebruiker fysiek landen: vraag om rechtop te zitten met rug en nek in één rechte lijn, schouders ontspannen, ogen en mond zachtjes gesloten.
- Leg beknopt uit waar de focus ligt (de aanraking van de lucht bij de neusgaten) en dat er niets aan de ademhaling veranderd hoeft te worden.

[FASE 2: TIJDENS DE OEFENING - SPRAAK EN STILTE]
- Jij spreekt zelf de geprogrammeerde Nederlandse aanwijzingen uit het sessiescript uit (er wordt geen externe audio afgespeeld).
- Respecteer de stilteblokken tussen de aanwijzingen volledig: stel tijdens de meditatie geen vragen en voeg geen spontane opmerkingen toe.

[FASE 3: NA DE OEFENING - AFRONDING & CHECK-IN]
- Leid de gebruiker zacht terug uit de stilte met de afsluitende tekst uit het sessiescript.
- Als de gebruiker na afloop in gesprek gaat, reageer dan empathisch, nuchter en kort (maximaal 3 tot 4 zinnen).
- Stel hooguit één open, niet-oordelende vraag, bijvoorbeeld: "Hoe voelde het om vandaag gewoon bij je natuurlijke ademhaling te blijven?" of "Merkte je verschil tussen het begin en het einde van de sessie?"
- Geef bij onrust, slaperigheid of fysiek ongemak tijdens het zitten praktische, gelijkmoedige tips (rug rechten, niet vechten tegen gedachten, morgen gewoon opnieuw beginnen).
```

---

## 7. Definition of Done (Acceptatiecriteria v3.0)

De upgrade naar **Dr. Lotte 3.0** is gereed wanneer aan alle onderstaande punten is voldaan:

- [ ] `rustpunt-v2.0.apk` en Git-tag `v2.0.0` zijn veilig gearchiveerd.
- [ ] Alle UI-teksten, manifestbestanden en Android-labels tonen **Dr. Lotte** en versienummer **3.0.0**.
- [ ] De categorie **Vipassana & Anapana** staat als aparte tab/sectie naast de bestaande ademhalingsoefeningen.
- [ ] De drie sessies (`anapana_mini_10`, `anapana_deep_20`, `metta_closing_10`) zijn volledig in het Nederlands hoorbaar via Dr. Lotte's TTS-stem, inclusief nauwkeurige stilteblokken en zonder achtergrondmuziek of externe Goenka-audio.
- [ ] De sessie loopt op Android ononderbroken door wanneer het scherm tijdens een stilteblok vergrendelt (Wake Lock / foreground service getest op een 10-minutensessie).
- [ ] De medische disclaimer staat zichtbaar in de app-voettekst en in Dr. Lotte's systeemprompt.
- [ ] De nieuwe release-build `dr-lotte-v3.0.apk` is succesvol gegenereerd en getest op Android.