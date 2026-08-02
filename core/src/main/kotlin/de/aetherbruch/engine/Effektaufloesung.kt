package de.aetherbruch.engine

import de.aetherbruch.model.Archetyp
import de.aetherbruch.model.Bedingung
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Dauer
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Seltenheit
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Ziel
import de.aetherbruch.model.Zone

/**
 * Der Rahmen, in dem ein Effekt aufgeloest wird.
 *
 * Traegt alles, was relative Ziele wie [Ziel.ANGREIFENDES_MONSTER] aufloesen
 * koennen -- ohne diesen Kontext waeren Fallen nicht formulierbar.
 */
data class Effektkontext(
    val quelle: KartenExemplar,
    val kontrolleur: Spielerseite,
    val gewaehltesZielId: Int? = null,
    val ausloeserMonsterId: Int? = null,
    val angriffskontext: Angriffskontext? = null,
)

/** Signalisiert, dass ein Effekt den laufenden Vorgang beendet hat. */
internal class Abbruchsignal(val angriffAbgebrochen: Boolean, val beschwoerungAnnulliert: Boolean)

/**
 * Loest ein gewaehltes Ziel in konkrete Kartenexemplare auf.
 *
 * Ziele, die eine Spielerwahl verlangen, benutzen [Effektkontext.gewaehltesZielId];
 * alle uebrigen leitet die Engine selbst ab. Deshalb duerfen Fallen und
 * automatische Ausloeser keine waehlbaren Ziele verwenden -- ein Test im
 * Kartenkatalog haelt das fest.
 */
internal fun Duell.zieleAufloesen(ziel: Ziel, kontext: Effektkontext): List<KartenExemplar> {
    val eigene = zustand(kontext.kontrolleur).monsterAufDemFeld
    val gegnerische = zustand(kontext.kontrolleur.gegner).monsterAufDemFeld

    fun gewaehlt(erlaubte: List<KartenExemplar>): List<KartenExemplar> =
        listOfNotNull(erlaubte.firstOrNull { it.exemplarId == kontext.gewaehltesZielId })

    return when (ziel) {
        Ziel.SELBST -> listOf(kontext.quelle)
        Ziel.EIGENER_SPIELER, Ziel.GEGNERISCHER_SPIELER -> emptyList()

        Ziel.EIN_EIGENES_MONSTER -> gewaehlt(eigene)
        Ziel.EIN_GEGNERISCHES_MONSTER -> gewaehlt(gegnerische)
        Ziel.EIN_BELIEBIGES_MONSTER -> gewaehlt(eigene + gegnerische)

        Ziel.ALLE_EIGENEN_MONSTER -> eigene
        Ziel.ALLE_GEGNERISCHEN_MONSTER -> gegnerische
        Ziel.ALLE_MONSTER -> eigene + gegnerische

        Ziel.STAERKSTES_GEGNERISCHES_MONSTER ->
            listOfNotNull(gegnerische.maxByOrNull { effektiverAngriff(it) })
        Ziel.SCHWAECHSTES_GEGNERISCHES_MONSTER ->
            listOfNotNull(gegnerische.minByOrNull { effektiverAngriff(it) })

        Ziel.ANGREIFENDES_MONSTER ->
            listOfNotNull(kontext.angriffskontext?.angreiferId?.let { alleExemplare[it] })
                .filter { it.zone == Zone.MONSTERZONE }
        Ziel.ANGEGRIFFENES_MONSTER ->
            listOfNotNull(kontext.angriffskontext?.zielId?.let { alleExemplare[it] })
                .filter { it.zone == Zone.MONSTERZONE }
        Ziel.AUSLOESENDES_MONSTER ->
            listOfNotNull(kontext.ausloeserMonsterId?.let { alleExemplare[it] })
                .filter { it.zone == Zone.MONSTERZONE }
    }
}

