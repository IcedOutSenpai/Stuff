package de.aetherbruch.ui.duell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import de.aetherbruch.ki.Spielstaerke
import de.aetherbruch.model.Deckliste

/**
 * Duell gegen die KI.
 *
 * Duenne Huelle um [Duellbrett]: Die Engine laeuft im selben Prozess, deshalb
 * kann hier die *echte* Liste legaler Aktionen an das Brett gereicht werden.
 */
@Composable
fun DuellScreen(
    eigenesDeck: Deckliste,
    gegnerdeck: Deckliste,
    spielstaerke: Spielstaerke,
    spielername: String,
    aufBeenden: (gewonnen: Boolean?) -> Unit,
) {
    val steuerung: Duellsteuerung = viewModel()
    val auswahl = rememberBrettauswahl()

    LaunchedEffect(Unit) {
        steuerung.starten(eigenesDeck, gegnerdeck, spielstaerke, spielername)
    }

    // Auf `version` lesen, damit jede Engine-Aenderung ein Neuzeichnen ausloest.
    @Suppress("UNUSED_EXPRESSION")
    steuerung.version
    val sicht = steuerung.sicht ?: return

    Duellbrett(
        sicht = sicht,
        auswahl = auswahl,
        erlaubteAktionen = steuerung.legaleAktionen(),
        gegnerHandelt = steuerung.kiDenkt,
        meldung = steuerung.meldung,
        aufMeldungSchliessen = { steuerung.meldungSchliessen() },
        aufAktion = { steuerung.ausfuehren(it) },
        aufVerlassen = { aufBeenden(steuerung.ergebnisFuerSpieler()) },
    )
}
