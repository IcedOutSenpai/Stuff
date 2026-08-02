package de.aetherbruch.engine

import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Zauberart
import de.aetherbruch.model.Ziel
import de.aetherbruch.model.Zone

/**
 * Alle Aktionen, die ein Spieler gerade ausfuehren duerfte.
 *
 * Die KI waehlt daraus aus, und die Oberflaeche kann damit anzeigen, was
 * anklickbar ist. Beides greift auf dieselbe Quelle zu wie [Duell.anwenden] --
 * so kann die Anzeige nicht von den tatsaechlichen Regeln abweichen.
 *
 * Bei Opferbeschwoerungen werden nicht alle Opferkombinationen aufgezaehlt,
 * sondern nur die guenstigste (moeglichst wenige und moeglichst schwache
 * Monster). Alles andere waere kombinatorisch teuer, ohne der KI zu helfen.
 */
fun Duell.legaleAktionen(seite: Spielerseite): List<Aktion> {
    if (istBeendet) return emptyList()

    val offene = offeneFallenentscheidung
    if (offene != null) {
        if (seite != offene.reagierenderSpieler) return emptyList()
        return offene.moeglicheFallenIds.map { Aktion.FalleAktivieren(it) } + Aktion.FallenPassen
    }

    if (seite != amZug) return emptyList()

    val zustand = zustand(seite)
    val aktionen = mutableListOf<Aktion>()

    if (phase.istHauptphase) {
        aktionen += hauptphasenAktionen(seite, zustand)
    }

    if (phase == Phase.KAMPFPHASE) {
        aktionen += kampfAktionen(seite, zustand)
    }

    aktionen += Aktion.PhaseWeiter
    if (phase != Phase.ENDPHASE) aktionen += Aktion.ZugBeenden
    return aktionen
}

private fun Duell.hauptphasenAktionen(seite: Spielerseite, zustand: Spielerzustand): List<Aktion> {
    val aktionen = mutableListOf<Aktion>()
    val freieMonsterzonen = zustand.monsterzone.count { it == null }
    val gegnerischeMonster = zustand(seite.gegner).monsterAufDemFeld
    val eigeneMonster = zustand.monsterAufDemFeld

    for (handkarte in zustand.hand) {
        val kosten = effektiveKosten(seite, handkarte.karte)
        if (zustand.aether < kosten) continue

        when (val karte = handkarte.karte) {
            is Karte.Monster -> when (karte.beschwoerungsart) {
                Beschwoerungsart.NORMAL -> if (freieMonsterzonen > 0) {
                    zielvarianten(seite, karte.effekt, eigeneMonster, gegnerischeMonster).forEach { ziel ->
                        aktionen += Aktion.MonsterBeschwoeren(
                            handkarte.exemplarId, Kampfposition.ANGRIFF, zielExemplarId = ziel,
                        )
                        aktionen += Aktion.MonsterBeschwoeren(
                            handkarte.exemplarId, Kampfposition.VERTEIDIGUNG, zielExemplarId = ziel,
                        )
                    }
                    aktionen += Aktion.MonsterSetzen(handkarte.exemplarId)
                }

                Beschwoerungsart.OPFER -> {
                    val opfer = guenstigsteOpfer(eigeneMonster, karte.geforderteOpfersumme)
                    if (opfer != null && (freieMonsterzonen + opfer.size) > 0) {
                        val opferIds = opfer.map { it.exemplarId }
                        val uebrige = eigeneMonster - opfer.toSet()
                        zielvarianten(seite, karte.effekt, uebrige, gegnerischeMonster).forEach { ziel ->
                            aktionen += Aktion.MonsterBeschwoeren(
                                handkarte.exemplarId, Kampfposition.ANGRIFF, opferIds, ziel,
                            )
                        }
                    }
                }

                Beschwoerungsart.RITUAL -> {
                    // Wird ueber den passenden Ritualzauber angeboten, nicht hier.
                }

                else -> Unit
            }

            is Karte.Zauber -> when (karte.zauberart) {
                Zauberart.RITUAL -> {
                    val monsterKarte = zustand.hand.firstOrNull {
                        it.karte.id == karte.ritualmonsterId
                    }
                    val ritualmonster = monsterKarte?.monster
                    if (monsterKarte != null && ritualmonster != null) {
                        val opferKandidaten = eigeneMonster +
                            zustand.hand.filter { it.monster != null && it.exemplarId != monsterKarte.exemplarId }
                        val opfer = guenstigsteOpfer(opferKandidaten, ritualmonster.ritualStufensumme)
                        val zonenNachOpfer = freieMonsterzonen +
                            (opfer?.count { it.zone == Zone.MONSTERZONE } ?: 0)
                        if (opfer != null && zonenNachOpfer > 0) {
                            aktionen += Aktion.RitualBeschwoeren(
                                handkarte.exemplarId,
                                monsterKarte.exemplarId,
                                opfer.map { it.exemplarId },
                            )
                        }
                    }
                }

                Zauberart.DAUER -> if (zustand.freieZauberFallenZone != null) {
                    zielvarianten(seite, karte.effekt, eigeneMonster, gegnerischeMonster).forEach { ziel ->
                        aktionen += Aktion.ZauberSpielen(handkarte.exemplarId, ziel)
                    }
                }

                Zauberart.NORMAL -> {
                    zielvarianten(seite, karte.effekt, eigeneMonster, gegnerischeMonster).forEach { ziel ->
                        aktionen += Aktion.ZauberSpielen(handkarte.exemplarId, ziel)
                    }
                }
            }

            is Karte.Feldzauber -> aktionen += Aktion.FeldzauberSpielen(handkarte.exemplarId)

            is Karte.Falle -> if (zustand.freieZauberFallenZone != null) {
                aktionen += Aktion.FalleSetzen(handkarte.exemplarId)
            }
        }
    }

    // Verschmelzungen aus dem Aetherdeck
    for (fusionsExemplar in zustand.aetherdeck) {
        val fusion = fusionsExemplar.monster ?: continue
        if (fusion.beschwoerungsart != Beschwoerungsart.VERSCHMELZUNG) continue
        if (zustand.aether < effektiveKosten(seite, fusion)) continue

        val verfuegbar = eigeneMonster.filter { !it.position.istVerdeckt }.toMutableList()
        val material = mutableListOf<KartenExemplar>()
        var vollstaendig = true
        for (materialId in fusion.materialien) {
            val treffer = verfuegbar.firstOrNull { it.karte.id == materialId }
            if (treffer == null) {
                vollstaendig = false
                break
            }
            verfuegbar.remove(treffer)
            material += treffer
        }
        if (vollstaendig && material.isNotEmpty()) {
            aktionen += Aktion.Verschmelzen(fusionsExemplar.exemplarId, material.map { it.exemplarId })
        }
    }

    // Positionswechsel
    for (monster in eigeneMonster) {
        if (monster.aufDasFeldInRunde == runde || monster.angriffeInDieserRunde > 0) continue
        val ziel = if (monster.position == Kampfposition.ANGRIFF) {
            Kampfposition.VERTEIDIGUNG
        } else {
            Kampfposition.ANGRIFF
        }
        aktionen += Aktion.PositionWechseln(monster.exemplarId, ziel)
    }

    return aktionen
}