/** Welcher Spieler von einem spielerbezogenen Ziel getroffen wird. */
private fun spielerZiel(ziel: Ziel, kontext: Effektkontext): Spielerseite? = when (ziel) {
    Ziel.EIGENER_SPIELER -> kontext.kontrolleur
    Ziel.GEGNERISCHER_SPIELER -> kontext.kontrolleur.gegner
    else -> null
}

/**
 * Prueft, ob eine Aktion mit waehlbarem Ziel ein gueltiges Ziel benannt hat.
 * Gibt bei Fehlern eine Meldung zurueck, sonst null.
 */
internal fun Duell.pruefeZielwahl(seite: Spielerseite, effekt: Effekt?, zielId: Int?): String? {
    val benoetigt = effekt?.let { benoetigteZielwahl(it) } ?: return null
    val eigene = zustand(seite).monsterAufDemFeld
    val gegnerische = zustand(seite.gegner).monsterAufDemFeld
    val erlaubte = when (benoetigt) {
        Ziel.EIN_EIGENES_MONSTER -> eigene
        Ziel.EIN_GEGNERISCHES_MONSTER -> gegnerische
        Ziel.EIN_BELIEBIGES_MONSTER -> eigene + gegnerische
        else -> return null
    }
    // Ohne gueltiges Ziel ist die Karte nicht spielbar. Die Alternative -- sie
    // spielen zu lassen und den Effekt verpuffen zu lassen -- wuerde den Spieler
    // die Karte verlieren lassen, ohne dass er den Fehler bemerkt, und machte
    // ausgerechnet „Unantastbar“ zur Falle fuer den eigenen Zug.
    val zielbar = erlaubte.filter { darfZielSein(it) }
    if (zielbar.isEmpty()) return "Es gibt derzeit kein gueltiges Ziel fuer diese Karte."

    val gewaehlt = zielbar.firstOrNull { it.exemplarId == zielId }
        ?: return "Fuer diese Karte muss ein gueltiges Ziel gewaehlt werden."
    return null
}

/** Unantastbare Monster koennen nicht gezielt angesprochen werden. */
internal fun Duell.darfZielSein(exemplar: KartenExemplar): Boolean =
    !hatSchluesselwort(exemplar, Schluesselwort.UNANTASTBAR)

/** Das erste waehlbare Ziel, das ein Effekt verlangt -- null, wenn keins. */
fun benoetigteZielwahl(effekt: Effekt): Ziel? = when (effekt) {
    is Effekt.Zerstoeren -> effekt.ziel.takeIf { it.istWaehlbar }
    is Effekt.Verbannen -> effekt.ziel.takeIf { it.istWaehlbar }
    is Effekt.Zurueckwerfen -> effekt.ziel.takeIf { it.istWaehlbar }
    is Effekt.WerteAendern -> effekt.ziel.takeIf { it.istWaehlbar }
    is Effekt.SchluesselwortVerleihen -> effekt.ziel.takeIf { it.istWaehlbar }
    is Effekt.PositionAendern -> effekt.ziel.takeIf { it.istWaehlbar }
    is Effekt.Schaden -> effekt.ziel.takeIf { it.istWaehlbar }
    is Effekt.Heilung -> effekt.ziel.takeIf { it.istWaehlbar }
    is Effekt.Folge -> effekt.effekte.firstNotNullOfOrNull { benoetigteZielwahl(it) }
    is Effekt.Wenn -> benoetigteZielwahl(effekt.dann) ?: effekt.sonst?.let { benoetigteZielwahl(it) }
    else -> null
}

