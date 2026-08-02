package de.aetherbruch.protokoll

import de.aetherbruch.engine.Aktion
import de.aetherbruch.engine.Duellsicht
import de.aetherbruch.engine.Ereignis
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Spielerseite
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Das Drahtformat zwischen App und Duellserver.
 *
 * Der Client schickt ausschliesslich Absichten ([Aktion]), niemals Ergebnisse.
 * Der Server fuehrt dieselbe Regel-Engine aus wie die App und antwortet mit der
 * redigierten [Duellsicht] des jeweiligen Spielers. Ein manipulierter Client
 * kann dadurch hoechstens ungueltige Aktionen schicken -- die der Server
 * ablehnt -- aber weder Regeln umgehen noch verdeckte Karten einsehen.
 */
@Serializable
sealed class ClientNachricht {

    /** Erste Nachricht nach dem Verbindungsaufbau. */
    @Serializable
    @SerialName("anmelden")
    data class Anmelden(
        val spielername: String,
        val deck: Deckliste,
        /** Erlaubt die Rueckkehr in ein laufendes Duell nach Verbindungsabbruch. */
        val sitzungsId: String? = null,
    ) : ClientNachricht()

    /** In die offene Warteschlange einreihen. */
    @Serializable
    @SerialName("schnellesDuell")
    data object SchnellesDuell : ClientNachricht()

    /** Einen privaten Raum eroeffnen und dessen Code zurueckbekommen. */
    @Serializable
    @SerialName("raumErstellen")
    data object RaumErstellen : ClientNachricht()

    /** Einem privaten Raum beitreten. */
    @Serializable
    @SerialName("raumBetreten")
    data class RaumBetreten(val raumcode: String) : ClientNachricht()

    /** Eine Spielaktion vorschlagen. */
    @Serializable
    @SerialName("spielAktion")
    data class SpielAktion(val aktion: Aktion) : ClientNachricht()

    /** Das laufende Duell aufgeben. */
    @Serializable
    @SerialName("aufgeben")
    data object Aufgeben : ClientNachricht()

    @Serializable
    @SerialName("ping")
    data object Ping : ClientNachricht()
}

@Serializable
sealed class ServerNachricht {

    @Serializable
    @SerialName("angemeldet")
    data class Angemeldet(val sitzungsId: String, val serverversion: String) : ServerNachricht()

    /** In der Warteschlange oder im eigenen Raum, noch ohne Gegner. */
    @Serializable
    @SerialName("wartet")
    data class Wartet(val raumcode: String?, val inWarteschlange: Int) : ServerNachricht()

    @Serializable
    @SerialName("duellBegonnen")
    data class DuellBegonnen(
        val eigeneSeite: Spielerseite,
        val gegnername: String,
        val sicht: Duellsicht,
    ) : ServerNachricht()

    /** Neuer Zustand nach einer Aktion, samt der Ereignisse seit der letzten Meldung. */
    @Serializable
    @SerialName("zustand")
    data class Zustand(
        val sicht: Duellsicht,
        val ereignisse: List<Ereignis> = emptyList(),
    ) : ServerNachricht()

    /** Die Aktion war nicht regelkonform. Der Zustand ist unveraendert. */
    @Serializable
    @SerialName("aktionAbgelehnt")
    data class AktionAbgelehnt(val grund: String) : ServerNachricht()

    @Serializable
    @SerialName("duellBeendet")
    data class DuellBeendet(val sieger: Spielerseite?, val grund: String) : ServerNachricht()

    @Serializable
    @SerialName("gegnerVerbindungWeg")
    data class GegnerVerbindungWeg(val kehrtVielleichtZurueck: Boolean) : ServerNachricht()

    @Serializable
    @SerialName("fehler")
    data class Fehler(val meldung: String) : ServerNachricht()

    @Serializable
    @SerialName("pong")
    data object Pong : ServerNachricht()
}

/**
 * Gemeinsame Serialisierungseinstellung fuer beide Seiten.
 *
 * [ignoreUnknownKeys] ist wichtig, damit eine aeltere App nicht abstuerzt,
 * wenn ein neuerer Server ein zusaetzliches Feld schickt.
 */
val ProtokollJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "art"
}

/** Version des Drahtformats -- beim Anmelden abgeglichen. */
const val PROTOKOLLVERSION: String = "1"
