package de.aetherbruch.engine

import de.aetherbruch.model.Balance
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Zone
import de.aetherbruch.model.alsMonster

/**
 * Ein konkretes Kartenexemplar im Duell.
 *
 * Getrennt von [Karte], weil dieselbe Kartendefinition mehrfach im Deck liegen
 * kann und jedes Exemplar eigenen Zustand traegt: Position, Buffs, ob es in
 * dieser Runde schon angegriffen hat.
 */
class KartenExemplar(
    val exemplarId: Int,
    val karte: Karte,
    val besitzer: Spielerseite,
    var zone: Zone,
) {
    var position: Kampfposition = Kampfposition.ANGRIFF

    /** Bleibt, solange die Karte auf dem Feld liegt. */
    var dauerhafterAngriff: Int = 0
    var dauerhafteVerteidigung: Int = 0

    /** Wird in der Endphase zurueckgesetzt. */
    var temporaererAngriff: Int = 0
    var temporaereVerteidigung: Int = 0

    val dauerhafteSchluesselwoerter: MutableSet<Schluesselwort> = mutableSetOf()
    val temporaereSchluesselwoerter: MutableSet<Schluesselwort> = mutableSetOf()

    var angriffeInDieserRunde: Int = 0

    /** Runde, in der die Karte auf das Feld kam. -1 = noch nicht gespielt. */
    var aufDasFeldInRunde: Int = -1

    /** Fuer Fallen: sie duerfen fruehestens in der Folgerunde ausloesen. */
    var gesetztInRunde: Int = -1

    /** Wiederkehr wirkt nur einmal pro Duell. */
    var wiederkehrVerbraucht: Boolean = false

    /** Fuer Dauerzauber und Feldzauber: liegt offen und wirkt. */
    var istAufgedeckt: Boolean = false

    val monster: Karte.Monster? get() = karte.alsMonster

    /** Basiswerte ohne Auren -- Auren kommen erst in [Duell.effektiverAngriff] dazu. */
    val grundangriff: Int get() = (monster?.angriff ?: 0) + dauerhafterAngriff + temporaererAngriff
    val grundverteidigung: Int get() = (monster?.verteidigung ?: 0) + dauerhafteVerteidigung + temporaereVerteidigung

    fun hatSchluesselwort(schluesselwort: Schluesselwort): Boolean =
        monster?.hat(schluesselwort) == true ||
            schluesselwort in dauerhafteSchluesselwoerter ||
            schluesselwort in temporaereSchluesselwoerter

    /** Setzt alles zurueck, was nur gilt, solange die Karte auf dem Feld liegt. */
    fun feldzustandZuruecksetzen() {
        position = Kampfposition.ANGRIFF
        dauerhafterAngriff = 0
        dauerhafteVerteidigung = 0
        temporaererAngriff = 0
        temporaereVerteidigung = 0
        dauerhafteSchluesselwoerter.clear()
        temporaereSchluesselwoerter.clear()
        angriffeInDieserRunde = 0
        aufDasFeldInRunde = -1
        gesetztInRunde = -1
        istAufgedeckt = false
    }

    fun kopie(): KartenExemplar {
        val neu = KartenExemplar(exemplarId, karte, besitzer, zone)
        neu.position = position
        neu.dauerhafterAngriff = dauerhafterAngriff
        neu.dauerhafteVerteidigung = dauerhafteVerteidigung
        neu.temporaererAngriff = temporaererAngriff
        neu.temporaereVerteidigung = temporaereVerteidigung
        neu.dauerhafteSchluesselwoerter.addAll(dauerhafteSchluesselwoerter)
        neu.temporaereSchluesselwoerter.addAll(temporaereSchluesselwoerter)
        neu.angriffeInDieserRunde = angriffeInDieserRunde
        neu.aufDasFeldInRunde = aufDasFeldInRunde
        neu.gesetztInRunde = gesetztInRunde
        neu.wiederkehrVerbraucht = wiederkehrVerbraucht
        neu.istAufgedeckt = istAufgedeckt
        return neu
    }

    override fun toString(): String = "${karte.name}#$exemplarId(${zone})"
}