/** Wertet eine Laufzeitbedingung aus. */
internal fun Duell.pruefeBedingung(bedingung: Bedingung, kontext: Effektkontext): Boolean {
    val eigener = zustand(kontext.kontrolleur)
    val gegner = zustand(kontext.kontrolleur.gegner)
    return when (bedingung) {
        Bedingung.GegnerHatMehrMonster ->
            gegner.monsterAufDemFeld.size > eigener.monsterAufDemFeld.size

        Bedingung.EigenesFeldIstLeer -> eigener.monsterAufDemFeld.isEmpty()

        is Bedingung.EigeneLebenspunkteUnter -> eigener.lebenspunkte < bedingung.schwelle
        is Bedingung.GegnerischeLebenspunkteUnter -> gegner.lebenspunkte < bedingung.schwelle
        is Bedingung.MindestensImFriedhof -> eigener.friedhof.size >= bedingung.anzahl

        is Bedingung.AusloeserMonsterMindestensStufe -> {
            val monster = kontext.ausloeserMonsterId?.let { alleExemplare[it] }?.monster
            monster != null && monster.stufe >= bedingung.stufe
        }

        is Bedingung.AusloeserMonsterMindestensAngriff -> {
            val exemplar = kontext.ausloeserMonsterId?.let { alleExemplare[it] }
            exemplar != null && effektiverAngriff(exemplar) >= bedingung.angriff
        }

        is Bedingung.EigenerFeldzauberAktiv ->
            eigener.feldzauber?.karte?.id == bedingung.kartenId

        is Bedingung.Nicht -> !pruefeBedingung(bedingung.bedingung, kontext)
        is Bedingung.Und -> bedingung.bedingungen.all { pruefeBedingung(it, kontext) }
    }
}

/**
 * Fuehrt einen Effekt aus.
 *
 * Gibt zurueck, ob der Effekt den laufenden Angriff abgebrochen oder eine
 * Beschwoerung annulliert hat -- die Aufrufer in [Kampf] und [Duell] brauchen
 * diese Information, um den unterbrochenen Vorgang nicht fortzusetzen.
 */
