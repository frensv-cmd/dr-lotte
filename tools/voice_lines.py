"""Single source of truth for everything Dr. Lotte says in guided sessions (v3.1).

Writes app/src/main/assets/voice_lines.json  {key: text}.
Clip files live in app/src/main/assets/audio/<key>.mp3 (ElevenLabs, voice "Cristina").
Vipassana intro/cue/outro texts come from exercises_vipassana.json and are not repeated here.
"""
import json, pathlib

L = {}

# --- shared breathing cues (must stay short: they fit inside a 1-4 s phase) ---
L.update({
    "cue_in_a": "Adem in.",
    "cue_in_b": "En adem in.",
    "cue_hold": "Houd vast.",
    "cue_out_a": "Adem uit.",
    "cue_out_b": "En adem uit.",
    "cue_out_long": "Langzaam uit.",
    "cue_wait": "Wacht even.",
    "cue_topup": "Nog even.",
    "enc_1": "Mooi zo.",
    "enc_2": "Goed zo. Volg gewoon mijn stem.",
    "enc_3": "Je doet het goed.",
    "enc_4": "Laat je schouders zakken.",
    "cnt_two": "Nog twee keer.",
    "cnt_last": "Laatste keer.",
})

BREATH = {
    "box": dict(
        intro="Welkom bij de box-ademhaling. Ga rechtop zitten, met je voeten op de grond, en sluit je ogen. We ademen in een vierkant ritme: vier tellen in, vier vasthouden, vier uit en vier wachten. Ik zeg telkens wat je doet. Jij volgt alleen mijn stem.",
        purpose="Het doel van deze oefening: met een vast, gelijkmatig ritme geef je je zenuwstelsel houvast. Dat helpt om spanning te laten zakken en je aandacht te bundelen, bijvoorbeeld voor een belangrijk moment of na een drukke dag.",
        reminder="Even ter herinnering waarom we dit doen: het vaste ritme geeft je lichaam houvast, zodat spanning kan zakken en je hoofd helderder wordt.",
        outro="Laat je adem nu weer vanzelf gaan. Merk op hoe je lichaam zich nu voelt. Open je ogen wanneer je er klaar voor bent.",
    ),
    "relax_478": dict(
        intro="Welkom bij de vier-zeven-acht-ademhaling. Ga gemakkelijk zitten of liggen en sluit je ogen. Je ademt vier tellen in door je neus, houdt zeven tellen vast en ademt acht tellen langzaam uit door je mond. Ik geef telkens het teken.",
        purpose="Het doel van deze oefening: door de adem even vast te houden en heel lang uit te ademen, schakelt je lichaam richting rust. Veel mensen gebruiken ze om te ontspannen of om makkelijker in slaap te vallen. Voel je je licht in je hoofd, adem dan gewoon normaal verder.",
        reminder="Even ter herinnering: de lange uitademing is de kern. Die helpt je lichaam om naar rust te schakelen. Forceer niets.",
        outro="Laat je adem weer vrij. Voel hoe zwaar en ontspannen je lichaam mag zijn. Blijf nog even liggen of zitten, zolang je wil.",
    ),
    "coherent": dict(
        intro="Welkom bij coherent ademen. Ga rechtop zitten en sluit je ogen. We ademen rustig, en even lang in als uit, ongeveer vijf en een halve tel elk. Dat zijn zo'n zes ademhalingen per minuut. Volg gewoon mijn stem.",
        purpose="Het doel van deze oefening: een rustig, gelijkmatig ademritme brengt je hartslag en je ademhaling in een kalm evenwicht. Je voelt je daarna vaak helderder en meer in balans. Het is een fijne oefening om elke dag te doen.",
        reminder="Even ter herinnering: het gaat om gelijkmatigheid. Even lang in als uit, zonder te forceren. Zo brengt je adem je lichaam in balans.",
        outro="Laat het ritme nu los en adem weer op je eigen tempo. Merk op hoe je je voelt. Open je ogen wanneer je er klaar voor bent.",
    ),
    "physiological_sigh": dict(
        intro="Welkom bij de fysiologische zucht. Sluit je ogen. Je ademt in door je neus, dan nog een klein beetje extra in, en daarna lang en rustig uit door je mond, als een zucht. Ik zeg telkens wanneer.",
        purpose="Het doel van deze oefening: met twee inademingen en een lange zucht uit kom je snel tot rust. Het is een korte oefening voor als je merkt dat spanning of onrust oploopt.",
        reminder="Even ter herinnering: de dubbele inademing en de lange zucht helpen je om snel tot rust te komen. Een paar keer is genoeg.",
        outro="Laat je adem nu weer vanzelf gaan. Merk het verschil met daarnet. Open je ogen wanneer je wil.",
    ),
    "extended_exhale": dict(
        intro="Welkom bij de verlengde uitademing. Ga gemakkelijk zitten en sluit je ogen. Je ademt vier tellen in en zes tellen uit. De uitademing is dus net wat langer. Ik begeleid je.",
        purpose="Het doel van deze oefening: een uitademing die langer is dan de inademing activeert je kalmeringssysteem. Zo help je je lichaam om rustiger te worden, zonder moeite.",
        reminder="Even ter herinnering: het geheim zit in de langere uitademing. Die vertelt je lichaam dat het mag ontspannen.",
        outro="Laat je adem nu weer vrij. Voel hoe je lichaam erbij zit. Open je ogen wanneer je er klaar voor bent.",
    ),
}
for pid, t in BREATH.items():
    for k, v in t.items():
        L[f"{pid}_{k}"] = v

