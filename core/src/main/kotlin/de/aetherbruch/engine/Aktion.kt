package de.aetherbruch.engine

import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Spielerseite
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Alles, was ein Spieler tun kann.
 *
 * Aktionen sind reine Absichtserklaerungen: Der Client schickt sie, die Engine
 * prueft und fuehrt aus. Deshalb sind sie serialisierbar -- im Online-Duell
 * ueberquert genau dieser Typ das Netz, und nur die Engine auf dem Server
 * entscheidet, ob etwas erlaubt ist.
 */
@Serializable
sealed class Aktion {

    /** Normal- oder Opferbeschwoerung eines Monsters aus der Hand. */
    @Serializable
    @SerialName("monsterBeschwoeren")
    data class MonsterBeschwoeren(
        val handExemplarId: Int,
        val position: Kampfposition = Kampfposition.ANGRIFF,
        val opferIds: List<Int> = emptyList(),
        val zielExemplarId: Int? = null,
    ) : Aktion()

    /** Monster verdeckt in Verteidigungsposition setzen. */
    @Serializable
    @SerialName("monsterSetzen")
    data class MonsterSetzen(val handExemplarId: Int) : Aktion()

    /** Verschmelzungsbeschwoerung aus dem Aetherdeck. */
    @Serializable
    @SerialName("verschmelzen")
    data class Verschmelzen(
        val aetherdeckExemplarId: Int,
        val materialIds: List<Int>,
        val position: Kampfposition = Kampfposition.ANGRIFF,
    ) : Aktion()

    /** Ritualbeschwoerung: Ritualzauber aus der Hand plus Monster aus der Hand. */
    @Serializable
    @SerialName("ritualBeschwoeren")
    data class RitualBeschwoeren(
        val zauberHandExemplarId: Int,
        val monsterHandExemplarId: Int,
        val opferIds: List<Int>,
        val position: Kampfposition = Kampfposition.ANGRIFF,
    ) : Aktion()

    /** Zauberkarte (normal oder dauerhaft) ausspielen. */
    @Serializable
    @SerialName("zauberSpielen")
    data class ZauberSpielen(
        val handExemplarId: Int,
        val zielExemplarId: Int? = null,
    ) : Aktion()

    /** Feldzauber aktivieren -- ersetzt einen bereits liegenden. */
    @Serializable
    @SerialName("feldzauberSpielen")
    data class FeldzauberSpielen(val handExemplarId: Int) : Aktion()

    /** Fallenkarte verdeckt setzen. */
    @Serializable
    @SerialName("falleSetzen")
    data class FalleSetzen(val handExemplarId: Int) : Aktion()

    /** Kampfposition eines eigenen Monsters wechseln (einmal pro Runde). */
    @Serializable
    @SerialName("positionWechseln")
    data class PositionWechseln(
        val exemplarId: Int,
        val position: Kampfposition,
    ) : Aktion()

    /** Angriff erklaeren. [zielExemplarId] null bedeutet Direktangriff. */
    @Serializable
    @SerialName("angreifen")
    data class Angreifen(
        val angreiferExemplarId: Int,
        val zielExemplarId: Int? = null,
    ) : Aktion()

    /** In die naechste Phase wechseln. */
    @Serializable
    @SerialName("phaseWeiter")
    data object PhaseWeiter : Aktion()

    /** Zug sofort beenden, unabhaengig von der aktuellen Phase. */
    @Serializable
    @SerialName("zugBeenden")
    data object ZugBeenden : Aktion()

    /** Antwort auf eine offene [Fallenentscheidung]. */
    @Serializable
    @SerialName("falleAktivieren")
    data class FalleAktivieren(val exemplarId: Int) : Aktion()

    /** Antwort auf eine offene [Fallenentscheidung]: keine Falle aktivieren. */
    @Serializable
    @SerialName("fallenPassen")
    data object FallenPassen : Aktion()
}

/**
 * Was im Duell passiert ist. Dient dem Protokoll, der Oberflaeche (Animationen)
 * und den Tests, die damit ohne Zustandsinspektion pruefen koennen.
 */
@Serializable
sealed class Ereignis {
    @Serializable @SerialName("zugBegonnen")
    data class ZugBegonnen(val spieler: Spielerseite, val runde: Int) : Ereignis()

    @Serializable @SerialName("phaseGewechselt")
    data class PhaseGewechselt(val spieler: Spielerseite, val phase: String) : Ereignis()

    @Serializable @SerialName("karteGezogen")
    data class KarteGezogen(val spieler: Spielerseite, val kartenname: String?) : Ereignis()

    @Serializable @SerialName("monsterBeschworen")
    data class MonsterBeschworen(
        val spieler: Spielerseite,
        val kartenname: String,
        val exemplarId: Int,
        val art: String,
        val verdeckt: Boolean,
    ) : Ereignis()

    @Serializable @SerialName("karteAktiviert")
    data class KarteAktiviert(val spieler: Spielerseite, val kartenname: String, val exemplarId: Int) : Ereignis()

    @Serializable @SerialName("falleAusgeloest")
    data class FalleAusgeloest(val spieler: Spielerseite, val kartenname: String, val exemplarId: Int) : Ereignis()

    @Serializable @SerialName("monsterAufgedeckt")
    data class MonsterAufgedeckt(val spieler: Spielerseite, val kartenname: String, val exemplarId: Int) : Ereignis()

    @Serializable @SerialName("angriffErklaert")
    data class AngriffErklaert(
        val spieler: Spielerseite,
        val angreiferId: Int,
        val zielId: Int?,
    ) : Ereignis()

    @Serializable @SerialName("angriffAbgebrochen")
    data class AngriffAbgebrochen(val angreiferId: Int) : Ereignis()

    @Serializable @SerialName("kampfAufgeloest")
    data class KampfAufgeloest(
        val angreiferId: Int,
        val zielId: Int?,
        val schadenAmVerteidiger: Int,
        val schadenAmAngreifer: Int,
    ) : Ereignis()

    @Serializable @SerialName("karteZerstoert")
    data class KarteZerstoert(val spieler: Spielerseite, val kartenname: String, val exemplarId: Int) : Ereignis()

    @Serializable @SerialName("lebenspunkteGeaendert")
    data class LebenspunkteGeaendert(val spieler: Spielerseite, val differenz: Int, val neuerStand: Int) : Ereignis()

    @Serializable @SerialName("duellBeendet")
    data class DuellBeendet(val sieger: Spielerseite?, val grund: String) : Ereignis()

    @Serializable @SerialName("hinweis")
    data class Hinweis(val text: String) : Ereignis()
}

/** Ergebnis eines Aktionsversuchs. */
sealed class Aktionsergebnis {
    /** Aktion war erlaubt und wurde ausgefuehrt. */
    data class Angenommen(val ereignisse: List<Ereignis>) : Aktionsergebnis()

    /** Aktion war nicht erlaubt. Der Zustand blieb unveraendert. */
    data class Abgelehnt(val grund: String) : Aktionsergebnis()
}
