package de.aetherbruch.server

import de.aetherbruch.engine.Aktion
import de.aetherbruch.karten.Starterdecks
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Fraktion
import de.aetherbruch.protokoll.ClientNachricht
import de.aetherbruch.protokoll.ProtokollJson
import de.aetherbruch.protokoll.ServerNachricht
import io.ktor.client.plugins.websocket.WebSockets as ClientWebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.withTimeout

/**
 * Prueft den Server als Ganzes: zwei echte WebSocket-Clients, ein echtes Duell.
 *
 * Im Mittelpunkt steht nicht die Spiellogik -- die ist in :core getestet --
 * sondern die Serverautoritaet: dass ungueltige Aktionen abgelehnt werden und
 * dass ueber die Leitung nichts geht, was der Empfaenger nicht sehen darf.
 */
class DuellserverTest {

    private suspend fun WebSocketSession.sende(nachricht: ClientNachricht) {
        send(Frame.Text(ProtokollJson.encodeToString(ClientNachricht.serializer(), nachricht)))
    }

    /** Liest genau die naechste Servernachricht, ohne zu filtern. */
    private suspend fun WebSocketSession.naechsteNachricht(): ServerNachricht = withTimeout(20_000) {
        while (true) {
            val rahmen = incoming.receive()
            if (rahmen is Frame.Text) {
                return@withTimeout ProtokollJson.decodeFromString(
                    ServerNachricht.serializer(),
                    rahmen.readText(),
                )
            }
        }
        error("unerreichbar")
    }

    /** Wartet auf die naechste Nachricht eines bestimmten Typs. */
    private suspend inline fun <reified T : ServerNachricht> WebSocketSession.warteAuf(
        maximalNachrichten: Int = 40,
    ): T = withTimeout(20_000) {
        repeat(maximalNachrichten) {
            val rahmen = incoming.receive()
            if (rahmen is Frame.Text) {
                val nachricht = ProtokollJson.decodeFromString(
                    ServerNachricht.serializer(),
                    rahmen.readText(),
                )
                if (nachricht is T) return@withTimeout nachricht
            }
        }
        error("Keine Nachricht vom Typ ${T::class.simpleName} innerhalb von $maximalNachrichten Nachrichten.")
    }

    @Test
    fun `zwei Clients werden gepaart und starten ein Duell`() = testApplication {
        application { duellserver() }
        val client = createClient { install(ClientWebSockets) }

        val einer = client.webSocketSession("/duell")
        val anderer = client.webSocketSession("/duell")

        einer.sende(ClientNachricht.Anmelden("Anna", Starterdecks.ASCHEFESTE))
        einer.warteAuf<ServerNachricht.Angemeldet>()
        anderer.sende(ClientNachricht.Anmelden("Bert", Starterdecks.TIEFENHAIN))
        anderer.warteAuf<ServerNachricht.Angemeldet>()

        einer.sende(ClientNachricht.SchnellesDuell)
        einer.warteAuf<ServerNachricht.Wartet>()
        anderer.sende(ClientNachricht.SchnellesDuell)

        val startEiner = einer.warteAuf<ServerNachricht.DuellBegonnen>()
        val startAnderer = anderer.warteAuf<ServerNachricht.DuellBegonnen>()

        assertEquals("Bert", startEiner.gegnername)
        assertEquals("Anna", startAnderer.gegnername)
        assertTrue(startEiner.eigeneSeite != startAnderer.eigeneSeite, "Beide bekamen dieselbe Seite.")
        assertEquals(4000, startEiner.sicht.ich.lebenspunkte)

        einer.close()
        anderer.close()
    }

    @Test
    fun `der Server schickt niemandem die gegnerische Hand`() = testApplication {
        application { duellserver() }
        val client = createClient { install(ClientWebSockets) }

        val einer = client.webSocketSession("/duell")
        val anderer = client.webSocketSession("/duell")

        einer.sende(ClientNachricht.Anmelden("Anna", Starterdecks.ASCHEFESTE))
        einer.warteAuf<ServerNachricht.Angemeldet>()
        anderer.sende(ClientNachricht.Anmelden("Bert", Starterdecks.ZWIELICHTORDEN))
        anderer.warteAuf<ServerNachricht.Angemeldet>()

        einer.sende(ClientNachricht.SchnellesDuell)
        einer.warteAuf<ServerNachricht.Wartet>()
        anderer.sende(ClientNachricht.SchnellesDuell)

        val start = einer.warteAuf<ServerNachricht.DuellBegonnen>()
        anderer.warteAuf<ServerNachricht.DuellBegonnen>()

        assertTrue(
            start.sicht.gegner.hand.isEmpty(),
            "Die gegnerische Hand darf nicht mitgeschickt werden.",
        )
        assertTrue(start.sicht.ich.hand.isNotEmpty(), "Die eigene Hand fehlt.")
        assertTrue(
            start.sicht.gegner.handgroesse > 0,
            "Die Anzahl gegnerischer Handkarten ist oeffentlich und sollte gemeldet werden.",
        )
        assertTrue(
            start.sicht.gegner.aetherdeck.isEmpty(),
            "Das gegnerische Aetherdeck darf nicht mitgeschickt werden.",
        )

        einer.close()
        anderer.close()
    }

