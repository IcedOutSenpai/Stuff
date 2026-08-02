package de.aetherbruch.ui.komponenten

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import de.aetherbruch.karten.Katalog
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Karte
import de.aetherbruch.ui.theme.Farben
import de.aetherbruch.ui.theme.Fraktionspalette

/**
 * Kartendetail als Ueberlagerung.
 *
 * Zeigt ausser den Werten auch die Schluesselwortbedeutungen im Klartext.
 * In einem Spiel mit zehn Schluesselwoertern ist das kein Luxus: Wer erst im
 * Regelbildschirm nachschlagen muss, verliert den Faden.
 */
@Composable
fun Kartendetail(
    karte: Karte,
    aufSchliessen: () -> Unit,
) {
    val palette = Fraktionspalette.fuer(karte.fraktion)
    val monster = karte as? Karte.Monster

    Dialog(onDismissRequest = aufSchliessen) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Farben.Nachtblau)
                .border(1.dp, rahmenfarbe(karte.seltenheit), RoundedCornerShape(16.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Kartenansicht(karte, Modifier.fillMaxWidth(0.62f).align(Alignment.CenterHorizontally))

            Spacer(Modifier.height(14.dp))
            Text(karte.name, color = Farben.Knochenweiss, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "${karte.typbezeichnung} · ${karte.fraktion.anzeigename} · ${karte.seltenheit.anzeigename}",
                color = palette.leuchten,
                fontSize = 12.sp,
            )

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Wertfeld("Aether", karte.kosten.toString())
                if (monster != null) {
                    Wertfeld("Stufe", "✦".repeat(monster.stufe))
                    Wertfeld("ANG", monster.angriff.toString(), Color(0xFFE0904F))
                    Wertfeld("VER", monster.verteidigung.toString(), Color(0xFF7FB4D9))
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(karte.text, color = Farben.Knochenweiss, fontSize = 13.sp, lineHeight = 19.sp)

            if (monster != null) {
                when (monster.beschwoerungsart) {
                    Beschwoerungsart.OPFER -> Hinweiszeile(
                        "Opferbeschwoerung",
                        "Verlangt zusaetzlich zum Aether eigene Monster mit einer " +
                            "Stufensumme von mindestens ${monster.geforderteOpfersumme}.",
                    )
                    Beschwoerungsart.VERSCHMELZUNG -> Hinweiszeile(
                        "Verschmelzung",
                        "Liegt im Aetherdeck. Beschwoerbar, wenn diese Monster offen auf " +
                            "deinem Feld liegen: " +
                            monster.materialien.joinToString(", ") { Katalog[it]?.name ?: it } + ".",
                    )
                    Beschwoerungsart.RITUAL -> Hinweiszeile(
                        "Sigillbeschwoerung",
                        "Nur ueber den zugehoerigen Ritualzauber, unter Opferung von " +
                            "Monstern mit Stufensumme ${monster.ritualStufensumme} " +
                            "vom Feld oder aus der Hand.",
                    )
                    else -> Unit
                }

                if (monster.schluesselwoerter.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    monster.schluesselwoerter.forEach { schluesselwort ->
                        Hinweiszeile(schluesselwort.anzeigename, schluesselwort.erklaerung)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Sigillknopf("Schliessen", aufKlick = aufSchliessen)
        }
    }
}

@Composable
private fun Wertfeld(beschriftung: String, wert: String, farbe: Color = Farben.Knochenweiss) {
    Column {
        Text(beschriftung.uppercase(), color = Farben.Gedaempft, fontSize = 9.sp, letterSpacing = 1.sp)
        Text(wert, color = farbe, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Hinweiszeile(titel: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Box(
            Modifier
                .width(3.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Farben.Sigillgold.copy(alpha = 0.7f)),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(titel, color = Farben.SigillgoldHell, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(text, color = Farben.Gedaempft, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

/** Halbtransparenter Hintergrund, der Klicks abfaengt. */
@Composable
fun Abdunklung(aufKlick: () -> Unit, inhalt: @Composable () -> Unit) {
    val quelle = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(interactionSource = quelle, indication = null, onClick = aufKlick),
        contentAlignment = Alignment.Center,
    ) {
        inhalt()
    }
}
