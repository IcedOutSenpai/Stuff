package de.aetherbruch.engine

import de.aetherbruch.model.Archetyp
import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Balance
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Dauerwirkung
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Seltenheit
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Zauberart
import de.aetherbruch.model.Zone

/**
 * Baukasten fuer Regeltests.
 *
 * Ein Duell aus echten Decks zu spielen, bis die interessante Stellung
 * entsteht, waere langsam und wuerde bei jeder Balanceaenderung brechen.
 * Stattdessen wird hier eine Stellung direkt gestellt -- die Tests pruefen
 * dann genau eine Regel.
 */
object Testkarten {

    fun monster(
        id: String,
        angriff: Int = 1000,
        verteidigung: Int = 1000,
        stufe: Int = 1,
        kosten: Int = 1,
        fraktion: Fraktion = Fraktion.NEUTRAL,
        schluesselwoerter: List<Schluesselwort> = emptyList(),
        ausloeser: Ausloeser? = null,
        effekt: Effekt? = null,
        beschwoerungsart: Beschwoerungsart = if (stufe >= 4) Beschwoerungsart.OPFER else Beschwoerungsart.NORMAL,
        materialien: List<String> = emptyList(),
        ritualStufensumme: Int = 0,
    ) = Karte.Monster(
        id = id,
        name = id,
        text = "Testkarte.",
        fraktion = fraktion,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = kosten,
        stufe = stufe,
        angriff = angriff,
        verteidigung = verteidigung,
        archetyp = Archetyp.HUMANOID,
        beschwoerungsart = beschwoerungsart,
        schluesselwoerter = schluesselwoerter,
        ausloeser = ausloeser,
        effekt = effekt,
        materialien = materialien,
        ritualStufensumme = ritualStufensumme,
    )

    fun zauber(
        id: String,
        kosten: Int = 1,
        effekt: Effekt? = null,
        zauberart: Zauberart = Zauberart.NORMAL,
        dauerwirkungen: List<Dauerwirkung> = emptyList(),
        ritualmonsterId: String? = null,
    ) = Karte.Zauber(
        id = id,
        name = id,
        text = "Testkarte.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = kosten,
        zauberart = zauberart,
        effekt = effekt,
        dauerwirkungen = dauerwirkungen,
        ritualmonsterId = ritualmonsterId,
    )

    fun feldzauber(
        id: String,
        kosten: Int = 1,
        dauerwirkungen: List<Dauerwirkung>,
        effektBeimAktivieren: Effekt? = null,
    ) = Karte.Feldzauber(
        id = id,
        name = id,
        text = "Testkarte.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = kosten,
        dauerwirkungen = dauerwirkungen,
        effektBeimAktivieren = effektBeimAktivieren,
    )

    fun falle(
        id: String,
        kosten: Int = 1,
        ausloeser: Ausloeser,
        effekt: Effekt,
    ) = Karte.Falle(
        id = id,
        name = id,
        text = "Testkarte.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = kosten,
        ausloeser = ausloeser,
        effekt = effekt,
    )

    /** Belangloses Fuellmaterial, damit ein Deck die Mindestgroesse erreicht. */
    val FUELLER = monster("fueller", angriff = 100, verteidigung = 100)
}

/**
 * Ein Duell mit frei stellbarer Ausgangslage.
 *
 * Beide Spieler starten mit einem Deck aus Fuellkarten; die Hand wird geleert,
 * damit nur die Karten im Spiel sind, die ein Test bewusst hinlegt.
 */
