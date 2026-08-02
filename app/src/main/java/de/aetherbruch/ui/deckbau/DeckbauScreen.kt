package de.aetherbruch.ui.deckbau

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.aetherbruch.daten.Spielstand
import de.aetherbruch.daten.neuesDeck
import de.aetherbruch.karten.Katalog
import de.aetherbruch.model.Balance
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Karte
import de.aetherbruch.model.gehoertInsAetherdeck
import de.aetherbruch.model.pruefeDeck
import de.aetherbruch.ui.komponenten.Kartenansicht
import de.aetherbruch.ui.komponenten.Kartendetail
import de.aetherbruch.ui.komponenten.Kleinknopf
import de.aetherbruch.ui.komponenten.Kopfzeile
import de.aetherbruch.ui.komponenten.Sigillknopf
import de.aetherbruch.ui.theme.Farben
import de.aetherbruch.ui.theme.Fraktionspalette

/**
 * Deckbau.
 *
 * Zwei Ansichten in einem Bildschirm: links der spielbare Pool, rechts die
 * Deckliste. Auf einem Telefon waeren zwei Spalten zu eng, deshalb wird
 * zwischen „Pool“ und „Deck“ umgeschaltet -- das ist ehrlicher als eine
 * Spalte, in der nichts mehr lesbar ist.
 */
@Composable
fun DeckbauScreen(
    stand: Spielstand,
    aufZurueck: () -> Unit,
    aufStandGeaendert: (Spielstand) -> Unit,
) {
    var bearbeitetesDeck by remember { mutableStateOf(stand.eigeneDecks.firstOrNull()) }

    if (bearbeitetesDeck == null) {
        DeckuebersichtScreen(
            stand = stand,
            aufZurueck = aufZurueck,
            aufStandGeaendert = aufStandGeaendert,
            aufBearbeiten = { bearbeitetesDeck = it },
        )
    } else {
        DeckeditorScreen(
            deck = bearbeitetesDeck!!,
            aufZurueck = { bearbeitetesDeck = null },
            aufSpeichern = { neu ->
                val ersetzt = stand.eigeneDecks.map { if (it.name == bearbeitetesDeck!!.name) neu else it }
                aufStandGeaendert(stand.copy(eigeneDecks = ersetzt))
                bearbeitetesDeck = neu
            },
        )
    }
}

