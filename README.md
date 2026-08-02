# ÄTHERBRUCH — Duell der Sigille

Ein Android-Sammelkartenspiel im Geist von Yu-Gi-Oh!, Magic und Hearthstone:
Monster, Zauber-, Feld- und Fallenkarten, vier Fraktionen, ein KI-Gegner und ein
Online-Modus über einen selbst gehosteten Duellserver.

Alle Kartenbilder werden **auf dem Gerät erzeugt** — das Projekt enthält keine
einzige Bilddatei.

---

## Schnellstart

**Nur spielen:** Die fertige APK liegt als Artefakt jedes CI-Laufs bereit —
im Reiter *Actions* einen grünen Lauf öffnen und `aetherbruch-debug-apk`
herunterladen. Auf dem Telefon muss die Installation aus unbekannten Quellen
erlaubt sein.

**Selbst bauen:**

```bash
./gradlew engineTest           # Regel-Engine, Protokoll und Server (kein Android SDK nötig)
./gradlew :app:assembleDebug   # APK — braucht ein Android SDK
./gradlew :server:run          # Duellserver auf Port 8080
```

---

## Das Spiel

Beide Duellanten starten mit **4000 Lebenspunkten**. Ressource ist der
**Äther**: Das Maximum steigt pro eigenem Zug um 1 bis höchstens 10 und füllt
sich jede Runde vollständig auf. Nicht verbrauchter Äther verfällt.

Zugablauf: Ziehphase → Hauptphase I → Kampfphase → Hauptphase II → Endphase.

### Vier Wege auf das Feld

Das ist der Kern des Spiels — kein Deck kommt mit nur einem davon aus.

| Weg | Voraussetzung |
|---|---|
| **Normalbeschwörung** | Stufe 1–3: nur Äther zahlen. Alternativ verdeckt setzen. |
| **Opferbeschwörung** | Titanen der Stufe 4–5: Äther **und** eigene Monster mit Stufensumme ≥ Stufe − 2. |
| **Verschmelzung** | Aus dem Ätherdeck, wenn die genannten Materialmonster offen im eigenen Feld liegen. |
| **Sigillbeschwörung** | Ein Ritualzauber holt sein Ritualmonster aus der Hand — gegen Opfer mit passender Stufensumme, vom Feld oder aus der Hand. |

### Kampf

Monster liegen in **Angriffs-** oder **Verteidigungsposition** und können
verdeckt gesetzt werden; beim Angriff decken sie auf und ihr **Wendeeffekt**
wirkt, *bevor* gerechnet wird.

- **Angriff gegen Angriff** — höherer Wert gewinnt, die Differenz trifft den
  Verlierer als Lebensschaden. Gleichstand: beide fallen, kein Schaden.
- **Angriff gegen Verteidigung** — höherer Angriff zerstört, richtet aber
  keinen Lebensschaden an (außer mit *Durchbruch*). Geringerer Angriff prallt
  ab: die Differenz trifft den **Angreifer**.
- **Direktangriff** nur bei leerem gegnerischen Feld.

### Fallen

Werden verdeckt gesetzt und kosten den Äther **beim Setzen** — das Auslösen ist
kostenlos. Ohne diese Regel wären sie praktisch unspielbar, weil dem
reagierenden Spieler im gegnerischen Zug kein frischer Äther zur Verfügung
steht. Sie lösen frühestens ab dem nächsten Zug aus; pro Auslöser wirkt
höchstens eine Falle.

### Fraktionen

**Aschefeste** (Feuer, Tempo, Durchbruch) · **Tiefenhain** (Wasser, Kartenzug,
Zurückwerfen) · **Rankenmoor** (Natur, Verteidigung, Sprosslinge) ·
**Zwielichtorden** (Schatten, Friedhof, Rituale) · **Wanderer** (fraktionslos,
in jedem Deck spielbar).

Rund 70 Karten, je ein Starterdeck pro Fraktion. Die gemessenen Siegquoten der
vier Starterdecks liegen zwischen 46 % und 57 % bei durchschnittlich 20 Zügen
pro Duell — ein Test hält diesen Korridor fest.

