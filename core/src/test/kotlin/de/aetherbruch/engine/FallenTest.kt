package de.aetherbruch.engine

import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Bedingung
import de.aetherbruch.model.Dauer
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Ziel
import de.aetherbruch.model.Zone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Fallen sind die einzige Stelle, an der der Spieler handelt, der nicht am Zug
 * ist. Entsprechend haengt hier am meisten: Zeitpunkt, Reihenfolge und die
 * Frage, wer ueberhaupt antworten darf.
 */
class FallenTest {

    private val ich = Spielerseite.UNTEN
    private val gegner = Spielerseite.OBEN

    private val angriffsfalle = Testkarten.falle(
        "spiegel",
        ausloeser = Ausloeser.BeiGegnerischemAngriff(),
        effekt = Effekt.Folge(listOf(Effekt.AngriffAbbrechen, Effekt.Schaden(600))),
    )

    @Test
    fun `eine Angriffsfalle unterbricht den Angriff und wartet auf die Entscheidung`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val tisch = Testtisch(listOf(angreiferKarte, angriffsfalle)).phase(Phase.KAMPFPHASE)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        val falle = tisch.falleSetzen(gegner, angriffsfalle)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))

        val entscheidung = tisch.duell.offeneFallenentscheidung
        assertNotNull(entscheidung, "Die Engine muesste jetzt auf eine Fallenentscheidung warten.")
        assertEquals(gegner, entscheidung.reagierenderSpieler)
        assertEquals(listOf(falle.exemplarId), entscheidung.moeglicheFallenIds)
        assertEquals(4000, tisch.zustand(gegner).lebenspunkte, "Vor der Entscheidung darf kein Schaden fallen.")
    }

    @Test
    fun `aktivierte Falle bricht den Angriff ab und wandert auf den Friedhof`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val tisch = Testtisch(listOf(angreiferKarte, angriffsfalle)).phase(Phase.KAMPFPHASE)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        val falle = tisch.falleSetzen(gegner, angriffsfalle)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))
        tisch.tun(gegner, Aktion.FalleAktivieren(falle.exemplarId))

        assertNull(tisch.duell.offeneFallenentscheidung)
        assertEquals(4000, tisch.zustand(gegner).lebenspunkte, "Der Angriff wurde abgebrochen.")
        assertEquals(3400, tisch.zustand(ich).lebenspunkte, "600 Fallenschaden erwartet.")
        assertEquals(Zone.FRIEDHOF, falle.zone, "Eine ausgeloeste Falle ist verbraucht.")
        assertEquals(
            1,
            angreifer.angriffeInDieserRunde,
            "Ein abgewehrter Angriff zaehlt trotzdem als Angriff.",
        )
    }

    @Test
    fun `passen laesst den Angriff normal durchlaufen`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val tisch = Testtisch(listOf(angreiferKarte, angriffsfalle)).phase(Phase.KAMPFPHASE)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        val falle = tisch.falleSetzen(gegner, angriffsfalle)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))
        tisch.tun(gegner, Aktion.FallenPassen)

        assertEquals(2200, tisch.zustand(gegner).lebenspunkte)
        assertEquals(Zone.ZAUBER_FALLEN_ZONE, falle.zone, "Wer passt, behaelt seine Falle.")
        assertTrue(!falle.istAufgedeckt, "Eine nicht aktivierte Falle bleibt verdeckt.")
    }

    @Test
    fun `eine in dieser Runde gesetzte Falle loest noch nicht aus`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val tisch = Testtisch(listOf(angreiferKarte, angriffsfalle)).phase(Phase.KAMPFPHASE)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        tisch.falleSetzen(gegner, angriffsfalle, gesetztInRunde = tisch.duell.runde)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))

        assertNull(
            tisch.duell.offeneFallenentscheidung,
            "Frisch gesetzte Fallen duerfen im selben Zug nicht ausloesen.",
        )
        assertEquals(2200, tisch.zustand(gegner).lebenspunkte)
    }

    @Test
    fun `nur der reagierende Spieler darf die Fallenentscheidung treffen`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val tisch = Testtisch(listOf(angreiferKarte, angriffsfalle)).phase(Phase.KAMPFPHASE)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        val falle = tisch.falleSetzen(gegner, angriffsfalle)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))

        val grund = tisch.tunUndScheitern(ich, Aktion.FalleAktivieren(falle.exemplarId))
        assertTrue(grund.contains("Fallenentscheidung"), "Unerwarteter Grund: $grund")
        assertNotNull(tisch.duell.offeneFallenentscheidung, "Die Entscheidung muss offen bleiben.")
    }

    @Test
    fun `waehrend einer offenen Fallenentscheidung sind andere Aktionen gesperrt`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val zweiter = Testkarten.monster("zweiter", angriff = 900)
        val tisch = Testtisch(listOf(angreiferKarte, zweiter, angriffsfalle)).phase(Phase.KAMPFPHASE)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        val nochEiner = tisch.aufsFeld(ich, zweiter)
        tisch.falleSetzen(gegner, angriffsfalle)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))

        val grund = tisch.tunUndScheitern(gegner, Aktion.Angreifen(nochEiner.exemplarId, null))
        assertTrue(grund.contains("Falle"), "Unerwarteter Grund: $grund")
    }

    @Test
    fun `Beschwoerungsfalle annulliert die Beschwoerung, bevor der Effekt wirkt`() {
        val titan = Testkarten.monster(
            "titan",
            kosten = 5,
            stufe = 4,
            angriff = 2400,
            ausloeser = Ausloeser.BeiBeschwoerung,
            effekt = Effekt.Schaden(800),
        )
        val knappe = Testkarten.monster("knappe", stufe = 1)
        val annullierer = Testkarten.falle(
            "kalter_vertrag",
            ausloeser = Ausloeser.BeiGegnerischerBeschwoerung(),
            effekt = Effekt.BeschwoerungAnnullieren,
        )
        val tisch = Testtisch(listOf(titan, knappe, annullierer)).aether(ich, 9)
        val hand = tisch.aufHand(ich, titan)
        val opfer = List(2) { tisch.aufsFeld(ich, knappe) }
        val falle = tisch.falleSetzen(gegner, annullierer)

        tisch.tun(ich, Aktion.MonsterBeschwoeren(hand.exemplarId, opferIds = opfer.map { it.exemplarId }))
        assertNotNull(tisch.duell.offeneFallenentscheidung)

        tisch.tun(gegner, Aktion.FalleAktivieren(falle.exemplarId))

        assertEquals(Zone.FRIEDHOF, hand.zone, "Das annullierte Monster muss das Feld verlassen.")
        assertEquals(
            4000,
            tisch.zustand(gegner).lebenspunkte,
            "Der Beschwoerungseffekt darf nach der Annullierung nicht mehr wirken.",
        )
    }

    @Test
    fun `Beschwoerungsfalle mit Stufenbedingung loest bei kleinen Monstern nicht aus`() {
        val knappe = Testkarten.monster("knappe", kosten = 1, stufe = 1)
        val hinterhalt = Testkarten.falle(
            "gluthinterhalt",
            ausloeser = Ausloeser.BeiGegnerischerBeschwoerung(
                Bedingung.AusloeserMonsterMindestensStufe(4),
            ),
            effekt = Effekt.Zerstoeren(Ziel.AUSLOESENDES_MONSTER),
        )
        val tisch = Testtisch(listOf(knappe, hinterhalt)).aether(ich, 5)
        val hand = tisch.aufHand(ich, knappe)
        tisch.falleSetzen(gegner, hinterhalt)

        tisch.tun(ich, Aktion.MonsterBeschwoeren(hand.exemplarId))

        assertNull(tisch.duell.offeneFallenentscheidung, "Stufe 1 erfuellt die Bedingung nicht.")
        assertEquals(Zone.MONSTERZONE, hand.zone)
    }

    @Test
    fun `Angriffsfalle mit Angriffswertbedingung greift nur bei starken Angreifern`() {
        val schwach = Testkarten.monster("schwach", angriff = 1200)
        val stark = Testkarten.monster("stark", angriff = 2400)
        val grab = Testkarten.falle(
            "rankengrab",
            ausloeser = Ausloeser.BeiGegnerischemAngriff(
                Bedingung.AusloeserMonsterMindestensAngriff(2000),
            ),
            effekt = Effekt.Folge(
                listOf(Effekt.AngriffAbbrechen, Effekt.Zerstoeren(Ziel.ANGREIFENDES_MONSTER)),
            ),
        )
        val tisch = Testtisch(listOf(schwach, stark, grab)).phase(Phase.KAMPFPHASE)
        val kleiner = tisch.aufsFeld(ich, schwach)
        val grosser = tisch.aufsFeld(ich, stark)
        val falle = tisch.falleSetzen(gegner, grab)

        tisch.tun(ich, Aktion.Angreifen(kleiner.exemplarId, null))
        assertNull(tisch.duell.offeneFallenentscheidung, "1200 ANG loest die Falle nicht aus.")
        assertEquals(2800, tisch.zustand(gegner).lebenspunkte)

        tisch.tun(ich, Aktion.Angreifen(grosser.exemplarId, null))
        assertNotNull(tisch.duell.offeneFallenentscheidung, "2400 ANG sollte die Falle anbieten.")
        tisch.tun(gegner, Aktion.FalleAktivieren(falle.exemplarId))

        assertEquals(Zone.FRIEDHOF, grosser.zone)
        assertEquals(2800, tisch.zustand(gegner).lebenspunkte, "Der Angriff wurde abgebrochen.")
    }

    @Test
    fun `eine Falle, die nur schwaecht, laesst den Kampf danach weiterlaufen`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val verteidigerKarte = Testkarten.monster("verteidiger", angriff = 1300)
        val klinge = Testkarten.falle(
            "zweite_klinge",
            ausloeser = Ausloeser.BeiGegnerischemAngriff(),
            effekt = Effekt.WerteAendern(
                angriff = -800,
                ziel = Ziel.ANGREIFENDES_MONSTER,
                dauer = Dauer.BIS_ZUGENDE,
            ),
        )
        val tisch = Testtisch(listOf(angreiferKarte, verteidigerKarte, klinge)).phase(Phase.KAMPFPHASE)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        val verteidiger = tisch.aufsFeld(gegner, verteidigerKarte)
        val falle = tisch.falleSetzen(gegner, klinge)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, verteidiger.exemplarId))
        tisch.tun(gegner, Aktion.FalleAktivieren(falle.exemplarId))

        // 1800 - 800 = 1000 gegen 1300: der Angreifer faellt.
        assertEquals(Zone.FRIEDHOF, angreifer.zone)
        assertEquals(Zone.MONSTERZONE, verteidiger.zone)
        assertEquals(3700, tisch.zustand(ich).lebenspunkte, "1300 - 1000 = 300 Rueckschlag erwartet.")
    }

    @Test
    fun `ohne gesetzte Falle laeuft der Angriff ohne Unterbrechung durch`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val tisch = Testtisch(listOf(angreiferKarte)).phase(Phase.KAMPFPHASE)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))

        assertNull(tisch.duell.offeneFallenentscheidung)
        assertEquals(2200, tisch.zustand(gegner).lebenspunkte)
    }
}
