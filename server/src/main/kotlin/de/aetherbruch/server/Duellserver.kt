package de.aetherbruch.server

import de.aetherbruch.model.Spielerseite
import de.aetherbruch.protokoll.ClientNachricht
import de.aetherbruch.protokoll.PROTOKOLLVERSION
import de.aetherbruch.protokoll.ProtokollJson
import de.aetherbruch.protokoll.ServerNachricht
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Eine offene Verbindung.
 *
 * Haelt nur, was der Server ueber den Client wissen muss. Der Spielzustand
 * liegt ausschliesslich im [Duellraum].
 */
class Verbindung(
    val sitzungsId: String,
    val sitzung: io.ktor.websocket.WebSocketSession,
) {
    @Volatile var teilnehmer: Teilnehmer? = null

    @Volatile var raum: Duellraum? = null

    @Volatile var seite: Spielerseite? = null

    suspend fun sende(nachricht: ServerNachricht) {
        try {
            sitzung.send(
                Frame.Text(ProtokollJson.encodeToString(ServerNachricht.serializer(), nachricht)),
            )
        } catch (fehler: Exception) {
            // Eine geschlossene Verbindung ist kein Fehlerfall -- der Gegner
            // soll trotzdem seine Nachricht bekommen.
        }
    }
}

/**
 * Die Vermittlung: Warteschlange, private Raeume und laufende Duelle.
 *
 * Alle Zustandsaenderungen laufen ueber eine Mutex. Bei zwei Spielern pro
 * Duell ist das keine spuerbare Einschraenkung, verhindert aber die Klasse von
 * Fehlern, bei der zwei gleichzeitige Beitritte denselben Raum fuellen.
 */
class Vermittlung {
    private val sperre = Mutex()

    private val warteschlange = ArrayDeque<Verbindung>()
    private val offeneRaeume = ConcurrentHashMap<String, Verbindung>()
    private val verbindungen = ConcurrentHashMap<String, Verbindung>()

    fun anmelden(verbindung: Verbindung) {
        verbindungen[verbindung.sitzungsId] = verbindung
    }

    fun verbindungVon(sitzungsId: String): Verbindung? = verbindungen[sitzungsId]

    /**
     * Reiht eine Verbindung in die Warteschlange ein und paart sie, sobald ein
     * zweiter Spieler da ist.
     */
    suspend fun schnellesDuell(verbindung: Verbindung): Duellraum? = sperre.withLock {
        warteschlange.removeAll { it.sitzungsId == verbindung.sitzungsId }
        val gegner = warteschlange.removeFirstOrNull()
        if (gegner == null || gegner.sitzung.outgoing.isClosedForSend) {
            warteschlange.addLast(verbindung)
            return@withLock null
        }
        raumOeffnen(gegner, verbindung)
    }

    suspend fun warteschlangenlaenge(): Int = sperre.withLock { warteschlange.size }

    suspend fun raumErstellen(verbindung: Verbindung): String = sperre.withLock {
        val code = Duellraum.neuerRaumcode()
        offeneRaeume[code] = verbindung
        code
    }

    suspend fun raumBetreten(verbindung: Verbindung, raumcode: String): Ergebnis = sperre.withLock {
        val code = raumcode.trim().uppercase()
        val warteneder = offeneRaeume.remove(code)
            ?: return@withLock Ergebnis.Fehlgeschlagen("Kein offener Raum mit dem Code „$code“.")
        if (warteneder.sitzungsId == verbindung.sitzungsId) {
            offeneRaeume[code] = warteneder
            return@withLock Ergebnis.Fehlgeschlagen("Du kannst deinem eigenen Raum nicht beitreten.")
        }
        Ergebnis.Gepaart(raumOeffnen(warteneder, verbindung, code))
    }