private fun Duell.kampfAktionen(seite: Spielerseite, zustand: Spielerzustand): List<Aktion> {
    if (runde <= 1) return emptyList()
    val aktionen = mutableListOf<Aktion>()
    val gegner = zustand(seite.gegner)
    val waechter = waechterDes(seite.gegner)

    for (angreifer in zustand.monsterAufDemFeld) {
        if (angriffshindernis(angreifer) != null) continue
        when {
            gegner.monsterAufDemFeld.isEmpty() ->
                aktionen += Aktion.Angreifen(angreifer.exemplarId, null)

            waechter.isNotEmpty() ->
                waechter.forEach { aktionen += Aktion.Angreifen(angreifer.exemplarId, it.exemplarId) }

            else -> gegner.monsterAufDemFeld.forEach {
                aktionen += Aktion.Angreifen(angreifer.exemplarId, it.exemplarId)
            }
        }
    }
    return aktionen
}

/**
 * Die moeglichen Zielangaben fuer eine Karte. Ohne Zielzwang genau ein
 * Eintrag (null), sonst je ein Eintrag pro erlaubtem Ziel.
 */
private fun Duell.zielvarianten(
    seite: Spielerseite,
    effekt: Effekt?,
    eigene: List<KartenExemplar>,
    gegnerische: List<KartenExemplar>,
): List<Int?> {
    val benoetigt = effekt?.let { benoetigteZielwahl(it) } ?: return listOf(null)
    val kandidaten = when (benoetigt) {
        Ziel.EIN_EIGENES_MONSTER -> eigene
        Ziel.EIN_GEGNERISCHES_MONSTER -> gegnerische
        Ziel.EIN_BELIEBIGES_MONSTER -> eigene + gegnerische
        else -> return listOf(null)
    }.filter { darfZielSein(it) }

    // Ohne gueltiges Ziel ist die Karte nicht spielbar -- sie wird gar nicht
    // erst angeboten. Das deckt sich mit der Pruefung in `pruefeZielwahl`.
    return kandidaten.map { it.exemplarId }
}

/**
 * Waehlt Opfer fuer eine Opfer- oder Ritualbeschwoerung: erst die schwaechsten,
 * bis die geforderte Stufensumme erreicht ist. Gibt null zurueck, wenn die
 * Summe nicht erreichbar ist.
 */
private fun guenstigsteOpfer(kandidaten: List<KartenExemplar>, gefordert: Int): List<KartenExemplar>? {
    if (gefordert <= 0) return emptyList()
    val sortiert = kandidaten
        .filter { it.monster != null }
        .sortedWith(compareBy({ it.monster!!.stufe }, { it.monster!!.angriff }))
    val gewaehlt = mutableListOf<KartenExemplar>()
    var summe = 0
    for (kandidat in sortiert) {
        if (summe >= gefordert) break
        gewaehlt += kandidat
        summe += kandidat.monster!!.stufe
    }
    return if (summe >= gefordert) gewaehlt else null
}
