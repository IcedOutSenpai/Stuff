package de.aetherbruch.ui.komponenten

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.aetherbruch.ui.theme.Farben

/**
 * Wiederkehrende Bausteine der Oberflaeche.
 *
 * Bewusst eigene Bausteine statt der Material-Standardknoepfe: Das Spiel hat
 * eine eigene, dunkel-goldene Bildsprache, und ein Material-Button mit
 * Wellenanimation fiele darin sofort auf.
 */

/** Kopfzeile mit Zuruecktaste -- ersetzt eine TopAppBar. */
@Composable
fun Kopfzeile(
    titel: String,
    aufZurueck: (() -> Unit)? = null,
    rechts: @Composable () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Farben.Nachtblau)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (aufZurueck != null) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Farben.Schiefer)
                    .clickable(onClick = aufZurueck),
                contentAlignment = Alignment.Center,
            ) {
                Text("‹", color = Farben.Sigillgold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
        }
        Text(
            titel,
            color = Farben.Knochenweiss,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        rechts()
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, Farben.Sigillgold.copy(alpha = 0.5f), Color.Transparent),
                ),
            ),
    )
}

/** Der Hauptknopf des Spiels. */
@Composable
fun Sigillknopf(
    beschriftung: String,
    modifier: Modifier = Modifier,
    unterzeile: String? = null,
    betont: Boolean = false,
    aktiv: Boolean = true,
    aufKlick: () -> Unit,
) {
    val rand = if (betont) Farben.Sigillgold else Farben.Sigillgold.copy(alpha = 0.35f)
    val fuellung = if (betont) {
        Brush.horizontalGradient(listOf(Color(0xFF3A2E14), Color(0xFF241C0D)))
    } else {
        Brush.horizontalGradient(listOf(Farben.Schiefer, Farben.Nachtblau))
    }

    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(fuellung)
            .border(1.dp, if (aktiv) rand else rand.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
            .clickable(enabled = aktiv, onClick = aufKlick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            beschriftung,
            color = if (aktiv) Farben.Knochenweiss else Farben.Gedaempft.copy(alpha = 0.5f),
            fontSize = 16.sp,
            fontWeight = if (betont) FontWeight.Bold else FontWeight.Medium,
        )
        if (unterzeile != null) {
            Spacer(Modifier.height(2.dp))
            Text(unterzeile, color = Farben.Gedaempft, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}

/** Kleiner Knopf fuer Werkzeugleisten. */
@Composable
fun Kleinknopf(
    beschriftung: String,
    modifier: Modifier = Modifier,
    ausgewaehlt: Boolean = false,
    aktiv: Boolean = true,
    aufKlick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (ausgewaehlt) Farben.Sigillgold.copy(alpha = 0.22f) else Farben.Schiefer)
            .border(
                1.dp,
                if (ausgewaehlt) Farben.Sigillgold else Color.Transparent,
                RoundedCornerShape(8.dp),
            )
            .clickable(enabled = aktiv, onClick = aufKlick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            beschriftung,
            color = when {
                !aktiv -> Farben.Gedaempft.copy(alpha = 0.4f)
                ausgewaehlt -> Farben.SigillgoldHell
                else -> Farben.Knochenweiss
            },
            fontSize = 12.sp,
            fontWeight = if (ausgewaehlt) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

/** Waagerechter Lebens- oder Aetherbalken. */
@Composable
fun Fortschrittsbalken(
    anteil: Float,
    farbe: Color,
    modifier: Modifier = Modifier,
    hoehe: Int = 6,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(hoehe.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Farben.Tiefschwarz),
    ) {
        Box(
            Modifier
                .fillMaxWidth(anteil.coerceIn(0f, 1f))
                .height(hoehe.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(farbe),
        )
    }
}

/** Abschnittsueberschrift innerhalb eines Bildschirms. */
@Composable
fun Abschnitt(titel: String, modifier: Modifier = Modifier) {
    Text(
        titel.uppercase(),
        color = Farben.Sigillgold,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        modifier = modifier.padding(top = 14.dp, bottom = 6.dp),
    )
}
