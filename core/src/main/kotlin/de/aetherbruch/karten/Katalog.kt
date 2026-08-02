package de.aetherbruch.karten

import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Karte
import de.aetherbruch.model.gehoertInsAetherdeck

/**
 * Der vollstaendige Kartenpool.
 *
 * Einzige Quelle fuer Kartendaten -- Decks, Sammlung, Oberflaeche und Server
 * schlagen hier nach. Decks speichern nur IDs, damit eine spaetere Anpassung
 * von Werten gespeicherte Decks nicht ungueltig macht.
 */
object Katalog {

    val alle: List<Karte> = buildList {
        addAll(WANDERER_KARTEN)
        addAll(ASCHEFESTE_KARTEN)
        addAll(TIEFENHAIN_KARTEN)
        addAll(RANKENMOOR_KARTEN)
        addAll(ZWIELICHTORDEN_KARTEN)
    }

    val nachId: Map<String, Karte> = alle.associateBy { it.id }

    init {
        val doppelte = alle.groupingBy { it.id }.eachCount().filterValues { it > 1 }.keys
        require(doppelte.isEmpty()) { "Doppelte Karten-IDs im Katalog: $doppelte" }
    }

    operator fun get(id: String): Karte? = nachId[id]

    fun vonFraktion(fraktion: Fraktion): List<Karte> = alle.filter { it.fraktion == fraktion }

    /** Alle Karten, die in einem Deck dieser Fraktion liegen duerfen. */
    fun spielbarIn(fraktion: Fraktion): List<Karte> =
        alle.filter { it.fraktion == fraktion || it.fraktion == Fraktion.NEUTRAL }

    val hauptdeckKarten: List<Karte> = alle.filterNot { it.gehoertInsAetherdeck }
    val aetherdeckKarten: List<Karte> = alle.filter { it.gehoertInsAetherdeck }
}

/**
 * Hilfsfunktion fuer Decklisten: `"a_glutmaehne" mal 3`.
 */
private infix fun String.mal(anzahl: Int): List<String> = List(anzahl) { this }

/**
 * Die vier Starterdecks -- je 30 Karten plus Aetherdeck.
 *
 * Jedes Deck ist so gebaut, dass es alle drei Beschwoerungswege mindestens
 * einmal zeigt, damit die Regeln beim Spielen von selbst erklaert werden.
 */
object Starterdecks {

    val ASCHEFESTE = Deckliste(
        name = "Glut und Belagerung",
        fraktion = Fraktion.ASCHEFESTE,
        hauptdeck = buildList {
            addAll("a_funkenwerferin" mal 3)
            addAll("a_kesselschmied" mal 3)
            addAll("a_glutmaehne" mal 3)
            addAll("a_brandmauer" mal 2)
            addAll("a_schlackenbestie" mal 3)
            addAll("a_belagerungsturm" mal 2)
            addAll("a_ascheatem" mal 1)
            addAll("a_brandopfer" mal 2)
            addAll("a_aschefall" mal 2)
            addAll("a_kriegstrommeln" mal 1)
            addAll("a_bastionen" mal 1)
            addAll("a_nachhall" mal 2)
            addAll("a_gluthinterhalt" mal 1)
            addAll("a_letzte_lunte" mal 1)
            addAll("n_wanderklinge" mal 1)
            addAll("n_aetherstoss" mal 2)
        },
        aetherdeck = listOf("a_aschewalzer", "a_aschewalzer"),
    )

    val TIEFENHAIN = Deckliste(
        name = "Ruf der Gezeiten",
        fraktion = Fraktion.TIEFENHAIN,
        hauptdeck = buildList {
            addAll("t_tiefenlotse" mal 3)
            addAll("t_nixe" mal 3)
            addAll("t_glasqualle" mal 2)
            addAll("t_strudelwaechter" mal 3)
            addAll("t_gezeitenritter" mal 3)
            addAll("t_tiefenfuerst" mal 2)
            addAll("t_aetherwal" mal 1)
            addAll("t_gezeitenruf" mal 2)
            addAll("t_sog_der_tiefe" mal 2)
            addAll("t_glockenspiel" mal 1)
            addAll("t_kathedrale" mal 1)
            addAll("t_nebelbank" mal 2)
            addAll("t_rueckstrom" mal 1)
            addAll("t_flutwand" mal 1)
            addAll("n_bollwerk" mal 1)
            addAll("n_zaesur" mal 2)
        },
        aetherdeck = listOf("t_sturmflutkoenig", "t_sturmflutkoenig"),
    )

    val RANKENMOOR = Deckliste(
        name = "Wuchern ohne Ende",
        fraktion = Fraktion.RANKENMOOR,
        hauptdeck = buildList {
            addAll("r_sprossenhueter" mal 3)
            addAll("r_moorlaeufer" mal 3)
            addAll("r_dornenwall" mal 2)
            addAll("r_rankenhexe" mal 3)
            addAll("r_wurzelbestie" mal 3)
            addAll("r_sylwen" mal 2)
            addAll("r_uralter_hain" mal 1)
            addAll("r_wildwuchs" mal 2)
            addAll("r_moorbalsam" mal 2)
            addAll("r_dornenkleid" mal 1)
            addAll("r_ewiges_moor" mal 1)
            addAll("r_dornenfessel" mal 2)
            addAll("r_rankengrab" mal 1)
            addAll("r_ungebremstes_wuchern" mal 1)
            addAll("n_ruinenkoloss" mal 1)
            addAll("n_zaesur" mal 2)
        },
        aetherdeck = listOf("r_moorherz", "r_moorherz"),
    )

    val ZWIELICHTORDEN = Deckliste(
        name = "Vertraege im Zwielicht",
        fraktion = Fraktion.ZWIELICHTORDEN,
        hauptdeck = buildList {
            addAll("z_schattenbote" mal 3)
            addAll("z_grabwaechter" mal 3)
            addAll("z_knochentaenzer" mal 3)
            addAll("z_seelenweber" mal 3)
            addAll("z_leichenhort" mal 3)
            addAll("z_nachtfuerst" mal 2)
            addAll("z_vertragsherr" mal 1)
            addAll("z_vertrag" mal 2)
            addAll("z_totenruf" mal 1)
            addAll("z_seelenzoll" mal 2)
            addAll("z_konvent" mal 1)
            addAll("z_seelenspiegel" mal 2)
            addAll("z_kalter_vertrag" mal 1)
            addAll("z_aetherbruch" mal 1)
            addAll("n_wanderklinge" mal 1)
            addAll("n_aetherstoss" mal 1)
        },
        aetherdeck = listOf("z_zwielichtschrecken", "z_zwielichtschrecken"),
    )

    val alle: List<Deckliste> = listOf(ASCHEFESTE, TIEFENHAIN, RANKENMOOR, ZWIELICHTORDEN)

    fun fuer(fraktion: Fraktion): Deckliste =
        alle.firstOrNull { it.fraktion == fraktion } ?: ASCHEFESTE
}
