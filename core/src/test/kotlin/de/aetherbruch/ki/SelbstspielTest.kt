package de.aetherbruch.ki

import de.aetherbruch.engine.Duell
import de.aetherbruch.engine.Duellergebnis
import de.aetherbruch.engine.legaleAktionen
import de.aetherbruch.engine.sichtFuer
import de.aetherbruch.karten.Katalog
import de.aetherbruch.karten.Starterdecks
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Spielerseite
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Der schaerfste Test der Engine.
 *
 * Ein paar hundert vollstaendige Duelle decken Zustandsfehler auf, die
 * gezielte Regeltests nicht finden: Karten, die sich gegenseitig in
 * unerwartete Lagen bringen, Zonen, die volllaufen, Effektketten, die nie
 * enden. Jedes Duell muss ohne Ausnahme durchlaufen und terminieren.
 */
class SelbstspielTest {

    private fun neuesDuell(
        deckUnten: Deckliste,
        deckOben: Deckliste,
        startwert: Long,
    ) = Duell(
        katalog = Katalog.nachId,
        deckUnten = deckUnten,
        deckOben = deckOben,
        startwert = startwert,
        beginner = if (startwert % 2 == 0L) Spielerseite.UNTEN else Spielerseite.OBEN,
    )

    @Test
    fun `zweihundert Duelle laufen ohne Ausnahme durch und terminieren`() {
        val decks = Starterdecks.alle
        var beendet = 0
        var siege = 0
        var unentschieden = 0
        val rundenzahlen = mutableListOf<Int>()

        var lauf = 0
        for (a in decks.indices) {
            for (b in decks.indices) {
                repeat(13) { wiederholung ->
                    val startwert = (lauf++ * 7919 + wiederholung).toLong()
                    val duell = neuesDuell(decks[a], decks[b], startwert)
                    spieleDuellAus(
                        duell,
                        Gegner(Spielerseite.UNTEN, Spielstaerke.NORMAL, startwert),
                        Gegner(Spielerseite.OBEN, Spielstaerke.NORMAL, startwert + 1),
                    )

                    assertTrue(
                        duell.istBeendet,
                        "Duell $startwert (${decks[a].name} vs. ${decks[b].name}) endete nicht. " +
                            "Runde ${duell.runde}, Phase ${duell.phase}.",
                    )
                    beendet++
                    rundenzahlen += duell.runde
                    when (duell.ergebnis) {
                        is Duellergebnis.Sieg -> siege++
                        is Duellergebnis.Unentschieden -> unentschieden++
                        null -> error("unmoeglich")
                    }
                }
            }
        }

        assertEquals(208, beendet, "Es sollten alle Paarungen gespielt worden sein.")
        assertTrue(
            siege > beendet / 2,
            "Die Mehrheit der Duelle sollte entschieden werden, war: $siege Siege, " +
                "$unentschieden unentschieden.",
        )
        val schnitt = rundenzahlen.average()
        assertTrue(
            schnitt in 4.0..55.0,
            "Die durchschnittliche Duelllaenge ($schnitt Zuege) liegt ausserhalb des Erwarteten.",
        )
    }

    @Test
    fun `gleicher Startwert ergibt exakt denselben Duellverlauf`() {
        fun lauf(): List<String> {
            val duell = neuesDuell(Starterdecks.ASCHEFESTE, Starterdecks.TIEFENHAIN, 4711L)
            spieleDuellAus(
                duell,
                Gegner(Spielerseite.UNTEN, Spielstaerke.SCHWER, 100L),
                Gegner(Spielerseite.OBEN, Spielstaerke.SCHWER, 200L),
            )
            return duell.protokoll.map { it.toString() }
        }

        val ersterLauf = lauf()
        val zweiterLauf = lauf()

        assertEquals(ersterLauf.size, zweiterLauf.size, "Unterschiedlich lange Protokolle.")
        assertEquals(ersterLauf, zweiterLauf, "Der Duellverlauf ist nicht reproduzierbar.")
    }

    @Test
    fun `die KI spielt ausschliesslich Aktionen, die die Engine erlaubt`() {
        val duell = neuesDuell(Starterdecks.RANKENMOOR, Starterdecks.ZWIELICHTORDEN, 99L)
        val unten = Gegner(Spielerseite.UNTEN, Spielstaerke.SCHWER, 1L)
        val oben = Gegner(Spielerseite.OBEN, Spielstaerke.SCHWER, 2L)

        var schritte = 0
        while (!duell.istBeendet && schritte++ < 400) {
            val entscheidung = duell.offeneFallenentscheidung
            val handelnder = entscheidung?.reagierenderSpieler ?: duell.amZug
            val erlaubteVorher = duell.legaleAktionen(handelnder)
            assertTrue(
                erlaubteVorher.isNotEmpty(),
                "In Runde ${duell.runde}, Phase ${duell.phase} gibt es fuer $handelnder " +
                    "keine einzige legale Aktion -- das Spiel waere blockiert.",
            )

            when (handelnder) {
                Spielerseite.UNTEN -> if (entscheidung != null) {
                    unten.fallenentscheidungTreffen(duell)
                } else {
                    unten.spieleZug(duell)
                }
                Spielerseite.OBEN -> if (entscheidung != null) {
                    oben.fallenentscheidungTreffen(duell)
                } else {
                    oben.spieleZug(duell)
                }
            }
        }
    }

