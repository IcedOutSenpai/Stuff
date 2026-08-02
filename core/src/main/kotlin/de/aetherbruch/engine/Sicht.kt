package de.aetherbruch.engine

import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Spielerseite
import kotlinx.serialization.Serializable

/**
 * Was ein einzelner Spieler sehen darf.
 *
 * Das ist keine reine Anzeigehilfe, sondern die Sicherheitsgrenze des
 * Online-Modus: Das ganze Spiel lebt von verdeckten Fallen und verdeckt
 * gesetzten Monstern. Wuerde der Server den vollstaendigen Zustand schicken und
 * erst der Client ausblenden, koennte jeder mit einem Netzwerkmitschnitt die
 * gegnerische Hand lesen. Deshalb entsteht hier eine Sicht, die die verborgenen
 * Informationen gar nicht erst enthaelt.
 */
@Serializable
data class Duellsicht(
    val eigeneSeite: Spielerseite,
    val amZug: Spielerseite,
    val phase: Phase,
    val runde: Int,
    val ich: Spielersicht,
    val gegner: Spielersicht,
    val offeneFallenentscheidung: Fallenentscheidungssicht? = null,
    val beendet: Boolean = false,
    val sieger: Spielerseite? = null,
    val endgrund: String? = null,
)

@Serializable
data class Spielersicht(
    val seite: Spielerseite,
    val name: String,
    val lebenspunkte: Int,
    val aether: Int,
    val maximalerAether: Int,
    val deckgroesse: Int,
    val handgroesse: Int,
    /** Nur beim eigenen Spieler gefuellt. */
    val hand: List<Kartensicht> = emptyList(),
    val monsterzone: List<Kartensicht?>,
    val zauberFallenZone: List<Kartensicht?>,
    val feldzauber: Kartensicht? = null,
    val friedhof: List<Kartensicht> = emptyList(),
    val aetherdeckGroesse: Int = 0,
    /** Nur beim eigenen Spieler gefuellt. */
    val aetherdeck: List<Kartensicht> = emptyList(),
)

/**
 * Eine Karte, wie der jeweilige Betrachter sie sieht.
 *
 * Bei verborgenen Karten ist [karte] null -- es wird also nicht etwa ein
 * Platzhalter mit echten Werten geschickt, sondern schlicht nichts.
 */
@Serializable
data class Kartensicht(
    val exemplarId: Int,
    val karte: Karte? = null,
    val verdeckt: Boolean = false,
    val position: Kampfposition = Kampfposition.ANGRIFF,
    val angriff: Int? = null,
    val verteidigung: Int? = null,
    val kannAngreifen: Boolean = false,
    val istWaechter: Boolean = false,
)

@Serializable
data class Fallenentscheidungssicht(
    val reagierenderSpieler: Spielerseite,
    val moeglicheFallenIds: List<Int>,
    val beschreibung: String,
)

/** Erzeugt die Sicht eines Spielers auf den aktuellen Zustand. */
fun Duell.sichtFuer(betrachter: Spielerseite): Duellsicht {
    val ergebnisJetzt = ergebnis
    return Duellsicht(
        eigeneSeite = betrachter,
        amZug = amZug,
        phase = phase,
        runde = runde,
        ich = spielersicht(betrachter, vollstaendig = true),
        gegner = spielersicht(betrachter.gegner, vollstaendig = false),
        offeneFallenentscheidung = offeneFallenentscheidung?.let {
            Fallenentscheidungssicht(
                reagierenderSpieler = it.reagierenderSpieler,
                // Auch die Kennungen der Fallen bekommt nur der, der entscheiden darf.
                moeglicheFallenIds = if (it.reagierenderSpieler == betrachter) it.moeglicheFallenIds else emptyList(),
                beschreibung = when (it.anlass) {
                    is Fallenanlass.Angriff -> "Ein Angriff wurde erklaert."
                    is Fallenanlass.Beschwoerung -> "Der Gegner hat ein Monster beschworen."
                },
            )
        },
        beendet = istBeendet,
        sieger = (ergebnisJetzt as? Duellergebnis.Sieg)?.sieger,
        endgrund = when (ergebnisJetzt) {
            is Duellergebnis.Sieg -> ergebnisJetzt.grund
            is Duellergebnis.Unentschieden -> ergebnisJetzt.grund
            null -> null
        },
    )
}

private fun Duell.spielersicht(seite: Spielerseite, vollstaendig: Boolean): Spielersicht {
    val zustand = zustand(seite)
    return Spielersicht(
        seite = seite,
        name = zustand.name,
        lebenspunkte = zustand.lebenspunkte,
        aether = zustand.aether,
        maximalerAether = zustand.maximalerAether,
        deckgroesse = zustand.deck.size,
        handgroesse = zustand.hand.size,
        hand = if (vollstaendig) zustand.hand.map { offeneKartensicht(it) } else emptyList(),
        monsterzone = zustand.monsterzone.map { it?.let { e -> monsterSicht(e, vollstaendig) } },
        zauberFallenZone = zustand.zauberFallenZone.map { it?.let { e -> zauberFalleSicht(e, vollstaendig) } },
        feldzauber = zustand.feldzauber?.let { offeneKartensicht(it) },
        friedhof = zustand.friedhof.map { offeneKartensicht(it) },
        aetherdeckGroesse = zustand.aetherdeck.size,
        aetherdeck = if (vollstaendig) zustand.aetherdeck.map { offeneKartensicht(it) } else emptyList(),
    )
}

private fun Duell.offeneKartensicht(exemplar: KartenExemplar): Kartensicht = Kartensicht(
    exemplarId = exemplar.exemplarId,
    karte = exemplar.karte,
    verdeckt = false,
    position = exemplar.position,
)

private fun Duell.monsterSicht(exemplar: KartenExemplar, vollstaendig: Boolean): Kartensicht {
    val verborgen = exemplar.position.istVerdeckt && !vollstaendig
    return Kartensicht(
        exemplarId = exemplar.exemplarId,
        karte = if (verborgen) null else exemplar.karte,
        verdeckt = exemplar.position.istVerdeckt,
        position = exemplar.position,
        angriff = if (verborgen) null else effektiverAngriff(exemplar),
        verteidigung = if (verborgen) null else effektiveVerteidigung(exemplar),
        kannAngreifen = exemplar.besitzer == amZug &&
            phase == Phase.KAMPFPHASE &&
            angriffshindernis(exemplar) == null,
        istWaechter = !exemplar.position.istVerdeckt &&
            hatSchluesselwort(exemplar, de.aetherbruch.model.Schluesselwort.WAECHTER),
    )
}

private fun Duell.zauberFalleSicht(exemplar: KartenExemplar, vollstaendig: Boolean): Kartensicht {
    val verborgen = !exemplar.istAufgedeckt && !vollstaendig
    return Kartensicht(
        exemplarId = exemplar.exemplarId,
        karte = if (verborgen) null else exemplar.karte,
        verdeckt = !exemplar.istAufgedeckt,
    )
}
