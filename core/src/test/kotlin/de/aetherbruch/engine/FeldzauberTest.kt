package de.aetherbruch.engine

import de.aetherbruch.model.Dauerwirkung
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Zauberart
import de.aetherbruch.model.Zone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Feldzauber und Dauerzauber wirken als Aura: Sie werden bei jeder Werteabfrage
 * neu angewandt statt einmalig in die Monsterwerte geschrieben. Diese Tests
 * halten fest, dass der Bonus verschwindet, sobald die Quelle weg ist.
 */
class FeldzauberTest {

    private val ich = Spielerseite.UNTEN
    private val gegner = Spielerseite.OBEN

    @Test
    fun `Feldzauber staerkt eigene Monster`() {
        val kaempfer = Testkarten.monster("kaempfer", angriff = 1000, verteidigung = 800)
        val bastion = Testkarten.feldzauber(
            "bastion",
            dauerwirkungen = listOf(Dauerwirkung.EigeneMonsterStaerken(angriff = 300, verteidigung = 200)),
        )
        val tisch = Testtisch(listOf(kaempfer, bastion))
        val monster = tisch.aufsFeld(ich, kaempfer)

        assertEquals(1000, tisch.duell.effektiverAngriff(monster))

        tisch.feldzauberLegen(ich, bastion)

        assertEquals(1300, tisch.duell.effektiverAngriff(monster))
        assertEquals(1000, tisch.duell.effektiveVerteidigung(monster))
    }

    @Test
    fun `Fraktionsfilter wirkt nur auf passende Monster`() {
        val eigener = Testkarten.monster("aschemann", angriff = 1000, fraktion = Fraktion.ASCHEFESTE)
        val fremder = Testkarten.monster("wassermann", angriff = 1000, fraktion = Fraktion.TIEFENHAIN)
        val bastion = Testkarten.feldzauber(
            "bastion",
            dauerwirkungen = listOf(
                Dauerwirkung.EigeneMonsterStaerken(angriff = 300, nurFraktion = Fraktion.ASCHEFESTE),
            ),
        )
        val tisch = Testtisch(listOf(eigener, fremder, bastion))
        val passend = tisch.aufsFeld(ich, eigener)
        val unpassend = tisch.aufsFeld(ich, fremder)
        tisch.feldzauberLegen(ich, bastion)

        assertEquals(1300, tisch.duell.effektiverAngriff(passend))
        assertEquals(1000, tisch.duell.effektiverAngriff(unpassend))
    }

    @Test
    fun `gegnerischer Feldzauber kann eigene Monster schwaechen`() {
        val kaempfer = Testkarten.monster("kaempfer", angriff = 1000)
        val kathedrale = Testkarten.feldzauber(
            "kathedrale",
            dauerwirkungen = listOf(Dauerwirkung.GegnerischeMonsterSchwaechen(angriff = 200)),
        )
        val tisch = Testtisch(listOf(kaempfer, kathedrale))
        val monster = tisch.aufsFeld(ich, kaempfer)
        tisch.feldzauberLegen(gegner, kathedrale)

        assertEquals(800, tisch.duell.effektiverAngriff(monster))
    }

    @Test
    fun `ein neuer Feldzauber ersetzt den alten und dessen Aura verschwindet`() {
        val kaempfer = Testkarten.monster("kaempfer", angriff = 1000)
        val alt = Testkarten.feldzauber(
            "alt",
            kosten = 3,
            dauerwirkungen = listOf(Dauerwirkung.EigeneMonsterStaerken(angriff = 500)),
        )
        val neu = Testkarten.feldzauber(
            "neu",
            kosten = 3,
            dauerwirkungen = listOf(Dauerwirkung.EigeneMonsterStaerken(angriff = 100)),
        )
        val tisch = Testtisch(listOf(kaempfer, alt, neu)).aether(ich, 9)
        val monster = tisch.aufsFeld(ich, kaempfer)
        val alterZauber = tisch.feldzauberLegen(ich, alt)
        assertEquals(1500, tisch.duell.effektiverAngriff(monster))

        val neuerZauber = tisch.aufHand(ich, neu)
        tisch.tun(ich, Aktion.FeldzauberSpielen(neuerZauber.exemplarId))

        assertEquals(Zone.FRIEDHOF, alterZauber.zone, "Der alte Feldzauber muss weichen.")
        assertEquals(1100, tisch.duell.effektiverAngriff(monster), "Nur die neue Aura darf noch wirken.")
    }

    @Test
    fun `Dauerzauber wirkt, solange er liegt, und verliert seine Wirkung im Friedhof`() {
        val kaempfer = Testkarten.monster("kaempfer", angriff = 1000, verteidigung = 1000)
        val dornenkleid = Testkarten.zauber(
            "dornenkleid",
            kosten = 3,
            zauberart = Zauberart.DAUER,
            dauerwirkungen = listOf(Dauerwirkung.EigeneMonsterStaerken(verteidigung = 600)),
        )
        val tisch = Testtisch(listOf(kaempfer, dornenkleid)).aether(ich, 9)
        val monster = tisch.aufsFeld(ich, kaempfer)
        val handkarte = tisch.aufHand(ich, dornenkleid)

        tisch.tun(ich, Aktion.ZauberSpielen(handkarte.exemplarId))
        assertEquals(1600, tisch.duell.effektiveVerteidigung(monster))
        assertEquals(Zone.ZAUBER_FALLEN_ZONE, handkarte.zone, "Ein Dauerzauber bleibt liegen.")

        tisch.duell.zerstoere(handkarte, durchKampf = false)
        assertEquals(1000, tisch.duell.effektiveVerteidigung(monster))
    }

