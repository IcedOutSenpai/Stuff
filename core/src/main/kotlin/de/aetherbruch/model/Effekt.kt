package de.aetherbruch.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wen oder was ein Effekt trifft.
 *
 * Ziele, die eine Auswahl erfordern ([istWaehlbar]), werden vom Spieler beim
 * Ausspielen bestimmt und als Kartenkennung in der Aktion mitgeschickt. Alle
 * uebrigen Ziele leitet die Engine selbst her -- das haelt die KI und den
 * Server einfach, weil sie nur bei echten Entscheidungen nachfragen muessen.
 */
@Serializable
enum class Ziel {
    /** Die Karte, von der der Effekt ausgeht. */
    SELBST,

    /** Der Spieler, dem die Karte gehoert. */
    EIGENER_SPIELER,
    GEGNERISCHER_SPIELER,

    EIN_EIGENES_MONSTER,
    EIN_GEGNERISCHES_MONSTER,
    EIN_BELIEBIGES_MONSTER,

    ALLE_EIGENEN_MONSTER,
    ALLE_GEGNERISCHEN_MONSTER,
    ALLE_MONSTER,

    /** Ohne Auswahl: das gegnerische Monster mit dem hoechsten Angriffswert. */
    STAERKSTES_GEGNERISCHES_MONSTER,
    SCHWAECHSTES_GEGNERISCHES_MONSTER,

    /** Nur im Fallen-/Reaktionskontext gueltig. */
    ANGREIFENDES_MONSTER,
    ANGEGRIFFENES_MONSTER,
    AUSLOESENDES_MONSTER;

    val istWaehlbar: Boolean
        get() = this == EIN_EIGENES_MONSTER ||
            this == EIN_GEGNERISCHES_MONSTER ||
            this == EIN_BELIEBIGES_MONSTER

    val trifftMehrere: Boolean
        get() = this == ALLE_EIGENEN_MONSTER ||
            this == ALLE_GEGNERISCHEN_MONSTER ||
            this == ALLE_MONSTER
}

/** Wie lange eine Werteaenderung anhaelt. */
@Serializable
enum class Dauer {
    /** Bis zum Ende des laufenden Zuges. */
    BIS_ZUGENDE,

    /** Solange das Monster auf dem Feld liegt. */
    DAUERHAFT,
}

/**
 * Ein einzelner Karteneffekt.
 *
 * Bewusst als Datentyp und nicht als Lambda modelliert: Karten muessen
 * serialisierbar sein (der Server schickt Kartendaten an die Clients), einzeln
 * testbar bleiben und von der KI bewertet werden koennen, ohne sie auszufuehren.
 */
@Serializable
sealed class Effekt {

    /** Fuegt einem Spieler direkten Lebensschaden zu. */
    @Serializable
    @SerialName("schaden")
    data class Schaden(val betrag: Int, val ziel: Ziel = Ziel.GEGNERISCHER_SPIELER) : Effekt()

    /** Stellt Lebenspunkte wieder her. */
    @Serializable
    @SerialName("heilung")
    data class Heilung(val betrag: Int, val ziel: Ziel = Ziel.EIGENER_SPIELER) : Effekt()

    /** Zieht Karten. Ein leeres Deck fuehrt nicht sofort zur Niederlage, sondern erst beim Ziehversuch in der Ziehphase. */
    @Serializable
    @SerialName("ziehen")
    data class Ziehen(val anzahl: Int, val ziel: Ziel = Ziel.EIGENER_SPIELER) : Effekt()

    /** Zerstoert Monster und legt sie auf den Friedhof. */
    @Serializable
    @SerialName("zerstoeren")
    data class Zerstoeren(val ziel: Ziel) : Effekt()

    /** Entfernt Monster aus dem Spiel, ohne den Friedhof zu beruehren. */
    @Serializable
    @SerialName("verbannen")
    data class Verbannen(val ziel: Ziel) : Effekt()

    /** Schickt ein Monster vom Feld zurueck auf die Hand seines Besitzers. */
    @Serializable
    @SerialName("zurueckwerfen")
    data class Zurueckwerfen(val ziel: Ziel) : Effekt()

    /** Veraendert Angriffs- und Verteidigungswert. */
    @Serializable
    @SerialName("werteAendern")
    data class WerteAendern(
        val angriff: Int = 0,
        val verteidigung: Int = 0,
        val ziel: Ziel,
        val dauer: Dauer = Dauer.BIS_ZUGENDE,
    ) : Effekt()