    /** Raeumt eine Verbindung aus Warteschlange und offenen Raeumen. */
    suspend fun entfernen(verbindung: Verbindung) = sperre.withLock {
        warteschlange.removeAll { it.sitzungsId == verbindung.sitzungsId }
        offeneRaeume.entries.removeAll { it.value.sitzungsId == verbindung.sitzungsId }
        verbindungen.remove(verbindung.sitzungsId)
        Unit
    }

    private fun raumOeffnen(
        ersterSpieler: Verbindung,
        zweiterSpieler: Verbindung,
        code: String = Duellraum.neuerRaumcode(),
    ): Duellraum {
        val raum = Duellraum(
            raumcode = code,
            unten = ersterSpieler.teilnehmer!!,
            oben = zweiterSpieler.teilnehmer!!,
        )
        ersterSpieler.raum = raum
        ersterSpieler.seite = Spielerseite.UNTEN
        zweiterSpieler.raum = raum
        zweiterSpieler.seite = Spielerseite.OBEN
        return raum
    }

    sealed class Ergebnis {
        data class Gepaart(val raum: Duellraum) : Ergebnis()
        data class Fehlgeschlagen(val grund: String) : Ergebnis()
    }
}

/**
 * Die Ktor-Anwendung.
 *
 * Ein einziger WebSocket-Endpunkt genuegt: Das gesamte Duell laeuft ueber
 * dieselbe Verbindung, und es gibt keinen Zustand, der sich sinnvoll ueber
 * REST abfragen liesse.
 */
fun Application.duellserver(vermittlung: Vermittlung = Vermittlung()) {
    install(WebSockets) {
        // Regelmaessige Pings, damit abgebrochene Mobilverbindungen erkannt
        // werden, statt als „laufendes Duell“ haengen zu bleiben.
        pingPeriodMillis = 20.seconds.inWholeMilliseconds
        timeoutMillis = 60.seconds.inWholeMilliseconds
        maxFrameSize = 512L * 1024L
    }

    routing {
        get("/") {
            call.respondText(
                "AETHERBRUCH-Duellserver, Protokollversion $PROTOKOLLVERSION.\n" +
                    "Verbinde dich mit ws://<diese-adresse>/duell.\n",
            )
        }

        get("/gesundheit") {
            call.respondText("ok")
        }

        webSocket("/duell") {
            val verbindung = Verbindung(UUID.randomUUID().toString(), this)
            vermittlung.anmelden(verbindung)

            try {
                for (frame in incoming) {
                    if (frame !is Frame.Text) continue
                    val nachricht = try {
                        ProtokollJson.decodeFromString(ClientNachricht.serializer(), frame.readText())
                    } catch (fehler: Exception) {
                        verbindung.sende(ServerNachricht.Fehler("Unlesbare Nachricht."))
                        continue
                    }
                    behandle(vermittlung, verbindung, nachricht)
                }
            } catch (fehler: ClosedReceiveChannelException) {
                // Regulaerer Verbindungsabbau.
            } finally {
                aufraeumen(vermittlung, verbindung)
            }
        }
    }
}

