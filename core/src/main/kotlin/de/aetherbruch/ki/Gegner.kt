package de.aetherbruch.ki

import de.aetherbruch.engine.Aktion
import de.aetherbruch.engine.Aktionsergebnis
import de.aetherbruch.engine.Duell
import de.aetherbruch.engine.KartenExemplar
import de.aetherbruch.engine.effektiverAngriff
import de.aetherbruch.engine.effektiveVerteidigung
import de.aetherbruch.engine.hatSchluesselwort
import de.aetherbruch.engine.legaleAktionen
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.rng.Zufall

/** Wie hart die KI spielt. */
enum class Spielstaerke(val anzeigename: String, val fehlerquote: Double) {
    LEICHT("Leicht", 0.35),
    NORMAL("Normal", 0.12),
    SCHWER("Schwer", 0.0),
}

/**
 * Der Bot.
 *
 * Bewusst eine Heuristik ohne Suchbaum: Der Zustandsraum ist durch verdeckte
 * Karten ohnehin unvollstaendig, und eine tiefe Suche waere auf einem Telefon
 * nicht bezahlbar. Stattdessen wird jede legale Aktion einzeln bewertet und
 * die beste gespielt, bis nichts Sinnvolles mehr uebrig ist.
 *
 * Die KI arbeitet ausschliesslich ueber [Duell.legaleAktionen] und
 * [Duell.anwenden] -- sie kann also nichts, was ein Mensch nicht auch koennte,
 * und sie sieht insbesondere keine verdeckten Karten des Gegners.
 */
