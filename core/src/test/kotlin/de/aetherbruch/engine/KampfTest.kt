package de.aetherbruch.engine

import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Zone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Kampfrechnung nach Yu-Gi-Oh-Vorbild. */
class KampfTest {

    private val ich = Spielerseite.UNTEN
    private val gegner = Spielerseite.OBEN

    private fun kampftisch(vararg karten: de.aetherbruch.model.Karte) =
        Testtisch(karten.toList()).phase(Phase.KAMPFPHASE).lebenspunkte(ich, 4000).lebenspunkte(gegner, 4000)

    @Test
    fun `staerkerer Angreifer zerstoert den Verteidiger und der Ueberschuss trifft die Lebenspunkte`() {
        val stark = Testkarten.monster("stark", angriff = 2000)
        val schwach = Testkarten.monster("schwach", angriff = 1200)
        val tisch = kampftisch(stark, schwach)
        val angreifer = tisch.aufsFeld(ich, stark)
        val verteidiger = tisch.aufsFeld(gegner, schwach)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, verteidiger.exemplarId))

        assertEquals(Zone.FRIEDHOF, verteidiger.zone)
        assertEquals(Zone.MONSTERZONE, angreifer.zone)
        assertEquals(3200, tisch.zustand(gegner).lebenspunkte, "2000 - 1200 = 800 Schaden erwartet.")
    }

    @Test
    fun `schwaecherer Angreifer faellt selbst und sein Besitzer nimmt den Schaden`() {
        val schwach = Testkarten.monster("schwach", angriff = 1200)
        val stark = Testkarten.monster("stark", angriff = 2000)
        val tisch = kampftisch(schwach, stark)
        val angreifer = tisch.aufsFeld(ich, schwach)
        val verteidiger = tisch.aufsFeld(gegner, stark)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, verteidiger.exemplarId))

        assertEquals(Zone.FRIEDHOF, angreifer.zone)
        assertEquals(Zone.MONSTERZONE, verteidiger.zone)
        assertEquals(3200, tisch.zustand(ich).lebenspunkte)
        assertEquals(4000, tisch.zustand(gegner).lebenspunkte)
    }

    @Test
    fun `bei Gleichstand fallen beide Monster ohne Schaden`() {
        val monster = Testkarten.monster("gleich", angriff = 1500)
        val tisch = kampftisch(monster)
        val angreifer = tisch.aufsFeld(ich, monster)
        val verteidiger = tisch.aufsFeld(gegner, monster)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, verteidiger.exemplarId))

        assertEquals(Zone.FRIEDHOF, angreifer.zone)
        assertEquals(Zone.FRIEDHOF, verteidiger.zone)
        assertEquals(4000, tisch.zustand(ich).lebenspunkte)
        assertEquals(4000, tisch.zustand(gegner).lebenspunkte)
    }

    @Test
    fun `Erstschlag laesst bei Gleichstand nur den Verteidiger fallen`() {
        val schneller = Testkarten.monster(
            "schneller",
            angriff = 1500,
            schluesselwoerter = listOf(Schluesselwort.ERSTSCHLAG),
        )
        val gleichstark = Testkarten.monster("gleichstark", angriff = 1500)
        val tisch = kampftisch(schneller, gleichstark)
        val angreifer = tisch.aufsFeld(ich, schneller)
        val verteidiger = tisch.aufsFeld(gegner, gleichstark)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, verteidiger.exemplarId))

        assertEquals(Zone.MONSTERZONE, angreifer.zone, "Erstschlag sollte den Angreifer retten.")
        assertEquals(Zone.FRIEDHOF, verteidiger.zone)
    }

    @Test
    fun `Angriff auf Verteidigungsposition richtet keinen Lebensschaden an`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 2000)
        val mauer = Testkarten.monster("mauer", angriff = 0, verteidigung = 1000)
        val tisch = kampftisch(angreiferKarte, mauer)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        val verteidiger = tisch.aufsFeld(gegner, mauer, position = Kampfposition.VERTEIDIGUNG)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, verteidiger.exemplarId))

        assertEquals(Zone.FRIEDHOF, verteidiger.zone)
        assertEquals(4000, tisch.zustand(gegner).lebenspunkte, "Ohne Durchbruch darf kein Schaden durchgehen.")
    }

    @Test
    fun `Durchbruch schickt den Ueberschuss auch gegen Verteidigungsposition durch`() {
        val brecher = Testkarten.monster(
            "brecher",
            angriff = 2000,
            schluesselwoerter = listOf(Schluesselwort.DURCHBRUCH),
        )
        val mauer = Testkarten.monster("mauer", angriff = 0, verteidigung = 1000)
        val tisch = kampftisch(brecher, mauer)
        val angreifer = tisch.aufsFeld(ich, brecher)
        val verteidiger = tisch.aufsFeld(gegner, mauer, position = Kampfposition.VERTEIDIGUNG)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, verteidiger.exemplarId))

        assertEquals(Zone.FRIEDHOF, verteidiger.zone)
        assertEquals(3000, tisch.zustand(gegner).lebenspunkte, "2000 - 1000 = 1000 Durchbruchschaden erwartet.")
    }

    @Test
    fun `Angriff gegen hoehere Verteidigung schadet dem Angreifer, zerstoert ihn aber nicht`() {
        val schwacherAngreifer = Testkarten.monster("schwach", angriff = 1000)
        val hoheMauer = Testkarten.monster("mauer", angriff = 0, verteidigung = 2300)
        val tisch = kampftisch(schwacherAngreifer, hoheMauer)
        val angreifer = tisch.aufsFeld(ich, schwacherAngreifer)
        val verteidiger = tisch.aufsFeld(gegner, hoheMauer, position = Kampfposition.VERTEIDIGUNG)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, verteidiger.exemplarId))

        assertEquals(Zone.MONSTERZONE, angreifer.zone, "Der Angreifer wird hier nicht zerstoert.")
        assertEquals(Zone.MONSTERZONE, verteidiger.zone)
        assertEquals(2700, tisch.zustand(ich).lebenspunkte, "2300 - 1000 = 1300 Rueckschlag erwartet.")
    }

    @Test
    fun `Direktangriff ist nur bei leerem gegnerischen Feld erlaubt`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val blocker = Testkarten.monster("blocker", angriff = 500)
        val tisch = kampftisch(angreiferKarte, blocker)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        val imWeg = tisch.aufsFeld(gegner, blocker)

        val grund = tisch.tunUndScheitern(ich, Aktion.Angreifen(angreifer.exemplarId, null))
        assertTrue(grund.contains("Direktangriff"), "Unerwarteter Grund: $grund")

        tisch.zustand(gegner).monsterzone[tisch.zustand(gegner).monsterzone.indexOf(imWeg)] = null
        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))
        assertEquals(2200, tisch.zustand(gegner).lebenspunkte)
    }

    @Test
    fun `Waechter muss zuerst angegriffen werden`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val waechterKarte = Testkarten.monster(
            "waechter",
            angriff = 800,
            schluesselwoerter = listOf(Schluesselwort.WAECHTER),
        )
        val beute = Testkarten.monster("beute", angriff = 300)
        val tisch = kampftisch(angreiferKarte, waechterKarte, beute)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        val waechter = tisch.aufsFeld(gegner, waechterKarte)
        val leichteBeute = tisch.aufsFeld(gegner, beute)

        val grund = tisch.tunUndScheitern(ich, Aktion.Angreifen(angreifer.exemplarId, leichteBeute.exemplarId))
        assertTrue(grund.contains("Waechter"), "Unerwarteter Grund: $grund")

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, waechter.exemplarId))
        assertEquals(Zone.FRIEDHOF, waechter.zone)
    }

    @Test
    fun `frisch beschworene Monster greifen nur mit Ansturm an`() {
        val traeger = Testkarten.monster("traeger", angriff = 1500)
        val stuermer = Testkarten.monster(
            "stuermer",
            angriff = 1500,
            schluesselwoerter = listOf(Schluesselwort.ANSTURM),
        )
        val tisch = kampftisch(traeger, stuermer)
        val ohneAnsturm = tisch.aufsFeld(ich, traeger, frischBeschworen = true)
        val mitAnsturm = tisch.aufsFeld(ich, stuermer, frischBeschworen = true)

        val grund = tisch.tunUndScheitern(ich, Aktion.Angreifen(ohneAnsturm.exemplarId, null))
        assertTrue(grund.contains("Ansturm"), "Unerwarteter Grund: $grund")

        tisch.tun(ich, Aktion.Angreifen(mitAnsturm.exemplarId, null))
        assertEquals(2500, tisch.zustand(gegner).lebenspunkte)
    }

    @Test
    fun `jedes Monster greift nur einmal pro Runde an, Doppelschlag zweimal`() {
        val normal = Testkarten.monster("normal", angriff = 500)
        val doppelt = Testkarten.monster(
            "doppelt",
            angriff = 500,
            schluesselwoerter = listOf(Schluesselwort.DOPPELSCHLAG),
        )
        val tisch = kampftisch(normal, doppelt)
        val einmal = tisch.aufsFeld(ich, normal)
        val zweimal = tisch.aufsFeld(ich, doppelt)

        tisch.tun(ich, Aktion.Angreifen(einmal.exemplarId, null))
        val grund = tisch.tunUndScheitern(ich, Aktion.Angreifen(einmal.exemplarId, null))
        assertTrue(grund.contains("bereits angegriffen"), "Unerwarteter Grund: $grund")

        tisch.tun(ich, Aktion.Angreifen(zweimal.exemplarId, null))
        tisch.tun(ich, Aktion.Angreifen(zweimal.exemplarId, null))
        val grund2 = tisch.tunUndScheitern(ich, Aktion.Angreifen(zweimal.exemplarId, null))
        assertTrue(grund2.contains("bereits angegriffen"), "Unerwarteter Grund: $grund2")

        assertEquals(4000 - 500 - 500 - 500, tisch.zustand(gegner).lebenspunkte)
    }

    @Test
    fun `verdeckter Verteidiger wird aufgedeckt und sein Wendeeffekt wirkt vor der Rechnung`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val wender = Testkarten.monster(
            "wender",
            angriff = 0,
            verteidigung = 500,
            schluesselwoerter = listOf(Schluesselwort.WENDEEFFEKT),
            ausloeser = Ausloeser.BeimAufdecken,
            // Der Wendeeffekt raeumt den Angreifer weg -- der Kampf muss dann entfallen.
            effekt = Effekt.Zerstoeren(de.aetherbruch.model.Ziel.STAERKSTES_GEGNERISCHES_MONSTER),
        )
        val tisch = kampftisch(angreiferKarte, wender)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        val verdeckt = tisch.aufsFeld(gegner, wender, position = Kampfposition.VERDECKT)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, verdeckt.exemplarId))

        assertEquals(Zone.FRIEDHOF, angreifer.zone, "Der Wendeeffekt sollte den Angreifer zerstoert haben.")
        assertEquals(Zone.MONSTERZONE, verdeckt.zone, "Der Verteidiger ueberlebt, weil der Kampf entfaellt.")
        assertEquals(Kampfposition.VERTEIDIGUNG, verdeckt.position)
    }

    @Test
    fun `Aetherzehrer heilt um den ausgeteilten Kampfschaden`() {
        val zehrer = Testkarten.monster(
            "zehrer",
            angriff = 1500,
            schluesselwoerter = listOf(Schluesselwort.AETHERZEHRER),
        )
        val tisch = kampftisch(zehrer).lebenspunkte(ich, 2000)
        val angreifer = tisch.aufsFeld(ich, zehrer)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))

        assertEquals(2500, tisch.zustand(gegner).lebenspunkte)
        assertEquals(3500, tisch.zustand(ich).lebenspunkte)
    }

    @Test
    fun `Kampffeste Monster ueberleben den Kampf`() {
        val brecher = Testkarten.monster("brecher", angriff = 3000)
        val fest = Testkarten.monster(
            "fest",
            angriff = 1000,
            schluesselwoerter = listOf(Schluesselwort.UNZERSTOERBAR_IM_KAMPF),
        )
        val tisch = kampftisch(brecher, fest)
        val angreifer = tisch.aufsFeld(ich, brecher)
        val verteidiger = tisch.aufsFeld(gegner, fest)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, verteidiger.exemplarId))

        assertEquals(Zone.MONSTERZONE, verteidiger.zone)
        assertEquals(2000, tisch.zustand(gegner).lebenspunkte, "Der Schaden geht trotzdem durch.")
    }

    @Test
    fun `in der ersten Runde darf nicht angegriffen werden`() {
        val monster = Testkarten.monster("monster", angriff = 1000)
        val tisch = kampftisch(monster).runde(1)
        val angreifer = tisch.aufsFeld(ich, monster)

        val grund = tisch.tunUndScheitern(ich, Aktion.Angreifen(angreifer.exemplarId, null))
        assertTrue(grund.contains("ersten Runde"), "Unerwarteter Grund: $grund")
    }

    @Test
    fun `ein Duell endet, wenn die Lebenspunkte auf null fallen`() {
        val monster = Testkarten.monster("monster", angriff = 2000)
        val tisch = kampftisch(monster).lebenspunkte(gegner, 1500)
        val angreifer = tisch.aufsFeld(ich, monster)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))

        assertTrue(tisch.duell.istBeendet)
        assertEquals(ich, (tisch.duell.ergebnis as Duellergebnis.Sieg).sieger)
        assertEquals(0, tisch.zustand(gegner).lebenspunkte, "Lebenspunkte duerfen nicht negativ werden.")
    }
}
