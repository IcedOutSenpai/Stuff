package de.aetherbruch.karten

import de.aetherbruch.model.Archetyp
import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Bedingung
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Dauerwirkung
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Seltenheit
import de.aetherbruch.model.Zauberart
import de.aetherbruch.model.Ziel

/**
 * Zwielichtorden -- Schatten und Vertraege.
 *
 * Die einzige Fraktion mit einer Sigillbeschwoerung: „Vertrag mit dem
 * Nachtfuersten" holt den Vertragsherrn direkt aus der Hand, wenn genug
 * Stufensumme geopfert wird. Ansonsten lebt der Orden vom Friedhof -- was
 * andere Fraktionen verlieren, ist hier Rohstoff.
 */
internal val ZWIELICHTORDEN_KARTEN: List<Karte> = listOf(

    Karte.Monster(
        id = "z_schattenbote",
        name = "Schattenbote Nyx",
        text = "Wenn Nyx beschworen wird: Der Gegner wirft 1 Karte ab.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 1,
        stufe = 1,
        angriff = 800,
        verteidigung = 200,
        archetyp = Archetyp.GEIST,
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.Abwerfen(1),
    ),

    Karte.Monster(
        id = "z_grabwaechter",
        name = "Grabwaechter der Stillen Halle",
        text = "Er zaehlt die Toten, damit keiner fehlt.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        stufe = 2,
        angriff = 1000,
        verteidigung = 1200,
        archetyp = Archetyp.UNTOT,
    ),

    Karte.Monster(
        id = "z_knochentaenzer",
        name = "Knochentaenzer",
        text = "Wiederkehr: Kehrt einmal pro Duell nach seiner Zerstoerung verdeckt zurueck.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 3,
        stufe = 2,
        angriff = 1300,
        verteidigung = 900,
        archetyp = Archetyp.UNTOT,
        schluesselwoerter = listOf(Schluesselwort.WIEDERKEHR),
    ),

    Karte.Monster(
        id = "z_seelenweber",
        name = "Seelenweber Corvin",
        text = "Wenn Corvin zerstoert wird: Hole 1 Monster der Stufe 3 oder niedriger " +
            "aus deinem Friedhof auf die Hand.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        stufe = 3,
        angriff = 1500,
        verteidigung = 1100,
        archetyp = Archetyp.HUMANOID,
        ausloeser = Ausloeser.BeiEigenerZerstoerung,
        effekt = Effekt.AusFriedhofHolen(anzahl = 1, nurMonster = true, hoechsteStufe = 3),
    ),

    Karte.Monster(
        id = "z_leichenhort",
        name = "Leichenhort",
        text = "Wenn dieses Monster Kampfschaden zufuegt: Hole 1 Karte aus deinem " +
            "Friedhof auf die Hand.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.SELTEN,
        kosten = 4,
        stufe = 3,
        angriff = 1800,
        verteidigung = 1300,
        archetyp = Archetyp.UNTOT,
        ausloeser = Ausloeser.BeiKampfschaden,
        effekt = Effekt.AusFriedhofHolen(anzahl = 1),
    ),

    Karte.Monster(
        id = "z_nachtfuerst",
        name = "Nachtfuerst Vareth",
        text = "Titan. Wenn Vareth beschworen wird: Fuege dem Gegner 500 Schaden zu " +
            "und heile dich um 500.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 6,
        stufe = 4,
        angriff = 2300,
        verteidigung = 1900,
        archetyp = Archetyp.UNTOT,
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.Folge(
            listOf(
                Effekt.Schaden(500),
                Effekt.Heilung(500),
            ),
        ),
    ),

    Karte.Monster(
        id = "z_vertragsherr",
        name = "Der Namenlose Vertragsherr",
        text = "Sigillbeschwoerung durch „Vertrag mit dem Nachtfuersten“ " +
            "(Opfer-Stufensumme 5). Unantastbar, Aetherzehrer.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.LEGENDAER,
        kosten = 0,
        stufe = 5,
        angriff = 2800,
        verteidigung = 2400,
        archetyp = Archetyp.GEIST,
        beschwoerungsart = Beschwoerungsart.RITUAL,
        ritualStufensumme = 5,
        schluesselwoerter = listOf(Schluesselwort.UNANTASTBAR, Schluesselwort.AETHERZEHRER),
    ),

    Karte.Monster(
        id = "z_zwielichtschrecken",
        name = "Zwielichtschrecken Corvin-Vareth",
        text = "Verschmelzung: Seelenweber Corvin + Leichenhort. Aetherzehrer. " +
            "Wenn beschworen: Der Gegner wirft 1 Karte ab.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 5,
        stufe = 5,
        angriff = 2500,
        verteidigung = 2000,
        archetyp = Archetyp.UNTOT,
        beschwoerungsart = Beschwoerungsart.VERSCHMELZUNG,
        materialien = listOf("z_seelenweber", "z_leichenhort"),
        schluesselwoerter = listOf(Schluesselwort.AETHERZEHRER),
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.Abwerfen(1),
    ),

    Karte.Zauber(
        id = "z_vertrag",
        name = "Vertrag mit dem Nachtfuersten",
        text = "Sigillbeschwoerung: Beschwoere „Der Namenlose Vertragsherr“ aus deiner " +
            "Hand, indem du Monster mit Stufensumme 5 vom Feld oder aus der Hand opferst.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.LEGENDAER,
        kosten = 3,
        zauberart = Zauberart.RITUAL,
        ritualmonsterId = "z_vertragsherr",
    ),

    Karte.Zauber(
        id = "z_totenruf",
        name = "Totenruf",
        text = "Beschwoere 1 Monster der Stufe 4 oder niedriger aus deinem Friedhof.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.SELTEN,
        kosten = 4,
        effekt = Effekt.AusFriedhofBeschwoeren(hoechsteStufe = 4),
    ),

    Karte.Zauber(
        id = "z_seelenzoll",
        name = "Seelenzoll",
        text = "Der Gegner wirft 1 Karte ab. Liegen mindestens 5 Karten in deinem " +
            "Friedhof, ziehe zusaetzlich 1 Karte.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        effekt = Effekt.Folge(
            listOf(
                Effekt.Abwerfen(1),
                Effekt.Wenn(
                    bedingung = Bedingung.MindestensImFriedhof(5),
                    dann = Effekt.Ziehen(1),
                ),
            ),
        ),
    ),

    Karte.Feldzauber(
        id = "z_konvent",
        name = "Der Blutrote Konvent",
        text = "Deine Zwielicht-Monster erhalten +300 ANG und +100 VER und kosten " +
            "1 Aether weniger.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        dauerwirkungen = listOf(
            Dauerwirkung.EigeneMonsterStaerken(
                angriff = 300,
                verteidigung = 100,
                nurFraktion = Fraktion.ZWIELICHTORDEN,
            ),
            Dauerwirkung.BeschwoerungVerbilligen(betrag = 1, nurFraktion = Fraktion.ZWIELICHTORDEN),
        ),
    ),

    Karte.Falle(
        id = "z_kalter_vertrag",
        name = "Kalter Vertrag",
        text = "Wenn der Gegner ein Monster beschwoert: Annulliere die Beschwoerung.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 4,
        ausloeser = Ausloeser.BeiGegnerischerBeschwoerung(),
        effekt = Effekt.BeschwoerungAnnullieren,
    ),

    Karte.Falle(
        id = "z_seelenspiegel",
        name = "Seelenspiegel",
        text = "Wenn der Gegner angreift: Fuege ihm 600 Schaden zu und heile dich um 600.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        ausloeser = Ausloeser.BeiGegnerischemAngriff(),
        effekt = Effekt.Folge(
            listOf(
                Effekt.Schaden(600),
                Effekt.Heilung(600),
            ),
        ),
    ),

    Karte.Falle(
        id = "z_aetherbruch",
        name = "Aetherbruch",
        text = "Wenn der Gegner angreift: Brich den Angriff ab und zerstoere alle " +
            "gegnerischen Monster.",
        fraktion = Fraktion.ZWIELICHTORDEN,
        seltenheit = Seltenheit.LEGENDAER,
        kosten = 5,
        ausloeser = Ausloeser.BeiGegnerischemAngriff(),
        effekt = Effekt.Folge(
            listOf(
                Effekt.AngriffAbbrechen,
                Effekt.Zerstoeren(Ziel.ALLE_GEGNERISCHEN_MONSTER),
            ),
        ),
    ),
)
