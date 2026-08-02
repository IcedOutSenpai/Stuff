package de.aetherbruch.ui.duell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import de.aetherbruch.netz.Duellverbindung
import de.aetherbruch.netz.Verbindungszustand

/**
 * Online-Duell.
 *
 * Wie [DuellScreen] eine Huelle um [Duellbrett] -- mit einem Unterschied: Die
 * Engine liegt auf dem Server. Legalitaet kann hier also nicht berechnet
 * werden, also werden Kandidaten angeboten und der Server entscheidet. Seine
 * Ablehnung erscheint als Hinweis, sein Zustand ersetzt den lokalen.
 */
@Composable
fun OnlineDuellScreen(
    verbindung: Duellverbindung,
    aufVerlassen: () -> Unit,
) {
    val auswahl = rememberBrettauswahl()
    val sicht by verbindung.sicht.collectAsState()
    val zustand by verbindung.zustand.collectAsState()
    val meldung by verbindung.meldung.collectAsState()

    val aktuelleSicht = sicht ?: return

    Duellbrett(
        sicht = aktuelleSicht,
        auswahl = auswahl,
        erlaubteAktionen = kandidatenAktionen(aktuelleSicht),
        gegnerHandelt = aktuelleSicht.amZug != aktuelleSicht.eigeneSeite &&
            zustand !is Verbindungszustand.Beendet,
        meldung = meldung,
        aufMeldungSchliessen = { verbindung.meldungSchliessen() },
        aufAktion = { verbindung.aktion(it) },
        aufVerlassen = {
            verbindung.trennen()
            aufVerlassen()
        },
    )
}
