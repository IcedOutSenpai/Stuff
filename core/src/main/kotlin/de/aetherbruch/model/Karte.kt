package de.aetherbruch.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wie ein Monster auf das Feld gelangt.
 *
 * Das ist das Herzstueck des Spiels: drei Wege mit voellig unterschiedlichen
 * Voraussetzungen, die Deckbau und Zugplanung praegen.
 */
@Serializable
enum class Beschwoerungsart {
    /** Stufe 1-3: nur Aether zahlen. */
    NORMAL,

    /** Stufe 4-5: Aether zahlen und eigene Monster opfern. */
    OPFER,

    /** Aus dem Aetherdeck, wenn die geforderten Materialien offen auf dem Feld liegen. */
    VERSCHMELZUNG,

    /** Aus der Hand, ausgeloest durch die zugehoerige Ritual-Zauberkarte. */
    RITUAL,

    /** Nicht regulaer beschwoerbar -- Token und Karten, die nur Effekte erzeugen. */
    KEINE,
}

/** Untertyp einer Zauberkarte. */
@Serializable
enum class Zauberart {
    /** Wirkt sofort und wandert danach auf den Friedhof. */
    NORMAL,

    /** Bleibt offen liegen und wirkt dauerhaft. */
    DAUER,

    /** Beschwoert ein bestimmtes Ritualmonster aus der Hand. */
    RITUAL,
}

/**
 * Eine Kartendefinition -- die unveraenderliche Schablone.
 *
 * Exemplare auf dem Feld sind [de.aetherbruch.engine.KartenExemplar]; die
 * Trennung ist wichtig, weil dieselbe Karte mehrfach im Deck liegen kann und
 * jedes Exemplar eigene Werte (Positionsbuffs, Schaden) traegt.
 */
@Serializable
sealed class Karte {
    abstract val id: String
    abstract val name: String
    abstract val text: String
    abstract val fraktion: Fraktion
    abstract val seltenheit: Seltenheit

    /** Aetherkosten beim Ausspielen. */
    abstract val kosten: Int

    /** Kurzform des Kartentyps fuer Anzeige und Filter. */
    abstract val typbezeichnung: String

    @Serializable
    @SerialName("monster")
    data class Monster(
        override val id: String,
        override val name: String,
        override val text: String,
        override val fraktion: Fraktion,
        override val seltenheit: Seltenheit,
        override val kosten: Int,
        val stufe: Int,
        val angriff: Int,
        val verteidigung: Int,
        val archetyp: Archetyp,
        val beschwoerungsart: Beschwoerungsart = if (stufe >= 4) Beschwoerungsart.OPFER else Beschwoerungsart.NORMAL,
        val schluesselwoerter: List<Schluesselwort> = emptyList(),
        val ausloeser: Ausloeser? = null,
        val effekt: Effekt? = null,
        /** Nur bei [Beschwoerungsart.VERSCHMELZUNG]: die IDs der Materialmonster. */
        val materialien: List<String> = emptyList(),
        /** Nur bei [Beschwoerungsart.RITUAL]: geforderte Opfer-Stufensumme. */
        val ritualStufensumme: Int = 0,
        /** Spielsteine verlassen das Feld ins Nichts statt auf den Friedhof. */
        val istToken: Boolean = false,
    ) : Karte() {
        override val typbezeichnung: String get() = when (beschwoerungsart) {
            Beschwoerungsart.VERSCHMELZUNG -> "Verschmelzungsmonster"
            Beschwoerungsart.RITUAL -> "Ritualmonster"
            Beschwoerungsart.OPFER -> "Titan"
            else -> "Monster"
        }

        val istTitan: Boolean get() = beschwoerungsart == Beschwoerungsart.OPFER

        /** Wie viel Stufensumme an Opfern eine Opferbeschwoerung verlangt. */
        val geforderteOpfersumme: Int get() =
            if (beschwoerungsart == Beschwoerungsart.OPFER) (stufe - 2).coerceAtLeast(1) else 0

        fun hat(schluesselwort: Schluesselwort): Boolean = schluesselwort in schluesselwoerter
    }

    @Serializable
    @SerialName("zauber")
    data class Zauber(
        override val id: String,
        override val name: String,
        override val text: String,
        override val fraktion: Fraktion,
        override val seltenheit: Seltenheit,
        override val kosten: Int,
        val zauberart: Zauberart = Zauberart.NORMAL,
        val effekt: Effekt? = null,
        val dauerwirkungen: List<Dauerwirkung> = emptyList(),
        /** Nur bei [Zauberart.RITUAL]: die ID des Monsters, das beschworen wird. */
        val ritualmonsterId: String? = null,
    ) : Karte() {
        override val typbezeichnung: String get() = when (zauberart) {
            Zauberart.DAUER -> "Dauerzauber"
            Zauberart.RITUAL -> "Ritualzauber"
            Zauberart.NORMAL -> "Zauberkarte"
        }
    }

    @Serializable
    @SerialName("feldzauber")
    data class Feldzauber(
        override val id: String,
        override val name: String,
        override val text: String,
        override val fraktion: Fraktion,
        override val seltenheit: Seltenheit,
        override val kosten: Int,
        val dauerwirkungen: List<Dauerwirkung>,
        /** Einmaliger Effekt beim Aktivieren, zusaetzlich zu den Dauerwirkungen. */
        val effektBeimAktivieren: Effekt? = null,
    ) : Karte() {
        override val typbezeichnung: String get() = "Feldzauber"
    }

    @Serializable
    @SerialName("falle")
    data class Falle(
        override val id: String,
        override val name: String,
        override val text: String,
        override val fraktion: Fraktion,
        override val seltenheit: Seltenheit,
        override val kosten: Int,
        val ausloeser: Ausloeser,
        val effekt: Effekt,
    ) : Karte() {
        override val typbezeichnung: String get() = "Fallenkarte"
    }
}

/** Bequemer Zugriff, ohne jedes Mal auf den Untertyp pruefen zu muessen. */
val Karte.istMonster: Boolean get() = this is Karte.Monster
val Karte.alsMonster: Karte.Monster? get() = this as? Karte.Monster

/**
 * Karten, die im Aetherdeck (Extradeck) liegen muessen statt im Hauptdeck.
 * Verschmelzungsmonster sind nie im Hauptdeck spielbar.
 */
val Karte.gehoertInsAetherdeck: Boolean
    get() = this is Karte.Monster && beschwoerungsart == Beschwoerungsart.VERSCHMELZUNG