internal fun Duell.loeseEffektAuf(effekt: Effekt, kontext: Effektkontext): Abbruchsignal {
    var angriffAbgebrochen = false
    var beschwoerungAnnulliert = false

    fun betroffene(ziel: Ziel): List<KartenExemplar> =
        zieleAufloesen(ziel, kontext).filter { darfZielSein(it) || ziel == Ziel.SELBST }

    when (effekt) {
        is Effekt.Schaden -> {
            val opfer = spielerZiel(effekt.ziel, kontext) ?: kontext.kontrolleur.gegner
            aendereLebenspunkte(opfer, -effekt.betrag)
        }

        is Effekt.Heilung -> {
            val begleiteter = spielerZiel(effekt.ziel, kontext) ?: kontext.kontrolleur
            aendereLebenspunkte(begleiteter, effekt.betrag)
        }

        is Effekt.Ziehen -> {
            val ziehender = spielerZiel(effekt.ziel, kontext) ?: kontext.kontrolleur
            repeat(effekt.anzahl) {
                if (!istBeendet) zieheKarte(ziehender)
            }
        }

        is Effekt.Zerstoeren -> betroffene(effekt.ziel).forEach { zerstoere(it, durchKampf = false) }

        is Effekt.Verbannen -> betroffene(effekt.ziel).forEach { exemplar ->
            val besitzer = zustand(exemplar.besitzer)
            besitzer.monsterzone.indexOfFirst { it === exemplar }
                .takeIf { it >= 0 }?.let { besitzer.monsterzone[it] = null }
            exemplar.feldzustandZuruecksetzen()
            exemplar.zone = Zone.VERBANNT
            besitzer.verbannt.add(exemplar)
            melde(Ereignis.Hinweis("„${exemplar.karte.name}“ wird aus dem Spiel verbannt."))
        }

        is Effekt.Zurueckwerfen -> betroffene(effekt.ziel).forEach { exemplar ->
            val besitzer = zustand(exemplar.besitzer)
            besitzer.monsterzone.indexOfFirst { it === exemplar }
                .takeIf { it >= 0 }?.let { besitzer.monsterzone[it] = null }
            exemplar.feldzustandZuruecksetzen()
            if (exemplar.monster?.istToken == true) {
                // Spielsteine existieren ausserhalb des Feldes nicht.
                exemplar.zone = Zone.VERBANNT
            } else {
                exemplar.zone = Zone.HAND
                besitzer.hand.add(exemplar)
            }
            melde(Ereignis.Hinweis("„${exemplar.karte.name}“ kehrt auf die Hand zurueck."))
        }

        is Effekt.WerteAendern -> betroffene(effekt.ziel).forEach { exemplar ->
            if (effekt.dauer == Dauer.DAUERHAFT) {
                exemplar.dauerhafterAngriff += effekt.angriff
                exemplar.dauerhafteVerteidigung += effekt.verteidigung
            } else {
                exemplar.temporaererAngriff += effekt.angriff
                exemplar.temporaereVerteidigung += effekt.verteidigung
            }
        }

        is Effekt.SchluesselwortVerleihen -> betroffene(effekt.ziel).forEach { exemplar ->
            if (effekt.dauer == Dauer.DAUERHAFT) {
                exemplar.dauerhafteSchluesselwoerter.add(effekt.schluesselwort)
            } else {
                exemplar.temporaereSchluesselwoerter.add(effekt.schluesselwort)
            }
        }

        is Effekt.PositionAendern -> betroffene(effekt.ziel).forEach { exemplar ->
            val warVerdeckt = exemplar.position.istVerdeckt
            exemplar.position = effekt.position
            if (warVerdeckt && !effekt.position.istVerdeckt) {
                melde(Ereignis.MonsterAufgedeckt(exemplar.besitzer, exemplar.karte.name, exemplar.exemplarId))
                wendeeffektAusloesen(exemplar)
            }
        }

        is Effekt.TokenBeschwoeren -> {
            val zustand = zustand(kontext.kontrolleur)
            repeat(effekt.anzahl) {
                val platz = zustand.freieMonsterzone ?: return@repeat
                val vorlage = Karte.Monster(
                    id = "token_${effekt.name.lowercase().replace(' ', '_')}",
                    name = effekt.name,
                    text = "Spielstein.",
                    fraktion = kontext.quelle.karte.fraktion,
                    seltenheit = Seltenheit.GEWOEHNLICH,
                    kosten = 0,
                    stufe = 1,
                    angriff = effekt.angriff,
                    verteidigung = effekt.verteidigung,
                    archetyp = effekt.archetyp,
                    beschwoerungsart = Beschwoerungsart.KEINE,
                    schluesselwoerter = effekt.schluesselwoerter,
                    istToken = true,
                )
                val exemplar = neuesExemplar(vorlage, kontext.kontrolleur, Zone.MONSTERZONE)
                exemplar.position = Kampfposition.ANGRIFF
                exemplar.aufDasFeldInRunde = runde
                zustand.monsterzone[platz] = exemplar
                melde(
                    Ereignis.MonsterBeschworen(
                        kontext.kontrolleur, vorlage.name, exemplar.exemplarId, "Spielstein", verdeckt = false,
                    ),
                )
            }
        }

        is Effekt.AusFriedhofHolen -> {
            val zustand = zustand(kontext.kontrolleur)
            val kandidaten = zustand.friedhof.filter { exemplar ->
                val monster = exemplar.monster
                when {
                    effekt.nurMonster && monster == null -> false
                    effekt.hoechsteStufe != null && (monster?.stufe ?: 0) > effekt.hoechsteStufe -> false
                    monster?.istToken == true -> false
                    else -> true
                }
            }.takeLast(effekt.anzahl)
            kandidaten.forEach { exemplar ->
                zustand.friedhof.remove(exemplar)
                exemplar.zone = Zone.HAND
                zustand.hand.add(exemplar)
                melde(Ereignis.Hinweis("„${exemplar.karte.name}“ kehrt aus dem Friedhof auf die Hand zurueck."))
            }
        }

        is Effekt.AusFriedhofBeschwoeren -> {
            val zustand = zustand(kontext.kontrolleur)
            val platz = zustand.freieMonsterzone
            val kandidat = zustand.friedhof
                .filter { it.monster != null && it.monster!!.stufe <= effekt.hoechsteStufe && !it.monster!!.istToken }
                .maxByOrNull { it.monster!!.angriff }
            if (platz != null && kandidat != null) {
                zustand.friedhof.remove(kandidat)
                kandidat.feldzustandZuruecksetzen()
                kandidat.zone = Zone.MONSTERZONE
                kandidat.position = effekt.position
                kandidat.aufDasFeldInRunde = runde
                zustand.monsterzone[platz] = kandidat
                melde(
                    Ereignis.MonsterBeschworen(
                        kontext.kontrolleur, kandidat.karte.name, kandidat.exemplarId, "Rueckholung", verdeckt = false,
                    ),
                )
            }
        }

        is Effekt.Abwerfen -> {
            val betroffen = spielerZiel(effekt.ziel, kontext) ?: kontext.kontrolleur.gegner
            val zustand = zustand(betroffen)
            repeat(effekt.anzahl) {
                if (zustand.hand.isEmpty()) return@repeat
                val index = zufall.naechsterInt(zustand.hand.size)
                val karte = zustand.hand.removeAt(index)
                karte.zone = Zone.FRIEDHOF
                zustand.friedhof.add(karte)
                melde(Ereignis.Hinweis("${zustand.name} wirft „${karte.karte.name}“ ab."))
            }
        }

        is Effekt.AetherGewinnen -> {
            val zustand = zustand(kontext.kontrolleur)
            zustand.aether = (zustand.aether + effekt.betrag).coerceAtMost(balance.maximalerAether)
        }

        Effekt.AngriffAbbrechen -> {
            angriffAbgebrochen = true
            kontext.angriffskontext?.let { melde(Ereignis.AngriffAbgebrochen(it.angreiferId)) }
        }

        Effekt.BeschwoerungAnnullieren -> {
            beschwoerungAnnulliert = true
            val betroffen = kontext.ausloeserMonsterId?.let { alleExemplare[it] }
            if (betroffen != null && betroffen.zone == Zone.MONSTERZONE) {
                melde(Ereignis.Hinweis("Die Beschwoerung von „${betroffen.karte.name}“ wird annulliert."))
                zerstoere(betroffen, durchKampf = false)
            }
        }

        is Effekt.Folge -> effekt.effekte.forEach { teil ->
            if (istBeendet) return@forEach
            val signal = loeseEffektAuf(teil, kontext)
            angriffAbgebrochen = angriffAbgebrochen || signal.angriffAbgebrochen
            beschwoerungAnnulliert = beschwoerungAnnulliert || signal.beschwoerungAnnulliert
        }

        is Effekt.Wenn -> {
            val zweig = if (pruefeBedingung(effekt.bedingung, kontext)) effekt.dann else effekt.sonst
            if (zweig != null) {
                val signal = loeseEffektAuf(zweig, kontext)
                angriffAbgebrochen = signal.angriffAbgebrochen
                beschwoerungAnnulliert = signal.beschwoerungAnnulliert
            }
        }
    }

    return Abbruchsignal(angriffAbgebrochen, beschwoerungAnnulliert)
}

