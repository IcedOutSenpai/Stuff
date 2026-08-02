package de.aetherbruch.ui.regeln

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.aetherbruch.model.Balance
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.ui.komponenten.Kopfzeile
import de.aetherbruch.ui.menue.Fraktionszeile
import de.aetherbruch.ui.theme.Farben

/**
 * Die Regeln im Klartext.
 *
 * Ein Spiel mit drei Beschwoerungswegen, Kampfpositionen und Fallen laesst sich
 * nicht allein ueber die Oberflaeche erklaeren. Der Bildschirm liest sich in
 * der Reihenfolge, in der man die Regeln beim Spielen braucht.
 */
@Composable
fun RegelnScreen(aufZurueck: () -> Unit) {
    val balance = Balance.STANDARD

    Column(Modifier.fillMaxSize().background(Farben.Tiefschwarz)) {
        Kopfzeile("Regeln", aufZurueck)

        LazyColumn(Modifier.weight(1f).padding(horizontal = 18.dp)) {

            item {
                Ueberschrift("Ziel des Duells")
                Absatz(
                    "Beide Duellanten starten mit ${balance.startLebenspunkte} Lebenspunkten. " +
                        "Wer seinen Gegner auf null bringt, gewinnt. Ebenso gewinnt, wessen Gegner " +
                        "keine Karte mehr ziehen kann.",
                )

                Ueberschrift("Aether")
                Absatz(
                    "Aether ist die Ressource fuer alles. Zu Beginn jedes eigenen Zuges steigt dein " +
                        "Maximum um 1, bis hoechstens ${balance.maximalerAether}, und fuellt sich " +
                        "vollstaendig auf. Nicht verbrauchter Aether verfaellt -- er laesst sich " +
                        "nicht in die naechste Runde mitnehmen.",
                )

                Ueberschrift("Der Zugablauf")
                Regelzeile("1 · Ziehphase", "Du ziehst eine Karte. Wer beginnt, zieht in seinem ersten Zug nicht.")
                Regelzeile("2 · Hauptphase I", "Beschwoeren, Zauber spielen, Fallen setzen, Positionen wechseln.")
                Regelzeile("3 · Kampfphase", "Angriffe erklaeren.")
                Regelzeile("4 · Hauptphase II", "Wie Hauptphase I -- fuer alles, was du nach dem Kampf noch tun willst.")
                Regelzeile("5 · Endphase", "Zeitlich begrenzte Effekte enden, ueberzaehlige Handkarten fallen weg.")
            }

            item {
                Ueberschrift("Die drei Beschwoerungswege")
                Absatz(
                    "Das Herzstueck des Spiels. Jedes Deck sollte mehr als einen davon bedienen -- " +
                        "wer nur auf einen setzt, steht ohne ihn mit leeren Haenden da.",
                )
                Regelzeile(
                    "Normalbeschwoerung",
                    "Monster der Stufe 1 bis 3: einfach die Aetherkosten zahlen. " +
                        "Alternativ verdeckt setzen -- dann liegt das Monster in " +
                        "Verteidigungsposition und der Gegner sieht nicht, was ihn erwartet.",
                )
                Regelzeile(
                    "Opferbeschwoerung",
                    "Titanen der Stufe 4 und 5 verlangen zusaetzlich eigene Monster als Opfer, " +
                        "deren Stufensumme mindestens Stufe minus 2 betraegt. Ein Titan der Stufe 5 " +
                        "kostet also Opfer mit Stufensumme 3.",
                )
                Regelzeile(
                    "Verschmelzung",
                    "Verschmelzungsmonster liegen im Aetherdeck (hoechstens ${balance.aetherdeckMaximum} " +
                        "Karten) und zaehlen nicht zum Hauptdeck. Sie erscheinen, sobald die auf ihnen " +
                        "genannten Materialmonster offen auf deinem Feld liegen; die Materialien " +
                        "wandern dabei auf den Friedhof.",
                )
                Regelzeile(
                    "Sigillbeschwoerung",
                    "Der vierte Weg und die Spezialitaet des Zwielichtordens: Ein Ritualzauber holt " +
                        "sein Ritualmonster aus deiner Hand, wenn du Monster mit ausreichender " +
                        "Stufensumme opferst -- vom Feld oder aus der Hand.",
                )
            }

            item {
                Ueberschrift("Kampf")
                Absatz(
                    "Ein Monster in Angriffsposition kaempft mit seinem Angriffswert, eines in " +
                        "Verteidigungsposition mit seinem Verteidigungswert. Frisch beschworene " +
                        "Monster koennen erst im naechsten Zug angreifen -- ausser sie haben Ansturm.",
                )
                Regelzeile(
                    "Angriff gegen Angriff",
                    "Der hoehere Wert gewinnt, der Verlierer wird zerstoert, und die Differenz trifft " +
                        "seinen Besitzer als Lebensschaden. Bei Gleichstand fallen beide, ohne Schaden.",
                )
                Regelzeile(
                    "Angriff gegen Verteidigung",
                    "Ist dein Angriff hoeher als die Verteidigung, wird das Monster zerstoert -- " +
                        "Lebensschaden entsteht dabei nicht. Ist deine Angriffskraft geringer, " +
                        "prallst du ab und nimmst die Differenz selbst als Schaden. Verteidigung " +
                        "ist also kein passives Aussitzen, sondern eine Drohung.",
                )
                Regelzeile(
                    "Direktangriff",
                    "Nur moeglich, wenn der Gegner kein einziges Monster im Feld hat.",
                )
                Regelzeile(
                    "Verdeckte Monster",
                    "Werden beim Angriff aufgedeckt -- und ihr Wendeeffekt wirkt, bevor der Kampf " +
                        "berechnet wird. Ein Angriff auf eine verdeckte Karte ist immer ein Risiko.",
                )
            }

            item {
                Ueberschrift("Zauber, Feldzauber und Fallen")
                Regelzeile(
                    "Zauberkarten",
                    "Wirken sofort und wandern auf den Friedhof. Dauerzauber bleiben stattdessen " +
                        "offen liegen und wirken, solange sie im Feld sind.",
                )
                Regelzeile(
                    "Feldzauber",
                    "Jeder Spieler hat genau einen Feldzauberplatz. Ein neuer Feldzauber ersetzt den " +
                        "alten, und dessen Wirkung endet sofort.",
                )
                Regelzeile(
                    "Fallenkarten",
                    "Werden verdeckt gesetzt und kosten den Aether beim Setzen -- das Ausloesen ist " +
                        "kostenlos. Sie koennen fruehestens ab dem naechsten Zug ausloesen; im Zug des " +
                        "Setzens sind sie noch stumm. Pro Ausloeser darf hoechstens eine Falle wirken.",
                )
                Absatz(
                    "Wenn eine Falle ausloesen koennte, haelt das Spiel an und fragt ihren Besitzer. " +
                        "Der Gegner sieht nur, dass gewartet wird -- nicht, welche Karte dort liegt.",
                )
            }

            item {
                Ueberschrift("Schluesselwoerter")
                Schluesselwort.entries.forEach { schluesselwort ->
                    Regelzeile(schluesselwort.anzeigename, schluesselwort.erklaerung)
                }
            }

            item {
                Ueberschrift("Deckbau")
                Absatz(
                    "Ein Hauptdeck umfasst ${balance.deckgroesseMinimum} bis " +
                        "${balance.deckgroesseMaximum} Karten, hoechstens " +
                        "${balance.maximaleKopienProKarte} Kopien je Karte. Dazu kommt ein " +
                        "Aetherdeck mit bis zu ${balance.aetherdeckMaximum} " +
                        "Verschmelzungsmonstern. Ein Deck traegt eine Fraktion; " +
                        "Wanderer-Karten passen in jedes Deck.",
                )

                Ueberschrift("Die Fraktionen")
                Fraktion.entries.forEach { fraktion ->
                    Fraktionszeile(fraktion)
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun Ueberschrift(text: String) {
    Spacer(Modifier.height(20.dp))
    Text(
        text.uppercase(),
        color = Farben.Sigillgold,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
    )
    Box(
        Modifier
            .padding(top = 4.dp, bottom = 8.dp)
            .width(48.dp)
            .height(1.dp)
            .background(Farben.Sigillgold.copy(alpha = 0.6f)),
    )
}

@Composable
private fun Absatz(text: String) {
    Text(
        text,
        color = Farben.Knochenweiss,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    )
}

@Composable
private fun Regelzeile(titel: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Box(
            Modifier
                .width(3.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Farben.Sigillgold.copy(alpha = 0.6f)),
        )
        Spacer(Modifier.width(9.dp))
        Column {
            Text(titel, color = Farben.SigillgoldHell, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(text, color = Farben.Gedaempft, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