class Gegner(
    private val seite: Spielerseite,
    private val spielstaerke: Spielstaerke = Spielstaerke.NORMAL,
    startwert: Long = 7L,
) {
    private val zufall = Zufall(startwert)

    /**
     * Spielt so lange, bis der Zug an den Gegner uebergeht, das Duell endet
     * oder eine Entscheidung des Gegners aussteht.
     *
     * [maximaleSchritte] ist eine Reissleine: Sollte eine Karte je eine
     * Zustandsschleife erzeugen, bleibt das Spiel bedienbar statt einzufrieren.
     */
    fun spieleZug(duell: Duell, maximaleSchritte: Int = 200) {
        var schritte = 0
        while (schritte++ < maximaleSchritte) {
            if (duell.istBeendet) return
            val entscheidung = duell.offeneFallenentscheidung
            if (entscheidung != null) {
                if (entscheidung.reagierenderSpieler != seite) return
                fallenentscheidungTreffen(duell)
                continue
            }
            if (duell.amZug != seite) return
            if (!einenSchrittSpielen(duell)) return
        }
    }

    /** Beantwortet eine offene Fallenentscheidung. */
    fun fallenentscheidungTreffen(duell: Duell) {
        val entscheidung = duell.offeneFallenentscheidung ?: return
        if (entscheidung.reagierenderSpieler != seite) return

        val kandidaten = entscheidung.moeglicheFallenIds.mapNotNull { duell.alleExemplare[it] }
        val beste = kandidaten.maxByOrNull { fallenwert(duell, it) }

        // Fallen sind knapp: Nur zuschlagen, wenn es sich lohnt. Sonst lieber
        // aufheben, bis ein groesserer Angriff kommt.
        val lohnt = beste != null && fallenwert(duell, beste) >= fallenSchwelle(duell)
        val aktion = if (lohnt && !patzt()) {
            Aktion.FalleAktivieren(beste.exemplarId)
        } else {
            Aktion.FallenPassen
        }
        duell.anwenden(seite, aktion)
    }

    private fun einenSchrittSpielen(duell: Duell): Boolean {
        val moeglich = duell.legaleAktionen(seite)
            .filter { it != Aktion.ZugBeenden }
        if (moeglich.isEmpty()) return false

        val handlungen = moeglich.filter { it != Aktion.PhaseWeiter }
        val bewertet = handlungen
            .map { it to bewerte(duell, it) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }

        if (bewertet.isEmpty()) {
            // Nichts Sinnvolles mehr in dieser Phase -- weiterschalten.
            return duell.anwenden(seite, Aktion.PhaseWeiter) is Aktionsergebnis.Angenommen &&
                !duell.istBeendet
        }

        // Auf niedrigen Schwierigkeitsgraden greift die KI gelegentlich daneben.
        val gewaehlt = if (patzt() && bewertet.size > 1) {
            bewertet[1 + zufall.naechsterInt(bewertet.size - 1)].first
        } else {
            bewertet.first().first
        }

        return when (duell.anwenden(seite, gewaehlt)) {
            is Aktionsergebnis.Angenommen -> true
            // Eine abgelehnte Aktion darf die Schleife nicht anhalten; die
            // Bewertung kann Randfaelle uebersehen, die Engine entscheidet.
            is Aktionsergebnis.Abgelehnt -> duell.anwenden(seite, Aktion.PhaseWeiter) is Aktionsergebnis.Angenommen
        }
    }

    private fun patzt(): Boolean =
        spielstaerke.fehlerquote > 0 && zufall.naechsterDouble() < spielstaerke.fehlerquote

    // ------------------------------------------------------------ Bewertung

    /**
     * Bewertet eine Aktion. Werte <= 0 gelten als „nicht spielenswert“.
     *
     * Die Groessenordnungen orientieren sich an Lebenspunkten, damit Schaden,
     * Brettpraesenz und Kartenvorteil ueberhaupt vergleichbar sind.
     */
    private fun bewerte(duell: Duell, aktion: Aktion): Int = when (aktion) {
        is Aktion.Angreifen -> angriffswert(duell, aktion)
        is Aktion.MonsterBeschwoeren -> beschwoerungswert(duell, aktion)
        is Aktion.MonsterSetzen -> setzwert(duell, aktion)
        is Aktion.Verschmelzen -> 900
        is Aktion.RitualBeschwoeren -> 950
        is Aktion.ZauberSpielen -> zauberwert(duell, aktion)
        is Aktion.FeldzauberSpielen -> feldzauberwert(duell, aktion)
        is Aktion.FalleSetzen -> fallenSetzwert(duell)
        is Aktion.PositionWechseln -> positionswert(duell, aktion)
        Aktion.PhaseWeiter, Aktion.ZugBeenden -> 0
        is Aktion.FalleAktivieren, Aktion.FallenPassen -> 0
    }

    private fun angriffswert(duell: Duell, aktion: Aktion.Angreifen): Int {
        val angreifer = duell.alleExemplare[aktion.angreiferExemplarId] ?: return 0
        val angriff = duell.effektiverAngriff(angreifer)
        val zielId = aktion.zielExemplarId ?: return 500 + angriff / 2 // Direktangriff

        val ziel = duell.alleExemplare[zielId] ?: return 0
        if (ziel.position.istVerdeckt) {
            // Verdeckte Monster sind ein Risiko: unbekannte Verteidigung und
            // moeglicher Wendeeffekt. Ein starker Angreifer riskiert es eher.
            return if (angriff >= 1800) 260 else 90
        }

        val zielwert = if (ziel.position.benutztVerteidigungswert) {
            duell.effektiveVerteidigung(ziel)
        } else {
            duell.effektiverAngriff(ziel)
        }
        val zielAngriff = duell.effektiverAngriff(ziel)

        return when {
            // Sauberer Abtausch mit Restschaden.
            angriff > zielwert -> {
                val ueberschuss = if (ziel.position.benutztVerteidigungswert) {
                    if (duell.hatSchluesselwort(angreifer, Schluesselwort.DURCHBRUCH)) angriff - zielwert else 0
                } else {
                    angriff - zielwert
                }
                400 + zielAngriff / 3 + ueberschuss / 2
            }
            // Gleichstand: lohnt nur gegen etwas Teureres.
            angriff == zielwert && !ziel.position.benutztVerteidigungswert ->
                if (duell.hatSchluesselwort(angreifer, Schluesselwort.ERSTSCHLAG)) 380 else 60
            // Wir wuerden verlieren -- nur bei sehr billigem Angreifer denkbar.
            else -> 0
        }
    }

    private fun beschwoerungswert(duell: Duell, aktion: Aktion.MonsterBeschwoeren): Int {
        val handkarte = duell.zustand(seite).hand
            .firstOrNull { it.exemplarId == aktion.handExemplarId } ?: return 0
        val monster = handkarte.monster ?: return 0

        var wert = 300 + monster.angriff / 4 + monster.verteidigung / 8

        // Opfer kosten Brettpraesenz -- das muss der Titan wieder hereinholen.
        val opferwert = aktion.opferIds
            .mapNotNull { duell.alleExemplare[it] }
            .sumOf { duell.effektiverAngriff(it) / 4 + 150 }
        wert -= opferwert

        // Ein Effekt ist Zusatznutzen, den die reine Statistik nicht abbildet.
        if (monster.effekt != null) wert += 150

        // Defensivposition, wenn wir hinten liegen und das Monster gut haelt.
        if (aktion.position == Kampfposition.VERTEIDIGUNG) {
            wert += if (monster.verteidigung > monster.angriff) 120 else -120
            if (unterDruck(duell)) wert += 100
        }

        return wert.coerceAtLeast(1)
    }

    private fun setzwert(duell: Duell, aktion: Aktion.MonsterSetzen): Int {
        val handkarte = duell.zustand(seite).hand
            .firstOrNull { it.exemplarId == aktion.handExemplarId } ?: return 0
        val monster = handkarte.monster ?: return 0
        // Verdeckt setzen lohnt bei Wendeeffekten und bei zaehen Verteidigern.
        var wert = 120 + monster.verteidigung / 6
        if (monster.hat(Schluesselwort.WENDEEFFEKT)) wert += 260
        if (monster.angriff >= 1600) wert -= 200
        return wert.coerceAtLeast(1)
    }

    private fun zauberwert(duell: Duell, aktion: Aktion.ZauberSpielen): Int {
        val handkarte = duell.zustand(seite).hand
            .firstOrNull { it.exemplarId == aktion.handExemplarId } ?: return 0
        val zauber = handkarte.karte as? Karte.Zauber ?: return 0

        var wert = 200 + zauber.dauerwirkungen.size * 150

        val ziel = aktion.zielExemplarId?.let { duell.alleExemplare[it] }
        if (ziel != null) {
            // Ein gezielter Zauber ist so viel wert wie das, was er trifft.
            wert += if (ziel.besitzer == seite) {
                duell.effektiverAngriff(ziel) / 6
            } else {
                duell.effektiverAngriff(ziel) / 3 + 150
            }
        }
        return wert
    }

    private fun feldzauberwert(duell: Duell, aktion: Aktion.FeldzauberSpielen): Int {
        val vorhandener = duell.zustand(seite).feldzauber
        val handkarte = duell.zustand(seite).hand
            .firstOrNull { it.exemplarId == aktion.handExemplarId } ?: return 0
        // Einen liegenden Feldzauber gegen denselben zu tauschen, waere Verschwendung.
        if (vorhandener != null && vorhandener.karte.id == handkarte.karte.id) return 0
        return if (vorhandener == null) 320 else 60
    }

    private fun fallenSetzwert(duell: Duell): Int {
        val zustand = duell.zustand(seite)
        // Fallen lohnen, wenn noch Aether uebrig ist, den sonst nichts nutzt.
        val restaether = zustand.aether
        return if (restaether >= 4) 140 else 240
    }

    private fun positionswert(duell: Duell, aktion: Aktion.PositionWechseln): Int {
        val exemplar = duell.alleExemplare[aktion.exemplarId] ?: return 0
        val angriff = duell.effektiverAngriff(exemplar)
        val verteidigung = duell.effektiveVerteidigung(exemplar)
        return when (aktion.position) {
            Kampfposition.VERTEIDIGUNG ->
                if (unterDruck(duell) && verteidigung > angriff) 200 else 0
            Kampfposition.ANGRIFF ->
                if (!unterDruck(duell) && angriff > verteidigung) 160 else 0
            Kampfposition.VERDECKT -> 0
        }
    }

    /** Wie viel eine Falle in der aktuellen Lage bringen wuerde. */
    private fun fallenwert(duell: Duell, falle: KartenExemplar): Int {
        val karte = falle.karte as? Karte.Falle ?: return 0
        val entscheidung = duell.offeneFallenentscheidung ?: return 0

        // Der eigentliche Ausloeser bestimmt den Wert: Ein Angriff, der uns viel
        // kostet, rechtfertigt eine Falle; ein Nadelstich nicht.
        val bedrohung = duell.zustand(seite.gegner).offeneMonster
            .maxOfOrNull { duell.effektiverAngriff(it) } ?: 0

        var wert = bedrohung / 2 + karte.kosten * 60
        if (duell.zustand(seite).lebenspunkte <= bedrohung) wert += 3000 // sonst verlieren wir
        if (entscheidung.moeglicheFallenIds.size == 1) wert += 40
        return wert
    }

    private fun fallenSchwelle(duell: Duell): Int {
        val eigeneLebenspunkte = duell.zustand(seite).lebenspunkte
        // Je knapper es steht, desto eher wird die Falle gezogen.
        return when {
            eigeneLebenspunkte <= 1200 -> 200
            eigeneLebenspunkte <= 2500 -> 500
            else -> 800
        }
    }

    private fun unterDruck(duell: Duell): Boolean {
        val eigene = duell.zustand(seite)
        val gegner = duell.zustand(seite.gegner)
        return gegner.offeneMonster.size > eigene.monsterAufDemFeld.size ||
            eigene.lebenspunkte < gegner.lebenspunkte / 2
    }
}

