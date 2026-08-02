package de.aetherbruch.engine

import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Zone

/**
 * Wie oft ein Monster in dieser Runde noch angreifen darf.
 */
internal fun Duell.verbleibendeAngriffe(exemplar: KartenExemplar): Int {
    val erlaubt = if (hatSchluesselwort(exemplar, Schluesselwort.DOPPELSCHLAG)) 2 else 1
    return (erlaubt - exemplar.angriffeInDieserRunde).coerceAtLeast(0)
}

/** Prueft, ob ein Monster gerade angreifen darf -- Grund als Text, sonst null. */
internal fun Duell.angriffshindernis(exemplar: KartenExemplar): String? {
    if (exemplar.zone != Zone.MONSTERZONE) return "Dieses Monster liegt nicht auf dem Feld."
    if (exemplar.position != Kampfposition.ANGRIFF) return "Nur Monster in Angriffsposition koennen angreifen."
    if (verbleibendeAngriffe(exemplar) <= 0) return "„${exemplar.karte.name}“ hat in dieser Runde bereits angegriffen."
    if (exemplar.aufDasFeldInRunde == runde && !hatSchluesselwort(exemplar, Schluesselwort.ANSTURM)) {
        return "„${exemplar.karte.name}“ kam gerade erst auf das Feld (kein Ansturm)."
    }
    return null
}

/**
 * Monster, die der Gegner zwingend zuerst angreifen muss.
 * Verdeckte Waechter zaehlen nicht -- der Angreifer kann sie ja nicht sehen.
 */
internal fun Duell.waechterDes(seite: Spielerseite): List<KartenExemplar> =
    zustand(seite).monsterAufDemFeld.filter {
        !it.position.istVerdeckt && hatSchluesselwort(it, Schluesselwort.WAECHTER)
    }

internal fun Duell.angriffErklaeren(seite: Spielerseite, aktion: Aktion.Angreifen): String? {
    if (phase != Phase.KAMPFPHASE) return "Angriffe sind nur in der Kampfphase moeglich."
    if (runde <= 1) return "In der ersten Runde darf noch nicht angegriffen werden."

    val angreifer = zustand(seite).monsterAufDemFeld
        .firstOrNull { it.exemplarId == aktion.angreiferExemplarId }
        ?: return "Dieses Monster liegt nicht in deiner Monsterzone."
    angriffshindernis(angreifer)?.let { return it }

    val gegner = zustand(seite.gegner)
    val waechter = waechterDes(seite.gegner)

    val ziel = aktion.zielExemplarId?.let { id ->
        gegner.monsterAufDemFeld.firstOrNull { it.exemplarId == id }
            ?: return "Dieses Ziel liegt nicht in der gegnerischen Monsterzone."
    }

    if (ziel == null) {
        if (gegner.monsterAufDemFeld.isNotEmpty()) {
            return "Ein Direktangriff ist nur moeglich, wenn der Gegner keine Monster hat."
        }
    } else if (waechter.isNotEmpty() && ziel !in waechter) {
        return "„${waechter.first().karte.name}“ ist ein Waechter und muss zuerst angegriffen werden."
    }

    melde(Ereignis.AngriffErklaert(seite, angreifer.exemplarId, ziel?.exemplarId))

    val kontext = Angriffskontext(
        angreiferId = angreifer.exemplarId,
        zielId = ziel?.exemplarId,
        istDirektangriff = ziel == null,
    )

    // Der Gegner darf jetzt mit einer Falle eingreifen -- vor der Schadensberechnung.
    val fallen = ausloesbareFallen(seite.gegner) { falle ->
        val ausloeser = (falle.karte as Karte.Falle).ausloeser
        ausloeser is Ausloeser.BeiGegnerischemAngriff &&
            (
                ausloeser.zusatzbedingung == null ||
                    pruefeBedingung(
                        ausloeser.zusatzbedingung,
                        Effektkontext(
                            falle,
                            falle.besitzer,
                            ausloeserMonsterId = angreifer.exemplarId,
                            angriffskontext = kontext,
                        ),
                    )
                )
    }

    if (fallen.isNotEmpty()) {
        schwebenderAngriff = kontext
        offeneFallenentscheidung = Fallenentscheidung(
            reagierenderSpieler = seite.gegner,
            moeglicheFallenIds = fallen.map { it.exemplarId },
            anlass = Fallenanlass.Angriff(kontext),
        )
        return null
    }

    kampfAusfuehren(kontext)
    return null
}

/**
 * Fuehrt einen erklaerten Angriff aus.
 *
 * Reihenfolge nach Yu-Gi-Oh-Vorbild: verdeckte Verteidiger werden zuerst
 * aufgedeckt (und ihr Wendeeffekt wirkt), erst danach werden die Kampfwerte
 * verglichen -- ein Wendeeffekt kann den Kampf also noch drehen.
 */
