package de.aetherbruch.ui.menue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.aetherbruch.daten.Spielstand
import de.aetherbruch.daten.deckIstSpielbar
import de.aetherbruch.karten.Katalog
import de.aetherbruch.karten.Starterdecks
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Karte
import de.aetherbruch.ui.komponenten.Abschnitt
import de.aetherbruch.ui.komponenten.Kopfzeile
import de.aetherbruch.ui.komponenten.Sigillknopf
import de.aetherbruch.ui.theme.Farben
import de.aetherbruch.ui.theme.Fraktionspalette

/**
 * Deck- und Gegnerwahl vor einem KI-Duell.
 *
 * Der Gegner wird ausdruecklich gewaehlt statt zufaellig gezogen: Wer gerade
 * ein Deck gegen Kontrolle baut, will es auch gegen Kontrolle testen koennen.
 */
@Composable
fun DeckwahlScreen(
    stand: Spielstand,
    aufZurueck: () -> Unit,
    aufStandGeaendert: (Spielstand) -> Unit,
    aufDuellStarten: (eigenes: Deckliste, gegner: Deckliste) -> Unit,
) {
    val decks = stand.alleDecks
    var eigenes by remember { mutableStateOf(stand.deckOder()) }
    var gegner by remember {
        mutableStateOf(Starterdecks.alle.firstOrNull { it.name != eigenes.name } ?: Starterdecks.TIEFENHAIN)
    }

    Column(Modifier.fillMaxSize().background(Farben.Tiefschwarz)) {
        Kopfzeile("Duell vorbereiten", aufZurueck)

        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp),
        ) {
            item { Abschnitt("Dein Deck") }
            items(decks) { deck ->
                Deckzeile(
                    deck = deck,
                    ausgewaehlt = deck.name == eigenes.name,
                    aufKlick = {
                        eigenes = deck
                        aufStandGeaendert(stand.copy(gewaehltesDeck = deck.name))
                        if (gegner.name == deck.name) {
                            gegner = Starterdecks.alle.first { it.name != deck.name }
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
            }

            item { Abschnitt("Gegner") }
            items(Starterdecks.alle) { deck ->
                Deckzeile(
                    deck = deck,
                    ausgewaehlt = deck.name == gegner.name,
                    aufKlick = { gegner = deck },
                )
                Spacer(Modifier.height(8.dp))
            }
            item { Spacer(Modifier.height(12.dp)) }
        }

        val spielbar = deckIstSpielbar(eigenes)
        Column(Modifier.padding(16.dp)) {
            if (!spielbar) {
                Text(
                    "„${eigenes.name}“ ist nicht regelkonform und kann nicht gespielt werden. " +
                        "Der Deckbau zeigt, was fehlt.",
                    color = Farben.Blutrot,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Sigillknopf(
                beschriftung = "Duell beginnen",
                unterzeile = "${eigenes.name} gegen ${gegner.name}",
                betont = true,
                aktiv = spielbar,
                aufKlick = { aufDuellStarten(eigenes, gegner) },
            )
        }
    }
}

@Composable
private fun Deckzeile(
    deck: Deckliste,
    ausgewaehlt: Boolean,
    aufKlick: () -> Unit,
) {
    val palette = Fraktionspalette.fuer(deck.fraktion)
    val monster = deck.hauptdeck.count { Katalog[it] is Karte.Monster }
    val zauber = deck.hauptdeck.count { Katalog[it] is Karte.Zauber || Katalog[it] is Karte.Feldzauber }
    val fallen = deck.hauptdeck.count { Katalog[it] is Karte.Falle }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (ausgewaehlt) palette.mittel.copy(alpha = 0.30f) else Farben.Nachtblau)
            .border(
                1.dp,
                if (ausgewaehlt) palette.leuchten else Color.Transparent,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = aufKlick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .height(42.dp)
                .width(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(palette.hell),
        )
        Spacer(Modifier.padding(horizontal = 6.dp))
        Column(Modifier.weight(1f)) {
            Text(deck.name, color = Farben.Knochenweiss, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                deck.fraktion.anzeigename,
                color = palette.leuchten,
                fontSize = 11.sp,
            )
            Text(
                "$monster Monster · $zauber Zauber · $fallen Fallen · " +
                    "${deck.aetherdeck.size} im Aetherdeck",
                color = Farben.Gedaempft,
                fontSize = 10.sp,
            )
        }
        Text(
            "${deck.hauptdeck.size}",
            color = if (ausgewaehlt) palette.leuchten else Farben.Gedaempft,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Kurzbeschreibung einer Fraktion -- auch in Deckbau und Regeln benutzt. */
@Composable
fun Fraktionszeile(
    fraktion: de.aetherbruch.model.Fraktion,
    modifier: Modifier = Modifier,
) {
    val palette = Fraktionspalette.fuer(fraktion)
    Row(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .height(34.dp)
                .width(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(palette.hell),
        )
        Spacer(Modifier.padding(horizontal = 5.dp))
        Column {
            Text(fraktion.anzeigename, color = palette.leuchten, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(fraktion.kurzbeschreibung, color = Farben.Gedaempft, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}
