package de.aetherbruch.model

import kotlinx.serialization.Serializable

/**
 * Ein Deck als Liste von Karten-IDs.
 *
 * Bewusst nur IDs statt vollstaendiger Karten: Decks werden gespeichert und
 * uebers Netz geschickt, und die Kartendefinitionen kommen ohnehin aus dem
 * Katalog. So bleiben gespeicherte Decks auch nach einer Kartenanpassung gueltig.
 */
@Serializable
data class Deckliste(
    val name: String,
    val fraktion: Fraktion,
    val hauptdeck: List<String>,
    val aetherdeck: List<String> = emptyList(),
) {
    val gesamtgroesse: Int get() = hauptdeck.size
}

/** Warum ein Deck nicht spielbar ist. */
data class Deckfehler(val meldung: String)

/**
 * Prueft ein Deck gegen die Regeln. Gibt eine leere Liste zurueck, wenn alles
 * in Ordnung ist.
 */
fun pruefeDeck(
    deck: Deckliste,
    katalog: Map<String, Karte>,
    balance: Balance = Balance.STANDARD,
): List<Deckfehler> {
    val fehler = mutableListOf<Deckfehler>()

    if (deck.hauptdeck.size < balance.deckgroesseMinimum) {
        fehler += Deckfehler(
            "Das Hauptdeck braucht mindestens ${balance.deckgroesseMinimum} Karten " +
                "(aktuell ${deck.hauptdeck.size}).",
        )
    }
    if (deck.hauptdeck.size > balance.deckgroesseMaximum) {
        fehler += Deckfehler(
            "Das Hauptdeck darf hoechstens ${balance.deckgroesseMaximum} Karten enthalten " +
                "(aktuell ${deck.hauptdeck.size}).",
        )
    }
    if (deck.aetherdeck.size > balance.aetherdeckMaximum) {
        fehler += Deckfehler(
            "Das Aetherdeck darf hoechstens ${balance.aetherdeckMaximum} Karten enthalten " +
                "(aktuell ${deck.aetherdeck.size}).",
        )
    }

    (deck.hauptdeck + deck.aetherdeck)
        .groupingBy { it }
        .eachCount()
        .filterValues { it > balance.maximaleKopienProKarte }
        .forEach { (id, anzahl) ->
            val name = katalog[id]?.name ?: id
            fehler += Deckfehler(
                "„$name“ liegt $anzahl-mal im Deck, erlaubt sind " +
                    "hoechstens ${balance.maximaleKopienProKarte}.",
            )
        }

    deck.hauptdeck.distinct().forEach { id ->
        val karte = katalog[id]
        when {
            karte == null -> fehler += Deckfehler("Unbekannte Karte: $id")
            karte.gehoertInsAetherdeck ->
                fehler += Deckfehler("„${karte.name}“ ist ein Verschmelzungsmonster und gehoert ins Aetherdeck.")
            !passtZurFraktion(karte, deck.fraktion) ->
                fehler += Deckfehler("„${karte.name}“ gehoert zu ${karte.fraktion.anzeigename} und passt nicht in ein ${deck.fraktion.anzeigename}-Deck.")
        }
    }

    deck.aetherdeck.distinct().forEach { id ->
        val karte = katalog[id]
        when {
            karte == null -> fehler += Deckfehler("Unbekannte Karte: $id")
            !karte.gehoertInsAetherdeck ->
                fehler += Deckfehler("„${karte.name}“ ist kein Verschmelzungsmonster und gehoert ins Hauptdeck.")
            !passtZurFraktion(karte, deck.fraktion) ->
                fehler += Deckfehler("„${karte.name}“ passt nicht in ein ${deck.fraktion.anzeigename}-Deck.")
        }
    }

    return fehler
}

private fun passtZurFraktion(karte: Karte, fraktion: Fraktion): Boolean =
    karte.fraktion == Fraktion.NEUTRAL || karte.fraktion == fraktion
