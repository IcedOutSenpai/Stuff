package de.aetherbruch.daten

import android.content.Context
import de.aetherbruch.karten.Katalog
import de.aetherbruch.karten.Starterdecks
import de.aetherbruch.ki.Spielstaerke
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.pruefeDeck
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Alles, was ein Spielstand enthaelt.
 *
 * Bewusst eine einzige serialisierbare Datenklasse in einer JSON-Datei statt
 * einer Datenbank: Die Datenmenge ist winzig, es gibt keine Abfragen, und jede
 * zusaetzliche Abhaengigkeit erhoeht das Risiko im Android-Build, den wir
 * lokal nicht kompilieren koennen.
 */
@Serializable
data class Spielstand(
    val spielername: String = "Duellant",
    val eigeneDecks: List<Deckliste> = emptyList(),
    val gewaehltesDeck: String? = null,
    val spielstaerke: String = Spielstaerke.NORMAL.name,
    val serverAdresse: String = "ws://10.0.2.2:8080",
    val siege: Int = 0,
    val niederlagen: Int = 0,
) {
    val staerke: Spielstaerke
        get() = Spielstaerke.entries.firstOrNull { it.name == spielstaerke } ?: Spielstaerke.NORMAL

    /** Starterdecks sind immer verfuegbar, eigene Decks kommen dazu. */
    val alleDecks: List<Deckliste> get() = Starterdecks.alle + eigeneDecks

    fun deckOder(standard: Deckliste = Starterdecks.ASCHEFESTE): Deckliste =
        alleDecks.firstOrNull { it.name == gewaehltesDeck } ?: standard
}

/**
 * Liest und schreibt den Spielstand.
 *
 * Fehlertolerant: Ein beschaedigter oder aelterer Spielstand fuehrt nicht zum
 * Absturz, sondern zu einem frischen Stand. Verlorene Decks sind aergerlich,
 * eine App, die sich nicht mehr starten laesst, ist schlimmer.
 */
class Speicher(private val verzeichnis: File) {

    private val datei: File get() = File(verzeichnis, DATEINAME)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun laden(): Spielstand {
        return try {
            if (!datei.exists()) return Spielstand()
            val stand = json.decodeFromString(Spielstand.serializer(), datei.readText())
            // Decks, die auf inzwischen entfernte Karten verweisen, werden
            // aussortiert statt beim Duellstart eine Ausnahme auszuloesen.
            stand.copy(
                eigeneDecks = stand.eigeneDecks.filter { deck ->
                    deck.hauptdeck.all { Katalog[it] != null } &&
                        deck.aetherdeck.all { Katalog[it] != null }
                },
            )
        } catch (fehler: Exception) {
            Spielstand()
        }
    }

    fun speichern(stand: Spielstand) {
        try {
            verzeichnis.mkdirs()
            // Erst in eine Nebendatei schreiben, dann umbenennen: So bleibt bei
            // einem Absturz mitten im Schreiben der alte Stand erhalten.
            val zwischendatei = File(verzeichnis, "$DATEINAME.neu")
            zwischendatei.writeText(json.encodeToString(Spielstand.serializer(), stand))
            zwischendatei.renameTo(datei)
        } catch (fehler: Exception) {
            // Ein fehlgeschlagener Schreibvorgang darf das laufende Spiel nicht
            // beenden -- der Spielstand ist Komfort, nicht Voraussetzung.
        }
    }

    private companion object {
        const val DATEINAME = "spielstand.json"
    }
}

fun Context.speicher(): Speicher = Speicher(filesDir)

/**
 * Legt ein neues, leeres Deck einer Fraktion an -- als Ausgangspunkt fuer den
 * Deckbau. Beginnt bewusst mit einer Kopie des Starterdecks statt mit nichts:
 * ein leeres Deck ist als Startpunkt fuer die meisten Spieler wertlos.
 */
fun neuesDeck(fraktion: Fraktion, name: String): Deckliste {
    val vorlage = Starterdecks.fuer(fraktion)
    return vorlage.copy(name = name, fraktion = fraktion)
}

/** Ob ein Deck gespielt werden darf. */
fun deckIstSpielbar(deck: Deckliste): Boolean = pruefeDeck(deck, Katalog.nachId).isEmpty()