    @Test
    fun `normaler Zauber wirkt einmal und landet sofort im Friedhof`() {
        val blitz = Testkarten.zauber("blitz", kosten = 2, effekt = Effekt.Schaden(800))
        val tisch = Testtisch(listOf(blitz)).aether(ich, 5)
        val handkarte = tisch.aufHand(ich, blitz)

        tisch.tun(ich, Aktion.ZauberSpielen(handkarte.exemplarId))

        assertEquals(3200, tisch.zustand(gegner).lebenspunkte)
        assertEquals(Zone.FRIEDHOF, handkarte.zone)
    }

    @Test
    fun `Aura verleiht Schluesselwoerter`() {
        val kaempfer = Testkarten.monster("kaempfer", angriff = 1000)
        val banner = Testkarten.feldzauber(
            "banner",
            dauerwirkungen = listOf(
                Dauerwirkung.EigenenMonsternSchluesselwort(Schluesselwort.ANSTURM),
            ),
        )
        val tisch = Testtisch(listOf(kaempfer, banner))
        val monster = tisch.aufsFeld(ich, kaempfer, frischBeschworen = true)

        assertFalse(tisch.duell.hatSchluesselwort(monster, Schluesselwort.ANSTURM))
        tisch.feldzauberLegen(ich, banner)
        assertTrue(tisch.duell.hatSchluesselwort(monster, Schluesselwort.ANSTURM))
    }

    @Test
    fun `Beschwoerungsverbilligung senkt die Aetherkosten`() {
        val teuer = Testkarten.monster("teuer", kosten = 4, fraktion = Fraktion.ZWIELICHTORDEN)
        val konvent = Testkarten.feldzauber(
            "konvent",
            dauerwirkungen = listOf(
                Dauerwirkung.BeschwoerungVerbilligen(betrag = 1, nurFraktion = Fraktion.ZWIELICHTORDEN),
            ),
        )
        val tisch = Testtisch(listOf(teuer, konvent))

        assertEquals(4, tisch.duell.effektiveKosten(ich, teuer))
        tisch.feldzauberLegen(ich, konvent)
        assertEquals(3, tisch.duell.effektiveKosten(ich, teuer))
    }

    @Test
    fun `unantastbare Monster koennen nicht Ziel eines Zaubers sein`() {
        val geschuetzt = Testkarten.monster(
            "geschuetzt",
            angriff = 1000,
            schluesselwoerter = listOf(Schluesselwort.UNANTASTBAR),
        )
        val zaesur = Testkarten.zauber(
            "zaesur",
            kosten = 2,
            effekt = Effekt.Zerstoeren(de.aetherbruch.model.Ziel.EIN_GEGNERISCHES_MONSTER),
        )
        val tisch = Testtisch(listOf(geschuetzt, zaesur)).aether(ich, 5)
        val ziel = tisch.aufsFeld(gegner, geschuetzt)
        val handkarte = tisch.aufHand(ich, zaesur)

        val grund = tisch.tunUndScheitern(ich, Aktion.ZauberSpielen(handkarte.exemplarId, ziel.exemplarId))

        assertTrue(grund.contains("unantastbar") || grund.contains("Ziel"), "Unerwarteter Grund: $grund")
        assertEquals(Zone.MONSTERZONE, ziel.zone)
    }

    @Test
    fun `temporaere Werte laufen zum Zugende aus, dauerhafte bleiben`() {
        val kaempfer = Testkarten.monster("kaempfer", angriff = 1000)
        val tisch = Testtisch(listOf(kaempfer))
        val monster = tisch.aufsFeld(ich, kaempfer)
        monster.temporaererAngriff = 800
        monster.dauerhafterAngriff = 200

        assertEquals(2000, tisch.duell.effektiverAngriff(monster))

        tisch.tun(ich, Aktion.ZugBeenden)

        assertEquals(1200, tisch.duell.effektiverAngriff(monster))
    }

    @Test
    fun `Wiederkehr bringt ein zerstoertes Monster in der naechsten eigenen Runde zurueck`() {
        val untoter = Testkarten.monster(
            "untoter",
            angriff = 1000,
            schluesselwoerter = listOf(Schluesselwort.WIEDERKEHR),
        )
        val tisch = Testtisch(listOf(untoter))
        val monster = tisch.aufsFeld(ich, untoter)

        tisch.duell.zerstoere(monster, durchKampf = true)
        assertEquals(Zone.FRIEDHOF, monster.zone)
        assertEquals(1, tisch.zustand(ich).wiederkehrWartend.size)

        // Eigener Zug beenden, gegnerischer Zug beenden -- dann bin ich wieder dran.
        tisch.tun(ich, Aktion.ZugBeenden)
        tisch.tun(gegner, Aktion.ZugBeenden)

        assertEquals(Zone.MONSTERZONE, monster.zone, "Das Monster sollte zurueckgekehrt sein.")
        assertEquals(Kampfposition.VERDECKT, monster.position)
        assertTrue(monster.wiederkehrVerbraucht, "Wiederkehr wirkt nur einmal.")
    }
}