// ------------------------------------------------------------------- Fallen

/**
 * Fallen, die gerade ausloesen koennten.
 *
 * Die Regel „fruehestens in der Folgerunde“ ist bewusst streng: ohne sie liesse
 * sich eine Falle im selben Zug setzen und sofort aktivieren, was den ganzen
 * Bluff-Charakter verdeckter Karten aushebeln wuerde.
 */
internal fun Duell.ausloesbareFallen(
    seite: Spielerseite,
    passt: (KartenExemplar) -> Boolean,
): List<KartenExemplar> = zustand(seite).gesetzteFallen
    .filter { it.gesetztInRunde in 0 until runde }
    .filter(passt)

/**
 * Loest die offene Fallenentscheidung auf und setzt den unterbrochenen Vorgang
 * fort. [gewaehlteFalle] null bedeutet: der Spieler passt.
 *
 * Pro Ausloeser darf hoechstens eine Falle aktiviert werden -- das haelt die
 * Kette endlich und die Oberflaeche verstaendlich.
 */
internal fun Duell.fallenentscheidungAufloesen(gewaehlteFalle: Int?) {
    val entscheidung = offeneFallenentscheidung ?: return
    offeneFallenentscheidung = null

    var angriffAbgebrochen = false
    var beschwoerungAnnulliert = false

    if (gewaehlteFalle != null) {
        val exemplar = alleExemplare[gewaehlteFalle]
        val falle = exemplar?.karte as? Karte.Falle
        if (exemplar != null && falle != null) {
            exemplar.istAufgedeckt = true
            melde(Ereignis.FalleAusgeloest(exemplar.besitzer, falle.name, exemplar.exemplarId))

            val kontext = when (val anlass = entscheidung.anlass) {
                is Fallenanlass.Angriff -> Effektkontext(
                    quelle = exemplar,
                    kontrolleur = exemplar.besitzer,
                    ausloeserMonsterId = anlass.kontext.angreiferId,
                    angriffskontext = anlass.kontext,
                )
                is Fallenanlass.Beschwoerung -> Effektkontext(
                    quelle = exemplar,
                    kontrolleur = exemplar.besitzer,
                    ausloeserMonsterId = anlass.beschworenesMonsterId,
                )
            }

            val signal = loeseEffektAuf(falle.effekt, kontext)
            angriffAbgebrochen = signal.angriffAbgebrochen
            beschwoerungAnnulliert = signal.beschwoerungAnnulliert

            // Die Falle hat gewirkt und wandert auf den Friedhof.
            if (exemplar.zone == Zone.ZAUBER_FALLEN_ZONE) {
                aufDenFriedhof(exemplar, durchKampf = false, ausloeseEffekte = false)
            }
        }
    }

    if (istBeendet) {
        schwebenderAngriff = null
        schwebendeBeschwoerungId = null
        return
    }

    val angriff = schwebenderAngriff
    val beschwoerung = schwebendeBeschwoerungId
    val ziel = schwebendesZiel
    schwebenderAngriff = null
    schwebendeBeschwoerungId = null
    schwebendesZiel = null

    if (angriff != null) {
        if (angriffAbgebrochen) {
            // Der Angreifer gilt trotzdem als angetreten -- sonst koennte er
            // nach einer abgewehrten Attacke sofort erneut angreifen.
            alleExemplare[angriff.angreiferId]?.let { it.angriffeInDieserRunde++ }
        } else {
            kampfAusfuehren(angriff)
        }
    }

    if (beschwoerung != null && !beschwoerungAnnulliert) {
        alleExemplare[beschwoerung]?.let { beschwoerungseffektAusloesen(it, ziel) }
    }
}

/** Ergaenzende Kurzform fuer Tests und die Oberflaeche. */
internal fun Fraktion.gehoertZu(andere: Fraktion): Boolean =
    this == Fraktion.NEUTRAL || this == andere

/** Nur fuer die Anzeige: Archetyp als lesbarer Text. */
fun Archetyp.anzeigename(): String = when (this) {
    Archetyp.BESTIE -> "Bestie"
    Archetyp.HUMANOID -> "Humanoid"
    Archetyp.DRACHE -> "Drache"
    Archetyp.KONSTRUKT -> "Konstrukt"
    Archetyp.GEIST -> "Geist"
    Archetyp.PFLANZE -> "Pflanze"
    Archetyp.UNTOT -> "Untot"
}