class Testtisch(
    zusatzkarten: List<Karte> = emptyList(),
    balance: Balance = Balance.STANDARD,
    startwert: Long = 42L,
) {
    private val katalog: Map<String, Karte> =
        (listOf(Testkarten.FUELLER) + zusatzkarten).associateBy { it.id }

    private val fuellerDeck = Deckliste(
        name = "Test",
        fraktion = Fraktion.NEUTRAL,
        hauptdeck = List(balance.deckgroesseMinimum) { Testkarten.FUELLER.id },
    )

    val duell = Duell(
        balance = balance,
        katalog = katalog,
        deckUnten = fuellerDeck,
        deckOben = fuellerDeck,
        startwert = startwert,
    )

    init {
        // Die Starthand interessiert in Regeltests nie und wuerde nur stoeren.
        Spielerseite.entries.forEach { seite ->
            val zustand = duell.zustand(seite)
            zustand.hand.toList().forEach { karte ->
                zustand.hand.remove(karte)
                karte.zone = Zone.DECK
                zustand.deck.addLast(karte)
            }
        }
        // Ab Runde 2, damit Angriffe erlaubt sind und Fallen ausloesen koennen.
        duell.runde = 2
        duell.phase = Phase.HAUPTPHASE_1
    }

    fun zustand(seite: Spielerseite) = duell.zustand(seite)

    fun aether(seite: Spielerseite, betrag: Int) = apply {
        zustand(seite).aether = betrag
        zustand(seite).maximalerAether = maxOf(zustand(seite).maximalerAether, betrag)
    }

    fun lebenspunkte(seite: Spielerseite, betrag: Int) = apply {
        zustand(seite).lebenspunkte = betrag
    }

    fun amZug(seite: Spielerseite) = apply { duell.amZug = seite }

    fun phase(phase: Phase) = apply { duell.phase = phase }

    fun runde(runde: Int) = apply { duell.runde = runde }

    fun aufHand(seite: Spielerseite, karte: Karte): KartenExemplar {
        val exemplar = duell.neuesExemplar(karte, seite, Zone.HAND)
        zustand(seite).hand.add(exemplar)
        return exemplar
    }

    fun insAetherdeck(seite: Spielerseite, karte: Karte): KartenExemplar {
        val exemplar = duell.neuesExemplar(karte, seite, Zone.AETHERDECK)
        zustand(seite).aetherdeck.add(exemplar)
        return exemplar
    }

    fun aufsFeld(
        seite: Spielerseite,
        karte: Karte,
        position: Kampfposition = Kampfposition.ANGRIFF,
        frischBeschworen: Boolean = false,
    ): KartenExemplar {
        val zustand = zustand(seite)
        val platz = requireNotNull(zustand.freieMonsterzone) { "Monsterzone von $seite ist voll." }
        val exemplar = duell.neuesExemplar(karte, seite, Zone.MONSTERZONE)
        exemplar.position = position
        exemplar.aufDasFeldInRunde = if (frischBeschworen) duell.runde else duell.runde - 1
        zustand.monsterzone[platz] = exemplar
        return exemplar
    }

    fun inFriedhof(seite: Spielerseite, karte: Karte): KartenExemplar {
        val exemplar = duell.neuesExemplar(karte, seite, Zone.FRIEDHOF)
        zustand(seite).friedhof.add(exemplar)
        return exemplar
    }

    /**
     * Legt eine Falle verdeckt aus. [gesetztInRunde] steuert, ob sie bereits
     * ausloesen darf -- der Standardwert liegt eine Runde zurueck.
     */
    fun falleSetzen(
        seite: Spielerseite,
        karte: Karte.Falle,
        gesetztInRunde: Int = duell.runde - 1,
    ): KartenExemplar {
        val zustand = zustand(seite)
        val platz = requireNotNull(zustand.freieZauberFallenZone) { "Zauber-/Fallenzone von $seite ist voll." }
        val exemplar = duell.neuesExemplar(karte, seite, Zone.ZAUBER_FALLEN_ZONE)
        exemplar.istAufgedeckt = false
        exemplar.gesetztInRunde = gesetztInRunde
        exemplar.aufDasFeldInRunde = gesetztInRunde
        zustand.zauberFallenZone[platz] = exemplar
        return exemplar
    }

    fun feldzauberLegen(seite: Spielerseite, karte: Karte.Feldzauber): KartenExemplar {
        val exemplar = duell.neuesExemplar(karte, seite, Zone.FELDZONE)
        exemplar.istAufgedeckt = true
        zustand(seite).feldzauber = exemplar
        return exemplar
    }

    fun dauerzauberLegen(seite: Spielerseite, karte: Karte.Zauber): KartenExemplar {
        val zustand = zustand(seite)
        val platz = requireNotNull(zustand.freieZauberFallenZone)
        val exemplar = duell.neuesExemplar(karte, seite, Zone.ZAUBER_FALLEN_ZONE)
        exemplar.istAufgedeckt = true
        zustand.zauberFallenZone[platz] = exemplar
        return exemplar
    }

    /** Fuehrt eine Aktion aus und scheitert laut, wenn sie abgelehnt wird. */
    fun tun(seite: Spielerseite, aktion: Aktion): List<Ereignis> {
        return when (val ergebnis = duell.anwenden(seite, aktion)) {
            is Aktionsergebnis.Angenommen -> ergebnis.ereignisse
            is Aktionsergebnis.Abgelehnt -> error("Aktion $aktion wurde abgelehnt: ${ergebnis.grund}")
        }
    }

    /** Erwartet, dass eine Aktion abgelehnt wird, und liefert den Grund. */
    fun tunUndScheitern(seite: Spielerseite, aktion: Aktion): String {
        return when (val ergebnis = duell.anwenden(seite, aktion)) {
            is Aktionsergebnis.Abgelehnt -> ergebnis.grund
            is Aktionsergebnis.Angenommen -> error("Aktion $aktion haette abgelehnt werden muessen.")
        }
    }
}