# --- guided step exercises: (text, silence seconds after the step) ---
GUIDED = {
    "breathing_space": dict(
        intro="Welkom bij de ademruimte van drie minuten. Ga rechtop zitten, in een houding die waardig en wakker voelt, en sluit je ogen. Ik begeleid je in drie korte stappen.",
        purpose="Het doel van deze oefening: even uit de automatische piloot stappen. Je merkt op wat er nu is, je verzamelt je aandacht bij je adem, en je verruimt ze weer naar je hele lichaam. Zo maak je ruimte in een drukke dag.",
        reminder="Even ter herinnering: deze ademruimte is een korte pauze uit de automatische piloot. Opmerken, verzamelen, verruimen.",
        steps=[
            ("Eerste stap: opmerken. Vraag je af: wat is er nu? Welke gedachten gaan er door je hoofd? Welke gevoelens zijn er? En wat voel je in je lichaam? Je hoeft niets te veranderen. Merk het alleen op.", 40),
            ("Tweede stap: verzamelen. Breng je aandacht nu naar je adem, in je buik. Voel hoe je buik meebeweegt bij elke inademing en elke uitademing. Dwaal je af, keer dan vriendelijk terug.", 45),
            ("Derde stap: verruimen. Laat je aandacht nu uitdijen, van je adem naar je hele lichaam. Je houding, je gezicht, je handen. Je hele lichaam dat hier zit en ademt.", 40),
        ],
        outro="Dit was de ademruimte. Neem deze ruimere aandacht mee in wat je hierna gaat doen. Open je ogen wanneer je er klaar voor bent.",
    ),
    "stop": dict(
        intro="Welkom bij de STOP-oefening. Je kan ze overal doen, ook met je ogen open. Sluit ze nu gerust even. Ik begeleid je door vier korte stappen.",
        purpose="Het doel van deze oefening: midden in het doen even stilstaan. Zo reageer je minder vanuit de automatische piloot en kies je bewuster hoe je verder gaat.",
        reminder="Even ter herinnering: STOP staat voor stoppen, ademen, observeren, en dan bewust verder gaan.",
        steps=[
            ("Stop. Onderbreek even wat je aan het doen bent. Laat alles een moment liggen.", 8),
            ("Adem. Neem één bewuste ademhaling. Voel de lucht naar binnen gaan, en weer naar buiten.", 14),
            ("Observeer. Wat merk je nu op? In je lichaam, in je gevoel, in je gedachten. Gewoon zien wat er is.", 25),
            ("En ga dan verder. Kies bewust wat je nu gaat doen, met wat meer aandacht.", 4),
        ],
        outro="Mooi. Dat was de STOP-oefening. Open je ogen en ga met aandacht verder.",
    ),
    "body_scan": dict(
        intro="Welkom bij de bodyscan. Ga liggen of zitten, in een houding waarin je lichaam goed ondersteund wordt, en sluit je ogen. We reizen met je aandacht langzaam door je lichaam, van je voeten naar je hoofd.",
        purpose="Het doel van deze oefening: opnieuw contact maken met je lichaam, zoals het nu is, zonder iets te willen veranderen. Je oefent om aandachtig en vriendelijk waar te nemen. Vaak kan je lichaam daardoor ontspannen, maar dat hoeft niet.",
        reminder="Even ter herinnering: bij de bodyscan gaat het om opmerken, niet om ontspannen of iets bereiken. Alles wat je voelt, mag er zijn.",
        steps=[
            ("Breng je aandacht naar je voeten. Je tenen, je voetzolen, je hielen. Misschien voel je warmte, koelte of tinteling, of misschien niets. Alles is goed.", 75),
            ("Laat je aandacht nu langzaam omhoog gaan. Je enkels, je onderbenen, je knieën en je bovenbenen. Dan je bekken en je buik, die zachtjes meebeweegt met je adem.", 95),
            ("Breng je aandacht naar je borst, je rug en je schouders. Merk op wat je daar voelt, zonder iets te veranderen. Spanning mag er zijn.", 90),
            ("Ga verder naar je armen en je handen, tot in je vingertoppen. Dan je nek, je gezicht, je kaak, je ogen, en de bovenkant van je hoofd.", 95),
            ("Voel nu je lichaam als één geheel. Van je kruin tot je tenen. Een lichaam dat hier ligt of zit, en ademt.", 60),
        ],
        outro="We ronden de bodyscan af. Beweeg zachtjes je vingers en je tenen. Rek je uit als je dat fijn vindt, en open je ogen op je eigen tempo.",
    ),
    "grounding_54321": dict(
        intro="Welkom bij de vijf-vier-drie-twee-één-oefening. Je komt terug in het hier en nu, via je zintuigen. Bij de eerste stap open je even je ogen. Daarna mag je ze weer sluiten.",
        purpose="Het doel van deze oefening: als je hoofd vol zit of als onrust je overspoelt, breng je je aandacht via je zintuigen terug naar dit moment. Dat geeft houvast en rust.",
        reminder="Even ter herinnering: je zintuigen zijn altijd in het nu. Daarom helpen ze je om terug te komen in dit moment.",
        steps=[
            ("Open je ogen even, en benoem in stilte vijf dingen die je ziet.", 25),
            ("Sluit je ogen nu gerust. Merk vier dingen op die je voelt. Je voeten op de grond, je handen, je kleding, of de lucht op je huid.", 25),
            ("Luister. Benoem drie dingen die je hoort, dichtbij of veraf.", 25),
            ("Twee dingen die je ruikt. Ruik je niets, dan is dat ook goed.", 20),
            ("En één ding dat je proeft.", 15),
        ],
        outro="Merk op hoe je nu hier bent. In dit moment, op deze plek. Open je ogen wanneer je er klaar voor bent.",
    ),
    "rain": dict(
        intro="Welkom bij RAIN. Ga gemakkelijk zitten en sluit je ogen. Breng een gevoel of een situatie voor de geest die je nu bezighoudt. Kies iets kleins om mee te beginnen.",
        purpose="Het doel van deze oefening: in plaats van een moeilijk gevoel weg te duwen, ga je er met zachte aandacht mee om. Herkennen, toelaten, onderzoeken en koesteren. Zo krijgt het gevoel meer ruimte, en jij ook.",
        reminder="Even ter herinnering: RAIN staat voor herkennen, toelaten, onderzoeken en koesteren. Je hoeft niets op te lossen.",
        steps=[
            ("Herkennen. Wat gebeurt er nu in jou? Geef het gevoel zachtjes een naam. Bijvoorbeeld: dit is onrust. Of: dit is verdriet.", 40),
            ("Toelaten. Laat het er even mogen zijn, precies zoals het is. Je hoeft het niet goed te vinden. Alleen ruimte geven.", 45),
            ("Onderzoeken. Waar voel je het in je lichaam? Is het warm, strak of zwaar? En wat heeft dit deel van jou nodig?", 50),
            ("Koesteren. Geef jezelf de vriendelijkheid die je nu nodig hebt. Misschien een hand op je hart, of een zachte zin, zoals: het is oké, ik ben er.", 45),
        ],
        outro="Merk op hoe je je nu voelt, na deze vier stappen. Neem die vriendelijkheid mee. Open je ogen wanneer je er klaar voor bent.",
    ),
    "self_compassion_break": dict(
        intro="Welkom bij de zelfcompassiepauze. Sluit je ogen en denk aan iets dat je op dit moment moeilijk vindt. Merk op hoe dat voelt in je lichaam.",
        purpose="Het doel van deze oefening: jezelf dezelfde vriendelijkheid geven die je aan een goede vriend zou geven. Dat helpt om moeilijke momenten te dragen, zonder jezelf hard te vallen.",
        reminder="Even ter herinnering: zelfcompassie betekent dat je jezelf vriendelijk behandelt, juist als het moeilijk is.",
        steps=[
            ("Zeg in jezelf: dit is een moment van lijden. Erken wat je voelt. Het is moeilijk, en dat mag je zien.", 30),
            ("Lijden hoort bij het leven. Je bent hierin niet alleen. Ook andere mensen voelen zich soms zo.", 30),
            ("Leg een hand op je hart, of op een andere plek die troost geeft. Voel de warmte van je hand. En vraag jezelf: mag ik vriendelijk zijn voor mezelf?", 45),
        ],
        outro="Neem deze warmte mee in de rest van je dag. Open je ogen wanneer je er klaar voor bent.",
    ),
    "loving_kindness": dict(
        intro="Welkom bij liefdevolle vriendelijkheid. Ga gemakkelijk zitten, sluit je ogen en adem een paar keer rustig. We sturen in stilte goede wensen, eerst naar jezelf, en dan steeds verder.",
        purpose="Het doel van deze oefening: warmte en vriendelijkheid oefenen, voor jezelf en voor anderen. Het gaat niet om een bepaald gevoel oproepen, maar om de intentie. Die mag groeien.",
        reminder="Even ter herinnering: het gaat om de goede wens, niet om een bijzonder gevoel. Ook als je weinig voelt, oefen je.",
        steps=[
            ("Wens jezelf in stilte toe: mag ik veilig zijn. Mag ik gezond zijn. Mag ik met rust zijn.", 60),
            ("Breng nu iemand voor de geest die je dierbaar is. Wens die persoon hetzelfde toe: mag je veilig zijn, gezond, en met rust.", 60),
            ("Denk nu aan iemand die je nauwelijks kent. Iemand neutraal. Wens ook die persoon in stilte het goede toe.", 55),
            ("Als dat lukt, denk dan aan iemand met wie het moeilijk loopt. Wens ook die persoon toe: mag je veilig zijn, gezond en met rust. Lukt het niet, keer dan terug naar jezelf.", 60),
            ("Laat je wensen nu uitdijen naar alle levende wezens, overal. Mogen alle wezens gelukkig zijn.", 50),
        ],
        outro="Laat de oefening rustig uitklinken. Neem deze vriendelijkheid mee. Open je ogen wanneer je er klaar voor bent.",
    ),
}
GUIDED_SILENCE = {}
for gid, t in GUIDED.items():
    for k in ("intro", "purpose", "reminder", "outro"):
        L[f"{gid}_{k}"] = t[k]
    for i, (text, sil) in enumerate(t["steps"], 1):
        L[f"{gid}_step{i}"] = text
    GUIDED_SILENCE[gid] = [s for _, s in t["steps"]]

