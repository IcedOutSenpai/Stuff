package de.aetherbruch.engine

import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Zauberart
import de.aetherbruch.model.Zone
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Die drei Beschwoerungswege -- das Kernstueck der Spielregeln. */
class BeschwoerungTest {

    private val ich = Spielerseite.UNTEN
    private val gegner = Spielerseite.OBEN

    @Test
    fun `Normalbeschwoerung zieht Aether ab und legt das Monster ins Feld`() {
        val soldat = Testkarten.monster("soldat", kosten = 3, angriff = 1500)
        val tisch = Testtisch(listOf(soldat)).aether(ich, 5)
        val hand = tisch.aufHand(ich, soldat)

        tisch.tun(ich, Aktion.MonsterBeschwoeren(hand.exemplarId))

        assertEquals(2, tisch.zustand(ich).aether, "Kosten wurden nicht abgezogen.")
        assertEquals(Zone.MONSTERZONE, hand.zone)
        assertEquals(Kampfposition.ANGRIFF, hand.position)
        assertContains(tisch.zustand(ich).monsterAufDemFeld, hand)
    }

    @Test
    fun `Beschwoerung ohne genug Aether wird abgelehnt und veraendert nichts`() {
        val titan = Testkarten.monster("titan", kosten = 6, stufe = 2)
        val tisch = Testtisch(listOf(titan)).aether(ich, 3)
        val hand = tisch.aufHand(ich, titan)

        val grund = tisch.tunUndScheitern(ich, Aktion.MonsterBeschwoeren(hand.exemplarId))

        assertTrue(grund.contains("Aether"), "Unerwarteter Ablehnungsgrund: $grund")
        assertEquals(3, tisch.zustand(ich).aether)
        assertEquals(Zone.HAND, hand.zone)
        assertTrue(tisch.zustand(ich).monsterAufDemFeld.isEmpty())
    }

    @Test
    fun `Opferbeschwoerung verlangt ausreichende Stufensumme`() {
        // Stufe 4 verlangt Opfer mit Stufensumme 2.
        val koloss = Testkarten.monster("koloss", kosten = 5, stufe = 4, angriff = 2200)
        val knappe = Testkarten.monster("knappe", stufe = 1)
        val tisch = Testtisch(listOf(koloss, knappe)).aether(ich, 9)
        val hand = tisch.aufHand(ich, koloss)
        val opfer1 = tisch.aufsFeld(ich, knappe)

        val grund = tisch.tunUndScheitern(
            ich,
            Aktion.MonsterBeschwoeren(hand.exemplarId, opferIds = listOf(opfer1.exemplarId)),
        )
        assertTrue(grund.contains("Stufensumme"), "Unerwarteter Grund: $grund")
        assertEquals(9, tisch.zustand(ich).aether, "Bei Ablehnung darf kein Aether verfallen.")

        val opfer2 = tisch.aufsFeld(ich, knappe)
        tisch.tun(
            ich,
            Aktion.MonsterBeschwoeren(
                hand.exemplarId,
                opferIds = listOf(opfer1.exemplarId, opfer2.exemplarId),
            ),
        )

        assertEquals(Zone.MONSTERZONE, hand.zone)
        assertEquals(Zone.FRIEDHOF, opfer1.zone, "Opfer muss auf den Friedhof.")
        assertEquals(Zone.FRIEDHOF, opfer2.zone)
        assertEquals(4, tisch.zustand(ich).aether)
    }

    @Test
    fun `Opferbeschwoerung gelingt auch bei vollem Feld, weil die Opfer Platz schaffen`() {
        val koloss = Testkarten.monster("koloss", kosten = 5, stufe = 4)
        val knappe = Testkarten.monster("knappe", stufe = 1)
        val tisch = Testtisch(listOf(koloss, knappe)).aether(ich, 9)
        val hand = tisch.aufHand(ich, koloss)
        val opfer = List(5) { tisch.aufsFeld(ich, knappe) }
        assertNull(tisch.zustand(ich).freieMonsterzone, "Das Feld sollte voll sein.")

        tisch.tun(
            ich,
            Aktion.MonsterBeschwoeren(
                hand.exemplarId,
                opferIds = listOf(opfer[0].exemplarId, opfer[1].exemplarId),
            ),
        )

        assertEquals(Zone.MONSTERZONE, hand.zone)
        assertEquals(4, tisch.zustand(ich).monsterAufDemFeld.size)
    }

