package de.aetherbruch.engine

import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Balance
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Dauerwirkung
import de.aetherbruch.model.Deckliste
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Phase
import de.aetherbruch.model.Schluesselwort
import de.aetherbruch.model.Spielerseite
import de.aetherbruch.model.Zauberart
import de.aetherbruch.model.Zone
import de.aetherbruch.rng.Zufall

/**
 * Die Regel-Engine.
 *
 * Zustandsbehaftet und autoritativ: Aktionen werden ausschliesslich ueber
 * [anwenden] eingebracht, jede Aktion wird zuerst vollstaendig geprueft. Eine
 * abgelehnte Aktion laesst den Zustand unangetastet. Genau darauf verlaesst
 * sich der Online-Server -- er fuehrt dieselbe Engine aus und akzeptiert vom
 * Client nur Absichten, nie Ergebnisse.
 */
class Duell(
    val balance: Balance = Balance.STANDARD,
    private val katalog: Map<String, Karte>,
    deckUnten: Deckliste,
    deckOben: Deckliste,
    nameUnten: String = "Spieler",
    nameOben: String = "Gegner",
    startwert: Long = 0L,
    beginner: Spielerseite = Spielerseite.UNTEN,
) {
    internal val zufall = Zufall(startwert)

    internal val zustaende: Map<Spielerseite, Spielerzustand> = mapOf(
        Spielerseite.UNTEN to Spielerzustand(Spielerseite.UNTEN, nameUnten, balance),
        Spielerseite.OBEN to Spielerzustand(Spielerseite.OBEN, nameOben, balance),
    )

    var amZug: Spielerseite = beginner
        internal set

    var phase: Phase = Phase.ZIEHPHASE
        internal set

    /** Zaehlt jeden einzelnen Spielerzug, nicht Runden zu zweit. */
    var runde: Int = 0
        internal set

    var ergebnis: Duellergebnis? = null
        internal set

    /** Wenn gesetzt, wartet die Engine auf eine Fallenantwort. */
    var offeneFallenentscheidung: Fallenentscheidung? = null
        internal set

    internal var schwebenderAngriff: Angriffskontext? = null
    internal var schwebendeBeschwoerungId: Int? = null
    internal var reaktionWurdeGenutzt: Boolean = false

    private val protokollIntern = mutableListOf<Ereignis>()
    val protokoll: List<Ereignis> get() = protokollIntern

    private var naechsteExemplarId = 1
    internal val alleExemplare = mutableMapOf<Int, KartenExemplar>()

    init {
        deckAufbauen(Spielerseite.UNTEN, deckUnten)
        deckAufbauen(Spielerseite.OBEN, deckOben)
        starthandZiehen()
        zugBeginnen()
    }

    fun zustand(seite: Spielerseite): Spielerzustand = zustaende.getValue(seite)
    internal val aktiverZustand: Spielerzustand get() = zustand(amZug)

    val istBeendet: Boolean get() = ergebnis != null

    // ---------------------------------------------------------------- Aufbau

    private fun deckAufbauen(seite: Spielerseite, deck: Deckliste) {
        val zustand = zustand(seite)
        val karten = deck.hauptdeck.mapNotNull { katalog[it] }
        require(karten.size == deck.hauptdeck.size) {
            "Deck „${deck.name}“ enthaelt Karten, die nicht im Katalog stehen."
        }
        zufall.gemischt(karten).forEach { karte ->
            zustand.deck.addLast(neuesExemplar(karte, seite, Zone.DECK))
        }
        deck.aetherdeck.mapNotNull { katalog[it] }.forEach { karte ->
            zustand.aetherdeck.add(neuesExemplar(karte, seite, Zone.AETHERDECK))
        }
    }

    internal fun neuesExemplar(karte: Karte, besitzer: Spielerseite, zone: Zone): KartenExemplar {
        val exemplar = KartenExemplar(naechsteExemplarId++, karte, besitzer, zone)
        alleExemplare[exemplar.exemplarId] = exemplar
        return exemplar
    }

    private fun starthandZiehen() {
        val nachziehender = amZug.gegner
        zustaende.values.forEach { zustand ->
            val anzahl = balance.starthandkarten +
                if (zustand.seite == nachziehender) balance.zusatzkarteFuerNachziehenden else 0
            repeat(anzahl) { zieheKarte(zustand.seite, stillschweigend = true) }
        }
    }

    // ------------------------------------------------------------ Zugablauf

    internal fun zugBeginnen() {
        if (istBeendet) return
        runde++
        if (runde > balance.rundenObergrenze) {
            beende(Duellergebnis.Unentschieden("Rundenobergrenze erreicht"))
            return
        }

        val zustand = aktiverZustand
        zustand.maximalerAether = (zustand.maximalerAether + balance.aetherZuwachsProRunde)
            .coerceAtMost(balance.maximalerAether)
        // In der allerersten Runde soll der Beginner nicht mit 0 Aether dastehen.
        if (zustand.maximalerAether < balance.startAether) zustand.maximalerAether = balance.startAether
        zustand.aether = zustand.maximalerAether

        zustand.monsterAufDemFeld.forEach { it.angriffeInDieserRunde = 0 }
        phase = Phase.ZIEHPHASE
        melde(Ereignis.ZugBegonnen(amZug, runde))

        wiederkehrAufloesen(zustand)

        // Der Beginner zieht in seinem ersten Zug nicht -- Ausgleich fuer den Tempovorteil.
        if (runde > 1) {
            zieheKarte(amZug)
            if (istBeendet) return
        }

        zugbeginnEffekteAusloesen(zustand)
        if (istBeendet) return

        phase = Phase.HAUPTPHASE_1
        melde(Ereignis.PhaseGewechselt(amZug, phase.anzeigename))
    }

    private fun zugbeginnEffekteAusloesen(zustand: Spielerzustand) {
        zustand.monsterAufDemFeld
            .filter { it.monster?.ausloeser == Ausloeser.BeiEigenemZugbeginn && !it.position.istVerdeckt }
            .forEach { exemplar ->
                exemplar.monster?.effekt?.let {
                    melde(Ereignis.KarteAktiviert(zustand.seite, exemplar.karte.name, exemplar.exemplarId))
                    loeseEffektAuf(it, Effektkontext(exemplar, zustand.seite))
                }
            }

        (listOfNotNull(zustand.feldzauber) + zustand.aktiveDauerzauber).forEach { quelle ->
            dauerwirkungenVon(quelle).filterIsInstance<Dauerwirkung.ZuZugbeginn>().forEach { wirkung ->
                melde(Ereignis.KarteAktiviert(zustand.seite, quelle.karte.name, quelle.exemplarId))
                loeseEffektAuf(wirkung.effekt, Effektkontext(quelle, zustand.seite))
            }
        }
    }

    private fun wiederkehrAufloesen(zustand: Spielerzustand) {
        if (zustand.wiederkehrWartend.isEmpty()) return
        val wartend = zustand.wiederkehrWartend.toList()
        zustand.wiederkehrWartend.clear()
        wartend.forEach { exemplar ->
            val platz = zustand.freieMonsterzone ?: return@forEach
            zustand.friedhof.remove(exemplar)
            exemplar.feldzustandZuruecksetzen()
            exemplar.wiederkehrVerbraucht = true
            exemplar.zone = Zone.MONSTERZONE
            exemplar.position = Kampfposition.VERDECKT
            exemplar.aufDasFeldInRunde = runde
            zustand.monsterzone[platz] = exemplar
            melde(Ereignis.Hinweis("„${exemplar.karte.name}“ kehrt durch Wiederkehr zurueck."))
        }
    }

    internal fun zugBeenden() {
        if (istBeendet) return
        phase = Phase.ENDPHASE
        melde(Ereignis.PhaseGewechselt(amZug, phase.anzeigename))

        val zustand = aktiverZustand
        // Temporaere Effekte laufen aus -- bei beiden Spielern, denn Fallen des
        // Gegners koennen im eigenen Zug ebenfalls temporaere Werte gesetzt haben.
        alleExemplare.values.forEach {
            it.temporaererAngriff = 0
            it.temporaereVerteidigung = 0
            it.temporaereSchluesselwoerter.clear()
        }

        while (zustand.hand.size > balance.maximaleHandkarten) {
            val abgeworfen = zustand.hand.removeAt(zustand.hand.lastIndex)
            abgeworfen.zone = Zone.FRIEDHOF
            zustand.friedhof.add(abgeworfen)
            melde(Ereignis.Hinweis("${zustand.name} wirft „${abgeworfen.karte.name}“ ab (Handkartenlimit)."))
        }

        amZug = amZug.gegner
        zugBeginnen()
    }

    // ------------------------------------------------------------ Ziehen etc.

    internal fun zieheKarte(seite: Spielerseite, stillschweigend: Boolean = false): KartenExemplar? {
        val zustand = zustand(seite)
        val karte = zustand.deck.removeFirstOrNull()
        if (karte == null) {
            beende(Duellergebnis.Sieg(seite.gegner, "${zustand.name} kann keine Karte mehr ziehen"))
            return null
        }
        karte.zone = Zone.HAND
        zustand.hand.add(karte)
        if (!stillschweigend) melde(Ereignis.KarteGezogen(seite, karte.karte.name))
        return karte
    }

    internal fun aendereLebenspunkte(seite: Spielerseite, differenz: Int) {
        if (differenz == 0) return
        val zustand = zustand(seite)
        zustand.lebenspunkte = (zustand.lebenspunkte + differenz).coerceAtLeast(0)
        melde(Ereignis.LebenspunkteGeaendert(seite, differenz, zustand.lebenspunkte))
        if (zustand.lebenspunkte <= 0) {
            beende(Duellergebnis.Sieg(seite.gegner, "${zustand.name} hat keine Lebenspunkte mehr"))
        }
    }

    /**
     * Ein Spieler gibt auf.
     *
     * Eigener Einstiegspunkt statt eines oeffentlichen [beende]: So kann von
     * aussen nur genau dieser eine Ausgang erzwungen werden, nicht ein
     * beliebiges Ergebnis. Der Online-Server braucht das bei Aufgabe und bei
     * endgueltigem Verbindungsabbruch.
     */
    fun aufgeben(seite: Spielerseite) {
        if (istBeendet) return
        beende(Duellergebnis.Sieg(seite.gegner, "${zustand(seite).name} hat aufgegeben"))
    }

    internal fun beende(neuesErgebnis: Duellergebnis) {
        if (ergebnis != null) return
        ergebnis = neuesErgebnis
        offeneFallenentscheidung = null
        schwebenderAngriff = null
        schwebendeBeschwoerungId = null
        when (neuesErgebnis) {
            is Duellergebnis.Sieg -> melde(Ereignis.DuellBeendet(neuesErgebnis.sieger, neuesErgebnis.grund))
            is Duellergebnis.Unentschieden -> melde(Ereignis.DuellBeendet(null, neuesErgebnis.grund))
        }
    }

    internal fun melde(ereignis: Ereignis) {
        protokollIntern.add(ereignis)
    }

    // ------------------------------------------------------- Aktionseinstieg

    /**
     * Fuehrt eine Aktion aus, wenn sie erlaubt ist.
     *
     * Gibt bei Ablehnung eine erklaerende Meldung zurueck; der Zustand bleibt
     * dann garantiert unveraendert.
     */
    fun anwenden(seite: Spielerseite, aktion: Aktion): Aktionsergebnis {
        if (istBeendet) return Aktionsergebnis.Abgelehnt("Das Duell ist bereits entschieden.")

        val ereignisseVorher = protokollIntern.size

        val offene = offeneFallenentscheidung
        if (offene != null) {
            if (seite != offene.reagierenderSpieler) {
                return Aktionsergebnis.Abgelehnt("Es wird auf die Fallenentscheidung des Gegners gewartet.")
            }
            return when (aktion) {
                is Aktion.FalleAktivieren -> {
                    if (aktion.exemplarId !in offene.moeglicheFallenIds) {
                        Aktionsergebnis.Abgelehnt("Diese Falle kann jetzt nicht aktiviert werden.")
                    } else {
                        fallenentscheidungAufloesen(aktion.exemplarId)
                        Aktionsergebnis.Angenommen(protokollIntern.drop(ereignisseVorher))
                    }
                }
                Aktion.FallenPassen -> {
                    fallenentscheidungAufloesen(null)
                    Aktionsergebnis.Angenommen(protokollIntern.drop(ereignisseVorher))
                }
                else -> Aktionsergebnis.Abgelehnt("Zuerst muss ueber die Falle entschieden werden.")
            }
        }

        if (seite != amZug) return Aktionsergebnis.Abgelehnt("Du bist nicht am Zug.")

        val ablehnung = ausfuehren(seite, aktion)
        return if (ablehnung != null) {
            Aktionsergebnis.Abgelehnt(ablehnung)
        } else {
            Aktionsergebnis.Angenommen(protokollIntern.drop(ereignisseVorher))
        }
    }

    /** Gibt bei Ablehnung den Grund zurueck, sonst null. */
    private fun ausfuehren(seite: Spielerseite, aktion: Aktion): String? = when (aktion) {
        is Aktion.MonsterBeschwoeren -> monsterBeschwoeren(seite, aktion)
        is Aktion.MonsterSetzen -> monsterSetzen(seite, aktion)
        is Aktion.Verschmelzen -> verschmelzen(seite, aktion)
        is Aktion.RitualBeschwoeren -> ritualBeschwoeren(seite, aktion)
        is Aktion.ZauberSpielen -> zauberSpielen(seite, aktion)
        is Aktion.FeldzauberSpielen -> feldzauberSpielen(seite, aktion)
        is Aktion.FalleSetzen -> falleSetzen(seite, aktion)
        is Aktion.PositionWechseln -> positionWechseln(seite, aktion)
        is Aktion.Angreifen -> angriffErklaeren(seite, aktion)
        Aktion.PhaseWeiter -> phaseWeiter()
        Aktion.ZugBeenden -> { zugBeenden(); null }
        is Aktion.FalleAktivieren, Aktion.FallenPassen ->
            "Gerade steht keine Fallenentscheidung an."
    }

    private fun phaseWeiter(): String? {
        when (phase) {
            Phase.ZIEHPHASE -> phase = Phase.HAUPTPHASE_1
            Phase.HAUPTPHASE_1 -> phase = Phase.KAMPFPHASE
            Phase.KAMPFPHASE -> phase = Phase.HAUPTPHASE_2
            Phase.HAUPTPHASE_2 -> { zugBeenden(); return null }
            Phase.ENDPHASE -> { zugBeenden(); return null }
        }
        melde(Ereignis.PhaseGewechselt(amZug, phase.anzeigename))
        return null
    }

    // -------------------------------------------------------- Beschwoerungen

    private fun handkarte(seite: Spielerseite, id: Int): KartenExemplar? =
        zustand(seite).hand.firstOrNull { it.exemplarId == id }

    /** Aetherkosten nach Abzug aller Verbilligungen. */
    fun effektiveKosten(seite: Spielerseite, karte: Karte): Int {
        var kosten = karte.kosten
        if (karte is Karte.Monster) {
            aktiveDauerwirkungen(seite)
                .filterIsInstance<Dauerwirkung.BeschwoerungVerbilligen>()
                .filter { it.nurFraktion == null || it.nurFraktion == karte.fraktion }
                .forEach { kosten -= it.betrag }
        }
        return kosten.coerceAtLeast(0)
    }

    private fun monsterBeschwoeren(seite: Spielerseite, aktion: Aktion.MonsterBeschwoeren): String? {
        if (!phase.istHauptphase) return "Monster koennen nur in einer Hauptphase beschworen werden."
        val zustand = zustand(seite)
        val exemplar = handkarte(seite, aktion.handExemplarId)
            ?: return "Diese Karte liegt nicht auf deiner Hand."
        val monster = exemplar.monster ?: return "„${exemplar.karte.name}“ ist kein Monster."
        if (monster.beschwoerungsart == Beschwoerungsart.VERSCHMELZUNG) {
            return "Verschmelzungsmonster werden aus dem Aetherdeck beschworen."
        }
        if (monster.beschwoerungsart == Beschwoerungsart.RITUAL) {
            return "„${monster.name}“ braucht den zugehoerigen Ritualzauber."
        }
        if (monster.beschwoerungsart == Beschwoerungsart.KEINE) {
            return "„${monster.name}“ kann nicht regulaer beschworen werden."
        }
        if (aktion.position == Kampfposition.VERDECKT) {
            return "Zum verdeckten Setzen dient die Aktion „Monster setzen“."
        }

        val kosten = effektiveKosten(seite, monster)
        if (zustand.aether < kosten) return "Nicht genug Aether: $kosten noetig, ${zustand.aether} vorhanden."

        // Opfer zuerst pruefen, dann die Zone -- sonst koennte eine an sich
        // gueltige Opferbeschwoerung an einem vollen Feld scheitern, obwohl die
        // Opfer selbst gerade Platz schaffen.
        val opfer = mutableListOf<KartenExemplar>()
        if (monster.beschwoerungsart == Beschwoerungsart.OPFER) {
            for (id in aktion.opferIds) {
                val kandidat = zustand.monsterAufDemFeld.firstOrNull { it.exemplarId == id }
                    ?: return "Ein gewaehltes Opfer liegt nicht in deiner Monsterzone."
                if (kandidat in opfer) return "Ein Monster kann nur einmal geopfert werden."
                opfer += kandidat
            }
            val summe = opfer.sumOf { it.monster?.stufe ?: 0 }
            if (summe < monster.geforderteOpfersumme) {
                return "„${monster.name}“ verlangt Opfer mit Stufensumme ${monster.geforderteOpfersumme}, " +
                    "gewaehlt wurden nur $summe."
            }
        } else if (aktion.opferIds.isNotEmpty()) {
            return "„${monster.name}“ verlangt keine Opfer."
        }

        val freieZonenNachOpfer = zustand.monsterzone.count { it == null } + opfer.size
        if (freieZonenNachOpfer == 0) return "Deine Monsterzone ist voll."

        // Ab hier ist die Aktion gueltig; jetzt darf der Zustand veraendert werden.
        zustand.aether -= kosten
        opfer.forEach { aufDenFriedhof(it, durchKampf = false, ausloeseEffekte = false) }
        zustand.hand.remove(exemplar)
        val platz = zustand.freieMonsterzone!!
        exemplar.zone = Zone.MONSTERZONE
        exemplar.position = aktion.position
        exemplar.aufDasFeldInRunde = runde
        exemplar.angriffeInDieserRunde = 0
        zustand.monsterzone[platz] = exemplar

        melde(
            Ereignis.MonsterBeschworen(
                seite,
                monster.name,
                exemplar.exemplarId,
                if (monster.beschwoerungsart == Beschwoerungsart.OPFER) "Opferbeschwoerung" else "Normalbeschwoerung",
                verdeckt = false,
            ),
        )
        beschwoerungAbschliessen(exemplar, aktion.zielExemplarId)
        return null
    }

    private fun monsterSetzen(seite: Spielerseite, aktion: Aktion.MonsterSetzen): String? {
        if (!phase.istHauptphase) return "Monster koennen nur in einer Hauptphase gesetzt werden."
        val zustand = zustand(seite)
        val exemplar = handkarte(seite, aktion.handExemplarId)
            ?: return "Diese Karte liegt nicht auf deiner Hand."
        val monster = exemplar.monster ?: return "„${exemplar.karte.name}“ ist kein Monster."
        if (monster.beschwoerungsart != Beschwoerungsart.NORMAL) {
            return "Nur normal beschwoerbare Monster koennen verdeckt gesetzt werden."
        }
        val kosten = effektiveKosten(seite, monster)
        if (zustand.aether < kosten) return "Nicht genug Aether: $kosten noetig, ${zustand.aether} vorhanden."
        val platz = zustand.freieMonsterzone ?: return "Deine Monsterzone ist voll."

        zustand.aether -= kosten
        zustand.hand.remove(exemplar)
        exemplar.zone = Zone.MONSTERZONE
        exemplar.position = Kampfposition.VERDECKT
        exemplar.aufDasFeldInRunde = runde
        exemplar.angriffeInDieserRunde = 0
        zustand.monsterzone[platz] = exemplar
        melde(
            Ereignis.MonsterBeschworen(seite, monster.name, exemplar.exemplarId, "Setzen", verdeckt = true),
        )
        // Verdecktes Setzen ist keine Beschwoerung im Sinne der Fallen -- es
        // loest weder gegnerische Beschwoerungsfallen noch eigene Effekte aus.
        return null
    }

    private fun verschmelzen(seite: Spielerseite, aktion: Aktion.Verschmelzen): String? {
        if (!phase.istHauptphase) return "Verschmelzungen sind nur in einer Hauptphase moeglich."
        val zustand = zustand(seite)
        val exemplar = zustand.aetherdeck.firstOrNull { it.exemplarId == aktion.aetherdeckExemplarId }
            ?: return "Diese Karte liegt nicht in deinem Aetherdeck."
        val monster = exemplar.monster ?: return "„${exemplar.karte.name}“ ist kein Monster."
        if (monster.beschwoerungsart != Beschwoerungsart.VERSCHMELZUNG) {
            return "„${monster.name}“ ist kein Verschmelzungsmonster."
        }

        val kosten = effektiveKosten(seite, monster)
        if (zustand.aether < kosten) return "Nicht genug Aether: $kosten noetig, ${zustand.aether} vorhanden."

        val material = mutableListOf<KartenExemplar>()
        for (id in aktion.materialIds) {
            val kandidat = zustand.monsterAufDemFeld.firstOrNull { it.exemplarId == id }
                ?: return "Ein Material liegt nicht offen in deiner Monsterzone."
            if (kandidat.position.istVerdeckt) return "Verdeckte Monster koennen nicht als Material dienen."
            if (kandidat in material) return "Ein Monster kann nur einmal als Material dienen."
            material += kandidat
        }
        val benoetigt = monster.materialien.toMutableList()
        for (kandidat in material) {
            if (!benoetigt.remove(kandidat.karte.id)) {
                return "„${kandidat.karte.name}“ ist kein Material fuer „${monster.name}“."
            }
        }
        if (benoetigt.isNotEmpty()) {
            val fehlend = benoetigt.mapNotNull { katalog[it]?.name ?: it }.joinToString(", ")
            return "Es fehlen noch Materialien: $fehlend."
        }

        zustand.aether -= kosten
        material.forEach { aufDenFriedhof(it, durchKampf = false, ausloeseEffekte = false) }
        zustand.aetherdeck.remove(exemplar)
        val platz = zustand.freieMonsterzone
            ?: return "Deine Monsterzone ist voll.".also {
                // Kann nicht eintreten: die Materialien haben gerade Platz gemacht.
            }
        exemplar.zone = Zone.MONSTERZONE
        exemplar.position = aktion.position.takeUnless { it.istVerdeckt } ?: Kampfposition.ANGRIFF
        exemplar.aufDasFeldInRunde = runde
        exemplar.angriffeInDieserRunde = 0
        zustand.monsterzone[platz] = exemplar
        melde(
            Ereignis.MonsterBeschworen(seite, monster.name, exemplar.exemplarId, "Verschmelzung", verdeckt = false),
        )
        beschwoerungAbschliessen(exemplar, null)
        return null
    }

    private fun ritualBeschwoeren(seite: Spielerseite, aktion: Aktion.RitualBeschwoeren): String? {
        if (!phase.istHauptphase) return "Rituale sind nur in einer Hauptphase moeglich."
        val zustand = zustand(seite)
        val zauberExemplar = handkarte(seite, aktion.zauberHandExemplarId)
            ?: return "Der Ritualzauber liegt nicht auf deiner Hand."
        val zauber = zauberExemplar.karte as? Karte.Zauber
            ?: return "„${zauberExemplar.karte.name}“ ist kein Zauber."
        if (zauber.zauberart != Zauberart.RITUAL) return "„${zauber.name}“ ist kein Ritualzauber."

        val monsterExemplar = handkarte(seite, aktion.monsterHandExemplarId)
            ?: return "Das Ritualmonster liegt nicht auf deiner Hand."
        val monster = monsterExemplar.monster ?: return "„${monsterExemplar.karte.name}“ ist kein Monster."
        if (monster.beschwoerungsart != Beschwoerungsart.RITUAL) return "„${monster.name}“ ist kein Ritualmonster."
        if (zauber.ritualmonsterId != null && zauber.ritualmonsterId != monster.id) {
            return "„${zauber.name}“ beschwoert nur „${katalog[zauber.ritualmonsterId]?.name ?: zauber.ritualmonsterId}“."
        }

        val kosten = effektiveKosten(seite, zauber)
        if (zustand.aether < kosten) return "Nicht genug Aether: $kosten noetig, ${zustand.aether} vorhanden."

        // Opfer duerfen vom Feld oder aus der Hand kommen -- das macht Rituale
        // auch dann spielbar, wenn das eigene Feld leergeraeumt wurde.
        val opfer = mutableListOf<KartenExemplar>()
        for (id in aktion.opferIds) {
            val kandidat = zustand.monsterAufDemFeld.firstOrNull { it.exemplarId == id }
                ?: zustand.hand.firstOrNull { it.exemplarId == id && it.monster != null }
                ?: return "Ein gewaehltes Opfer liegt weder auf deinem Feld noch auf deiner Hand."
            if (kandidat.exemplarId == monsterExemplar.exemplarId) {
                return "Das Ritualmonster kann sich nicht selbst opfern."
            }
            if (kandidat in opfer) return "Ein Monster kann nur einmal geopfert werden."
            opfer += kandidat
        }
        val summe = opfer.sumOf { it.monster?.stufe ?: 0 }
        if (summe < monster.ritualStufensumme) {
            return "„${monster.name}“ verlangt Opfer mit Stufensumme ${monster.ritualStufensumme}, " +
                "gewaehlt wurden nur $summe."
        }

        val zonenNachOpfer = zustand.monsterzone.count { it == null } +
            opfer.count { it.zone == Zone.MONSTERZONE }
        if (zonenNachOpfer == 0) return "Deine Monsterzone ist voll."

        zustand.aether -= kosten
        opfer.forEach { opfermonster ->
            if (opfermonster.zone == Zone.HAND) {
                zustand.hand.remove(opfermonster)
                opfermonster.zone = Zone.FRIEDHOF
                zustand.friedhof.add(opfermonster)
            } else {
                aufDenFriedhof(opfermonster, durchKampf = false, ausloeseEffekte = false)
            }
        }
        zustand.hand.remove(zauberExemplar)
        zauberExemplar.zone = Zone.FRIEDHOF
        zustand.friedhof.add(zauberExemplar)

        zustand.hand.remove(monsterExemplar)
        val platz = zustand.freieMonsterzone!!
        monsterExemplar.zone = Zone.MONSTERZONE
        monsterExemplar.position = aktion.position.takeUnless { it.istVerdeckt } ?: Kampfposition.ANGRIFF
        monsterExemplar.aufDasFeldInRunde = runde
        monsterExemplar.angriffeInDieserRunde = 0
        zustand.monsterzone[platz] = monsterExemplar

        melde(Ereignis.KarteAktiviert(seite, zauber.name, zauberExemplar.exemplarId))
        melde(
            Ereignis.MonsterBeschworen(seite, monster.name, monsterExemplar.exemplarId, "Sigillbeschwoerung", verdeckt = false),
        )
        beschwoerungAbschliessen(monsterExemplar, null)
        return null
    }

    /**
     * Gemeinsamer Abschluss aller offenen Beschwoerungen: erst bekommt der
     * Gegner die Gelegenheit, mit einer Falle einzugreifen, danach wirkt der
     * eigene Beschwoerungseffekt. Diese Reihenfolge ist der Grund, warum
     * Beschwoerungen nicht sofort abgeschlossen werden koennen.
     */
    internal fun beschwoerungAbschliessen(exemplar: KartenExemplar, gewaehltesZiel: Int?) {
        val fallen = ausloesbareFallen(exemplar.besitzer.gegner) { falle ->
            val ausloeser = (falle.karte as Karte.Falle).ausloeser
            ausloeser is Ausloeser.BeiGegnerischerBeschwoerung &&
                (
                    ausloeser.zusatzbedingung == null ||
                        pruefeBedingung(
                            ausloeser.zusatzbedingung,
                            Effektkontext(falle, falle.besitzer, ausloeserMonsterId = exemplar.exemplarId),
                        )
                    )
        }

        if (fallen.isNotEmpty()) {
            schwebendeBeschwoerungId = exemplar.exemplarId
            schwebendesZiel = gewaehltesZiel
            offeneFallenentscheidung = Fallenentscheidung(
                reagierenderSpieler = exemplar.besitzer.gegner,
                moeglicheFallenIds = fallen.map { it.exemplarId },
                anlass = Fallenanlass.Beschwoerung(exemplar.exemplarId),
            )
            return
        }
        beschwoerungseffektAusloesen(exemplar, gewaehltesZiel)
    }

    internal var schwebendesZiel: Int? = null

    internal fun beschwoerungseffektAusloesen(exemplar: KartenExemplar, gewaehltesZiel: Int?) {
        val monster = exemplar.monster ?: return
        if (exemplar.zone != Zone.MONSTERZONE) return
        if (monster.ausloeser == Ausloeser.BeiBeschwoerung && monster.effekt != null) {
            melde(Ereignis.KarteAktiviert(exemplar.besitzer, monster.name, exemplar.exemplarId))
            loeseEffektAuf(
                monster.effekt,
                Effektkontext(exemplar, exemplar.besitzer, gewaehltesZielId = gewaehltesZiel),
            )
        }
    }

    // ----------------------------------------------------- Zauber und Fallen

    private fun zauberSpielen(seite: Spielerseite, aktion: Aktion.ZauberSpielen): String? {
        if (!phase.istHauptphase) return "Zauber koennen nur in einer Hauptphase gespielt werden."
        val zustand = zustand(seite)
        val exemplar = handkarte(seite, aktion.handExemplarId)
            ?: return "Diese Karte liegt nicht auf deiner Hand."
        val zauber = exemplar.karte as? Karte.Zauber ?: return "„${exemplar.karte.name}“ ist kein Zauber."
        if (zauber.zauberart == Zauberart.RITUAL) {
            return "Ritualzauber werden ueber die Ritualbeschwoerung gespielt."
        }
        val kosten = effektiveKosten(seite, zauber)
        if (zustand.aether < kosten) return "Nicht genug Aether: $kosten noetig, ${zustand.aether} vorhanden."

        val platz = if (zauber.zauberart == Zauberart.DAUER) {
            zustand.freieZauberFallenZone ?: return "Deine Zauber-/Fallenzone ist voll."
        } else {
            null
        }

        val fehler = pruefeZielwahl(seite, zauber.effekt, aktion.zielExemplarId)
        if (fehler != null) return fehler

        zustand.aether -= kosten
        zustand.hand.remove(exemplar)
        melde(Ereignis.KarteAktiviert(seite, zauber.name, exemplar.exemplarId))

        if (platz != null) {
            exemplar.zone = Zone.ZAUBER_FALLEN_ZONE
            exemplar.istAufgedeckt = true
            exemplar.aufDasFeldInRunde = runde
            zustand.zauberFallenZone[platz] = exemplar
        } else {
            exemplar.zone = Zone.FRIEDHOF
            zustand.friedhof.add(exemplar)
        }
        zauber.effekt?.let {
            loeseEffektAuf(it, Effektkontext(exemplar, seite, gewaehltesZielId = aktion.zielExemplarId))
        }
        return null
    }

    private fun feldzauberSpielen(seite: Spielerseite, aktion: Aktion.FeldzauberSpielen): String? {
        if (!phase.istHauptphase) return "Feldzauber koennen nur in einer Hauptphase gespielt werden."
        val zustand = zustand(seite)
        val exemplar = handkarte(seite, aktion.handExemplarId)
            ?: return "Diese Karte liegt nicht auf deiner Hand."
        val feldzauber = exemplar.karte as? Karte.Feldzauber
            ?: return "„${exemplar.karte.name}“ ist kein Feldzauber."
        val kosten = effektiveKosten(seite, feldzauber)
        if (zustand.aether < kosten) return "Nicht genug Aether: $kosten noetig, ${zustand.aether} vorhanden."

        zustand.aether -= kosten
        zustand.hand.remove(exemplar)

        zustand.feldzauber?.let { alt ->
            alt.zone = Zone.FRIEDHOF
            alt.istAufgedeckt = false
            zustand.friedhof.add(alt)
            melde(Ereignis.Hinweis("„${alt.karte.name}“ weicht „${feldzauber.name}“."))
        }

        exemplar.zone = Zone.FELDZONE
        exemplar.istAufgedeckt = true
        exemplar.aufDasFeldInRunde = runde
        zustand.feldzauber = exemplar
        melde(Ereignis.KarteAktiviert(seite, feldzauber.name, exemplar.exemplarId))
        feldzauber.effektBeimAktivieren?.let {
            loeseEffektAuf(it, Effektkontext(exemplar, seite))
        }
        return null
    }

    private fun falleSetzen(seite: Spielerseite, aktion: Aktion.FalleSetzen): String? {
        if (!phase.istHauptphase) return "Fallen koennen nur in einer Hauptphase gesetzt werden."
        val zustand = zustand(seite)
        val exemplar = handkarte(seite, aktion.handExemplarId)
            ?: return "Diese Karte liegt nicht auf deiner Hand."
        val falle = exemplar.karte as? Karte.Falle ?: return "„${exemplar.karte.name}“ ist keine Falle."
        val kosten = effektiveKosten(seite, falle)
        // Fallen kosten beim Setzen, die spaetere Aktivierung ist kostenlos.
        // Andernfalls waeren sie kaum spielbar: im gegnerischen Zug steht dem
        // reagierenden Spieler kein frischer Aether zur Verfuegung.
        if (zustand.aether < kosten) return "Nicht genug Aether: $kosten noetig, ${zustand.aether} vorhanden."
        val platz = zustand.freieZauberFallenZone ?: return "Deine Zauber-/Fallenzone ist voll."

        zustand.aether -= kosten
        zustand.hand.remove(exemplar)
        exemplar.zone = Zone.ZAUBER_FALLEN_ZONE
        exemplar.istAufgedeckt = false
        exemplar.gesetztInRunde = runde
        exemplar.aufDasFeldInRunde = runde
        zustand.zauberFallenZone[platz] = exemplar
        melde(Ereignis.Hinweis("${zustand.name} setzt eine Karte verdeckt."))
        return null
    }

    private fun positionWechseln(seite: Spielerseite, aktion: Aktion.PositionWechseln): String? {
        if (!phase.istHauptphase) return "Die Position kann nur in einer Hauptphase gewechselt werden."
        val zustand = zustand(seite)
        val exemplar = zustand.monsterAufDemFeld.firstOrNull { it.exemplarId == aktion.exemplarId }
            ?: return "Dieses Monster liegt nicht in deiner Monsterzone."
        if (aktion.position == Kampfposition.VERDECKT) return "Ein Monster kann nicht verdeckt werden."
        if (exemplar.aufDasFeldInRunde == runde) {
            return "„${exemplar.karte.name}“ kam gerade erst auf das Feld."
        }
        if (exemplar.angriffeInDieserRunde > 0) {
            return "„${exemplar.karte.name}“ hat in dieser Runde bereits angegriffen."
        }
        if (exemplar.position == aktion.position) return "Das Monster liegt bereits so."

        val warVerdeckt = exemplar.position.istVerdeckt
        exemplar.position = aktion.position
        // Ein Positionswechsel gilt fuer diese Runde als Handlung des Monsters.
        exemplar.aufDasFeldInRunde = runde
        if (warVerdeckt) {
            melde(Ereignis.MonsterAufgedeckt(seite, exemplar.karte.name, exemplar.exemplarId))
            wendeeffektAusloesen(exemplar)
        }
        return null
    }

    internal fun wendeeffektAusloesen(exemplar: KartenExemplar) {
        val monster = exemplar.monster ?: return
        if (monster.ausloeser == Ausloeser.BeimAufdecken && monster.effekt != null) {
            melde(Ereignis.KarteAktiviert(exemplar.besitzer, monster.name, exemplar.exemplarId))
            loeseEffektAuf(monster.effekt, Effektkontext(exemplar, exemplar.besitzer))
        }
    }

    // ------------------------------------------------------------- Friedhof

    /**
     * Bringt eine Feldkarte auf den Friedhof.
     *
     * [ausloeseEffekte] steuert, ob Zerstoerungseffekte und Wiederkehr greifen:
     * beim Opfern und beim Verschmelzen verlassen Monster das Feld freiwillig
     * und sollen ihre Zerstoerungseffekte nicht ausloesen.
     */
    internal fun aufDenFriedhof(
        exemplar: KartenExemplar,
        durchKampf: Boolean,
        ausloeseEffekte: Boolean = true,
    ) {
        val zustand = zustand(exemplar.besitzer)
        when (exemplar.zone) {
            Zone.MONSTERZONE -> zustand.monsterzone.indexOfFirst { it === exemplar }
                .takeIf { it >= 0 }?.let { zustand.monsterzone[it] = null }
            Zone.ZAUBER_FALLEN_ZONE -> zustand.zauberFallenZone.indexOfFirst { it === exemplar }
                .takeIf { it >= 0 }?.let { zustand.zauberFallenZone[it] = null }
            Zone.FELDZONE -> if (zustand.feldzauber === exemplar) zustand.feldzauber = null
            Zone.HAND -> zustand.hand.remove(exemplar)
            else -> Unit
        }

        val monster = exemplar.monster
        val effekt = monster?.effekt
        val loestAus = ausloeseEffekte && monster?.ausloeser == Ausloeser.BeiEigenerZerstoerung && effekt != null
        val kehrtWieder = ausloeseEffekte && durchKampf &&
            exemplar.hatSchluesselwort(Schluesselwort.WIEDERKEHR) && !exemplar.wiederkehrVerbraucht

        exemplar.feldzustandZuruecksetzen()

        if (monster?.istToken == true) {
            exemplar.zone = Zone.VERBANNT
        } else {
            exemplar.zone = Zone.FRIEDHOF
            zustand.friedhof.add(exemplar)
        }

        if (loestAus) {
            melde(Ereignis.KarteAktiviert(exemplar.besitzer, exemplar.karte.name, exemplar.exemplarId))
            loeseEffektAuf(effekt!!, Effektkontext(exemplar, exemplar.besitzer))
        }
        if (kehrtWieder) {
            zustand.wiederkehrWartend.add(exemplar)
        }
    }

    internal fun zerstoere(exemplar: KartenExemplar, durchKampf: Boolean) {
        if (exemplar.zone != Zone.MONSTERZONE &&
            exemplar.zone != Zone.ZAUBER_FALLEN_ZONE &&
            exemplar.zone != Zone.FELDZONE
        ) {
            return
        }
        if (durchKampf && exemplar.hatSchluesselwort(Schluesselwort.UNZERSTOERBAR_IM_KAMPF)) {
            melde(Ereignis.Hinweis("„${exemplar.karte.name}“ ist kampffest und ueberlebt."))
            return
        }
        melde(Ereignis.KarteZerstoert(exemplar.besitzer, exemplar.karte.name, exemplar.exemplarId))
        aufDenFriedhof(exemplar, durchKampf = durchKampf)
    }
}