@Composable
private fun DeckuebersichtScreen(
    stand: Spielstand,
    aufZurueck: () -> Unit,
    aufStandGeaendert: (Spielstand) -> Unit,
    aufBearbeiten: (Deckliste) -> Unit,
) {
    var neueFraktion by remember { mutableStateOf(Fraktion.ASCHEFESTE) }

    Column(Modifier.fillMaxSize().background(Farben.Tiefschwarz)) {
        Kopfzeile("Deckbau", aufZurueck)

        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            item {
                Text(
                    "Eigene Decks",
                    color = Farben.Sigillgold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
                )
            }

            if (stand.eigeneDecks.isEmpty()) {
                item {
                    Text(
                        "Noch keine eigenen Decks. Ein neues Deck startet als Kopie des " +
                            "Starterdecks seiner Fraktion -- so kannst du sofort spielen und " +
                            "Stueck fuer Stueck umbauen.",
                        color = Farben.Gedaempft,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
            }

            items(stand.eigeneDecks) { deck ->
                val fehler = pruefeDeck(deck, Katalog.nachId)
                Sigillknopf(
                    beschriftung = deck.name,
                    unterzeile = "${deck.fraktion.anzeigename} · ${deck.hauptdeck.size} Karten" +
                        if (fehler.isEmpty()) " · spielbar" else " · ${fehler.size} Problem(e)",
                    aufKlick = { aufBearbeiten(deck) },
                )
                Spacer(Modifier.height(8.dp))
            }

            item {
                Text(
                    "Neues Deck",
                    color = Farben.Sigillgold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Fraktion.entries.filter { it.istFraktionsgebunden }.forEach { f ->
                        Kleinknopf(f.anzeigename, ausgewaehlt = neueFraktion == f) { neueFraktion = f }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Sigillknopf(
                    beschriftung = "Deck anlegen",
                    unterzeile = neueFraktion.kurzbeschreibung,
                    betont = true,
                    aufKlick = {
                        val name = freierName(stand.eigeneDecks, neueFraktion)
                        aufStandGeaendert(
                            stand.copy(eigeneDecks = stand.eigeneDecks + neuesDeck(neueFraktion, name)),
                        )
                    },
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun freierName(vorhandene: List<Deckliste>, fraktion: Fraktion): String {
    val basis = "${fraktion.anzeigename}-Deck"
    if (vorhandene.none { it.name == basis }) return basis
    var nummer = 2
    while (vorhandene.any { it.name == "$basis $nummer" }) nummer++
    return "$basis $nummer"
}

@Composable
private fun DeckeditorScreen(
    deck: Deckliste,
    aufZurueck: () -> Unit,
    aufSpeichern: (Deckliste) -> Unit,
) {
    val balance = Balance.STANDARD
    var zeigeDeck by remember { mutableStateOf(false) }
    var detailkarte by remember { mutableStateOf<Karte?>(null) }
    var name by remember { mutableStateOf(deck.name) }

    val pool = remember(deck.fraktion) {
        Katalog.spielbarIn(deck.fraktion).sortedWith(compareBy({ it.kosten }, { it.name }))
    }
    val anzahlen = remember(deck) {
        (deck.hauptdeck + deck.aetherdeck).groupingBy { it }.eachCount()
    }
    val fehler = remember(deck) { pruefeDeck(deck, Katalog.nachId) }

    fun hinzufuegen(karte: Karte) {
        val bereits = anzahlen[karte.id] ?: 0
        if (bereits >= balance.maximaleKopienProKarte) return
        val neu = if (karte.gehoertInsAetherdeck) {
            if (deck.aetherdeck.size >= balance.aetherdeckMaximum) return
            deck.copy(aetherdeck = deck.aetherdeck + karte.id)
        } else {
            if (deck.hauptdeck.size >= balance.deckgroesseMaximum) return
            deck.copy(hauptdeck = deck.hauptdeck + karte.id)
        }
        aufSpeichern(neu.copy(name = name))
    }

    fun entfernen(karte: Karte) {
        val neu = if (karte.gehoertInsAetherdeck) {
            deck.copy(aetherdeck = deck.aetherdeck.toMutableList().apply { remove(karte.id) })
        } else {
            deck.copy(hauptdeck = deck.hauptdeck.toMutableList().apply { remove(karte.id) })
        }
        aufSpeichern(neu.copy(name = name))
    }

    Column(Modifier.fillMaxSize().background(Farben.Tiefschwarz)) {
        Kopfzeile(if (zeigeDeck) "Deckliste" else "Kartenpool", aufZurueck) {
            Text(
                "${deck.hauptdeck.size}/${balance.deckgroesseMinimum}",
                color = if (fehler.isEmpty()) Farben.Giftgruen else Farben.Sigillgold,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        // Deckname
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Name", color = Farben.Gedaempft, fontSize = 11.sp)
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(color = Farben.Knochenweiss, fontSize = 14.sp),
                cursorBrush = SolidColor(Farben.Sigillgold),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Farben.Schiefer)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            )
            Spacer(Modifier.width(8.dp))
            Kleinknopf("Sichern") { aufSpeichern(deck.copy(name = name)) }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Kleinknopf("Pool", ausgewaehlt = !zeigeDeck, modifier = Modifier.weight(1f)) { zeigeDeck = false }
            Kleinknopf("Deck", ausgewaehlt = zeigeDeck, modifier = Modifier.weight(1f)) { zeigeDeck = true }
        }

        Kostenkurve(deck)

        if (fehler.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                fehler.take(3).forEach {
                    Text("• ${it.meldung}", color = Farben.Blutrot, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
        }

        val angezeigt = if (zeigeDeck) {
            (deck.hauptdeck + deck.aetherdeck).distinct().mapNotNull { Katalog[it] }
                .sortedWith(compareBy({ it.kosten }, { it.name }))
        } else {
            pool
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(angezeigt, key = { it.id }) { karte ->
                val anzahl = anzahlen[karte.id] ?: 0
                Box {
                    Kartenansicht(
                        karte = karte,
                        kompakt = true,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { if (zeigeDeck) entfernen(karte) else hinzufuegen(karte) },
                    )
                    if (anzahl > 0) {
                        Box(
                            Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Farben.Sigillgold)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text("×$anzahl", color = Farben.Tiefschwarz, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Farben.Schiefer.copy(alpha = 0.9f))
                            .clickable { detailkarte = karte }
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text("i", color = Farben.Knochenweiss, fontSize = 10.sp)
                    }
                }
            }
        }

        Text(
            if (zeigeDeck) {
                "Tippen entfernt eine Kopie. „i“ zeigt die Kartendetails."
            } else {
                "Tippen legt eine Kopie ins Deck (max. ${balance.maximaleKopienProKarte}). " +
                    "„i“ zeigt die Kartendetails."
            },
            color = Farben.Gedaempft,
            fontSize = 10.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }

    detailkarte?.let { karte ->
        Kartendetail(karte = karte, aufSchliessen = { detailkarte = null })
    }
}

/**
 * Die Kostenkurve. Ohne sie baut man beim ersten Deck zuverlaessig zu teuer --
 * ein Blick auf die Balken erspart drei verlorene Duelle.
 */
@Composable
private fun Kostenkurve(deck: Deckliste) {
    val verteilung = remember(deck) {
        val zaehler = IntArray(11)
        deck.hauptdeck.mapNotNull { Katalog[it] }.forEach { karte ->
            zaehler[karte.kosten.coerceIn(0, 10)]++
        }
        zaehler.toList()
    }
    val hoechster = (verteilung.maxOrNull() ?: 1).coerceAtLeast(1)
    val palette = Fraktionspalette.fuer(deck.fraktion)

    Row(
        Modifier
            .fillMaxWidth()
            .height(46.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        verteilung.forEachIndexed { kosten, anzahl ->
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((2 + 26 * anzahl / hoechster).dp)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(if (anzahl > 0) palette.hell else Farben.Schiefer),
                )
                Text(
                    kosten.toString(),
                    color = Farben.Gedaempft,
                    fontSize = 8.sp,
                )
            }
        }
    }
}

/** Farbe fuer Anzeigen, die ausserhalb der Deckbau-Datei gebraucht werden. */
val DeckbauAkzent: Color get() = Farben.Sigillgold