internal fun Duell.kampfAusfuehren(kontext: Angriffskontext) {
    val angreifer = alleExemplare[kontext.angreiferId] ?: return
    if (angreifer.zone != Zone.MONSTERZONE) {
        melde(Ereignis.AngriffAbgebrochen(kontext.angreiferId))
        return
    }
    angreifer.angriffeInDieserRunde++

    val verteidiger = kontext.zielId?.let { alleExemplare[it] }

    if (verteidiger == null || verteidiger.zone != Zone.MONSTERZONE) {
        // Auch ein zwischenzeitlich entferntes Ziel fuehrt nicht zum Direktangriff:
        // der Angriff laeuft ins Leere, wenn er nicht als Direktangriff erklaert wurde.
        if (!kontext.istDirektangriff) {
            melde(Ereignis.AngriffAbgebrochen(kontext.angreiferId))
            return
        }
        val schaden = effektiverAngriff(angreifer)
        melde(Ereignis.KampfAufgeloest(angreifer.exemplarId, null, schaden, 0))
        aendereLebenspunkte(angreifer.besitzer.gegner, -schaden)
        nachKampfschaden(angreifer, schaden)
        return
    }

    if (verteidiger.position.istVerdeckt) {
        verteidiger.position = Kampfposition.VERTEIDIGUNG
        melde(Ereignis.MonsterAufgedeckt(verteidiger.besitzer, verteidiger.karte.name, verteidiger.exemplarId))
        wendeeffektAusloesen(verteidiger)
        // Der Wendeeffekt kann den Angreifer vom Feld geraeumt haben.
        if (angreifer.zone != Zone.MONSTERZONE || verteidiger.zone != Zone.MONSTERZONE) {
            melde(Ereignis.AngriffAbgebrochen(kontext.angreiferId))
            return
        }
    }

    val angriffswert = effektiverAngriff(angreifer)
    val verteidigerWert = kampfwert(verteidiger)
    val angreiferHatDurchbruch = hatSchluesselwort(angreifer, Schluesselwort.DURCHBRUCH)
    val angreiferHatErstschlag = hatSchluesselwort(angreifer, Schluesselwort.ERSTSCHLAG)

    var schadenAmVerteidigerSpieler = 0
    var schadenAmAngreiferSpieler = 0
    var verteidigerZerstoert = false
    var angreiferZerstoert = false

    if (verteidiger.position.benutztVerteidigungswert) {
        when {
            angriffswert > verteidigerWert -> {
                verteidigerZerstoert = true
                if (angreiferHatDurchbruch) schadenAmVerteidigerSpieler = angriffswert - verteidigerWert
            }
            angriffswert < verteidigerWert -> {
                // Kennzeichen von Yu-Gi-Oh: der Angreifer nimmt den Rueckschlag,
                // wird aber nicht zerstoert.
                schadenAmAngreiferSpieler = verteidigerWert - angriffswert
            }
            else -> Unit
        }
    } else {
        when {
            angriffswert > verteidigerWert -> {
                verteidigerZerstoert = true
                schadenAmVerteidigerSpieler = angriffswert - verteidigerWert
            }
            angriffswert < verteidigerWert -> {
                angreiferZerstoert = true
                schadenAmAngreiferSpieler = verteidigerWert - angriffswert
            }
            else -> {
                // Gleichstand: normalerweise fallen beide. Erstschlag laesst den
                // Angreifer zuerst zuschlagen, sodass nur der Verteidiger faellt.
                verteidigerZerstoert = true
                angreiferZerstoert = !angreiferHatErstschlag
            }
        }
    }

    melde(
        Ereignis.KampfAufgeloest(
            angreifer.exemplarId,
            verteidiger.exemplarId,
            schadenAmVerteidigerSpieler,
            schadenAmAngreiferSpieler,
        ),
    )

    if (schadenAmVerteidigerSpieler > 0) {
        aendereLebenspunkte(verteidiger.besitzer, -schadenAmVerteidigerSpieler)
    }
    if (schadenAmAngreiferSpieler > 0) {
        aendereLebenspunkte(angreifer.besitzer, -schadenAmAngreiferSpieler)
    }

    if (verteidigerZerstoert) zerstoere(verteidiger, durchKampf = true)
    if (angreiferZerstoert) zerstoere(angreifer, durchKampf = true)

    if (schadenAmVerteidigerSpieler > 0) nachKampfschaden(angreifer, schadenAmVerteidigerSpieler)
}

/** Aetherzehrer-Heilung und Kampfschaden-Ausloeser. */
private fun Duell.nachKampfschaden(angreifer: KartenExemplar, schaden: Int) {
    if (schaden <= 0) return
    if (hatSchluesselwort(angreifer, Schluesselwort.AETHERZEHRER)) {
        aendereLebenspunkte(angreifer.besitzer, schaden)
    }
    val monster = angreifer.monster ?: return
    if (monster.ausloeser == Ausloeser.BeiKampfschaden && monster.effekt != null &&
        angreifer.zone == Zone.MONSTERZONE
    ) {
        melde(Ereignis.KarteAktiviert(angreifer.besitzer, monster.name, angreifer.exemplarId))
        loeseEffektAuf(monster.effekt, Effektkontext(angreifer, angreifer.besitzer))
    }
}
