package de.aetherbruch.netz

import de.aetherbruch.engine.Aktion
import de.aetherbruch.engine.Duellsicht
import de.aetherbruch.engine.Ereignis
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.protokoll.ClientNachricht
import de.aetherbruch.protokoll.ProtokollJson
import de.aetherbruch.protokoll.ServerNachricht
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Wo die Verbindung gerade steht. */
sealed interface Verbindungszustand {
    data object Getrennt : Verbindungszustand
    data object Verbinde : Verbindungszustand
    data object Angemeldet : Verbindungszustand
    data class Wartet(val raumcode: String?, val inWarteschlange: Int) : Verbindungszustand
    data class ImDuell(val eigeneSeite: Spielerseite, val gegnername: String) : Verbindungszustand
    data class Beendet(val sieger: Spielerseite?, val grund: String) : Verbindungszustand
    data class Fehlgeschlagen(val meldung: String) : Verbindungszustand
}

/**
 * Die Client-Seite des Online-Duells.
 *
 * Haelt bewusst keinen eigenen Spielzustand: Alles, was angezeigt wird, kommt
 * als [Duellsicht] vom Server. Ein Nachbauen der Regeln im Client waere nicht
 * nur doppelte Arbeit, sondern koennte auch von der Serverwahrheit abweichen --
 * und der Server hat immer recht.
 */
class Duellverbindung(private val bereich: CoroutineScope) {

    private val klient = HttpClient(OkHttp) {
        install(WebSockets)
    }

    private var sitzung: WebSocketSession? = null
    private var leser: Job? = null

    private val zustandIntern = MutableStateFlow<Verbindungszustand>(Verbindungszustand.Getrennt)
    val zustand: StateFlow<Verbindungszustand> = zustandIntern

    private val sichtIntern = MutableStateFlow<Duellsicht?>(null)
    val sicht: StateFlow<Duellsicht?> = sichtIntern

    private val meldungIntern = MutableStateFlow<String?>(null)
    val meldung: StateFlow<String?> = meldungIntern

    private val ereignisseIntern = MutableStateFlow<List<Ereignis>>(emptyList())
    val ereignisse: StateFlow<List<Ereignis>> = ereignisseIntern

    /**
     * Baut die Verbindung auf und meldet sich an.
     *
     * [adresse] ist die Basisadresse ohne Pfad, etwa `ws://192.168.1.20:8080`.
     */
    fun verbinden(adresse: String, spielername: String, deck: Deckliste) {
        trennen()
        zustandIntern.value = Verbindungszustand.Verbinde
        meldungIntern.value = null

        leser = bereich.launch {
            try {
                val ziel = vollstaendigeAdresse(adresse)
                val neueSitzung = klient.webSocketSession(ziel)
                sitzung = neueSitzung
                senden(ClientNachricht.Anmelden(spielername, deck))

                for (rahmen in neueSitzung.incoming) {
                    if (rahmen !is Frame.Text) continue
                    val nachricht = try {
                        ProtokollJson.decodeFromString(ServerNachricht.serializer(), rahmen.readText())
                    } catch (fehler: Exception) {
                        continue
                    }
                    verarbeiten(nachricht)
                }
                if (zustandIntern.value !is Verbindungszustand.Beendet) {
                    zustandIntern.value = Verbindungszustand.Getrennt
                }
            } catch (fehler: ClosedReceiveChannelException) {
                if (zustandIntern.value !is Verbindungszustand.Beendet) {
                    zustandIntern.value = Verbindungszustand.Getrennt
                }
            } catch (fehler: Exception) {
                zustandIntern.value = Verbindungszustand.Fehlgeschlagen(
                    fehler.message ?: "Der Server ist nicht erreichbar.",
                )
            }
        }
    }

    private fun verarbeiten(nachricht: ServerNachricht) {
        when (nachricht) {
            is ServerNachricht.Angemeldet -> zustandIntern.value = Verbindungszustand.Angemeldet

            is ServerNachricht.Wartet ->
                zustandIntern.value = Verbindungszustand.Wartet(nachricht.raumcode, nachricht.inWarteschlange)

            is ServerNachricht.DuellBegonnen -> {
                sichtIntern.value = nachricht.sicht
                zustandIntern.value = Verbindungszustand.ImDuell(nachricht.eigeneSeite, nachricht.gegnername)
            }

            is ServerNachricht.Zustand -> {
                sichtIntern.value = nachricht.sicht
                if (nachricht.ereignisse.isNotEmpty()) {
                    ereignisseIntern.value = nachricht.ereignisse
                }
            }

            is ServerNachricht.AktionAbgelehnt -> meldungIntern.value = nachricht.grund

            is ServerNachricht.DuellBeendet ->
                zustandIntern.value = Verbindungszustand.Beendet(nachricht.sieger, nachricht.grund)

            is ServerNachricht.GegnerVerbindungWeg ->
                meldungIntern.value = "Der Gegner hat die Verbindung verloren."

            is ServerNachricht.Fehler ->
                zustandIntern.value = Verbindungszustand.Fehlgeschlagen(nachricht.meldung)

            ServerNachricht.Pong -> Unit
        }
    }

    fun schnellesDuell() = senden(ClientNachricht.SchnellesDuell)

    fun raumErstellen() = senden(ClientNachricht.RaumErstellen)

    fun raumBetreten(code: String) = senden(ClientNachricht.RaumBetreten(code))

    fun aktion(aktion: Aktion) = senden(ClientNachricht.SpielAktion(aktion))

    fun aufgeben() = senden(ClientNachricht.Aufgeben)

    fun meldungSchliessen() {
        meldungIntern.value = null
    }

    private fun senden(nachricht: ClientNachricht) {
        val aktuelleSitzung = sitzung ?: return
        bereich.launch {
            try {
                if (aktuelleSitzung.isActive) {
                    aktuelleSitzung.send(
                        Frame.Text(ProtokollJson.encodeToString(ClientNachricht.serializer(), nachricht)),
                    )
                }
            } catch (fehler: Exception) {
                zustandIntern.value = Verbindungszustand.Fehlgeschlagen(
                    "Die Nachricht konnte nicht gesendet werden.",
                )
            }
        }
    }

    fun trennen() {
        val alteSitzung = sitzung
        sitzung = null
        leser?.cancel()
        leser = null
        sichtIntern.value = null
        if (alteSitzung != null) {
            bereich.launch {
                try {
                    alteSitzung.close()
                } catch (fehler: Exception) {
                    // Bereits geschlossen.
                }
            }
        }
    }

    fun freigeben() {
        trennen()
        klient.close()
    }

    private companion object {
        /**
         * Ergaenzt Schema und Pfad, damit auch `192.168.1.20:8080` funktioniert.
         * Ohne diese Nachsicht scheitert der haeufigste Tippfehler stumm.
         */
        fun vollstaendigeAdresse(eingabe: String): String {
            var adresse = eingabe.trim()
            if (adresse.startsWith("http://")) adresse = "ws://" + adresse.removePrefix("http://")
            if (adresse.startsWith("https://")) adresse = "wss://" + adresse.removePrefix("https://")
            if (!adresse.startsWith("ws://") && !adresse.startsWith("wss://")) {
                adresse = "ws://$adresse"
            }
            adresse = adresse.trimEnd('/')
            if (!adresse.endsWith("/duell")) adresse = "$adresse/duell"
            return adresse
        }
    }
}
