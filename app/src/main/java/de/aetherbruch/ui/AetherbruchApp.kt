package de.aetherbruch.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import de.aetherbruch.daten.Spielstand
import de.aetherbruch.daten.speicher
import de.aetherbruch.model.Deckliste
import de.aetherbruch.ui.deckbau.DeckbauScreen
import de.aetherbruch.ui.duell.DuellScreen
import de.aetherbruch.ui.menue.DeckwahlScreen
import de.aetherbruch.ui.menue.HauptmenueScreen
import de.aetherbruch.ui.online.OnlineLobbyScreen
import de.aetherbruch.ui.regeln.RegelnScreen
import de.aetherbruch.ui.sammlung.SammlungScreen

/**
 * Wohin man in der App gelangen kann.
 *
 * Bewusst eine versiegelte Klasse mit Zustandswechsel statt Navigation-Compose:
 * Die App hat sieben Bildschirme und keine Deeplinks. Typsichere Ziele mit
 * echten Parametern sind hier klarer als Routen-Zeichenketten -- und eine
 * Abhaengigkeit weniger in dem Modul, das sich lokal nicht kompilieren laesst.
 */
sealed interface Ziel {
    data object Hauptmenue : Ziel
    data object Sammlung : Ziel
    data object Deckbau : Ziel
    data object Regeln : Ziel
    data object OnlineLobby : Ziel
    data class Deckwahl(val fuerOnline: Boolean) : Ziel
    data class Duell(val eigenesDeck: Deckliste, val gegnerdeck: Deckliste) : Ziel
}

@Composable
fun AetherbruchApp() {
    val kontext = LocalContext.current
    val speicher = remember { kontext.speicher() }
    var stand by remember { mutableStateOf(Spielstand()) }
    var geladen by remember { mutableStateOf(false) }
    var ziel by remember { mutableStateOf<Ziel>(Ziel.Hauptmenue) }

    LaunchedEffect(Unit) {
        stand = speicher.laden()
        geladen = true
    }

    fun aktualisiere(neu: Spielstand) {
        stand = neu
        speicher.speichern(neu)
    }

    // Die Systemtaste „Zurueck“ fuehrt immer ins Hauptmenue; im Hauptmenue
    // selbst greift sie nicht, sodass Android die App beendet.
    BackHandler(enabled = ziel != Ziel.Hauptmenue) {
        ziel = Ziel.Hauptmenue
    }

    if (!geladen) return

    when (val aktuell = ziel) {
        Ziel.Hauptmenue -> HauptmenueScreen(
            stand = stand,
            aufDuell = { ziel = Ziel.Deckwahl(fuerOnline = false) },
            aufOnline = { ziel = Ziel.OnlineLobby },
            aufSammlung = { ziel = Ziel.Sammlung },
            aufDeckbau = { ziel = Ziel.Deckbau },
            aufRegeln = { ziel = Ziel.Regeln },
            aufStandGeaendert = ::aktualisiere,
        )

        is Ziel.Deckwahl -> DeckwahlScreen(
            stand = stand,
            aufZurueck = { ziel = Ziel.Hauptmenue },
            aufStandGeaendert = ::aktualisiere,
            aufDuellStarten = { eigenes, gegner ->
                ziel = Ziel.Duell(eigenes, gegner)
            },
        )

        is Ziel.Duell -> DuellScreen(
            eigenesDeck = aktuell.eigenesDeck,
            gegnerdeck = aktuell.gegnerdeck,
            spielstaerke = stand.staerke,
            spielername = stand.spielername,
            aufBeenden = { gewonnen ->
                if (gewonnen != null) {
                    aktualisiere(
                        if (gewonnen) {
                            stand.copy(siege = stand.siege + 1)
                        } else {
                            stand.copy(niederlagen = stand.niederlagen + 1)
                        },
                    )
                }
                ziel = Ziel.Hauptmenue
            },
        )

        Ziel.Sammlung -> SammlungScreen(aufZurueck = { ziel = Ziel.Hauptmenue })

        Ziel.Deckbau -> DeckbauScreen(
            stand = stand,
            aufZurueck = { ziel = Ziel.Hauptmenue },
            aufStandGeaendert = ::aktualisiere,
        )

        Ziel.Regeln -> RegelnScreen(aufZurueck = { ziel = Ziel.Hauptmenue })

        Ziel.OnlineLobby -> OnlineLobbyScreen(
            stand = stand,
            aufZurueck = { ziel = Ziel.Hauptmenue },
            aufStandGeaendert = ::aktualisiere,
        )
    }
}