    /** Verleiht einem Monster ein Schluesselwort. */
    @Serializable
    @SerialName("schluesselwortVerleihen")
    data class SchluesselwortVerleihen(
        val schluesselwort: Schluesselwort,
        val ziel: Ziel,
        val dauer: Dauer = Dauer.BIS_ZUGENDE,
    ) : Effekt()

    /** Beschwoert Spielsteine (Token) in die eigene Monsterzone. */
    @Serializable
    @SerialName("tokenBeschwoeren")
    data class TokenBeschwoeren(
        val name: String,
        val anzahl: Int,
        val angriff: Int,
        val verteidigung: Int,
        val archetyp: Archetyp = Archetyp.PFLANZE,
        val schluesselwoerter: List<Schluesselwort> = emptyList(),
    ) : Effekt()

    /** Holt eine Karte aus dem eigenen Friedhof zurueck auf die Hand. */
    @Serializable
    @SerialName("ausFriedhofHolen")
    data class AusFriedhofHolen(
        val anzahl: Int = 1,
        val nurMonster: Boolean = false,
        val hoechsteStufe: Int? = null,
    ) : Effekt()

    /** Beschwoert ein Monster direkt aus dem eigenen Friedhof auf das Feld. */
    @Serializable
    @SerialName("ausFriedhofBeschwoeren")
    data class AusFriedhofBeschwoeren(
        val hoechsteStufe: Int,
        val position: Kampfposition = Kampfposition.ANGRIFF,
    ) : Effekt()

    /** Laesst einen Spieler zufaellig Handkarten abwerfen. */
    @Serializable
    @SerialName("abwerfen")
    data class Abwerfen(val anzahl: Int, val ziel: Ziel = Ziel.GEGNERISCHER_SPIELER) : Effekt()

    /** Gewaehrt sofort zusaetzlichen Aether im laufenden Zug. */
    @Serializable
    @SerialName("aetherGewinnen")
    data class AetherGewinnen(val betrag: Int) : Effekt()

    /** Aendert die Kampfposition eines Monsters. */
    @Serializable
    @SerialName("positionAendern")
    data class PositionAendern(val ziel: Ziel, val position: Kampfposition) : Effekt()

    /**
     * Bricht den laufenden Angriff ab. Nur aus einer Falle heraus sinnvoll.
     * Das angreifende Monster gilt fuer diesen Zug als bereits angetreten.
     */
    @Serializable
    @SerialName("angriffAbbrechen")
    data object AngriffAbbrechen : Effekt()

    /**
     * Annulliert die ausloesende Beschwoerung: das Monster verlaesst das Feld,
     * bevor es wirken kann. Nur aus einer Falle heraus sinnvoll.
     */
    @Serializable
    @SerialName("beschwoerungAnnullieren")
    data object BeschwoerungAnnullieren : Effekt()

    /** Fuehrt mehrere Effekte nacheinander aus. */
    @Serializable
    @SerialName("folge")
    data class Folge(val effekte: List<Effekt>) : Effekt()

    /** Fuehrt [dann] nur aus, wenn [bedingung] zum Zeitpunkt der Aufloesung zutrifft. */
    @Serializable
    @SerialName("wenn")
    data class Wenn(val bedingung: Bedingung, val dann: Effekt, val sonst: Effekt? = null) : Effekt()
}

/** Laufzeitbedingung fuer [Effekt.Wenn] und fuer Fallen-Ausloeser. */
@Serializable
sealed class Bedingung {

    @Serializable
    @SerialName("gegnerHatMehrMonster")
    data object GegnerHatMehrMonster : Bedingung()

    @Serializable
    @SerialName("eigenesFeldIstLeer")
    data object EigenesFeldIstLeer : Bedingung()

    @Serializable
    @SerialName("eigeneLebenspunkteUnter")
    data class EigeneLebenspunkteUnter(val schwelle: Int) : Bedingung()

    @Serializable
    @SerialName("gegnerischeLebenspunkteUnter")
    data class GegnerischeLebenspunkteUnter(val schwelle: Int) : Bedingung()

    @Serializable
    @SerialName("mindestensImFriedhof")
    data class MindestensImFriedhof(val anzahl: Int) : Bedingung()

    @Serializable
    @SerialName("ausloeserMonsterMindestensStufe")
    data class AusloeserMonsterMindestensStufe(val stufe: Int) : Bedingung()

