package de.aetherbruch.ui.komponenten

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.aetherbruch.art.KartenArtwork
import de.aetherbruch.art.Kartenrueckseite
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Seltenheit
import de.aetherbruch.ui.theme.Farben
import de.aetherbruch.ui.theme.Fraktionspalette

/** Das uebliche Seitenverhaeltnis einer Sammelkarte. */
const val KARTEN_SEITENVERHAELTNIS = 0.70f

/** Rahmenfarbe nach Seltenheit -- auf einen Blick erkennbar, was man zieht. */
fun rahmenfarbe(seltenheit: Seltenheit): Color = when (seltenheit) {
    Seltenheit.GEWOEHNLICH -> Color(0xFF6B6478)
    Seltenheit.SELTEN -> Color(0xFF6FA8D9)
    Seltenheit.MYTHISCH -> Color(0xFFC77BD9)
    Seltenheit.LEGENDAER -> Farben.Sigillgold
}

/**
 * Die vollstaendige Kartenansicht mit Artwork, Werten und Text.
 *
 * Wird in Sammlung, Deckbau und Kartendetail benutzt. Auf dem Duellfeld kommt
 * stattdessen [Feldkarte] zum Einsatz, weil dort kein Platz fuer Kartentext ist.
 */
@Composable
fun Kartenansicht(
    karte: Karte,
    modifier: Modifier = Modifier,
    kompakt: Boolean = false,
) {
    val palette = Fraktionspalette.fuer(karte.fraktion)
    val rahmen = rahmenfarbe(karte.seltenheit)

    Column(
        modifier
            .aspectRatio(KARTEN_SEITENVERHAELTNIS)
            .clip(RoundedCornerShape(10.dp))
            .background(Farben.Nachtblau)
            .border(1.5.dp, rahmen.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
            .padding(3.dp),
    ) {
        // Kopfzeile: Name und Aetherkosten
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = karte.name,
                color = Farben.Knochenweiss,
                fontSize = if (kompakt) 8.sp else 10.sp,
                lineHeight = if (kompakt) 9.sp else 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(3.dp))
            Aetherperle(karte.kosten, klein = kompakt)
        }

        // Artwork
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(palette.tief),
        ) {
            KartenArtwork(karte, Modifier.fillMaxSize())
        }

        // Typzeile
        Text(
            text = typzeile(karte),
            color = palette.leuchten,
            fontSize = if (kompakt) 7.sp else 8.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        )

        if (!kompakt) {
            Text(
                text = karte.text,
                color = Farben.Gedaempft,
                fontSize = 8.sp,
                lineHeight = 10.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .weight(0.42f),
            )
        }

        val monster = karte as? Karte.Monster
        if (monster != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "ANG ${monster.angriff}",
                    color = Color(0xFFE0904F),
                    fontSize = if (kompakt) 8.sp else 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "VER ${monster.verteidigung}",
                    color = Color(0xFF7FB4D9),
                    fontSize = if (kompakt) 8.sp else 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** Zweite Zeile der Karte: Typ, Fraktion und -- bei Monstern -- die Stufe. */
private fun typzeile(karte: Karte): String {
    val monster = karte as? Karte.Monster
    val stufe = monster?.let { " · " + "✦".repeat(it.stufe) } ?: ""
    return "${karte.typbezeichnung} · ${karte.fraktion.anzeigename}$stufe"
}

/** Die Aetherkosten als Perle. */
@Composable
fun Aetherperle(kosten: Int, klein: Boolean = false) {
    val groesse = if (klein) 14.dp else 18.dp
    Box(
        Modifier
            .size(groesse)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF4C8FBF), Color(0xFF1E3D57)),
                ),
            )
            .border(1.dp, Farben.SigillgoldHell.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = kosten.toString(),
            color = Color.White,
            fontSize = if (klein) 8.sp else 10.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

/** Eine verdeckte Karte. */
@Composable
fun VerdeckteKarte(modifier: Modifier = Modifier) {
    Box(
        modifier
            .aspectRatio(KARTEN_SEITENVERHAELTNIS)
            .clip(RoundedCornerShape(10.dp))
            .border(1.5.dp, Farben.Sigillgold.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
    ) {
        Kartenrueckseite(Modifier.fillMaxSize())
    }
}

/** Beschriftete Kennzahl, etwa fuer Deck- und Friedhofzaehler. */
@Composable
fun Kennzahl(
    beschriftung: String,
    wert: String,
    modifier: Modifier = Modifier,
    farbe: Color = Farben.Knochenweiss,
) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(wert, color = farbe, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(
            beschriftung,
            color = Farben.Gedaempft,
            fontSize = 8.sp,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
