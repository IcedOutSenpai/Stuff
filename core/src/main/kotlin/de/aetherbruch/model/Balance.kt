package de.aetherbruch.model

/**
 * Alle Stellschrauben der Spielbalance an einer Stelle.
 *
 * Absichtlich kein `object` mit Konstanten, sondern eine Datenklasse: Tests
 * koennen abweichende Werte einsetzen (etwa sehr kleine Decks), ohne globalen
 * Zustand zu veraendern.
 */
data class Balance(
    val startLebenspunkte: Int = 4000,
    val startAether: Int = 1,
    val maximalerAether: Int = 10,
    val aetherZuwachsProRunde: Int = 1,

    val starthandkarten: Int = 5,
    /** Ausgleich fuer den Nachteil, als Zweiter zu beginnen. */
    val zusatzkarteFuerNachziehenden: Int = 1,

    val maximaleHandkarten: Int = 8,
    val monsterzonen: Int = 5,
    val zauberFallenZonen: Int = 4,

    val deckgroesseMinimum: Int = 30,
    val deckgroesseMaximum: Int = 40,
    val aetherdeckMaximum: Int = 8,
    val maximaleKopienProKarte: Int = 3,

    /** Verschmelzungen kosten weniger, weil sie zusaetzlich Material verlangen. */
    val verschmelzungsRabatt: Int = 2,

    /** Nach so vielen Runden endet ein Duell unentschieden -- verhindert Endlosspiele. */
    val rundenObergrenze: Int = 60,
) {
    companion object {
        val STANDARD = Balance()
    }
}