private suspend fun behandle(
    vermittlung: Vermittlung,
    verbindung: Verbindung,
    nachricht: ClientNachricht,
) {
    when (nachricht) {
        ClientNachricht.Ping -> verbindung.sende(ServerNachricht.Pong)

        is ClientNachricht.Anmelden -> {
            val ablehnung = deckAblehnungsgrund(nachricht.deck)
            if (ablehnung != null) {
                verbindung.sende(ServerNachricht.Fehler(ablehnung))
                return
            }
            val name = nachricht.spielername.trim().take(24).ifBlank { "Duellant" }
            verbindung.teilnehmer = Teilnehmer(verbindung.sitzungsId, name, nachricht.deck)
            verbindung.sende(ServerNachricht.Angemeldet(verbindung.sitzungsId, PROTOKOLLVERSION))
        }

        ClientNachricht.SchnellesDuell -> {
            if (verbindung.teilnehmer == null) {
                verbindung.sende(ServerNachricht.Fehler("Erst anmelden, dann ein Duell suchen."))
                return
            }
            val raum = vermittlung.schnellesDuell(verbindung)
            if (raum == null) {
                verbindung.sende(
                    ServerNachricht.Wartet(null, vermittlung.warteschlangenlaenge()),
                )
            } else {
                duellStarten(vermittlung, raum)
            }
        }

        ClientNachricht.RaumErstellen -> {
            if (verbindung.teilnehmer == null) {
                verbindung.sende(ServerNachricht.Fehler("Erst anmelden, dann einen Raum eroeffnen."))
                return
            }
            val code = vermittlung.raumErstellen(verbindung)
            verbindung.sende(ServerNachricht.Wartet(code, 0))
        }

        is ClientNachricht.RaumBetreten -> {
            if (verbindung.teilnehmer == null) {
                verbindung.sende(ServerNachricht.Fehler("Erst anmelden, dann einen Raum betreten."))
                return
            }
            when (val ergebnis = vermittlung.raumBetreten(verbindung, nachricht.raumcode)) {
                is Vermittlung.Ergebnis.Fehlgeschlagen ->
                    verbindung.sende(ServerNachricht.Fehler(ergebnis.grund))
                is Vermittlung.Ergebnis.Gepaart -> duellStarten(vermittlung, ergebnis.raum)
            }
        }

        is ClientNachricht.SpielAktion -> {
            val raum = verbindung.raum
            val seite = verbindung.seite
            if (raum == null || seite == null) {
                verbindung.sende(ServerNachricht.Fehler("Du bist in keinem Duell."))
                return
            }
            zustellen(vermittlung, raum, raum.aktionAnwenden(seite, nachricht.aktion))
        }

        ClientNachricht.Aufgeben -> {
            val raum = verbindung.raum
            val seite = verbindung.seite
            if (raum == null || seite == null) return
            zustellen(vermittlung, raum, raum.aufgeben(seite))
        }
    }
}

private suspend fun duellStarten(vermittlung: Vermittlung, raum: Duellraum) {
    zustellen(vermittlung, raum, raum.begruessung())
}

/** Schickt die Antworten des Raums an die jeweils zustaendige Verbindung. */
private suspend fun zustellen(
    vermittlung: Vermittlung,
    raum: Duellraum,
    zustellungen: List<Zustellung>,
) {
    zustellungen.forEach { zustellung ->
        val sitzungsId = raum.teilnehmer(zustellung.an).sitzungsId
        vermittlung.verbindungVon(sitzungsId)?.sende(zustellung.nachricht)
    }
}

/**
 * Beim Verbindungsabbruch verliert der abgebrochene Spieler.
 *
 * Bewusst kein Wiederverbinden mit Zeitfenster: Das braeuchte eine
 * Sitzungsverwaltung, die den halben Server ausmacht, und in einem Spiel mit
 * verdeckten Karten waere ein „unterbrochenes“ Duell fuer den Gegner nicht von
 * einem Abbruch zu unterscheiden. Der Gegner bekommt stattdessen sofort ein
 * Ergebnis statt einer Haengepartie.
 */
private suspend fun aufraeumen(vermittlung: Vermittlung, verbindung: Verbindung) {
    val raum = verbindung.raum
    val seite = verbindung.seite
    if (raum != null && seite != null && !raum.istBeendet) {
        val gegnerSeite = seite.gegner
        val gegnerVerbindung = vermittlung.verbindungVon(raum.teilnehmer(gegnerSeite).sitzungsId)
        gegnerVerbindung?.sende(ServerNachricht.GegnerVerbindungWeg(kehrtVielleichtZurueck = false))
        zustellen(vermittlung, raum, raum.aufgeben(seite))
    }
    vermittlung.entfernen(verbindung)
    try {
        verbindung.sitzung.close(CloseReason(CloseReason.Codes.NORMAL, "Verbindung beendet"))
    } catch (fehler: Exception) {
        // Bereits geschlossen.
    }
}
