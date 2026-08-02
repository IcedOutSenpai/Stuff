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
 * Tiefenhain -- Wasser und Kontrolle.
 *
 * Gewinnt ueber Kartenvorteil und darueber, gegnerische Monster auf die Hand
 * zurueckzuwerfen: Der Gegner muss denselben Aether zweimal bezahlen. Traege
 * im fruehen Spiel, dominant im spaeten.
 */
internal val TIEFENHAIN_KARTEN: List<Karte> = listOf(

    Karte.Monster(
        id = "t_tiefenlotse",
        name = "Tiefenlotse Marn",
        text = "Wenn Marn beschworen wird: Ziehe 1 Karte.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 1,
        stufe = 1,
        angriff = 600,
        verteidigung = 600,
        archetyp = Archetyp.HUMANOID,
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.Ziehen(1),
    ),

    Karte.Monster(
        id = "t_nixe",
        name = "Nixe der Ertrunkenen Glocke",
        text = "Wendeeffekt: Wirf das staerkste gegnerische Monster auf die Hand zurueck.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.SELTEN,
        kosten = 2,
        stufe = 2,
        angriff = 900,
        verteidigung = 1300,
        archetyp = Archetyp.GEIST,
        schluesselwoerter = listOf(Schluesselwort.WENDEEFFEKT),
        ausloeser = Ausloeser.BeimAufdecken,
        effekt = Effekt.Zurueckwerfen(Ziel.STAERKSTES_GEGNERISCHES_MONSTER),
    ),

    Karte.Monster(
        id = "t_glasqualle",
        name = "Glasqualle im Zwielicht",
        text = "Unantastbar: Kann nicht Ziel von Zaubern und Fallen sein.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        stufe = 2,
        angriff = 1400,
        verteidigung = 1000,
        archetyp = Archetyp.GEIST,
        schluesselwoerter = listOf(Schluesselwort.UNANTASTBAR),
    ),

    Karte.Monster(
        id = "t_strudelwaechter",
        name = "Strudelwaechter",
        text = "Waechter.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 3,
        stufe = 3,
        angriff = 1200,
        verteidigung = 1800,
        archetyp = Archetyp.KONSTRUKT,
        schluesselwoerter = listOf(Schluesselwort.WAECHTER),
    ),

    Karte.Monster(
        id = "t_gezeitenritter",
        name = "Gezeitenritter Aluin",
        text = "Der letzte Ritter, der die versunkenen Hoefe noch bei Namen kennt.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 4,
        stufe = 3,
        angriff = 1800,
        verteidigung = 1500,
        archetyp = Archetyp.HUMANOID,
    ),

    Karte.Monster(
        id = "t_tiefenfuerst",
        name = "Fuerst der Versunkenen Hoefe",
        text = "Titan. Wenn dieses Monster Kampfschaden zufuegt: Ziehe 1 Karte.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.SELTEN,
        kosten = 6,
        stufe = 4,
        angriff = 2300,
        verteidigung = 2100,
        archetyp = Archetyp.HUMANOID,
        ausloeser = Ausloeser.BeiKampfschaden,
        effekt = Effekt.Ziehen(1),
    ),

    Karte.Monster(
        id = "t_aetherwal",
        name = "Aetherwal Grondamar",
        text = "Titan. Wenn Grondamar beschworen wird: Wirf das staerkste gegnerische " +
            "Monster auf die Hand zurueck.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 7,
        stufe = 5,
        angriff = 2700,
        verteidigung = 2400,
        archetyp = Archetyp.BESTIE,
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.Zurueckwerfen(Ziel.STAERKSTES_GEGNERISCHES_MONSTER),
    ),

    Karte.Monster(
        id = "t_sturmflutkoenig",
        name = "Sturmflutkoenig Aluin",
        text = "Verschmelzung: Gezeitenritter Aluin + Strudelwaechter. Wenn beschworen: " +
            "Wirf das staerkste gegnerische Monster zurueck und ziehe 1 Karte.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 5,
        stufe = 5,
        angriff = 2500,
        verteidigung = 2200,
        archetyp = Archetyp.HUMANOID,
        beschwoerungsart = Beschwoerungsart.VERSCHMELZUNG,
        materialien = listOf("t_gezeitenritter", "t_strudelwaechter"),
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.Folge(
            listOf(
                Effekt.Zurueckwerfen(Ziel.STAERKSTES_GEGNERISCHES_MONSTER),
                Effekt.Ziehen(1),
            ),
        ),
    ),

    Karte.Zauber(
        id = "t_gezeitenruf",
        name = "Gezeitenruf",
        text = "Ziehe 2 Karten.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        effekt = Effekt.Ziehen(2),
    ),

    Karte.Zauber(
        id = "t_sog_der_tiefe",
        name = "Sog der Tiefe",
        text = "Wirf 1 gegnerisches Monster deiner Wahl auf die Hand zurueck.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 3,
        effekt = Effekt.Zurueckwerfen(Ziel.EIN_GEGNERISCHES_MONSTER),
    ),

    Karte.Zauber(
        id = "t_glockenspiel",
        name = "Das Glockenspiel der Ertrunkenen",
        text = "Dauerzauber: Deine Monster erhalten +500 VER.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        zauberart = Zauberart.DAUER,
        dauerwirkungen = listOf(
            Dauerwirkung.EigeneMonsterStaerken(verteidigung = 500),
        ),
    ),

    Karte.Feldzauber(
        id = "t_kathedrale",
        name = "Versunkene Kathedrale",
        text = "Deine Tiefenhain-Monster erhalten +200 ANG und +400 VER. " +
            "Gegnerische Monster verlieren 200 ANG.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        dauerwirkungen = listOf(
            Dauerwirkung.EigeneMonsterStaerken(
                angriff = 200,
                verteidigung = 400,
                nurFraktion = Fraktion.TIEFENHAIN,
            ),
            Dauerwirkung.GegnerischeMonsterSchwaechen(angriff = 200),
        ),
    ),

    Karte.Falle(
        id = "t_rueckstrom",
        name = "Der Rueckstrom",
        text = "Wenn der Gegner angreift: Wirf das angreifende Monster auf die Hand zurueck.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        ausloeser = Ausloeser.BeiGegnerischemAngriff(),
        effekt = Effekt.Folge(
            listOf(
                Effekt.AngriffAbbrechen,
                Effekt.Zurueckwerfen(Ziel.ANGREIFENDES_MONSTER),
            ),
        ),
    ),

    Karte.Falle(
        id = "t_nebelbank",
        name = "Nebelbank",
        text = "Wenn der Gegner angreift: Brich den Angriff ab.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 1,
        ausloeser = Ausloeser.BeiGegnerischemAngriff(),
        effekt = Effekt.AngriffAbbrechen,
    ),

    Karte.Falle(
        id = "t_flutwand",
        name = "Flutwand",
        text = "Wenn der Gegner ein Monster der Stufe 4 oder hoeher beschwoert: " +
            "Annulliere die Beschwoerung.",
        fraktion = Fraktion.TIEFENHAIN,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 3,
        ausloeser = Ausloeser.BeiGegnerischerBeschwoerung(
            Bedingung.AusloeserMonsterMindestensStufe(4),
        ),
        effekt = Effekt.BeschwoerungAnnullieren,
    ),
)