    @Test
    fun `die Sicht bleibt waehrend eines kompletten Duells erzeugbar`() {
        val duell = neuesDuell(Starterdecks.TIEFENHAIN, Starterdecks.ASCHEFESTE, 555L)
        val unten = Gegner(Spielerseite.UNTEN, Spielstaerke.NORMAL, 11L)
        val oben = Gegner(Spielerseite.OBEN, Spielstaerke.NORMAL, 22L)

        var schritte = 0
        while (!duell.istBeendet && schritte++ < 400) {
            Spielerseite.entries.forEach { seite ->
                val sicht = duell.sichtFuer(seite)
                assertNotNull(sicht)
                assertTrue(
                    sicht.gegner.hand.isEmpty(),
                    "Die gegnerische Hand darf nie in der Sicht auftauchen.",
                )
                assertTrue(sicht.ich.lebenspunkte >= 0)
            }
            if (duell.offeneFallenentscheidung != null) {
                unten.fallenentscheidungTreffen(duell)
                oben.fallenentscheidungTreffen(duell)
                continue
            }
            when (duell.amZug) {
                Spielerseite.UNTEN -> unten.spieleZug(duell)
                Spielerseite.OBEN -> oben.spieleZug(duell)
            }
        }
        assertTrue(duell.istBeendet, "Das Duell sollte innerhalb von 400 Schritten enden.")
    }

    @Test
    fun `kein Duell verletzt die Zonenbegrenzungen`() {
        repeat(30) { i ->
            val duell = neuesDuell(
                Starterdecks.alle[i % Starterdecks.alle.size],
                Starterdecks.alle[(i + 1) % Starterdecks.alle.size],
                i.toLong() * 31,
            )
            val unten = Gegner(Spielerseite.UNTEN, Spielstaerke.NORMAL, i.toLong())
            val oben = Gegner(Spielerseite.OBEN, Spielstaerke.NORMAL, i.toLong() + 500)

            var schritte = 0
            while (!duell.istBeendet && schritte++ < 400) {
                if (duell.offeneFallenentscheidung != null) {
                    unten.fallenentscheidungTreffen(duell)
                    oben.fallenentscheidungTreffen(duell)
                    continue
                }
                when (duell.amZug) {
                    Spielerseite.UNTEN -> unten.spieleZug(duell)
                    Spielerseite.OBEN -> oben.spieleZug(duell)
                }

                Spielerseite.entries.forEach { seite ->
                    val zustand = duell.zustand(seite)
                    assertTrue(
                        zustand.monsterzone.size == duell.balance.monsterzonen,
                        "Die Monsterzone hat ihre Groesse veraendert.",
                    )
                    assertTrue(
                        zustand.monsterAufDemFeld.size <= duell.balance.monsterzonen,
                        "Mehr Monster auf dem Feld als Zonen vorhanden.",
                    )
                    assertTrue(
                        zustand.hand.size <= duell.balance.maximaleHandkarten + 6,
                        "Die Hand ist unerwartet gross: ${zustand.hand.size}.",
                    )
                    assertTrue(zustand.lebenspunkte >= 0, "Negative Lebenspunkte.")
                }
            }
        }
    }

    /**
     * Kein Beweis fuer gute Balance, sondern eine Reissleine: Wenn eine
     * Kartenaenderung eine Fraktion unspielbar oder uebermaechtig macht, faellt
     * das hier auf, bevor es jemand von Hand bemerkt. Die Grenzen sind weit
     * gesetzt, damit gewollte Feinjustierung den Test nicht staendig bricht.
     */
    @Test
    fun `keine Fraktion ist unspielbar oder uebermaechtig`() {
        val decks = Starterdecks.alle
        val siege = HashMap<String, Int>()
        val spiele = HashMap<String, Int>()

        var lauf = 0
        for (eigenes in decks) {
            for (fremdes in decks) {
                if (eigenes === fremdes) continue
                repeat(20) { i ->
                    val startwert = (lauf++ * 104729 + i).toLong()
                    val duell = neuesDuell(eigenes, fremdes, startwert)
                    spieleDuellAus(
                        duell,
                        Gegner(Spielerseite.UNTEN, Spielstaerke.NORMAL, startwert),
                        Gegner(Spielerseite.OBEN, Spielstaerke.NORMAL, startwert + 1),
                    )
                    spiele[eigenes.name] = (spiele[eigenes.name] ?: 0) + 1
                    spiele[fremdes.name] = (spiele[fremdes.name] ?: 0) + 1
                    val sieger = (duell.ergebnis as? Duellergebnis.Sieg)?.sieger
                    val gewinnerdeck = when (sieger) {
                        Spielerseite.UNTEN -> eigenes.name
                        Spielerseite.OBEN -> fremdes.name
                        null -> null
                    }
                    if (gewinnerdeck != null) siege[gewinnerdeck] = (siege[gewinnerdeck] ?: 0) + 1
                }
            }
        }

        val quoten = decks.associate { deck ->
            deck.name to (siege[deck.name] ?: 0).toDouble() / (spiele[deck.name] ?: 1)
        }
        val bericht = quoten.entries.joinToString("\n") {
            " - %-26s %.1f%%".format(it.key, it.value * 100)
        }
        quoten.forEach { (name, quote) ->
            assertTrue(
                quote in 0.25..0.75,
                "Die Siegquote von „$name“ liegt bei %.1f%% und damit ausserhalb von 25-75%%.\n"
                    .format(quote * 100) + bericht,
            )
        }
    }
}
