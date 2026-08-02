package de.aetherbruch.karten

import de.aetherbruch.model.Archetyp
import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Bedingung
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Dauer
import de.aetherbruch.model.Dauerwirkung
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Seltenheit
import de.aetherbruch.model.Zauberart
import de.aetherbruch.model.Ziel

/**
 * Aschefeste -- Feuer und Belagerung.
 *
 * Spielt auf Tempo: billige Angreifer, Direktschaden und Durchbruch. Verliert
 * das lange Spiel gegen Tiefenhain, gewinnt aber, wenn der Gegner sein Feld
 * nicht rechtzeitig stabilisiert.
 */
internal val ASCHEFESTE_KARTEN: List<Karte> = listOf(

    Karte.Monster(
        id = "a_funkenwerferin",
        name = "Funkenwerferin Zela",
        text = "Wenn Zela beschworen wird: Fuege dem Gegner 300 Schaden zu.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 1,
        stufe = 1,
        angriff = 700,
        verteidigung = 300,
        archetyp = Archetyp.HUMANOID,
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.Schaden(300),
    ),

    Karte.Monster(
        id = "a_kesselschmied",
        name = "Kesselschmied Borvald",
        text = "Wendeeffekt: Fuege dem Gegner 500 Schaden zu.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        stufe = 2,
        angriff = 1000,
        verteidigung = 1000,
        archetyp = Archetyp.HUMANOID,
        schluesselwoerter = listOf(Schluesselwort.WENDEEFFEKT),
        ausloeser = Ausloeser.BeimAufdecken,
        effekt = Effekt.Schaden(500),
    ),

    Karte.Monster(
        id = "a_brandmauer",
        name = "Brandmauer von Kessel",
        text = "Waechter.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 3,
        stufe = 2,
        angriff = 300,
        verteidigung = 2100,
        archetyp = Archetyp.KONSTRUKT,
        schluesselwoerter = listOf(Schluesselwort.WAECHTER),
    ),

    Karte.Monster(
        id = "a_glutmaehne",
        name = "Glutmaehne, Laeufer der Aschefeste",
        text = "Ansturm.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        stufe = 3,
        angriff = 1400,
        verteidigung = 700,
        archetyp = Archetyp.BESTIE,
        schluesselwoerter = listOf(Schluesselwort.ANSTURM),
    ),

    Karte.Monster(
        id = "a_schlackenbestie",
        name = "Schlackenbestie",
        text = "Durchbruch.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 4,
        stufe = 3,
        angriff = 1700,
        verteidigung = 1000,
        archetyp = Archetyp.BESTIE,
        schluesselwoerter = listOf(Schluesselwort.DURCHBRUCH),
    ),

    Karte.Monster(
        id = "a_belagerungsturm",
        name = "Belagerungsturm Ruthar",
        text = "Titan. Durchbruch.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.SELTEN,
        kosten = 6,
        stufe = 4,
        angriff = 2400,
        verteidigung = 1800,
        archetyp = Archetyp.KONSTRUKT,
        schluesselwoerter = listOf(Schluesselwort.DURCHBRUCH),
    ),

    Karte.Monster(
        id = "a_ascheatem",
        name = "Ascheatem, Drache der Sieben Feuer",
        text = "Titan. Wenn Ascheatem beschworen wird: Fuege dem Gegner 600 Schaden zu.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 8,
        stufe = 5,
        angriff = 2900,
        verteidigung = 2200,
        archetyp = Archetyp.DRACHE,
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.Schaden(600),
    ),

    Karte.Monster(
        id = "a_aschewalzer",
        name = "Aschewalzer Grondamar",
        text = "Verschmelzung: Glutmaehne + Schlackenbestie. Ansturm, Durchbruch.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.MYTHISCH,
        kosten = 5,
        stufe = 5,
        angriff = 2600,
        verteidigung = 1600,
        archetyp = Archetyp.BESTIE,
        beschwoerungsart = Beschwoerungsart.VERSCHMELZUNG,
        schluesselwoerter = listOf(Schluesselwort.ANSTURM, Schluesselwort.DURCHBRUCH),
        materialien = listOf("a_glutmaehne", "a_schlackenbestie"),
    ),

    Karte.Zauber(
        id = "a_aschefall",
        name = "Aschefall",
        text = "Alle gegnerischen Monster verlieren bis zum Zugende 500 ANG. " +
            "Fuege dem Gegner 500 Schaden zu.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.SELTEN,
        kosten = 4,
        effekt = Effekt.Folge(
            listOf(
                Effekt.WerteAendern(
                    angriff = -500,
                    ziel = Ziel.ALLE_GEGNERISCHEN_MONSTER,
                    dauer = Dauer.BIS_ZUGENDE,
                ),
                Effekt.Schaden(500),
            ),
        ),
    ),

    Karte.Zauber(
        id = "a_brandopfer",
        name = "Brandopfer",
        text = "1 eigenes Monster erhaelt bis zum Zugende +800 ANG und Durchbruch.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        effekt = Effekt.Folge(
            listOf(
                Effekt.WerteAendern(angriff = 800, ziel = Ziel.EIN_EIGENES_MONSTER, dauer = Dauer.BIS_ZUGENDE),
                Effekt.SchluesselwortVerleihen(
                    Schluesselwort.DURCHBRUCH,
                    Ziel.EIN_EIGENES_MONSTER,
                    Dauer.BIS_ZUGENDE,
                ),
            ),
        ),
    ),

    Karte.Zauber(
        id = "a_kriegstrommeln",
        name = "Kriegstrommeln der Feste",
        text = "Dauerzauber: Deine Aschefeste-Monster erhalten +200 ANG.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        zauberart = Zauberart.DAUER,
        dauerwirkungen = listOf(
            Dauerwirkung.EigeneMonsterStaerken(angriff = 200, nurFraktion = Fraktion.ASCHEFESTE),
        ),
    ),

    Karte.Feldzauber(
        id = "a_bastionen",
        name = "Die Brennenden Bastionen",
        text = "Deine Aschefeste-Monster erhalten +200 ANG. Zu Beginn deines Zuges: " +
            "Fuege dem Gegner 150 Schaden zu.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        dauerwirkungen = listOf(
            Dauerwirkung.EigeneMonsterStaerken(angriff = 200, nurFraktion = Fraktion.ASCHEFESTE),
            Dauerwirkung.ZuZugbeginn(Effekt.Schaden(150)),
        ),
    ),

    Karte.Falle(
        id = "a_nachhall",
        name = "Nachhall des Sturzes",
        text = "Wenn der Gegner angreift: Fuege ihm 700 Schaden zu.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        ausloeser = Ausloeser.BeiGegnerischemAngriff(),
        effekt = Effekt.Schaden(700),
    ),

    Karte.Falle(
        id = "a_gluthinterhalt",
        name = "Gluthinterhalt",
        text = "Wenn der Gegner ein Monster der Stufe 4 oder hoeher beschwoert: " +
            "Zerstoere es.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        ausloeser = Ausloeser.BeiGegnerischerBeschwoerung(
            Bedingung.AusloeserMonsterMindestensStufe(4),
        ),
        effekt = Effekt.Zerstoeren(Ziel.AUSLOESENDES_MONSTER),
    ),

    Karte.Falle(
        id = "a_letzte_lunte",
        name = "Die Letzte Lunte",
        text = "Wenn der Gegner angreift: Das angreifende Monster verliert dauerhaft 1000 ANG.",
        fraktion = Fraktion.ASCHEFESTE,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        ausloeser = Ausloeser.BeiGegnerischemAngriff(),
        effekt = Effekt.WerteAendern(
            angriff = -1000,
            ziel = Ziel.ANGREIFENDES_MONSTER,
            dauer = Dauer.DAUERHAFT,
        ),
    ),
)
