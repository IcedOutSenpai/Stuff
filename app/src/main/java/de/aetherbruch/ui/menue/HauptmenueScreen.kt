package de.aetherbruch.ui.menue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.aetherbruch.daten.Spielstand
import de.aetherbruch.karten.Katalog
import de.aetherbruch.ki.Spielstaerke
import de.aetherbruch.ui.komponenten.Abschnitt
import de.aetherbruch.ui.komponenten.Kennzahl
import de.aetherbruch.ui.komponenten.Kleinknopf
import de.aetherbruch.ui.komponenten.Sigillknopf
import de.aetherbruch.ui.theme.Farben

@Composable
fun HauptmenueScreen(
    stand: Spielstand,
    aufDuell: () -> Unit,
    aufOnline: () -> Unit,
    aufSammlung: () -> Unit,
    aufDeckbau: () -> Unit,
    aufRegeln: () -> Unit,
    aufStandGeaendert: (Spielstand) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Farben.Tiefschwarz, Farben.Nachtblau, Farben.Tiefschwarz),
                ),
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(48.dp))

        Text(
            "AETHERBRUCH",
            color = Farben.Sigillgold,
            fontSize = 34.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            letterSpacing = 7.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Duell der Sigille",
            color = Farben.Gedaempft,
            fontSize = 13.sp,
            letterSpacing = 3.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )

        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Farben.Tiefschwarz,
                            Farben.Sigillgold.copy(alpha = 0.6f),
                            Farben.Tiefschwarz,
                        ),
                    ),
                ),
        )

        Sigillknopf(
            beschriftung = "Duell gegen die KI",
            unterzeile = "Waehle dein Deck und tritt an",
            betont = true,
            aufKlick = aufDuell,
        )
        Spacer(Modifier.height(10.dp))
        Sigillknopf(
            beschriftung = "Online-Duell",
            unterzeile = "Gegen einen anderen Spieler ueber einen Duellserver",
            aufKlick = aufOnline,
        )
        Spacer(Modifier.height(10.dp))
        Sigillknopf(
            beschriftung = "Deckbau",
            unterzeile = "${stand.eigeneDecks.size} eigene Decks",
            aufKlick = aufDeckbau,
        )
        Spacer(Modifier.height(10.dp))
        Sigillknopf(
            beschriftung = "Sammlung",
            unterzeile = "${Katalog.alle.size} Karten",
            aufKlick = aufSammlung,
        )
        Spacer(Modifier.height(10.dp))
        Sigillknopf(
            beschriftung = "Regeln",
            unterzeile = "Die drei Beschwoerungswege und alles Weitere",
            aufKlick = aufRegeln,
        )

        Abschnitt("Schwierigkeit")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spielstaerke.entries.forEach { staerke ->
                Kleinknopf(
                    beschriftung = staerke.anzeigename,
                    ausgewaehlt = stand.staerke == staerke,
                    aufKlick = { aufStandGeaendert(stand.copy(spielstaerke = staerke.name)) },
                )
            }
        }

        Abschnitt("Bilanz")
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Kennzahl("Siege", stand.siege.toString(), farbe = Farben.Giftgruen)
            Kennzahl("Niederlagen", stand.niederlagen.toString(), farbe = Farben.Blutrot)
            Kennzahl(
                "Quote",
                if (stand.siege + stand.niederlagen == 0) {
                    "–"
                } else {
                    "%d%%".format(stand.siege * 100 / (stand.siege + stand.niederlagen))
                },
            )
        }

        Spacer(Modifier.height(32.dp))
        Text(
            "Alle Kartenbilder werden auf dem Geraet aus dem Kartennamen erzeugt.",
            color = Farben.Gedaempft.copy(alpha = 0.6f),
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
    }
}