    @Test
    fun `verdeckt gesetztes Monster liegt verdeckt und loest keinen Beschwoerungseffekt aus`() {
        val spaeher = Testkarten.monster(
            "spaeher",
            kosten = 1,
            ausloeser = Ausloeser.BeiBeschwoerung,
            effekt = Effekt.Schaden(500),
        )
        val tisch = Testtisch(listOf(spaeher)).aether(ich, 5)
        val hand = tisch.aufHand(ich, spaeher)
        val lebenVorher = tisch.zustand(gegner).lebenspunkte

        tisch.tun(ich, Aktion.MonsterSetzen(hand.exemplarId))

        assertEquals(Kampfposition.VERDECKT, hand.position)
        assertEquals(
            lebenVorher,
            tisch.zustand(gegner).lebenspunkte,
            "Verdecktes Setzen darf keinen Beschwoerungseffekt ausloesen.",
        )
    }

    @Test
    fun `Verschmelzung verlangt genau die genannten Materialien`() {
        val feuer = Testkarten.monster("feuer", stufe = 3, kosten = 3)
        val wasser = Testkarten.monster("wasser", stufe = 3, kosten = 3)
        val fremd = Testkarten.monster("fremd", stufe = 3, kosten = 3)
        val fusion = Testkarten.monster(
            "fusion",
            kosten = 5,
            stufe = 5,
            angriff = 2600,
            beschwoerungsart = Beschwoerungsart.VERSCHMELZUNG,
            materialien = listOf("feuer", "wasser"),
        )
        val tisch = Testtisch(listOf(feuer, wasser, fremd, fusion)).aether(ich, 9)
        val imAetherdeck = tisch.insAetherdeck(ich, fusion)
        val m1 = tisch.aufsFeld(ich, feuer)
        val falsch = tisch.aufsFeld(ich, fremd)

        val grund = tisch.tunUndScheitern(
            ich,
            Aktion.Verschmelzen(imAetherdeck.exemplarId, listOf(m1.exemplarId, falsch.exemplarId)),
        )
        assertTrue(grund.contains("Material"), "Unerwarteter Grund: $grund")

        val m2 = tisch.aufsFeld(ich, wasser)
        tisch.tun(ich, Aktion.Verschmelzen(imAetherdeck.exemplarId, listOf(m1.exemplarId, m2.exemplarId)))

        assertEquals(Zone.MONSTERZONE, imAetherdeck.zone)
        assertEquals(Zone.FRIEDHOF, m1.zone)
        assertEquals(Zone.FRIEDHOF, m2.zone)
        assertEquals(4, tisch.zustand(ich).aether)
    }

    @Test
    fun `verdeckte Monster taugen nicht als Verschmelzungsmaterial`() {
        val feuer = Testkarten.monster("feuer", stufe = 3)
        val wasser = Testkarten.monster("wasser", stufe = 3)
        val fusion = Testkarten.monster(
            "fusion",
            kosten = 5,
            stufe = 5,
            beschwoerungsart = Beschwoerungsart.VERSCHMELZUNG,
            materialien = listOf("feuer", "wasser"),
        )
        val tisch = Testtisch(listOf(feuer, wasser, fusion)).aether(ich, 9)
        val imAetherdeck = tisch.insAetherdeck(ich, fusion)
        val m1 = tisch.aufsFeld(ich, feuer)
        val m2 = tisch.aufsFeld(ich, wasser, position = Kampfposition.VERDECKT)

        val grund = tisch.tunUndScheitern(
            ich,
            Aktion.Verschmelzen(imAetherdeck.exemplarId, listOf(m1.exemplarId, m2.exemplarId)),
        )
        assertTrue(grund.contains("Verdeckte"), "Unerwarteter Grund: $grund")
    }

    @Test
    fun `Sigillbeschwoerung opfert Karten von Feld und Hand`() {
        val ritualmonster = Testkarten.monster(
            "vertragsherr",
            kosten = 0,
            stufe = 5,
            angriff = 2800,
            beschwoerungsart = Beschwoerungsart.RITUAL,
            ritualStufensumme = 5,
        )
        val ritualzauber = Testkarten.zauber(
            "vertrag",
            kosten = 3,
            zauberart = Zauberart.RITUAL,
            ritualmonsterId = "vertragsherr",
        )
        val grosserDiener = Testkarten.monster("diener3", stufe = 3)
        val kleinerDiener = Testkarten.monster("diener2", stufe = 2)

        val tisch = Testtisch(listOf(ritualmonster, ritualzauber, grosserDiener, kleinerDiener))
            .aether(ich, 5)
        val zauber = tisch.aufHand(ich, ritualzauber)
        val monster = tisch.aufHand(ich, ritualmonster)
        val opferFeld = tisch.aufsFeld(ich, grosserDiener)
        val opferHand = tisch.aufHand(ich, kleinerDiener)

        tisch.tun(
            ich,
            Aktion.RitualBeschwoeren(
                zauber.exemplarId,
                monster.exemplarId,
                listOf(opferFeld.exemplarId, opferHand.exemplarId),
            ),
        )

        assertEquals(Zone.MONSTERZONE, monster.zone)
        assertEquals(Zone.FRIEDHOF, zauber.zone, "Der Ritualzauber muss verbraucht werden.")
        assertEquals(Zone.FRIEDHOF, opferFeld.zone)
        assertEquals(Zone.FRIEDHOF, opferHand.zone)
        assertEquals(2, tisch.zustand(ich).aether)
    }

