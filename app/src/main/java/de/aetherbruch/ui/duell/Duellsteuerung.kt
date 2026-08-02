package de.aetherbruch.ui.duell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.aetherbruch.engine.Aktion
import de.aetherbruch.engine.Aktionsergebnis
import de.aetherbruch.engine.Duell
import de.aetherbruch.engine.Duellergebnis
import de.aetherbruch.engine.Duellsicht
import de.aetherbruch.engine.legaleAktionen
import de.aetherbruch.engine.sichtFuer
import de.aetherbruch.karten.Katalog
import de.aetherbruch.ki.Gegner
import de.aetherbruch.ki.Spielstaerke
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Spielerseite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Bindeglied zwischen Engine und Oberflaeche fuer das Duell gegen die KI.
 *
 * Die Engine bleibt die einzige Regelinstanz -- diese Klasse haelt keinen
 * eigenen Spielzustand, sondern nur, was die Oberflaeche zusaetzlich braucht:
 * die aktuelle Sicht, eine Fehlermeldung und ob die KI gerade zieht. Die
 * Auswahl des Spielers liegt in [Brettauswahl], weil sie kein Spielzustand ist.
 */
class Duellsteuerung : ViewModel() {

    private var duell: Duell? = null
    private var bot: Gegner? = null

    /** Zaehlt Zustandsaenderungen -- die Oberflaeche zeichnet daraufhin neu. */
    var version by mutableIntStateOf(0)
        private set

    var sicht by mutableStateOf<Duellsicht?>(null)
        private set

    var meldung by mutableStateOf<String?>(null)
        private set

    var kiDenkt by mutableStateOf(false)
        private set

    val eigeneSeite: Spielerseite = Spielerseite.UNTEN

    fun starten(
        eigenesDeck: Deckliste,
        gegnerdeck: Deckliste,
        spielstaerke: Spielstaerke,
        spielername: String,
    ) {
        if (duell != null) return
        val startwert = System.currentTimeMillis()
        val neuesDuell = Duell(
            katalog = Katalog.nachId,
            deckUnten = eigenesDeck,
            deckOben = gegnerdeck,
            nameUnten = spielername,
            nameOben = "Gegner",
            startwert = startwert,
            beginner = Spielerseite.UNTEN,
        )
        duell = neuesDuell
        bot = Gegner(Spielerseite.OBEN, spielstaerke, startwert + 1)
        aktualisieren()
    }

    private fun aktualisieren() {
        val aktuell = duell ?: return
        sicht = aktuell.sichtFuer(eigeneSeite)
        version++
    }

    /** Ergebnis aus Sicht des Spielers: true = gewonnen, null = unentschieden oder offen. */
    fun ergebnisFuerSpieler(): Boolean? = when (val ergebnis = duell?.ergebnis) {
        is Duellergebnis.Sieg -> ergebnis.sieger == eigeneSeite
        is Duellergebnis.Unentschieden -> null
        null -> null
    }

    fun legaleAktionen(): List<Aktion> = duell?.legaleAktionen(eigeneSeite) ?: emptyList()

    fun ausfuehren(aktion: Aktion) {
        val aktuell = duell ?: return
        if (kiDenkt) return

        when (val ergebnis = aktuell.anwenden(eigeneSeite, aktion)) {
            is Aktionsergebnis.Abgelehnt -> {
                meldung = ergebnis.grund
                aktualisieren()
            }
            is Aktionsergebnis.Angenommen -> {
                meldung = null
                aktualisieren()
                kiAmZug()
            }
        }
    }

    fun meldungSchliessen() {
        meldung = null
    }

    /**
     * Laesst die KI ziehen, sobald sie an der Reihe ist -- oder eine
     * Fallenentscheidung ansteht.
     *
     * Die kurzen Pausen sind kein Selbstzweck: Ohne sie waeren gegnerische
     * Beschwoerungen und Angriffe in einem einzigen Bildaufbau vorbei, und man
     * saehe nur noch das Ergebnis.
     */
    private fun kiAmZug() {
        val aktuell = duell ?: return
        val gegnerBot = bot ?: return
        if (aktuell.istBeendet) return

        val gegnerMussHandeln = aktuell.offeneFallenentscheidung?.reagierenderSpieler == Spielerseite.OBEN ||
            (aktuell.offeneFallenentscheidung == null && aktuell.amZug == Spielerseite.OBEN)
        if (!gegnerMussHandeln) return

        kiDenkt = true
        viewModelScope.launch {
            var schritte = 0
            while (schritte++ < 40) {
                val entscheidung = aktuell.offeneFallenentscheidung
                if (entscheidung != null) {
                    if (entscheidung.reagierenderSpieler != Spielerseite.OBEN) break
                    delay(500)
                    gegnerBot.fallenentscheidungTreffen(aktuell)
                    aktualisieren()
                    continue
                }
                if (aktuell.istBeendet || aktuell.amZug != Spielerseite.OBEN) break
                delay(650)
                gegnerBot.spieleZug(aktuell)
                aktualisieren()
            }
            kiDenkt = false
            aktualisieren()
        }
    }
}
