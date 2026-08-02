package de.aetherbruch.karten

import de.aetherbruch.model.Archetyp
import de.aetherbruch.model.Ausloeser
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
 * Fraktionslose Karten. Sie duerfen in jedem Deck liegen und bilden das
 * Grundgeruest, damit jede Fraktion Zugriff auf Kartenzug, Entfernung und
 * einen soliden Titanen hat.
 */
internal val WANDERER_KARTEN: List<Karte> = listOf(

    Karte.Monster(
        id = "n_aetherspaeher",
        name = "Aetherspaeher Vim",
        text = "Wenn Vim beschworen wird: Ziehe 1 Karte.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 1,
        stufe = 1,
        angriff = 500,
        verteidigung = 400,
        archetyp = Archetyp.HUMANOID,
        ausloeser = Ausloeser.BeiBeschwoerung,
        effekt = Effekt.Ziehen(1),
    ),

    Karte.Monster(
        id = "n_wanderklinge",
        name = "Wanderklinge Torv",
        text = "Ein Soeldner ohne Wappen, aber mit ruhiger Hand.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        stufe = 2,
        angriff = 1200,
        verteidigung = 800,
        archetyp = Archetyp.HUMANOID,
    ),

    Karte.Monster(
        id = "n_bollwerk",
        name = "Bollwerk der Namenlosen Wacht",
        text = "Waechter.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        stufe = 2,
        angriff = 400,
        verteidigung = 1900,
        archetyp = Archetyp.KONSTRUKT,
        schluesselwoerter = listOf(Schluesselwort.WAECHTER),
    ),

    Karte.Monster(
        id = "n_ruinenkoloss",
        name = "Koloss aus Ruinenstein",
        text = "Titan. Was einst ein Torbogen war, geht heute selbst.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.SELTEN,
        kosten = 5,
        stufe = 4,
        angriff = 2200,
        verteidigung = 2000,
        archetyp = Archetyp.KONSTRUKT,
    ),

    Karte.Zauber(
        id = "n_zaesur",
        name = "Zaesur",
        text = "Zerstoere 1 gegnerisches Monster deiner Wahl.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.SELTEN,
        kosten = 4,
        effekt = Effekt.Zerstoeren(Ziel.EIN_GEGNERISCHES_MONSTER),
    ),

    Karte.Zauber(
        id = "n_aetherstoss",
        name = "Aetherstoss",
        text = "Fuege dem Gegner 800 Schaden zu.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        effekt = Effekt.Schaden(800),
    ),

    Karte.Zauber(
        id = "n_verbotener_handel",
        name = "Verbotener Handel",
        text = "Ziehe 2 Karten, dann wirf 1 Karte ab.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 3,
        effekt = Effekt.Folge(
            listOf(
                Effekt.Ziehen(2),
                Effekt.Abwerfen(1, Ziel.EIGENER_SPIELER),
            ),
        ),
    ),

    Karte.Feldzauber(
        id = "n_wegzoll",
        name = "Wegzoll der Wanderer",
        text = "Alle deine Monster erhalten +200 ANG und +200 VER.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 3,
        dauerwirkungen = listOf(
            Dauerwirkung.EigeneMonsterStaerken(angriff = 200, verteidigung = 200),
        ),
    ),

    Karte.Falle(
        id = "n_zweite_klinge",
        name = "Die Zweite Klinge",
        text = "Wenn der Gegner angreift: Das angreifende Monster verliert bis " +
            "zum Zugende 800 ANG.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.GEWOEHNLICH,
        kosten = 2,
        ausloeser = Ausloeser.BeiGegnerischemAngriff(),
        effekt = Effekt.WerteAendern(
            angriff = -800,
            ziel = Ziel.ANGREIFENDES_MONSTER,
            dauer = Dauer.BIS_ZUGENDE,
        ),
    ),

    Karte.Falle(
        id = "n_spiegel_der_reue",
        name = "Spiegel der Reue",
        text = "Wenn der Gegner angreift: Brich den Angriff ab und fuege dem " +
            "Gegner 600 Schaden zu.",
        fraktion = Fraktion.NEUTRAL,
        seltenheit = Seltenheit.SELTEN,
        kosten = 3,
        ausloeser = Ausloeser.BeiGegnerischemAngriff(),
        effekt = Effekt.Folge(
            listOf(
                Effekt.AngriffAbbrechen,
                Effekt.Schaden(600),
            ),
        ),
    ),
)
