package de.aetherbruch.ui.sammlung

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.aetherbruch.karten.Katalog
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Karte
import de.aetherbruch.ui.komponenten.Kartenansicht
import de.aetherbruch.ui.komponenten.Kartendetail
import de.aetherbruch.ui.komponenten.Kleinknopf
import de.aetherbruch.ui.komponenten.Kopfzeile
import de.aetherbruch.ui.theme.Farben

/** Welche Kartenarten sich filtern lassen. */
private enum class Typfilter(val anzeigename: String) {
    ALLE("Alle"),
    MONSTER("Monster"),
    ZAUBER("Zauber"),
    FELDZAUBER("Feldzauber"),
    FALLEN("Fallen"),
}

@Composable
fun SammlungScreen(aufZurueck: () -> Unit) {
    var fraktion by remember { mutableStateOf<Fraktion?>(null) }
    var typ by remember { mutableStateOf(Typfilter.ALLE) }
    var detailkarte by remember { mutableStateOf<Karte?>(null) }

    val karten = remember(fraktion, typ) {
        Katalog.alle
            .filter { fraktion == null || it.fraktion == fraktion }
            .filter {
                when (typ) {
                    Typfilter.ALLE -> true
                    Typfilter.MONSTER -> it is Karte.Monster
                    Typfilter.ZAUBER -> it is Karte.Zauber
                    Typfilter.FELDZAUBER -> it is Karte.Feldzauber
                    Typfilter.FALLEN -> it is Karte.Falle
                }
            }
            .sortedWith(compareBy({ it.fraktion.ordinal }, { it.kosten }, { it.name }))
    }

    Column(Modifier.fillMaxSize().background(Farben.Tiefschwarz)) {
        Kopfzeile("Sammlung", aufZurueck) {
            Text("${karten.size}", color = Farben.Sigillgold, fontSize = 15.sp)
        }

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Kleinknopf("Alle Fraktionen", ausgewaehlt = fraktion == null) { fraktion = null }
            Fraktion.entries.forEach { f ->
                Kleinknopf(f.anzeigename, ausgewaehlt = fraktion == f) { fraktion = f }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Typfilter.entries.forEach { t ->
                Kleinknopf(t.anzeigename, ausgewaehlt = typ == t) { typ = t }
            }
        }

        if (karten.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Keine Karten fuer diesen Filter.", color = Farben.Gedaempft, fontSize = 13.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(karten, key = { it.id }) { karte ->
                    Kartenansicht(
                        karte = karte,
                        kompakt = true,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { detailkarte = karte },
                    )
                }
            }
        }
    }

    detailkarte?.let { karte ->
        Kartendetail(karte = karte, aufSchliessen = { detailkarte = null })
    }
}

/** Kompakte Kartenkachel mit Anzahl -- vom Deckbau mitbenutzt. */
@Composable
fun Kartenkachel(
    karte: Karte,
    anzahl: Int,
    modifier: Modifier = Modifier,
    aufKlick: () -> Unit,
    aufLangesKlicken: (() -> Unit)? = null,
) {
    Box(modifier) {
        Kartenansicht(
            karte = karte,
            kompakt = true,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = aufKlick),
        )
        if (anzahl > 0) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Farben.Sigillgold)
                    .clickable(enabled = aufLangesKlicken != null) { aufLangesKlicken?.invoke() }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text("×$anzahl", color = Farben.Tiefschwarz, fontSize = 11.sp)
            }
        }
    }
    Spacer(Modifier.height(0.dp))
}