    @Test
    fun `der Server lehnt Aktionen des Spielers ab, der nicht am Zug ist`() = testApplication {
        application { duellserver() }
        val client = createClient { install(ClientWebSockets) }

        val einer = client.webSocketSession("/duell")
        val anderer = client.webSocketSession("/duell")

        einer.sende(ClientNachricht.Anmelden("Anna", Starterdecks.ASCHEFESTE))
        einer.warteAuf<ServerNachricht.Angemeldet>()
        anderer.sende(ClientNachricht.Anmelden("Bert", Starterdecks.RANKENMOOR))
        anderer.warteAuf<ServerNachricht.Angemeldet>()

        einer.sende(ClientNachricht.SchnellesDuell)
        einer.warteAuf<ServerNachricht.Wartet>()
        anderer.sende(ClientNachricht.SchnellesDuell)

        val startEiner = einer.warteAuf<ServerNachricht.DuellBegonnen>()
        val startAnderer = anderer.warteAuf<ServerNachricht.DuellBegonnen>()

        // Wer nicht am Zug ist, versucht den Zug zu beenden.
        val (wartender, start) = if (startEiner.sicht.amZug == startEiner.eigeneSeite) {
            anderer to startAnderer
        } else {
            einer to startEiner
        }
        assertTrue(start.sicht.amZug != start.eigeneSeite)

        wartender.sende(ClientNachricht.SpielAktion(Aktion.ZugBeenden))
        val ablehnung = wartender.warteAuf<ServerNachricht.AktionAbgelehnt>()
        assertTrue(
            ablehnung.grund.contains("nicht am Zug"),
            "Unerwarteter Ablehnungsgrund: ${ablehnung.grund}",
        )

        einer.close()
        anderer.close()
    }

    @Test
    fun `Aufgeben beendet das Duell fuer beide Seiten`() = testApplication {
        application { duellserver() }
        val client = createClient { install(ClientWebSockets) }

        val einer = client.webSocketSession("/duell")
        val anderer = client.webSocketSession("/duell")

        einer.sende(ClientNachricht.Anmelden("Anna", Starterdecks.ASCHEFESTE))
        einer.warteAuf<ServerNachricht.Angemeldet>()
        anderer.sende(ClientNachricht.Anmelden("Bert", Starterdecks.TIEFENHAIN))
        anderer.warteAuf<ServerNachricht.Angemeldet>()

        einer.sende(ClientNachricht.SchnellesDuell)
        einer.warteAuf<ServerNachricht.Wartet>()
        anderer.sende(ClientNachricht.SchnellesDuell)

        val startEiner = einer.warteAuf<ServerNachricht.DuellBegonnen>()
        anderer.warteAuf<ServerNachricht.DuellBegonnen>()

        einer.sende(ClientNachricht.Aufgeben)

        val endeEiner = einer.warteAuf<ServerNachricht.DuellBeendet>()
        val endeAnderer = anderer.warteAuf<ServerNachricht.DuellBeendet>()

        assertNotNull(endeEiner.sieger)
        assertEquals(endeEiner.sieger, endeAnderer.sieger, "Beide Seiten muessen denselben Sieger sehen.")
        assertTrue(endeEiner.sieger != startEiner.eigeneSeite, "Wer aufgibt, verliert.")

        einer.close()
        anderer.close()
    }

    @Test
    fun `ein privater Raum laesst sich ueber seinen Code betreten`() = testApplication {
        application { duellserver() }
        val client = createClient { install(ClientWebSockets) }

        val gastgeber = client.webSocketSession("/duell")
        val gast = client.webSocketSession("/duell")

        gastgeber.sende(ClientNachricht.Anmelden("Anna", Starterdecks.ASCHEFESTE))
        gastgeber.warteAuf<ServerNachricht.Angemeldet>()
        gast.sende(ClientNachricht.Anmelden("Bert", Starterdecks.RANKENMOOR))
        gast.warteAuf<ServerNachricht.Angemeldet>()

        gastgeber.sende(ClientNachricht.RaumErstellen)
        val wartet = gastgeber.warteAuf<ServerNachricht.Wartet>()
        val code = assertNotNull(wartet.raumcode, "Es wurde kein Raumcode vergeben.")
        assertEquals(6, code.length)

        gast.sende(ClientNachricht.RaumBetreten(code))
        gastgeber.warteAuf<ServerNachricht.DuellBegonnen>()
        val startGast = gast.warteAuf<ServerNachricht.DuellBegonnen>()
        assertEquals("Anna", startGast.gegnername)

        gastgeber.close()
        gast.close()
    }

