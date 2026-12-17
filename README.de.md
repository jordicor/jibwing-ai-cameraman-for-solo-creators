# Jibwing — KI-Kameramann für Solo-Creator

**Deine Filmcrew. Auch wenn du allein drehst.**

[English](README.md) · [Español](README.es.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · **Deutsch**

[![Claudia filmt allein auf einer Dachterrasse: Ihre KI schlägt einen halben Schritt ins Licht vor, zoomt auf 2x und startet die Aufnahme](docs/images/jibwing-rooftop.webp)](https://youtu.be/0fi3qzldwiQ)

Wenn du dich selbst filmst, stehst du genau an dem einen Ort, von dem aus du die Einstellung nicht beurteilen kannst. Jibwing stellt dir eine KI hinter die Kamera. Sie schaut durch deine DJI Osmo Pocket 3, während du über deine Kopfhörer mit ihr sprichst, und das Gespräch läuft weiter, während du auf deine Position gehst. Du kannst fragen, wie das Licht auf dein Gesicht fällt, und sie eine Minute später die Kamera etwas nach oben neigen und die Aufnahme starten lassen.

Die KI ist ein Spitzenmodell deiner Wahl: Claude, Gemini, GPT oder Grok. Du sprichst mit ihr wie mit jemandem aus deiner Crew, über die Einstellung oder über alles andere, und Befehle musst du keine lernen.

Jibwing besteht aus einer Android-App und einem kleinen Server, den du selbst betreibst. Es ist kostenlos und Open Source unter der MIT-Lizenz und nutzt dein eigenes KI-Konto, also bezahlst du den Anbieter direkt für das, was du nutzt.

## In Aktion

| <a href="https://youtu.be/0fi3qzldwiQ"><img src="docs/images/ad-rooftop.jpg" width="230" alt="One-woman crew: Claudia filmt allein auf einer Dachterrasse"></a> | <a href="https://youtu.be/0EyBk-kMTGQ"><img src="docs/images/ad-scout.jpg" width="230" alt="Where should I film? Claudia sucht mit ihrer KI einen Drehort im Park"></a> | <a href="https://youtube.com/shorts/C7TV2X1HXIY"><img src="docs/images/ad-whisper.jpg" height="129" alt="Shhh... Claudia flüstert ihrer KI in einer Bibliothek etwas zu"></a> |
| --- | --- | --- |
| **Auf dem Dach** (0:29). Mochi schlägt einen halben Schritt ins Licht vor. Claudia bittet um 2x Zoom und um die Aufnahme, und Mochi bestätigt, dass der Take gespeichert ist. | **Auf der Suche nach einem ruhigen Ort** (0:54). Sie probieren eine Bank im Gegenlicht, einen lauten Brunnen und eine ruhigere Treppe. Bevor Mochi ihr folgt, soll Claudia vier Finger hochhalten. | **Ein Flüstern in der Bibliothek** (0:15). Vom anderen Ende des Raums flüstert Claudia „Mochi… closer“ in ihre Kopfhörer. Der Bildausschnitt wird enger, und nur sie hört die Antwort. |

Mochi heißt der Assistent in diesen Videos. Deinem gibst du einen beliebigen Namen und rufst ihn bei diesem Namen.

### Are We Rolling?

<a href="https://youtu.be/SBn1annhzdc"><img src="docs/images/are-we-rolling.jpg" width="720" alt="Are We Rolling? Claudias Musikvideo"></a>

Claudia hat daraus sogar einen Song gemacht. [**Are We Rolling?**](https://youtu.be/SBn1annhzdc) (2:54) ist ihr komplettes Musikvideo, allein gedreht auf einer Dachterrasse in der Abenddämmerung, nachts in einer Gasse in Seoul und einer Seitenstraße in Tokio, in einem Park und in einer Bibliothek. Achte auf die Tauben.

## Was Jibwing kann

Jibwing verbindet das Modell mit der Kamera, den Mikrofonen und dem Smartphone. Das Modell denkt selbst, also kann es dein Skript mit dir besprechen, über eine Szene nachdenken, eine Frage beantworten, die nichts mit Filmen zu tun hat, oder etwas im Web nachschlagen. Wenn es handeln muss, nutzt es die Werkzeuge von Jibwing: Es schaut noch einmal hin, misst Bild oder Ton, bewegt die Pocket, startet die Aufnahme und prüft das Ergebnis, bevor es dir sagt, dass es geklappt hat.

### Ein echtes Gespräch

Ruf die KI beim Namen, unterbrich sie mitten im Satz und frag nach, wie du es bei einem Menschen tun würdest. Du kannst zehn Minuten über dein Intro reden und dann sagen „okay, etwas näher, und Aufnahme“, ohne den Modus zu wechseln. Bitte sie, sich eine Notiz zum Drehort zu merken, und beim nächsten Mal hat sie sie noch. Sie kennt auch die App: Frag, was sie kann oder wo eine Einstellung ist, und sie antwortet anhand von Jibwings eigener Anleitung in deiner Sprache.

### Die Einstellung messen

„Wie fällt das Licht auf mein Gesicht?“ Die KI holt sich ein frisches Bild von der Pocket und misst es: RGB- und Luminanz-Histogramme, wie viel vom Bild in den Tiefen oder Lichtern liegt, die Helligkeit in einem 3x3-Raster und die Kantenschärfe. Sie kann dein Gesicht mit dem Hintergrund vergleichen, um zu erklären, warum ein Platz im Gegenlicht nicht funktioniert, und dann vorschlagen, wo du dich hinstellen sollst.

### Den Drehort anhören

„Wie laut ist es hier?“ Sie nimmt 30 Sekunden Umgebungsgeräusch auf, oder 60, wenn der Lärm kommt und geht, und auf Wunsch eine Probe deiner Stimme. Sie meldet Pegel, Spitzen und Frequenzbänder und sagt dir, mit welchem Mikrofon sie gemessen hat. Die Analyse läuft auf deinem Server. Vergleiche den Brunnen und die Treppe anhand von Zahlen, bevor du dich entscheidest.

### Die Pocket 3 steuern

Schwenken, Neigen, Zoomen und Stoppen. Über WLAN startet und stoppt sie die Aufnahme der Pocket auf deren eigene microSD-Karte, prüft, ob die Kamera wirklich aufnimmt, und bestätigt später, dass der Take gespeichert wurde. Solange die Pocket aufnimmt, hält sich der Assistent zurück, damit deine Moderation aus dem Gespräch bleibt, und meldet sich erst wieder, wenn du kurz pausierst und ihn beim Namen rufst. Sie liest Einstellungen wie Belichtung und Weißabgleich aus, ändert sie und liest sie erneut aus, um die Änderung zu bestätigen. Wenn der Bildausschnitt besser sein könnte, bewegt sie entweder selbst die Kamera oder bittet dich, dich zu bewegen, denn sie weiß, dass die Pocket schwenken, neigen und zoomen, aber nicht das Stativ versetzen kann. Ist die Pocket per USB als Webcam verbunden, stehen dir Vorschau, Schwenken, Neigen und manuelle Bildgestaltung zur Verfügung.

### Der Person folgen, die darum bittet

Bevor sie ActiveTrack einschaltet, bittet sie dich, eine zufällige Anzahl Finger hochzuhalten, damit sie weiß, wem sie folgen soll. Eine Gesichtsreferenz behält sie nur für diese Sitzung, und sobald die Pocket das Ziel erfasst hat, prüft sie ein neues Bild: genau ein Gesicht im Tracking-Rahmen, und zwar das richtige. Schlägt diese Prüfung fehl, beendet sie das Tracking. Mit „Folge mir wieder“ erfasst sie dich wieder. Um ein Objekt zu verfolgen („verfolg den roten Ballon weiter“), sucht sie es in einem frischen Bild und bittet dich, mit einem gesprochenen zweistelligen Code zu bestätigen.

### Die Szene erkunden und eine Einstellung wiederfinden

Bei feststehendem Stativ kann die Pocket etwa 240 Grad in sechs Ansichten abschwenken, zum Ausgangspunkt zurückkehren und sich für die Sitzung eine Karte der Szene merken. Später dreht sie sich bei „geh zurück zur Treppe“ dorthin und schaut erneut hin, um den Bildausschnitt zu prüfen. Wenn du auf dem Server Vorschlagsbilder einschaltest, kann sie aus der aktuellen Ansicht auch ein Bild einer vorgeschlagenen Pose oder Komposition erstellen und auf deinem Smartphone zeigen. Ein Tippen verkleinert es in eine Ecke, damit du es mit dem Live-Bild vergleichen kannst.

### Du entscheidest, wie sie hört, spricht und sieht

Mikrofon und Sprachausgabe der KI wählst du getrennt. Nutze deine Kopfhörer für beides, und niemand sonst hört sie. Du gibst deinen Freunden bei einem Treffen Regieanweisungen? Leg ihre Stimme auf den Lautsprecher des Smartphones, damit sie allen sagt, wo sie stehen sollen, während du über deine Kopfhörer weiter mit ihr sprichst. Du kannst sie auch bitten, während des Gesprächs umzuschalten.

Neben der Pocket kann sie durch die Front- oder Rückkamera des Smartphones schauen, wenn du es erlaubst. Zeig ihr die Umgebung mit dem Smartphone, während die Pocket die Einstellung hält. Mit Gemini Live kannst du schnelle Wechsel, über 70 Sprachen mit optionalem Reasoning oder kontinuierliches Duplex-Gespräch wählen und das Bild-Coaching einschalten: Die KI bekommt bis zu ein Pocket-Bild pro Sekunde (im Duplex-Modus sogar während sie spricht) und meldet sich von selbst, wenn sie etwas sieht, das sich zu korrigieren lohnt.

## So funktioniert es

```mermaid
flowchart LR
    pocket["DJI Osmo Pocket 3"] <-->|"WLAN + Bluetooth oder USB"| phone["Android-Smartphone<br/>Jibwing-App"]
    earbuds["Deine Kopfhörer"] <-->|"Stimme"| phone
    phone <-->|"sicherer WebSocket"| server["Dein Server<br/>Jibwing + Opticnerve"]
    server <-->|"dein API-Schlüssel"| ai["KI-Anbieter deiner Wahl<br/>Claude, Gemini, GPT, Grok"]
```

Die App steuert die Pocket und überträgt den Ton des Gesprächs. Dein Server verwahrt die API-Schlüssel, erkennt den Namen des Assistenten, bevor er ein Gespräch startet, führt die Bild- und Tonmessungen durch und spricht mit dem KI-Anbieter. Das Smartphone bekommt nur ein Kopplungstoken. Die Pocket nimmt dein Video auf ihre eigene microSD-Karte auf.

## Deine Daten

Jibwing hat kein eigenes Konto und keinen eigenen Cloud-Dienst: Es läuft auf deinem Smartphone und deinem Server. Um mit dir zu sprechen und die Einstellung zu sehen, schickt Jibwing den Ton, die Bilder und die Prompts, die es braucht, über dein Konto an den KI-Anbieter, den du gewählt hast. Das Erkennen des Assistentennamens und der Gesichtsabgleich fürs Folgen laufen auf deinem Server, und die Gesichtsreferenz bleibt nur für diese Sitzung im Arbeitsspeicher.

## Loslegen

**Was du brauchst**

- Ein Smartphone mit Android 13 oder neuer. Eine iOS-App gibt es nicht.
- Eine DJI Osmo Pocket 3.
- Einen Computer oder Server, den du selbst betreibst, mit Python 3.11+, [uv](https://docs.astral.sh/uv/) und ffmpeg. Das Smartphone erreicht ihn über eine vertrauenswürdige HTTPS/WSS-Adresse: dein eigenes Zertifikat, einen Reverse Proxy oder einen Tunnel.
- Ein Konto bei einem KI-Anbieter. Die Anleitung nutzt ElevenLabs Agents, das mit einem einzigen Schlüssel Spracherkennung, Modell (standardmäßig Claude) und Stimme abdeckt. Gemini Live und OpenAI Realtime funktionieren auch, ebenso xAI, wobei Grok keine Bilder sehen kann. Gemini und Grok suchen selbst im Web; Claude und GPT suchen über einen ChatGPT-Plan, der mit `jibwing chatgpt login` auf deinem Server angemeldet ist.

Jibwing selbst ist kostenlos. Dein KI-Anbieter rechnet deine Nutzung ab. Den Server einzurichten kostet derzeit noch etwas Arbeit, und für alle, die sich das sparen möchten, kommt vielleicht später eine gehostete Plug-and-play-Option. Selbst gehostet bekommst du alles, was Jibwing kann.

Getestet mit den Smartphones Galaxy S25 Ultra und Galaxy S22 Ultra, einer DJI Osmo Pocket 3 und Galaxy Buds3 Pro.

**Installation**

Installiere den Server und seine Engine aus dem Release:

```sh
uv tool install "jibwing @ https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/archive/refs/tags/v0.2.1.zip"
```

Installiere dann die APK aus demselben [GitHub-Release](https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/releases) auf deinem Smartphone. Wenn die HTTPS/WSS-Route steht, richte den Server ein und starte ihn (ersetze die Adresse und den Dateipfad):

```sh
jibwing setup --hearing                 # local recognition of the assistant's name
jibwing secrets set ELEVENLABS_API_KEY  # asks for the key with hidden input
jibwing models fetch                    # face models, only needed for person following
jibwing start --gateway --provider elevenlabs --public-url wss://YOUR_SERVER/session --pairing-file /YOUR_PRIVATE_DIRECTORY/jibwing-pairing.json
```

Importiere die Kopplungsdatei in der App, verbinde die Pocket, starte ein Gespräch und sag den Namen des Assistenten. Die Anleitung [Erste Schritte](docs/getting-started.md) erklärt jeden Schritt, auch die sichere Route und die anderen Anbieter.

## Dokumentation

- [Erste Schritte](docs/getting-started.md): Server, sicheres Gateway, ElevenLabs-Agent und Android-Build.
- [Die Android-App](docs/app.md): ihre Bildschirme, die Einrichtung und das Audio-Routing.
- [Companion-Referenz](docs/companion.md): das Gespräch, seine Anbieter und die Werkzeuge der KI.

Die Anleitungen sind auf Englisch.

Jibwing ist ein kleines Python-Paket, fest an Opticnerve v0.3.0 gebunden, plus die Android-App. [Opticnerve](https://github.com/jordicor/opticnerve) ist die offene Engine, die Kamera-Augen mit KI-Gehirnen verbindet, und [MyCamIsAlive](https://github.com/jordicor/mycamisalive) nutzt sie für Heimkameras. Nichts an der Engine bleibt unter Verschluss.

## Lizenz und Mitwirken

MIT. Modelle und Abhängigkeiten von Drittanbietern behalten ihre eigenen Lizenzen: Das ArcFace-Gesichtsmodell, das für das Folgen von Personen genutzt wird, ist nur für die nicht kommerzielle Nutzung lizenziert. Jibwing ist ein unabhängiges Projekt, weder mit DJI verbunden noch von DJI unterstützt. DJI, Osmo und ActiveTrack sind Marken von SZ DJI Technology Co., Ltd., andere Produktnamen gehören ihren jeweiligen Inhabern.

Fehler, Ideen und Berichte von echten Drehs sind in den [Issues](https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/issues) willkommen, Pull Requests ebenso.

## Wer dahintersteht

**Ein Labor von OjoCentauri.** OjoCentauri ist die KI-Sparte von Acerting Art Inc. mit Sitz in Florida. Jibwing wird von [Jordi Cor](https://jordicor.com) entwickelt.

Jordi macht Tonaufnahmen im Freien, meist allein, mit einem binauralen Kunstkopf Neumann KU100 und Kinokameras. Das ist die Arbeit hinter Acerting Art auf YouTube (433.000 Abonnenten, über 318 Mio. Aufrufe). Außerdem war er YouTube-Certified-Berater und hat mit mehr als 30 Kanälen gearbeitet, darunter mit dem FC Barcelona. Jibwing ist die Filmcrew, die er nie hatte.

Verfolge die Entwicklung: [YouTube](https://youtube.com/@JordiCor) · [LinkedIn](https://www.linkedin.com/in/jordicor/) · [X](https://x.com/jordicor)

Mehr aus dem Labor: [GranSabio](https://gransabio.jordicor.com), dazu Aurvek, Axiotheon, KatariShoji und Atagia auf [jordicor.com](https://jordicor.com).
