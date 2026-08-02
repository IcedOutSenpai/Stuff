package de.aetherbruch.ui.online

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.aetherbruch.daten.Spielstand
import de.aetherbruch.daten.deckIstSpielbar
import de.aetherbruch.netz.Duellverbindung
import de.aetherbruch.netz.Verbindungszustand
import de.aetherbruch.ui.duell.OnlineDuellScreen
import de.aetherbruch.ui.komponenten.Abschnitt
import de.aetherbruch.ui.komponenten.Kleinknopf
import de.aetherbruch.ui.komponenten.Kopfzeile
import de.aetherbruch.ui.komponenten.Sigillknopf
import de.aetherbruch.ui.theme.Farben

/**
 * Einstieg in Online-Duelle.
 *
 * Der Duellserver wird nicht zentral betrieben -- jeder hostet seinen eigenen.
 * Deshalb steht die Serveradresse hier ganz oben statt in versteckten
 * Einstellungen, und die Anleitung zum Selbsthosten steht gleich daneben.
 */
@Composable
fun OnlineLobbyScreen(
    stand: Spielstand,
    aufZurueck: () -> Unit,
    aufStandGeaendert: (Spielstand) -> Unit,
) {
    val bereich = rememberCoroutineScope()
    val verbindung = remember { Duellverbindung(bereich) }
    val zustand by verbindung.zustand.collectAsState()
    val sicht by verbindung.sicht.collectAsState()

    var adresse by remember { mutableStateOf(stand.serverAdresse) }
    var name by remember { mutableStateOf(stand.spielername) }
    var raumcode by remember { mutableStateOf("") }

    // Die Verbindung muss beim Verlassen des Bildschirms sicher geschlossen
    // werden, sonst laeuft auf dem Server ein Duell weiter, das niemand spielt.
    DisposableEffect(Unit) {
        onDispose { verbindung.freigeben() }
    }

    // Sobald ein Duell laeuft, uebernimmt das Brett den ganzen Bildschirm.
    if (sicht != null && zustand !is Verbindungszustand.Fehlgeschlagen) {
        OnlineDuellScreen(
            verbindung = verbindung,
            aufVerlassen = aufZurueck,
        )
        return
    }

    val deck = stand.deckOder()
    val deckSpielbar = deckIstSpielbar(deck)

    Column(Modifier.fillMaxSize().background(Farben.Tiefschwarz)) {
        Kopfzeile("Online-Duell", aufZurueck)

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
        ) {
            Zustandszeile(zustand)

            Abschnitt("Spielername")
            Eingabefeld(name) { name = it }

            Abschnitt("Duellserver")
            Eingabefeld(adresse) { adresse = it }
            Text(
                "Zum Beispiel ws://192.168.1.20:8080 fuer einen Server im selben WLAN, " +
                    "oder ws://10.0.2.2:8080 im Android-Emulator. Schema und Pfad werden " +
                    "bei Bedarf ergaenzt.",
                color = Farben.Gedaempft,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 6.dp),
            )

            Abschnitt("Dein Deck")
            Text(
                "${deck.name} · ${deck.fraktion.anzeigename} · ${deck.hauptdeck.size} Karten" +
                    if (deckSpielbar) "" else " · nicht regelkonform",
                color = if (deckSpielbar) Farben.Knochenweiss else Farben.Blutrot,
                fontSize = 13.sp,
            )
            Text(
                "Das Deck waehlst du unter „Duell gegen die KI“. Der Server prueft es " +
                    "bei der Anmeldung erneut.",
                color = Farben.Gedaempft,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 4.dp),
            )

            Abschnitt("Verbinden")
            val verbunden = zustand !is Verbindungszustand.Getrennt &&
                zustand !is Verbindungszustand.Fehlgeschlagen &&
                zustand !is Verbindungszustand.Verbinde

            Sigillknopf(
                beschriftung = if (verbunden) "Verbindung trennen" else "Mit dem Server verbinden",
                unterzeile = if (verbunden) null else "Sichert zugleich Name und Adresse",
                betont = !verbunden,
                aktiv = deckSpielbar,
                aufKlick = {
                    if (verbunden) {
                        verbindung.trennen()
                    } else {
                        aufStandGeaendert(
                            stand.copy(serverAdresse = adresse.trim(), spielername = name.trim()),
                        )
                        verbindung.verbinden(adresse, name.ifBlank { "Duellant" }, deck)
                    }
                },
            )

            if (zustand is Verbindungszustand.Angemeldet || zustand is Verbindungszustand.Wartet) {
                Spacer(Modifier.height(12.dp))
                Sigillknopf(
                    beschriftung = "Schnelles Duell",
                    unterzeile = "In die offene Warteschlange des Servers einreihen",
                    betont = true,
                    aufKlick = { verbindung.schnellesDuell() },
                )
                Spacer(Modifier.height(10.dp))
                Sigillknopf(
                    beschriftung = "Privaten Raum eroeffnen",
                    unterzeile = "Du bekommst einen Code, den du weitergeben kannst",
                    aufKlick = { verbindung.raumErstellen() },
                )

                Abschnitt("Einem Raum beitreten")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Eingabefeld(raumcode) { raumcode = it.uppercase().take(6) }
                    }
                    Spacer(Modifier.width(10.dp))
                    Kleinknopf("Beitreten", aktiv = raumcode.length == 6) {
                        verbindung.raumBetreten(raumcode)
                    }
                }
            }

            Abschnitt("Einen eigenen Server betreiben")
            Hinweis("1", "Das Projekt auf einem Rechner im selben Netz auschecken.")
            Hinweis("2", "./gradlew :server:run starten — oder docker compose up --build.")
            Hinweis("3", "Die IP dieses Rechners oben eintragen, auf beiden Geraeten.")
            Hinweis(
                "4",
                "Der Server ist autoritativ: Er fuehrt dieselbe Regel-Engine aus wie die App " +
                    "und schickt jedem Spieler nur, was dieser sehen darf. Es gibt keine " +
                    "Accounts und keinen zentralen Dienst.",
            )

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun Zustandszeile(zustand: Verbindungszustand) {
    val (text, farbe) = when (zustand) {
        Verbindungszustand.Getrennt -> "Nicht verbunden" to Farben.Gedaempft
        Verbindungszustand.Verbinde -> "Verbinde …" to Farben.Sigillgold
        Verbindungszustand.Angemeldet -> "Angemeldet — bereit fuer ein Duell" to Farben.Giftgruen
        is Verbindungszustand.Wartet -> if (zustand.raumcode != null) {
            "Raumcode: ${zustand.raumcode} — warte auf einen Gegner" to Farben.SigillgoldHell
        } else {
            "In der Warteschlange (${zustand.inWarteschlange})" to Farben.Sigillgold
        }
        is Verbindungszustand.ImDuell -> "Im Duell gegen ${zustand.gegnername}" to Farben.Giftgruen
        is Verbindungszustand.Beendet -> "Duell beendet: ${zustand.grund}" to Farben.Knochenweiss
        is Verbindungszustand.Fehlgeschlagen -> zustand.meldung to Farben.Blutrot
    }

    Spacer(Modifier.height(12.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Farben.Nachtblau)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = farbe, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp)
    }
}

@Composable
private fun Eingabefeld(wert: String, aufAenderung: (String) -> Unit) {
    BasicTextField(
        value = wert,
        onValueChange = aufAenderung,
        singleLine = true,
        textStyle = TextStyle(color = Farben.Knochenweiss, fontSize = 14.sp),
        cursorBrush = SolidColor(Farben.Sigillgold),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Farben.Schiefer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

@Composable
private fun Hinweis(nummer: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Text(nummer, color = Farben.Sigillgold, fontSize = 12.sp)
        Spacer(Modifier.width(10.dp))
        Text(text, color = Farben.Gedaempft, fontSize = 12.sp, lineHeight = 17.sp)
    }
}