    @Test
    fun `Sigillbeschwoerung mit zu wenig Stufensumme scheitert folgenlos`() {
        val ritualmonster = Testkarten.monster(
            "vertragsherr",
            stufe = 5,
            beschwoerungsart = Beschwoerungsart.RITUAL,
            ritualStufensumme = 5,
        )
        val ritualzauber = Testkarten.zauber(
            "vertrag",
            kosten = 3,
            zauberart = Zauberart.RITUAL,
            ritualmonsterId = "vertragsherr",
        )
        val diener = Testkarten.monster("diener2", stufe = 2)
        val tisch = Testtisch(listOf(ritualmonster, ritualzauber, diener)).aether(ich, 5)
        val zauber = tisch.aufHand(ich, ritualzauber)
        val monster = tisch.aufHand(ich, ritualmonster)
        val opfer = tisch.aufsFeld(ich, diener)

        val grund = tisch.tunUndScheitern(
            ich,
            Aktion.RitualBeschwoeren(zauber.exemplarId, monster.exemplarId, listOf(opfer.exemplarId)),
        )

        assertTrue(grund.contains("Stufensumme"), "Unerwarteter Grund: $grund")
        assertEquals(Zone.HAND, zauber.zone)
        assertEquals(Zone.HAND, monster.zone)
        assertEquals(Zone.MONSTERZONE, opfer.zone)
        assertEquals(5, tisch.zustand(ich).aether)
    }

    @Test
    fun `Ritualmonster laesst sich nicht normal beschwoeren`() {
        val ritualmonster = Testkarten.monster(
            "vertragsherr",
            kosten = 1,
            stufe = 5,
            beschwoerungsart = Beschwoerungsart.RITUAL,
            ritualStufensumme = 5,
        )
        val tisch = Testtisch(listOf(ritualmonster)).aether(ich, 10)
        val hand = tisch.aufHand(ich, ritualmonster)

        val grund = tisch.tunUndScheitern(ich, Aktion.MonsterBeschwoeren(hand.exemplarId))
        assertTrue(grund.contains("Ritualzauber"), "Unerwarteter Grund: $grund")
    }

    @Test
    fun `Beschwoerungseffekt loest genau einmal aus`() {
        val bote = Testkarten.monster(
            "bote",
            kosten = 2,
            ausloeser = Ausloeser.BeiBeschwoerung,
            effekt = Effekt.Schaden(700),
        )
        val tisch = Testtisch(listOf(bote)).aether(ich, 5).lebenspunkte(gegner, 4000)
        val hand = tisch.aufHand(ich, bote)

        tisch.tun(ich, Aktion.MonsterBeschwoeren(hand.exemplarId))

        assertEquals(3300, tisch.zustand(gegner).lebenspunkte)
    }

    @Test
    fun `Beschwoerung nur in der Hauptphase`() {
        val soldat = Testkarten.monster("soldat", kosten = 1)
        val tisch = Testtisch(listOf(soldat)).aether(ich, 5).phase(Phase.KAMPFPHASE)
        val hand = tisch.aufHand(ich, soldat)

        val grund = tisch.tunUndScheitern(ich, Aktion.MonsterBeschwoeren(hand.exemplarId))
        assertTrue(grund.contains("Hauptphase"), "Unerwarteter Grund: $grund")
    }

    @Test
    fun `der Spieler, der nicht am Zug ist, darf nichts tun`() {
        val soldat = Testkarten.monster("soldat", kosten = 1)
        val tisch = Testtisch(listOf(soldat)).aether(gegner, 5)
        val hand = tisch.aufHand(gegner, soldat)

        val grund = tisch.tunUndScheitern(gegner, Aktion.MonsterBeschwoeren(hand.exemplarId))
        assertTrue(grund.contains("nicht am Zug"), "Unerwarteter Grund: $grund")
    }

    @Test
    fun `fremde Handkarten lassen sich nicht ausspielen`() {
        val soldat = Testkarten.monster("soldat", kosten = 1)
        val tisch = Testtisch(listOf(soldat)).aether(ich, 5)
        val fremdeKarte = tisch.aufHand(gegner, soldat)

        val grund = tisch.tunUndScheitern(ich, Aktion.MonsterBeschwoeren(fremdeKarte.exemplarId))
        assertTrue(grund.contains("nicht auf deiner Hand"), "Unerwarteter Grund: $grund")
        assertSame(Zone.HAND, fremdeKarte.zone)
    }
}