---

## Aufbau

```
:core        reines Kotlin/JVM — Modell, Regel-Engine, Kartenkatalog, KI, Sichtfilterung
:protocol    reines Kotlin/JVM — Wire-DTOs für den Online-Modus
:server      Ktor/Netty — autoritativer Duellserver, nutzt :core unverändert
:app         Android/Jetpack Compose — Oberfläche und prozedurales Artwork
```

`:core`, `:protocol` und `:server` bauen **ohne Android SDK**. `settings.gradle.kts`
bindet `:app` nur ein, wenn ein SDK vorhanden ist (`ANDROID_HOME`,
`ANDROID_SDK_ROOT` oder `local.properties`) — sonst würde ein nicht auflösbares
Android Gradle Plugin die gesamte Konfiguration scheitern lassen, auch für die
davon unabhängigen Module.

### Prozedurales Artwork

Jede Karte leitet ihren Startwert aus ihrer ID ab (`stabilerHash`), gezeichnet
wird mit Compose-Canvas in Ebenen: Himmel-Verlauf, ferne Silhouetten aus
Wertrauschen, ein Mittelmotiv je Kartentyp (Kreatursilhouette, Sigill,
Bruchglas, Landschaft), Lichtpunkte und Vignette. Die Palette kommt aus der
Fraktion, die Silhouette aus dem Archetyp.

Gleiche Karte ⇒ gleiches Bild, auf jedem Gerät. Die Geometrie entsteht in
`Modifier.drawWithCache` einmal pro Größe statt pro Frame.

### Online-Modus

Der Server ist **autoritativ**: Der Client schickt nur eine `Aktion`
(Absichtserklärung), der Server führt dieselbe `:core`-Engine aus, validiert und
antwortet mit der **redigierten** Sicht jedes Spielers. In einem Spiel mit
verdeckten Fallen ist das keine Kür — würde der volle Zustand geschickt und
erst der Client ausblenden, ließe sich die gegnerische Hand aus einem
Netzwerkmitschnitt lesen. Ein Test prüft, dass die verborgenen Daten nicht
einmal in der serialisierten Sicht auftauchen.

Es gibt **keinen zentralen Dienst**: Jeder hostet seinen eigenen Server.

```bash
./gradlew :server:run     # oder:
docker compose up --build
```

Danach in der App unter *Online-Duell* die Adresse eintragen, etwa
`ws://192.168.1.20:8080` im Heimnetz oder `ws://10.0.2.2:8080` im Emulator.
Es gibt keine Accounts (nur Name und Geräte-Sitzung) und keine
Anti-Cheat-Maßnahmen über die Serverautorität hinaus.

---

## Tests

```bash
./gradlew engineTest
```

85 Tests, die tatsächlich Regeln prüfen statt Struktur:

- **Beschwörung** — Kosten, Opfer-Stufensummen, Fusionsmaterialien, Rituale
- **Kampf** — alle Positionskombinationen inkl. Rückschaden an den Angreifer,
  Durchbruch, Erstschlag, Wächterzwang, Angriffsverbot im Beschwörungszug
- **Fallen** — Unterbrechung des laufenden Vorgangs, „frühestens ab dem
  nächsten Zug“, Annullierung vor dem Beschwörungseffekt
- **Feldzauber** — Auren wirken und verschwinden mit ihrer Quelle
- **Sichtfilterung** — gegnerische Hand, Deck und verdeckte Karten tauchen
  nirgends auf, auch nicht serialisiert
- **Katalog** — eindeutige IDs, gültige Materialien, spielbare Starterdecks
- **Selbstspiel** — 208 vollständige KI-Duelle laufen ohne Ausnahme durch
- **Server** — echte WebSocket-Clients, Serverautorität, Raumcodes

Das Android-Modul wird von GitHub Actions gebaut; erst ein grüner
`Android-APK`-Job belegt, dass die Oberfläche kompiliert.
