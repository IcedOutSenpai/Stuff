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
import de.aetherbruch.engine.Ereignis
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
 * welche Karte gerade ausgewaehlt ist, welche Meldung angezeigt wird und ob
 * die KI gerade denkt.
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

    /** Ausgewaehlte Handkarte oder ausgewaehltes Feldmonster. */
    var ausgewaehlteHandkarte by mutableStateOf<Int?>(null)
    var ausgewaehlterAngreifer by mutableStateOf<Int?>(null)

    /** Wartet auf die Wahl von Opfern bzw. eines Zieles. */
    var opferauswahl by mutableStateOf<Opferauswahl?>(null)
    var zielauswahlFuer by mutableStateOf<Int?>(null)

    var letzteEreignisse by mutableStateOf<List<Ereignis>>(emptyList())
        private set

    val eigeneSeite: Spielerseite = Spielerseite.UNTEN

    data class Opferauswahl(
        val handExemplarId: Int,
        val benoetigteStufensumme: Int,
        val gewaehlt: List<Int> = emptyList(),
        val gewaehlteSumme: Int = 0,
    )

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
        letzteEreignisse = aktuell.protokoll.takeLast(6)
        version++
    }

    /** Ergebnis aus Sicht des Spielers: true = gewonnen, null = noch offen. */
    fun ergebnisFuerSpieler(): Boolean? = when (val ergebnis = duell?.ergebnis) {
        is Duellergebnis.Sieg -> ergebnis.sieger == eigeneSeite
        is Duellergebnis.Unentschieden -> null
        null -> null
    }

    val istBeendet: Boolean get() = duell?.istBeendet == true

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
                auswahlZuruecksetzen()
                aktualisieren()
                kiAmZug()
            }
        }
    }

    fun auswahlZuruecksetzen() {
        ausgewaehlteHandkarte = null
        ausgewaehlterAngreifer = null
        opferauswahl = null
        zielauswahlFuer = null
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

    /** Antwort auf eine eigene Fallenentscheidung. */
    fun falleAktivieren(exemplarId: Int) = ausfuehren(Aktion.FalleAktivieren(exemplarId))

    fun fallenPassen() = ausfuehren(Aktion.FallenPassen)

    /** Beginnt die Opferauswahl fuer eine Opferbeschwoerung. */
    fun opferauswahlBeginnen(handExemplarId: Int, benoetigteStufensumme: Int) {
        opferauswahl = Opferauswahl(handExemplarId, benoetigteStufensumme)
    }

    fun opferUmschalten(exemplarId: Int, stufe: Int) {
        val aktuell = opferauswahl ?: return
        opferauswahl = if (exemplarId in aktuell.gewaehlt) {
            aktuell.copy(
                gewaehlt = aktuell.gewaehlt - exemplarId,
                gewaehlteSumme = aktuell.gewaehlteSumme - stufe,
            )
        } else {
            aktuell.copy(
                gewaehlt = aktuell.gewaehlt + exemplarId,
                gewaehlteSumme = aktuell.gewaehlteSumme + stufe,
            )
        }
    }

    fun opferbeschwoerungAusfuehren(position: de.aetherbruch.model.Kampfposition) {
        val aktuell = opferauswahl ?: return
        ausfuehren(
            Aktion.MonsterBeschwoeren(
                handExemplarId = aktuell.handExemplarId,
                position = position,
                opferIds = aktuell.gewaehlt,
            ),
        )
    }
}