L.update({
    "silent_intro": "Welkom bij de stille zit. Ga rechtop zitten en sluit je ogen. Ik ben nu even stil. Een zachte klank geeft het einde aan.",
    "silent_purpose": "Het doel van deze oefening: gewoon zitten, zonder begeleiding. Je oefent om bij jezelf te blijven, ook in de stilte. Dwaal je af, keer dan rustig terug naar je adem.",
    "silent_reminder": "Even ter herinnering: in de stilte hoef je niets te bereiken. Zitten en opmerken is genoeg.",
    "silent_outro": "De tijd is om. Neem nog even de tijd om na te voelen, en open dan je ogen.",
    "anapana_mini_10_purpose": "Het doel van Anapana: je geest kalmeren en scherper maken, door alleen de natuurlijke adem waar te nemen zoals hij is. Je stuurt niets. Je traint aandacht en gelijkmoedigheid, de basis van de Vipassana-traditie van S.N. Goenka.",
    "anapana_mini_10_reminder": "Even ter herinnering: bij Anapana neem je de adem alleen waar, zonder hem te veranderen. Zo wordt je geest rustiger en scherper.",
    "anapana_deep_20_purpose": "Het doel van deze langere Anapana: met langere stiltes je concentratie verdiepen. Hoe fijner je de aanraking van de adem bij je neusgaten voelt, hoe scherper en rustiger je geest wordt.",
    "anapana_deep_20_reminder": "Even ter herinnering: deze langere zit verdiept je concentratie. Waarnemen, niet sturen. Afdwalen is normaal. Terugkeren is de oefening.",
    "metta_closing_10_purpose": "Het doel van Metta: de rust die je opbouwt delen, met jezelf en met alle wezens om je heen. In de traditie sluit je er een meditatie mee af. Het gaat om de goede wens, met een open hart.",
    "metta_closing_10_reminder": "Even ter herinnering: met Metta deel je de rust en harmonie die je opbouwde. De goede wens is genoeg.",
})

if __name__ == "__main__":
    root = pathlib.Path(__file__).resolve().parents[1]
    out = root / "app/src/main/assets/voice_lines.json"
    out.write_text(json.dumps({"lines": L, "guided_silence_seconds": GUIDED_SILENCE}, ensure_ascii=False, indent=1), encoding="utf-8")
    print(len(L), "lines,", sum(len(v) for v in L.values()), "chars ->", out)
