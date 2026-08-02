package de.aetherbruch.model

import kotlinx.serialization.Serializable

/** Die beiden Duellanten. */
@Serializable
enum class Spielerseite {
    UNTEN,
    OBEN;

    val gegner: Spielerseite get() = if (this == UNTEN) OBEN else UNTEN
}

/**
 * Die fuenf Fraktionen. Bestimmt Spielstil, Farbpalette und Artwork-Motive.
 */
@Serializable
enum class Fraktion(val anzeigename: String, val kurzbeschreibung: String) {
    ASCHEFESTE("Aschefeste", "Feuer und Belagerung. Schneller Druck, Direktschaden, Durchbruch."),
    TIEFENHAIN("Tiefenhain", "Wasser und Kontrolle. Karten ziehen, Monster zurueckwerfen, ausbremsen."),
    RANKENMOOR("Rankenmoor", "Wildwuchs und Geduld. Verteidigung, Heilung, Sprossen-Token."),
    ZWIELICHTORDEN("Zwielichtorden", "Schatten und Vertraege. Friedhof-Recycling, Opfer, Rituale."),
    NEUTRAL("Wanderer", "Fraktionslos. In jedem Deck spielbar.");

    val istFraktionsgebunden: Boolean get() = this != NEUTRAL
}

/** Bestimmt den Rahmen im Artwork und die Verfuegbarkeit in der Sammlung. */
@Serializable
enum class Seltenheit(val anzeigename: String) {
    GEWOEHNLICH("Gewoehnlich"),
    SELTEN("Selten"),
    MYTHISCH("Mythisch"),
    LEGENDAER("Legendaer"),
}

/** Steuert die Silhouette, die der Artwork-Renderer fuer ein Monster zeichnet. */
@Serializable
enum class Archetyp {
    BESTIE,
    HUMANOID,
    DRACHE,
    KONSTRUKT,
    GEIST,
    PFLANZE,
    UNTOT,
}

/** Wie ein Monster auf dem Feld liegt. */
@Serializable
enum class Kampfposition {
    /** Offen, greift an, benutzt ANG. */
    ANGRIFF,

    /** Offen, greift nicht an, benutzt VER. */
    VERTEIDIGUNG,

    /** Verdeckt in Verteidigung. Deckt beim Angriff auf und loest Wendeeffekte aus. */
    VERDECKT;

    val istVerdeckt: Boolean get() = this == VERDECKT
    val benutztVerteidigungswert: Boolean get() = this != ANGRIFF
}

/** Zugabschnitte. Fallen und Effekte binden sich an diese Phasen. */
@Serializable
enum class Phase(val anzeigename: String) {
    ZIEHPHASE("Ziehphase"),
    HAUPTPHASE_1("Hauptphase I"),
    KAMPFPHASE("Kampfphase"),
    HAUPTPHASE_2("Hauptphase II"),
    ENDPHASE("Endphase");

    val istHauptphase: Boolean get() = this == HAUPTPHASE_1 || this == HAUPTPHASE_2
}

/** Wo eine Karte gerade liegt. */
@Serializable
enum class Zone {
    DECK,
    HAND,
    MONSTERZONE,
    ZAUBER_FALLEN_ZONE,
    FELDZONE,
    FRIEDHOF,
    AETHERDECK,
    VERBANNT,
}

/** Sondereigenschaften von Monstern. */
@Serializable
enum class Schluesselwort(val anzeigename: String, val erklaerung: String) {
    WAECHTER(
        "Waechter",
        "Solange dieses Monster offen in Angriffs- oder Verteidigungsposition liegt, " +
            "muss der Gegner es angreifen, bevor er andere Monster oder dich direkt angreift.",
    ),
    ANSTURM(
        "Ansturm",
        "Darf bereits in dem Zug angreifen, in dem es beschworen wurde.",
    ),
    DURCHBRUCH(
        "Durchbruch",
        "Ueberschuessiger Kampfschaden geht als Lebensschaden an den Gegner durch -- " +
            "auch gegen Monster in Verteidigungsposition.",
    ),
    ERSTSCHLAG(
        "Erstschlag",
        "Greift dieses Monster an, schlaegt es zuerst zu: Bei gleichem Angriffswert " +
            "wird nur der Verteidiger zerstoert.",
    ),
    DOPPELSCHLAG(
        "Doppelschlag",
        "Darf pro Kampfphase zweimal angreifen.",
    ),
    UNANTASTBAR(
        "Unantastbar",
        "Kann nicht als Ziel von Zauber- und Fallenkarten gewaehlt werden.",
    ),
    WIEDERKEHR(
        "Wiederkehr",
        "Kehrt einmal pro Duell nach seiner Zerstoerung in der Endphase " +
            "verdeckt auf das Feld zurueck.",
    ),
    AETHERZEHRER(
        "Aetherzehrer",
        "Der von diesem Monster ausgeteilte Kampfschaden heilt dich um denselben Betrag.",
    ),
    WENDEEFFEKT(
        "Wendeeffekt",
        "Der Effekt dieses Monsters loest aus, wenn es aus verdeckter Position aufgedeckt wird.",
    ),
    UNZERSTOERBAR_IM_KAMPF(
        "Kampffest",
        "Wird durch Kampf nicht zerstoert.",
    ),
}
