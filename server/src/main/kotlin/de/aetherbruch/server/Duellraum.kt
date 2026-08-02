package de.aetherbruch.server

import de.aetherbruch.engine.Aktion
import de.aetherbruch.engine.Aktionsergebnis
import de.aetherbruch.engine.Duell
import de.aetherbruch.engine.Duellergebnis
import de.aetherbruch.engine.Ereignis
import de.aetherbruch.engine.sichtFuer
import de.aetherbruch.karten.Katalog
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.pruefeDeck
import de.aetherbruch.protokoll.ServerNachricht
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Ein angemeldeter Spieler samt Deck. */
data class Teilnehmer(
    val sitzungsId: String,
    val name: String,
    val deck: Deckliste,
)

/** Eine Nachricht mit ihrem Ziel. */
data class Zustellung(
    val an: Spielerseite,
    val nachricht: ServerNachricht,
)

/**
 * Ein Duell zwischen zwei Verbindungen.
 *
 * Der Raum haelt die Engine und ist die einzige Stelle, an der sie veraendert
 * wird -- geschuetzt durch eine Mutex, weil beide Spieler gleichzeitig
 * schicken koennen. Die Alternative, jedem Client eine Kopie zu geben und
 * Ergebnisse zu vergleichen, waere sowohl aufwendiger als auch unsicherer.
 */
class Duellraum(
    val raumcode: String,
    val unten: Teilnehmer,
    val oben: Teilnehmer,
    startwert: Long = System.nanoTime(),
) {
    private val sperre = Mutex()

    private val duell = Duell(
        katalog = Katalog.nachId,
        deckUnten = unten.deck,
        deckOben = oben.deck,
        nameUnten = unten.name,
        nameOben = oben.name,
        startwert = startwert,
        beginner = if (startwert % 2 == 0L) Spielerseite.UNTEN else Spielerseite.OBEN,
    )

    private var zuletztGemeldet = 0

    fun teilnehmer(seite: Spielerseite): Teilnehmer = if (seite == Spielerseite.UNTEN) unten else oben

    fun seiteVon(sitzungsId: String): Spielerseite? = when (sitzungsId) {
        unten.sitzungsId -> Spielerseite.UNTEN
        oben.sitzungsId -> Spielerseite.OBEN
        else -> null
    }

    val istBeendet: Boolean get() = duell.istBeendet

    /** Die Startnachrichten fuer beide Spieler. */
    suspend fun begruessung(): List<Zustellung> = sperre.withLock {
        zuletztGemeldet = duell.protokoll.size
        listOf(
            Zustellung(
                Spielerseite.UNTEN,
                ServerNachricht.DuellBegonnen(
                    eigeneSeite = Spielerseite.UNTEN,
                    gegnername = oben.name,
                    sicht = duell.sichtFuer(Spielerseite.UNTEN),
                ),
            ),
            Zustellung(
                Spielerseite.OBEN,
                ServerNachricht.DuellBegonnen(
                    eigeneSeite = Spielerseite.OBEN,
                    gegnername = unten.name,
                    sicht = duell.sichtFuer(Spielerseite.OBEN),
                ),
            ),
        )
    }

    /**
     * Wendet eine Aktion an und erzeugt die Antworten.
     *
     * Bei einer Ablehnung erfaehrt nur der Absender den Grund -- der Gegner
     * soll aus Fehlversuchen nichts ueber dessen Hand lernen koennen.
     */
    suspend fun aktionAnwenden(seite: Spielerseite, aktion: Aktion): List<Zustellung> = sperre.withLock {
        when (val ergebnis = duell.anwenden(seite, aktion)) {
            is Aktionsergebnis.Abgelehnt ->
                listOf(Zustellung(seite, ServerNachricht.AktionAbgelehnt(ergebnis.grund)))

            is Aktionsergebnis.Angenommen -> zustandsmeldungen()
        }
    }

    /** Erklaert einen Spieler zum Verlierer -- bei Aufgabe oder endgueltigem Abbruch. */
    suspend fun aufgeben(seite: Spielerseite): List<Zustellung> = sperre.withLock {
        duell.aufgeben(seite)
        zustandsmeldungen()
    }

    suspend fun aktuelleSicht(seite: Spielerseite): ServerNachricht.Zustand = sperre.withLock {
        ServerNachricht.Zustand(duell.sichtFuer(seite), emptyList())
    }

    /** Zustand plus die seit der letzten Meldung angefallenen Ereignisse. */
    private fun zustandsmeldungen(): List<Zustellung> {
        val neueEreignisse: List<Ereignis> = duell.protokoll.drop(zuletztGemeldet)
        zuletztGemeldet = duell.protokoll.size

        val meldungen = Spielerseite.entries.map { seite ->
            Zustellung(seite, ServerNachricht.Zustand(duell.sichtFuer(seite), neueEreignisse))
        }.toMutableList()

        when (val ergebnis = duell.ergebnis) {
            is Duellergebnis.Sieg -> Spielerseite.entries.forEach { seite ->
                meldungen += Zustellung(
                    seite,
                    ServerNachricht.DuellBeendet(ergebnis.sieger, ergebnis.grund),
                )
            }
            is Duellergebnis.Unentschieden -> Spielerseite.entries.forEach { seite ->
                meldungen += Zustellung(seite, ServerNachricht.DuellBeendet(null, ergebnis.grund))
            }
            null -> Unit
        }
        return meldungen
    }

    companion object {
        private val zaehler = AtomicLong(0)

        /**
         * Raumcodes sind kurz und gut vorlesbar -- sie werden per Sprache oder
         * Nachricht weitergegeben, nicht kopiert. Verwechselbare Zeichen wie
         * 0/O und 1/I fehlen deshalb.
         */
        private const val ZEICHEN = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun neuerRaumcode(): String {
            val nummer = zaehler.incrementAndGet()
            val zufall = java.util.concurrent.ThreadLocalRandom.current()
            return buildString {
                repeat(5) { append(ZEICHEN[zufall.nextInt(ZEICHEN.length)]) }
                // Der Zaehleranteil macht Kollisionen bei gleichzeitigen
                // Anfragen praktisch unmoeglich.
                append(ZEICHEN[(nummer % ZEICHEN.length).toInt()])
            }
        }
    }
}

/** Prueft ein eingehendes Deck. Gibt bei Fehlern eine Meldung zurueck, sonst null. */
fun deckAblehnungsgrund(deck: Deckliste): String? {
    val fehler = pruefeDeck(deck, Katalog.nachId)
    if (fehler.isEmpty()) return null
    return "Das Deck ist nicht regelkonform: " + fehler.joinToString("; ") { it.meldung }
}
