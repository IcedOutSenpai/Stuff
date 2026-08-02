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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.aetherbruch.daten.Spielstand
import de.aetherbruch.ui.komponenten.Abschnitt
import de.aetherbruch.ui.komponenten.Kopfzeile
import de.aetherbruch.ui.komponenten.Sigillknopf
import de.aetherbruch.ui.theme.Farben

/**
 * Einstiegspunkt fuer Online-Duelle.
 *
 * Der Duellserver wird bewusst nicht mitgeliefert betrieben: Es gibt keinen
 * zentralen Dienst, sondern jeder hostet seinen eigenen. Deshalb steht die
 * Serveradresse hier ganz oben statt in versteckten Einstellungen.
 */
@Composable
fun OnlineLobbyScreen(
    stand: Spielstand,
    aufZurueck: () -> Unit,
    aufStandGeaendert: (Spielstand) -> Unit,
) {
    var adresse by remember { mutableStateOf(stand.serverAdresse) }
    var name by remember { mutableStateOf(stand.spielername) }
    var status by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(Farben.Tiefschwarz)) {
        Kopfzeile("Online-Duell", aufZurueck)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
        ) {
            Abschnitt("Spielername")
            Eingabefeld(name) { name = it }

            Abschnitt("Duellserver")
            Eingabefeld(adresse) { adresse = it }
            Text(
                "Zum Beispiel ws://192.168.1.20:8080 fuer einen Server im selben WLAN. " +
                    "Im Android-Emulator erreichst du den Rechner unter ws://10.0.2.2:8080.",
                color = Farben.Gedaempft,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(top = 6.dp),
            )

            Spacer(Modifier.height(16.dp))
            Sigillknopf(
                beschriftung = "Einstellungen sichern",
                aufKlick = {
                    aufStandGeaendert(stand.copy(serverAdresse = adresse.trim(), spielername = name.trim()))
                    status = "Gesichert."
                },
            )

            Abschnitt("Duell suchen")
            Sigillknopf(
                beschriftung = "Schnelles Duell",
                unterzeile = "Sucht einen Gegner in der Warteschlange des Servers",
                betont = true,
                aufKlick = {
                    status = "Der Verbindungsaufbau ist noch nicht angebunden. " +
                        "Der Duellserver liegt im Modul :server und laesst sich mit " +
                        "./gradlew :server:run starten."
                },
            )

            status?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Farben.Sigillgold, fontSize = 12.sp, lineHeight = 17.sp)
            }

            Abschnitt("So richtest du einen Server ein")
            Hinweis("1", "Auf einem Rechner im selben Netz das Projekt auschecken.")
            Hinweis("2", "./gradlew :server:run starten -- der Server lauscht auf Port 8080.")
            Hinweis("3", "Die IP dieses Rechners oben eintragen, auf beiden Geraeten.")
            Hinweis(
                "4",
                "Der Server ist autoritativ: Er fuehrt dieselbe Regel-Engine aus wie die App " +
                    "und schickt jedem Spieler nur, was dieser sehen darf.",
            )

            Spacer(Modifier.height(28.dp))
        }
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