    @Test
    fun `ein unbekannter Raumcode wird abgelehnt`() = testApplication {
        application { duellserver() }
        val client = createClient { install(ClientWebSockets) }

        val gast = client.webSocketSession("/duell")
        gast.sende(ClientNachricht.Anmelden("Bert", Starterdecks.RANKENMOOR))
        gast.warteAuf<ServerNachricht.Angemeldet>()

        gast.sende(ClientNachricht.RaumBetreten("ZZZZZZ"))
        val fehler = gast.warteAuf<ServerNachricht.Fehler>()
        assertTrue(fehler.meldung.contains("Kein offener Raum"), "Unerwartet: ${fehler.meldung}")

        gast.close()
    }

    @Test
    fun `ein regelwidriges Deck wird bei der Anmeldung abgelehnt`() = testApplication {
        application { duellserver() }
        val client = createClient { install(ClientWebSockets) }

        val sitzung = client.webSocketSession("/duell")
        val zuKlein = Deckliste(
            name = "Zu klein",
            fraktion = Fraktion.ASCHEFESTE,
            hauptdeck = List(5) { "a_glutmaehne" },
        )
        sitzung.sende(ClientNachricht.Anmelden("Mogler", zuKlein))

        val fehler = sitzung.warteAuf<ServerNachricht.Fehler>()
        assertTrue(fehler.meldung.contains("regelkonform"), "Unerwartet: ${fehler.meldung}")

        // Ohne gueltige Anmeldung darf auch kein Duell gesucht werden koennen.
        sitzung.sende(ClientNachricht.SchnellesDuell)
        val zweiterFehler = sitzung.warteAuf<ServerNachricht.Fehler>()
        assertTrue(zweiterFehler.meldung.contains("anmelden"), "Unerwartet: ${zweiterFehler.meldung}")

        sitzung.close()
    }

    @Test
    fun `ein vollstaendiges Duell laesst sich ueber den Server ausspielen`() = testApplication {
        application { duellserver() }
        val client = createClient { install(ClientWebSockets) }

        val einer = client.webSocketSession("/duell")
        val anderer = client.webSocketSession("/duell")

        einer.sende(ClientNachricht.Anmelden("Anna", Starterdecks.ASCHEFESTE))
        einer.warteAuf<ServerNachricht.Angemeldet>()
        anderer.sende(ClientNachricht.Anmelden("Bert", Starterdecks.TIEFENHAIN))
        anderer.warteAuf<ServerNachricht.Angemeldet>()

        einer.sende(ClientNachricht.SchnellesDuell)
        einer.warteAuf<ServerNachricht.Wartet>()
        anderer.sende(ClientNachricht.SchnellesDuell)

        val startEiner = einer.warteAuf<ServerNachricht.DuellBegonnen>()
        val startAnderer = anderer.warteAuf<ServerNachricht.DuellBegonnen>()

        // Beide beenden abwechselnd ihren Zug -- irgendwann laeuft ein Deck leer
        // und das Duell endet. Das prueft die vollstaendige Schleife ueber das
        // Netz, ohne die Spiellogik zu wiederholen.
        //
        // Wichtig: Jede Aktion erzeugt eine Zustandsmeldung fuer *beide*
        // Verbindungen. Wuerde nur die handelnde Seite gelesen, liefe die
        // andere Warteschlange voll und der Test saehe einen immer aelteren
        // Zustand -- die haeufigste Fehlerquelle bei WebSocket-Tests.
        var amZug = if (startEiner.sicht.amZug == startEiner.eigeneSeite) einer else anderer
        var wartend = if (amZug === einer) anderer else einer
        var beendet = false
        var sieger: de.aetherbruch.model.Spielerseite? = null

        repeat(120) {
            if (beendet) return@repeat
            amZug.sende(ClientNachricht.SpielAktion(Aktion.ZugBeenden))
            listOf(einer, anderer).forEach { verbindung ->
                if (beendet) return@forEach
                when (val nachricht = verbindung.naechsteNachricht()) {
                    is ServerNachricht.Zustand -> if (nachricht.sicht.beendet) {
                        beendet = true
                        sieger = nachricht.sicht.sieger
                    }
                    is ServerNachricht.DuellBeendet -> {
                        beendet = true
                        sieger = nachricht.sieger
                    }
                    is ServerNachricht.AktionAbgelehnt ->
                        error("Zug beenden wurde abgelehnt: ${nachricht.grund}")
                    else -> Unit
                }
            }
            val tausch = amZug
            amZug = wartend
            wartend = tausch
        }

        assertTrue(beendet, "Das Duell haette innerhalb von 120 Zuegen enden muessen.")
        assertNotNull(sieger, "Ein durch Deckmangel entschiedenes Duell braucht einen Sieger.")
        assertTrue(startAnderer.sicht.runde >= 1)

        einer.close()
        anderer.close()
    }
}