    @Serializable
    @SerialName("ausloeserMonsterMindestensAngriff")
    data class AusloeserMonsterMindestensAngriff(val angriff: Int) : Bedingung()

    @Serializable
    @SerialName("eigenesFeldzauberAktiv")
    data class EigenerFeldzauberAktiv(val kartenId: String) : Bedingung()

    @Serializable
    @SerialName("nicht")
    data class Nicht(val bedingung: Bedingung) : Bedingung()

    @Serializable
    @SerialName("und")
    data class Und(val bedingungen: List<Bedingung>) : Bedingung()
}

/**
 * Wann ein Effekt von selbst ausloest.
 *
 * Fallenkarten tragen immer einen Ausloeser; Monster koennen einen tragen
 * (etwa [BeiBeschwoerung] oder [BeimAufdecken]).
 */
@Serializable
sealed class Ausloeser {

    /** Loest aus, sobald die Karte selbst auf das Feld kommt. */
    @Serializable
    @SerialName("beiBeschwoerung")
    data object BeiBeschwoerung : Ausloeser()

    /** Loest aus, wenn ein verdecktes Monster aufgedeckt wird (Wendeeffekt). */
    @Serializable
    @SerialName("beimAufdecken")
    data object BeimAufdecken : Ausloeser()

    /** Loest aus, wenn die Karte selbst zerstoert wird. */
    @Serializable
    @SerialName("beiEigenerZerstoerung")
    data object BeiEigenerZerstoerung : Ausloeser()

    /** Loest aus, wenn der Gegner einen Angriff erklaert. */
    @Serializable
    @SerialName("beiGegnerischemAngriff")
    data class BeiGegnerischemAngriff(val zusatzbedingung: Bedingung? = null) : Ausloeser()

    /** Loest aus, wenn der Gegner ein Monster beschwoert. */
    @Serializable
    @SerialName("beiGegnerischerBeschwoerung")
    data class BeiGegnerischerBeschwoerung(val zusatzbedingung: Bedingung? = null) : Ausloeser()

    /** Loest zu Beginn des eigenen Zuges aus. */
    @Serializable
    @SerialName("beiEigenemZugbeginn")
    data object BeiEigenemZugbeginn : Ausloeser()

    /** Loest aus, wenn dieses Monster einem Spieler Kampfschaden zufuegt. */
    @Serializable
    @SerialName("beiKampfschaden")
    data object BeiKampfschaden : Ausloeser()
}

/**
 * Statische Wirkung, die anliegt, solange die Karte offen im Spiel ist --
 * Feldzauber und Dauerzauber. Anders als [Effekt] wird eine Dauerwirkung nicht
 * einmalig aufgeloest, sondern bei jeder Werteabfrage neu angewandt.
 */
@Serializable
sealed class Dauerwirkung {

    /** Erhoeht Werte eigener Monster, optional nur einer Fraktion. */
    @Serializable
    @SerialName("eigeneMonsterStaerken")
    data class EigeneMonsterStaerken(
        val angriff: Int = 0,
        val verteidigung: Int = 0,
        val nurFraktion: Fraktion? = null,
        val nurArchetyp: Archetyp? = null,
    ) : Dauerwirkung()

    /** Schwaecht gegnerische Monster. */
    @Serializable
    @SerialName("gegnerischeMonsterSchwaechen")
    data class GegnerischeMonsterSchwaechen(
        val angriff: Int = 0,
        val verteidigung: Int = 0,
    ) : Dauerwirkung()

    /** Verleiht allen eigenen Monstern ein Schluesselwort. */
    @Serializable
    @SerialName("eigenenMonsternSchluesselwort")
    data class EigenenMonsternSchluesselwort(
        val schluesselwort: Schluesselwort,
        val nurFraktion: Fraktion? = null,
    ) : Dauerwirkung()

    /** Wiederkehrender Effekt zu Beginn jedes eigenen Zuges. */
    @Serializable
    @SerialName("zuZugbeginn")
    data class ZuZugbeginn(val effekt: Effekt) : Dauerwirkung()

    /** Senkt die Aetherkosten eigener Monster einer Fraktion. */
    @Serializable
    @SerialName("beschwoerungVerbilligen")
    data class BeschwoerungVerbilligen(
        val betrag: Int,
        val nurFraktion: Fraktion? = null,
    ) : Dauerwirkung()
}
