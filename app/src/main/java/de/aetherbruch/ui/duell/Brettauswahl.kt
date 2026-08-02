package de.aetherbruch.ui.duell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.aetherbruch.engine.Aktion
import de.aetherbruch.engine.Duellsicht
import de.aetherbruch.engine.Kartensicht
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Zauberart

/**
 * Was der Spieler gerade auf dem Brett angetippt hat.
 *
 * Bewusst getrennt von der Spiellogik: Eine Auswahl ist kein Spielzustand,
 * sondern reine Oberflaeche. Dadurch koennen KI-Duell und Online-Duell
 * dasselbe Brett benutzen, obwohl ihre Datenquellen voellig verschieden sind.
 */
class Brettauswahl {
    var handkarte by mutableStateOf<Int?>(null)
    var angreifer by mutableStateOf<Int?>(null)
    var opfer by mutableStateOf<Opferauswahl?>(null)

    data class Opferauswahl(
        val handExemplarId: Int,
        val benoetigteStufensumme: Int,
        val gewaehlt: List<Int> = emptyList(),
        val gewaehlteSumme: Int = 0,
    )

    fun zuruecksetzen() {
        handkarte = null
        angreifer = null
        opfer = null
    }

    fun handkarteUmschalten(exemplarId: Int) {
        handkarte = if (handkarte == exemplarId) null else exemplarId
        angreifer = null
    }

    fun angreiferUmschalten(exemplarId: Int) {
        angreifer = if (angreifer == exemplarId) null else exemplarId
        handkarte = null
    }

    fun opferauswahlBeginnen(handExemplarId: Int, stufensumme: Int) {
        opfer = Opferauswahl(handExemplarId, stufensumme)
    }

