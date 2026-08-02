package de.aetherbruch.karten

import de.aetherbruch.model.Archetyp
import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Bedingung
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Dauerwirkung
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Seltenheit
import de.aetherbruch.model.Zauberart
import de.aetherbruch.model.Ziel

/**
 * Rankenmoor -- Wildwuchs und Geduld.
 *
 * Ueberlebt die fruehen Runden hinter hohen Verteidigungswerten, fuellt das
 * Feld mit Sprosslingen und gewinnt spaet ueber Titanen, die kaum noch zu
 * raeumen sind. Sprosslinge sind ausserdem Opfermaterial -- die Fraktion
 * kommt am leichtesten an ihre Opferbeschwoerungen.
 */
internal val RANKENMOOR_KARTEN: List<Karte> = listOf(

    Karte.Monster(
        id = "r_sprossenhueter",
        name = "Sprossenhueter Fenn",
        text = "Wenn Fenn beschworen wird: Beschwoere 1 Sprossling (300/300).",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 1,
        stufe = 1,
        angriff = 400,
        verteidigung = 800,
        archetyp = Archetyp.PFLANZE,
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.TokenBeschwoeren(
            name = "Sprossling",
            anzahl = 1,
            angriff = 300,
            verteidigung = 300,
        ),
    ),

    Karte.Monster(
        id = "r_moorlaeufer",
        name = "Moorlaeufer",
        text = "Trittsicher, wo andere versinken.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        stufe = 2,
        angriff = 1300,
        verteidigung = 1100,
        archetyp = Archetyp.BESTIE,
    ),

    Karte.Monster(
        id = "r_dornenwall",
        name = "Dornenwall",
        text = "Waechter.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 3,
        stufe = 2,
        angriff = 200,
        verteidigung = 2300,
        archetyp = Archetyp.PFLANZE,
        schluesselwoerter = listOf(Schluesselwort.WAECHTER),
    ),

    Karte.Monster(
        id = "r_rankenhexe",
        name = "Rankenhexe Mirel",
        text = "Wendeeffekt: Heile dich um 800 Lebenspunkte.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        stufe = 3,
        angriff = 1500,
        verteidigung = 1400,
        archetyp = Archetyp.HUMANOID,
        schluesselwoerter = listOf(Schluesselwort.WENDEEFFEKT),
        ausloeser = Ausloeser.BeimAufdecken,
        effekt = Effekt.Heilung(800),
    ),

    Karte.Monster(
        id = "r_wurzelbestie",
        name = "Wurzelbestie aus dem Moor",
        text = "Wiederkehr: Kehrt einmal pro Duell nach ihrer Zerstoerung verdeckt zurueck.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.SELTEN,
        kosten = 4,
        stufe = 3,
        angriff = 1700,
        verteidigung = 1600,
        archetyp = Archetyp.PFLANZE,
        schluesselwoerter = listOf(Schluesselwort.WIEDERKEHR),
    ),

    Karte.Monster(
        id = "r_sylwen",
        name = "Sylwen, Herrin des Rankenmoors",
        text = "Titan. Wenn Sylwen beschworen wird: Beschwoere 2 Sprosslinge (400/400).",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 6,
        stufe = 4,
        angriff = 2200,
        verteidigung = 2300,
        archetyp = Archetyp.HUMANOID,
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.TokenBeschwoeren(
            name = "Sprossling",
            anzahl = 2,
            angriff = 400,
            verteidigung = 400,
        ),
    ),

    Karte.Monster(
        id = "r_uralter_hain",
        name = "Der Uralte Hain",
        text = "Titan. Waechter. Kampffest: Wird durch Kampf nicht zerstoert.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 8,
        stufe = 5,
        angriff = 2500,
        verteidigung = 2900,
        archetyp = Archetyp.PFLANZE,
        schluesselwoerter = listOf(
            Schluesselwort.WAECHTER,
            Schluesselwort.UNZERSTOERBAR_IM_KAMPF,
        ),
    ),

    Karte.Monster(
        id = "r_moorherz",
        name = "Moorherz, Die Ewige Ranke",
        text = "Verschmelzung: Wurzelbestie + Rankenhexe Mirel. Waechter, Aetherzehrer.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 5,
        stufe = 5,
        angriff = 2400,
        verteidigung = 2600,
        archetyp = Archetyp.PFLANZE,
        beschwoerungsart = Beschwoerungsart.VERSCHMELZUNG,
        materialien = listOf("r_wurzelbestie", "r_rankenhexe"),
        schluesselwoerter = listOf(Schluesselwort.WAECHTER, Schluesselwort.AETHERZEHRER),
    ),

    Karte.Zauber(
        id = "r_wildwuchs",
        name = "Wildwuchs",
        text = "Beschwoere 2 Sprosslinge (400/400).",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 3,
        effekt = Effekt.TokenBeschwoeren(
            name = "Sprossling",
            anzahl = 2,
            angriff = 400,
            verteidigung = 400,
        ),
    ),

    Karte.Zauber(
        id = "r_moorbalsam",
        name = "Moorbalsam",
        text = "Heile dich um 1500 Lebenspunkte.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        effekt = Effekt.Heilung(1500),
    ),

    Karte.Zauber(
        id = "r_dornenkleid",
        name = "Dornenkleid",
        text = "Dauerzauber: Deine Monster erhalten +300 ANG und +400 VER. " +
            "Aus einem Wall wird so eine Front.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        zauberart = Zauberart.DAUER,
        dauerwirkungen = listOf(
            Dauerwirkung.EigeneMonsterStaerken(angriff = 300, verteidigung = 400),
        ),
    ),

    Karte.Feldzauber(
        id = "r_ewiges_moor",
        name = "Das Ewig Wuchernde Moor",
        text = "Deine Rankenmoor-Monster erhalten +200 ANG und +300 VER. " +
            "Zu Beginn deines Zuges: Heile dich um 400 Lebenspunkte.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        dauerwirkungen = listOf(
            Dauerwirkung.EigeneMonsterStaerken(
                angriff = 200,
                verteidigung = 300,
                nurFraktion = Fraktion.RANKENMOOR,
            ),
            Dauerwirkung.ZuZugbeginn(Effekt.Heilung(400)),
        ),
    ),

    Karte.Falle(
        id = "r_rankengrab",
        name = "Rankengrab",
        text = "Wenn der Gegner mit einem Monster mit 2000 ANG oder mehr angreift: " +
            "Zerstoere es.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        ausloeser = Ausloeser.BeiGegnerischemAngriff(
            Bedingung.AusloeserMonsterMindestensAngriff(2000),
        ),
        effekt = Effekt.Folge(
            listOf(
                Effekt.AngriffAbbrechen,
                Effekt.Zerstoeren(Ziel.ANGREIFENDES_MONSTER),
            ),
        ),
    ),

    Karte.Falle(
        id = "r_dornenfessel",
        name = "Dornenfessel",
        text = "Wenn der Gegner angreift: Brich den Angriff ab und zwinge das " +
            "angreifende Monster in Verteidigungsposition.",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        ausloeser = Ausloeser.BeiGegnerischemAngriff(),
        effekt = Effekt.Folge(
            listOf(
                Effekt.AngriffAbbrechen,
                Effekt.PositionAendern(Ziel.ANGREIFENDES_MONSTER, Kampfposition.VERTEIDIGUNG),
            ),
        ),
    ),

    Karte.Falle(
        id = "r_ungebremstes_wuchern",
        name = "Ungebremstes Wuchern",
        text = "Wenn der Gegner ein Monster beschwoert: Beschwoere 2 Sprosslinge (400/400).",
        fraktion = Fraktion.RANKENMOOR,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        ausloeser = Ausloeser.BeiGegnerischerBeschwoerung(),
        effekt = Effekt.TokenBeschwoeren(
            name = "Sprossling",
            anzahl = 2,
            angriff = 400,
            verteidigung = 400,
        ),
    ),
)