/** Alles, was einem Duellanten gehoert. */
class Spielerzustand(
    val seite: Spielerseite,
    val name: String,
    balance: Balance,
) {
    var lebenspunkte: Int = balance.startLebenspunkte
    var aether: Int = 0
    var maximalerAether: Int = 0

    val deck: ArrayDeque<KartenExemplar> = ArrayDeque()
    val hand: MutableList<KartenExemplar> = mutableListOf()
    val friedhof: MutableList<KartenExemplar> = mutableListOf()
    val verbannt: MutableList<KartenExemplar> = mutableListOf()
    val aetherdeck: MutableList<KartenExemplar> = mutableListOf()

    val monsterzone: Array<KartenExemplar?> = arrayOfNulls(balance.monsterzonen)
    val zauberFallenZone: Array<KartenExemplar?> = arrayOfNulls(balance.zauberFallenZonen)
    var feldzauber: KartenExemplar? = null

    /** Monster, die in dieser Runde durch Wiederkehr zurueckkehren sollen. */
    val wiederkehrWartend: MutableList<KartenExemplar> = mutableListOf()

    val monsterAufDemFeld: List<KartenExemplar> get() = monsterzone.filterNotNull()

    val offeneMonster: List<KartenExemplar>
        get() = monsterzone.filterNotNull().filter { !it.position.istVerdeckt }

    val freieMonsterzone: Int? get() = monsterzone.indexOfFirst { it == null }.takeIf { it >= 0 }
    val freieZauberFallenZone: Int? get() = zauberFallenZone.indexOfFirst { it == null }.takeIf { it >= 0 }

    val gesetzteFallen: List<KartenExemplar>
        get() = zauberFallenZone.filterNotNull().filter { it.karte is Karte.Falle && !it.istAufgedeckt }

    val aktiveDauerzauber: List<KartenExemplar>
        get() = zauberFallenZone.filterNotNull().filter { it.karte is Karte.Zauber && it.istAufgedeckt }

    fun kopieren(ziel: Spielerzustand, exemplare: MutableMap<Int, KartenExemplar>) {
        fun uebertragen(quelle: KartenExemplar): KartenExemplar =
            exemplare.getOrPut(quelle.exemplarId) { quelle.kopie() }

        ziel.lebenspunkte = lebenspunkte
        ziel.aether = aether
        ziel.maximalerAether = maximalerAether
        deck.forEach { ziel.deck.addLast(uebertragen(it)) }
        hand.forEach { ziel.hand.add(uebertragen(it)) }
        friedhof.forEach { ziel.friedhof.add(uebertragen(it)) }
        verbannt.forEach { ziel.verbannt.add(uebertragen(it)) }
        aetherdeck.forEach { ziel.aetherdeck.add(uebertragen(it)) }
        wiederkehrWartend.forEach { ziel.wiederkehrWartend.add(uebertragen(it)) }
        monsterzone.forEachIndexed { i, e -> ziel.monsterzone[i] = e?.let(::uebertragen) }
        zauberFallenZone.forEachIndexed { i, e -> ziel.zauberFallenZone[i] = e?.let(::uebertragen) }
        ziel.feldzauber = feldzauber?.let(::uebertragen)
    }
}

/** Wie ein Duell ausging. */
sealed class Duellergebnis {
    data class Sieg(val sieger: Spielerseite, val grund: String) : Duellergebnis()
    data class Unentschieden(val grund: String) : Duellergebnis()
}

/**
 * Ein schwebender Angriff, waehrend auf eine Fallenentscheidung gewartet wird.
 */
data class Angriffskontext(
    val angreiferId: Int,
    val zielId: Int?,
    val istDirektangriff: Boolean,
)

/**
 * Der Punkt, an dem die Engine anhaelt und eine Antwort des reagierenden
 * Spielers braucht: Falle aktivieren oder passen.
 *
 * Ohne diesen Zwischenschritt liessen sich Fallen nicht spielbar umsetzen --
 * sie muessen zwischen Angriffserklaerung und Schadensberechnung eingreifen
 * koennen, und der reagierende Spieler ist nicht der Spieler am Zug.
 */
data class Fallenentscheidung(
    val reagierenderSpieler: Spielerseite,
    val moeglicheFallenIds: List<Int>,
    val anlass: Fallenanlass,
)

/** Wodurch die Fallenentscheidung ausgeloest wurde. */
sealed class Fallenanlass {
    data class Angriff(val kontext: Angriffskontext) : Fallenanlass()
    data class Beschwoerung(val beschworenesMonsterId: Int) : Fallenanlass()
}