/**
 * Spielt ein vollstaendiges Duell zwischen zwei Bots.
 *
 * Dient dem Selbstspiel-Test und ist zugleich das Geruest, mit dem sich
 * Balanceaenderungen ueberpruefen lassen.
 */
fun spieleDuellAus(
    duell: Duell,
    unten: Gegner,
    oben: Gegner,
    maximaleZuege: Int = 400,
): Duell {
    var zuege = 0
    while (!duell.istBeendet && zuege++ < maximaleZuege) {
        val entscheidung = duell.offeneFallenentscheidung
        if (entscheidung != null) {
            when (entscheidung.reagierenderSpieler) {
                Spielerseite.UNTEN -> unten.fallenentscheidungTreffen(duell)
                Spielerseite.OBEN -> oben.fallenentscheidungTreffen(duell)
            }
            continue
        }
        val vorherAmZug = duell.amZug
        val vorherRunde = duell.runde
        when (duell.amZug) {
            Spielerseite.UNTEN -> unten.spieleZug(duell)
            Spielerseite.OBEN -> oben.spieleZug(duell)
        }
        // Reissleine: Wenn ein Bot weder den Zug abgibt noch das Spiel
        // veraendert, wird der Zug erzwungen beendet.
        if (!duell.istBeendet &&
            duell.amZug == vorherAmZug &&
            duell.runde == vorherRunde &&
            duell.offeneFallenentscheidung == null
        ) {
            duell.anwenden(duell.amZug, Aktion.ZugBeenden)
        }
    }
    return duell
}

/** Nur zur Anzeige: die Phase in Kurzform. */
fun Phase.kuerzel(): String = when (this) {
    Phase.ZIEHPHASE -> "ZP"
    Phase.HAUPTPHASE_1 -> "HP1"
    Phase.KAMPFPHASE -> "KP"
    Phase.HAUPTPHASE_2 -> "HP2"
    Phase.ENDPHASE -> "EP"
}
