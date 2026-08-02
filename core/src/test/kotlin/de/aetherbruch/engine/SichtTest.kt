package de.aetherbruch.engine

import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Spielerseite
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

/**
 * Die Sichtfilterung ist die Sicherheitsgrenze des Online-Modus.
 *
 * Das Spiel lebt von verdeckten Fallen und verdeckt gesetzten Monstern. Wuerde
 * der Server den vollen Zustand schicken und erst der Client ausblenden,
 * koennte jeder mit einem Netzwerkmitschnitt die gegnerische Hand lesen. Diese
 * Tests pruefen deshalb nicht die Anzeige, sondern dass die verborgenen Daten
 * gar nicht erst in der Sicht landen -- auch nicht in ihrer serialisierten Form.
 */
class SichtTest {

    private val ich = Spielerseite.UNTEN
    private val gegner = Spielerseite.OBEN
    private val json = Json { encodeDefaults = true }

    @Test
    fun `die gegnerische Hand ist in meiner Sicht nicht enthalten`() {
        val geheimnis = Testkarten.monster("streng_geheim", angriff = 1234)
        val tisch = Testtisch(listOf(geheimnis))
        tisch.aufHand(gegner, geheimnis)
        tisch.aufHand(gegner, geheimnis)

        val sicht = tisch.duell.sichtFuer(ich)

        assertEquals(2, sicht.gegner.handgroesse, "Die Anzahl der Handkarten ist oeffentlich.")
        assertTrue(sicht.gegner.hand.isEmpty(), "Die Karten selbst duerfen nicht mitkommen.")

        val serialisiert = json.encodeToString(Duellsicht.serializer(), sicht)
        assertFalse(
            serialisiert.contains("streng_geheim"),
            "Der Kartenname taucht im serialisierten Zustand auf.",
        )
    }

    @Test
    fun `eine verdeckte gegnerische Falle bleibt vollstaendig verborgen`() {
        val falle = Testkarten.falle(
            "geheime_falle",
            ausloeser = Ausloeser.BeiGegnerischemAngriff(),
            effekt = Effekt.Schaden(600),
        )
        val tisch = Testtisch(listOf(falle))
        tisch.falleSetzen(gegner, falle)

        val sicht = tisch.duell.sichtFuer(ich)
        val zone = sicht.gegner.zauberFallenZone.filterNotNull()

        assertEquals(1, zone.size, "Dass dort etwas liegt, ist sichtbar.")
        assertTrue(zone.first().verdeckt)
        assertNull(zone.first().karte, "Die Kartendaten duerfen nicht mitkommen.")
        assertFalse(
            json.encodeToString(Duellsicht.serializer(), sicht).contains("geheime_falle"),
            "Der Fallenname taucht im serialisierten Zustand auf.",
        )
    }

    @Test
    fun `ein verdecktes gegnerisches Monster verraet weder Karte noch Werte`() {
        val monster = Testkarten.monster("verstecktes_monster", angriff = 2500, verteidigung = 2100)
        val tisch = Testtisch(listOf(monster))
        tisch.aufsFeld(gegner, monster, position = Kampfposition.VERDECKT)

        val sicht = tisch.duell.sichtFuer(ich)
        val feld = sicht.gegner.monsterzone.filterNotNull().first()

        assertTrue(feld.verdeckt)
        assertNull(feld.karte)
        assertNull(feld.angriff, "Auch die Kampfwerte muessen verborgen bleiben.")
        assertNull(feld.verteidigung)
        assertFalse(
            json.encodeToString(Duellsicht.serializer(), sicht).contains("verstecktes_monster"),
            "Der Monstername taucht im serialisierten Zustand auf.",
        )
    }

    @Test
    fun `eigene verdeckte Karten sehe ich selbst`() {
        val monster = Testkarten.monster("mein_monster", angriff = 1500)
        val falle = Testkarten.falle(
            "meine_falle",
            ausloeser = Ausloeser.BeiGegnerischemAngriff(),
            effekt = Effekt.Schaden(600),
        )
        val tisch = Testtisch(listOf(monster, falle))
        tisch.aufsFeld(ich, monster, position = Kampfposition.VERDECKT)
        tisch.falleSetzen(ich, falle)
        tisch.aufHand(ich, monster)

        val sicht = tisch.duell.sichtFuer(ich)

        assertNotNull(sicht.ich.monsterzone.filterNotNull().first().karte)
        assertNotNull(sicht.ich.zauberFallenZone.filterNotNull().first().karte)
        assertEquals(1, sicht.ich.hand.size)
        assertNotNull(sicht.ich.hand.first().karte)
    }

    @Test
    fun `das Deck wird nur als Zahl gemeldet`() {
        val tisch = Testtisch()
        val sicht = tisch.duell.sichtFuer(ich)

        assertTrue(sicht.ich.deckgroesse > 0)
        assertTrue(sicht.gegner.deckgroesse > 0)
        // Es gibt in der Sicht schlicht kein Feld, das Deckkarten enthalten koennte.
        assertTrue(sicht.gegner.hand.isEmpty())
        assertTrue(sicht.gegner.aetherdeck.isEmpty(), "Das gegnerische Aetherdeck ist geheim.")
    }

    @Test
    fun `der Friedhof ist fuer beide Seiten offen`() {
        val monster = Testkarten.monster("gefallener", angriff = 1000)
        val tisch = Testtisch(listOf(monster))
        tisch.inFriedhof(gegner, monster)

        val sicht = tisch.duell.sichtFuer(ich)

        assertEquals(1, sicht.gegner.friedhof.size)
        assertNotNull(sicht.gegner.friedhof.first().karte, "Der Friedhof ist oeffentlich einsehbar.")
    }

    @Test
    fun `die Fallenkennungen bekommt nur der Spieler, der entscheiden darf`() {
        val angreiferKarte = Testkarten.monster("angreifer", angriff = 1800)
        val falle = Testkarten.falle(
            "reaktion",
            ausloeser = Ausloeser.BeiGegnerischemAngriff(),
            effekt = Effekt.Schaden(600),
        )
        val tisch = Testtisch(listOf(angreiferKarte, falle)).phase(Phase.KAMPFPHASE)
        val angreifer = tisch.aufsFeld(ich, angreiferKarte)
        tisch.falleSetzen(gegner, falle)

        tisch.tun(ich, Aktion.Angreifen(angreifer.exemplarId, null))

        val meineSicht = tisch.duell.sichtFuer(ich)
        val gegnerSicht = tisch.duell.sichtFuer(gegner)

        assertNotNull(meineSicht.offeneFallenentscheidung, "Dass gewartet wird, sehen beide.")
        assertTrue(
            meineSicht.offeneFallenentscheidung.moeglicheFallenIds.isEmpty(),
            "Der Angreifer darf nicht erfahren, welche Karte reagieren koennte.",
        )
        assertEquals(1, gegnerSicht.offeneFallenentscheidung?.moeglicheFallenIds?.size)
    }

    @Test
    fun `die Sicht ueberlebt eine Serialisierungsrunde unveraendert`() {
        val monster = Testkarten.monster("held", angriff = 1500)
        val tisch = Testtisch(listOf(monster))
        tisch.aufsFeld(ich, monster)
        tisch.aufHand(ich, monster)

        val sicht = tisch.duell.sichtFuer(ich)
        val text = json.encodeToString(Duellsicht.serializer(), sicht)
        val zurueck = json.decodeFromString(Duellsicht.serializer(), text)

        assertEquals(sicht, zurueck)
    }
}
