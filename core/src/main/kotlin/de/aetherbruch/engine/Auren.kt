package de.aetherbruch.engine

import de.aetherbruch.model.Dauerwirkung
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Zone

/**
 * Dauerwirkungen -- die statischen Auren von Feldzaubern und Dauerzaubern.
 *
 * Sie werden nicht einmalig angewandt, sondern bei jeder Werteabfrage neu
 * berechnet. Das ist etwas teurer, dafuer verschwinden Boni automatisch, sobald
 * die Quelle das Feld verlaesst -- der haeufigste Fehler bei der Alternative,
 * Boni direkt in die Monsterwerte zu schreiben.
 */
internal fun Duell.dauerwirkungenVon(quelle: KartenExemplar): List<Dauerwirkung> = when (val karte = quelle.karte) {
    is Karte.Feldzauber -> karte.dauerwirkungen
    is Karte.Zauber -> karte.dauerwirkungen
    else -> emptyList()
}

/** Alle aktuell wirksamen Dauerwirkungen eines Spielers. */
internal fun Duell.aktiveDauerwirkungen(seite: Spielerseite): List<Dauerwirkung> {
    val zustand = zustand(seite)
    val quellen = listOfNotNull(zustand.feldzauber) + zustand.aktiveDauerzauber
    return quellen.filter { it.istAufgedeckt }.flatMap { dauerwirkungenVon(it) }
}

private fun passt(
    exemplar: KartenExemplar,
    nurFraktion: de.aetherbruch.model.Fraktion?,
    nurArchetyp: de.aetherbruch.model.Archetyp?,
): Boolean {
    val monster = exemplar.monster ?: return false
    if (nurFraktion != null && monster.fraktion != nurFraktion) return false
    if (nurArchetyp != null && monster.archetyp != nurArchetyp) return false
    return true
}

/** Summierte Aurenboni auf Angriff und Verteidigung eines Monsters. */
internal fun Duell.aurenFuer(exemplar: KartenExemplar): Pair<Int, Int> {
    if (exemplar.zone != Zone.MONSTERZONE) return 0 to 0
    var angriff = 0
    var verteidigung = 0

    aktiveDauerwirkungen(exemplar.besitzer)
        .filterIsInstance<Dauerwirkung.EigeneMonsterStaerken>()
        .filter { passt(exemplar, it.nurFraktion, it.nurArchetyp) }
        .forEach {
            angriff += it.angriff
            verteidigung += it.verteidigung
        }

    aktiveDauerwirkungen(exemplar.besitzer.gegner)
        .filterIsInstance<Dauerwirkung.GegnerischeMonsterSchwaechen>()
        .forEach {
            angriff -= it.angriff
            verteidigung -= it.verteidigung
        }

    return angriff to verteidigung
}

/** Angriffswert inklusive aller Boni und Auren, nie unter 0. */
fun Duell.effektiverAngriff(exemplar: KartenExemplar): Int =
    (exemplar.grundangriff + aurenFuer(exemplar).first).coerceAtLeast(0)

/** Verteidigungswert inklusive aller Boni und Auren, nie unter 0. */
fun Duell.effektiveVerteidigung(exemplar: KartenExemplar): Int =
    (exemplar.grundverteidigung + aurenFuer(exemplar).second).coerceAtLeast(0)

/** Der im Kampf zaehlende Wert, abhaengig von der Kampfposition. */
fun Duell.kampfwert(exemplar: KartenExemplar): Int =
    if (exemplar.position.benutztVerteidigungswert) effektiveVerteidigung(exemplar) else effektiverAngriff(exemplar)

/** Schluesselwort inklusive der von Auren verliehenen. */
fun Duell.hatSchluesselwort(exemplar: KartenExemplar, schluesselwort: Schluesselwort): Boolean {
    if (exemplar.hatSchluesselwort(schluesselwort)) return true
    if (exemplar.zone != Zone.MONSTERZONE) return false
    return aktiveDauerwirkungen(exemplar.besitzer)
        .filterIsInstance<Dauerwirkung.EigenenMonsternSchluesselwort>()
        .any {
            it.schluesselwort == schluesselwort &&
                (it.nurFraktion == null || exemplar.monster?.fraktion == it.nurFraktion)
        }
}