    fun opferUmschalten(exemplarId: Int, stufe: Int) {
        val aktuell = opfer ?: return
        opfer = if (exemplarId in aktuell.gewaehlt) {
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
}

@Composable
fun rememberBrettauswahl(): Brettauswahl = remember { Brettauswahl() }

/**
 * Baut aus der eigenen Sicht die Aktionen, die dem Spieler angeboten werden.
 *
 * Nur fuer das Online-Duell noetig: Dort liegt die Engine auf dem Server, und
 * die redigierte Sicht reicht nicht aus, um Legalitaet zu bestimmen. Diese
 * Funktion trifft daher bewusst *keine* Regelentscheidung -- sie sammelt nur,
 * was plausibel anklickbar ist. Ob eine Aktion erlaubt ist, entscheidet
 * ausschliesslich der Server, und eine Ablehnung erscheint als Hinweis.
 *
 * Im KI-Duell wird stattdessen die echte Liste aus `legaleAktionen` benutzt.
 */
fun kandidatenAktionen(sicht: Duellsicht): List<Aktion> {
    if (sicht.beendet || sicht.amZug != sicht.eigeneSeite) return emptyList()

    val aktionen = mutableListOf<Aktion>()
    val eigeneMonster = sicht.ich.monsterzone.filterNotNull()
    val gegnerischeMonster = sicht.gegner.monsterzone.filterNotNull()

    if (sicht.phase.istHauptphase) {
        sicht.ich.hand.forEach { handkarte ->
            when (val karte = handkarte.karte) {
                null -> Unit

                is Karte.Monster -> when (karte.beschwoerungsart) {
                    Beschwoerungsart.NORMAL -> {
                        zielkandidaten(karte, eigeneMonster, gegnerischeMonster).forEach { ziel ->
                            aktionen += Aktion.MonsterBeschwoeren(
                                handkarte.exemplarId, Kampfposition.ANGRIFF, zielExemplarId = ziel,
                            )
                            aktionen += Aktion.MonsterBeschwoeren(
                                handkarte.exemplarId, Kampfposition.VERTEIDIGUNG, zielExemplarId = ziel,
                            )
                        }
                        aktionen += Aktion.MonsterSetzen(handkarte.exemplarId)
                    }

                    Beschwoerungsart.OPFER ->
                        // Die Opfer waehlt der Spieler; die Aktion entsteht erst
                        // beim Bestaetigen der Opferleiste.
                        aktionen += Aktion.MonsterBeschwoeren(handkarte.exemplarId)

                    else -> Unit
                }

                is Karte.Zauber -> when (karte.zauberart) {
                    Zauberart.RITUAL -> {
                        val monsterKarte = sicht.ich.hand.firstOrNull { it.karte?.id == karte.ritualmonsterId }
                        val ritualmonster = monsterKarte?.karte as? Karte.Monster
                        if (monsterKarte != null && ritualmonster != null) {
                            val opfer = opferkandidaten(
                                eigeneMonster + sicht.ich.hand.filter {
                                    it.karte is Karte.Monster && it.exemplarId != monsterKarte.exemplarId
                                },
                                ritualmonster.ritualStufensumme,
                            )
                            if (opfer != null) {
                                aktionen += Aktion.RitualBeschwoeren(
                                    handkarte.exemplarId,
                                    monsterKarte.exemplarId,
                                    opfer,
                                )
                            }
                        }
                    }

                    else -> zielkandidaten(karte, eigeneMonster, gegnerischeMonster).forEach { ziel ->
                        aktionen += Aktion.ZauberSpielen(handkarte.exemplarId, ziel)
                    }
                }

                is Karte.Feldzauber -> aktionen += Aktion.FeldzauberSpielen(handkarte.exemplarId)

                is Karte.Falle -> aktionen += Aktion.FalleSetzen(handkarte.exemplarId)
            }
        }

        // Verschmelzungen: Das eigene Aetherdeck und das eigene Feld sind
        // vollstaendig sichtbar, die Materialpruefung ist also moeglich.
        sicht.ich.aetherdeck.forEach { fusionsKarte ->
            val fusion = fusionsKarte.karte as? Karte.Monster ?: return@forEach
            val verfuegbar = eigeneMonster.filter { !it.verdeckt }.toMutableList()
            val material = mutableListOf<Int>()
            var vollstaendig = true
            fusion.materialien.forEach { materialId ->
                val treffer = verfuegbar.firstOrNull { it.karte?.id == materialId }
                if (treffer == null) {
                    vollstaendig = false
                } else {
                    verfuegbar.remove(treffer)
                    material += treffer.exemplarId
                }
            }
            if (vollstaendig && material.isNotEmpty()) {
                aktionen += Aktion.Verschmelzen(fusionsKarte.exemplarId, material)
            }
        }

        eigeneMonster.forEach { monster ->
            val ziel = if (monster.position == Kampfposition.ANGRIFF) {
                Kampfposition.VERTEIDIGUNG
            } else {
                Kampfposition.ANGRIFF
            }
            aktionen += Aktion.PositionWechseln(monster.exemplarId, ziel)
        }
    }

    if (sicht.phase == Phase.KAMPFPHASE) {
        eigeneMonster.filter { it.kannAngreifen }.forEach { angreifer ->
            if (gegnerischeMonster.isEmpty()) {
                aktionen += Aktion.Angreifen(angreifer.exemplarId, null)
            } else {
                val waechter = gegnerischeMonster.filter { it.istWaechter }
                val ziele = if (waechter.isNotEmpty()) waechter else gegnerischeMonster
                ziele.forEach { aktionen += Aktion.Angreifen(angreifer.exemplarId, it.exemplarId) }
            }
        }
    }

    aktionen += Aktion.PhaseWeiter
    aktionen += Aktion.ZugBeenden
    return aktionen
}

private fun zielkandidaten(
    karte: Karte,
    eigene: List<Kartensicht>,
    gegnerische: List<Kartensicht>,
): List<Int?> {
    val effekt = when (karte) {
        is Karte.Monster -> karte.effekt
        is Karte.Zauber -> karte.effekt
        else -> null
    } ?: return listOf(null)

    return when (de.aetherbruch.engine.benoetigteZielwahl(effekt)) {
        de.aetherbruch.model.Ziel.EIN_EIGENES_MONSTER -> eigene.map { it.exemplarId }
        de.aetherbruch.model.Ziel.EIN_GEGNERISCHES_MONSTER -> gegnerische.map { it.exemplarId }
        de.aetherbruch.model.Ziel.EIN_BELIEBIGES_MONSTER -> (eigene + gegnerische).map { it.exemplarId }
        else -> listOf(null)
    }
}

/** Waehlt die schwaechsten Opfer, bis die Stufensumme erreicht ist. */
private fun opferkandidaten(kandidaten: List<Kartensicht>, gefordert: Int): List<Int>? {
    if (gefordert <= 0) return emptyList()
    val sortiert = kandidaten
        .mapNotNull { sicht -> (sicht.karte as? Karte.Monster)?.let { sicht to it } }
        .sortedWith(compareBy({ it.second.stufe }, { it.second.angriff }))
    val gewaehlt = mutableListOf<Int>()
    var summe = 0
    for ((sicht, monster) in sortiert) {
        if (summe >= gefordert) break
        gewaehlt += sicht.exemplarId
        summe += monster.stufe
    }
    return if (summe >= gefordert) gewaehlt else null
}
