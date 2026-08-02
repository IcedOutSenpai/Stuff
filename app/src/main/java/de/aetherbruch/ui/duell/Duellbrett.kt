package de.aetherbruch.ui.duell

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.aetherbruch.engine.Aktion
import de.aetherbruch.engine.Duellsicht
import de.aetherbruch.engine.Kartensicht
import de.aetherbruch.engine.Spielersicht
import de.aetherbruch.model.Balance
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Kampfposition
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Phase
import de.aetherbruch.ui.komponenten.Aetherperle
import de.aetherbruch.ui.komponenten.Fortschrittsbalken
import de.aetherbruch.ui.komponenten.KARTEN_SEITENVERHAELTNIS
import de.aetherbruch.ui.komponenten.Kartenansicht
import de.aetherbruch.ui.komponenten.Kartendetail
import de.aetherbruch.ui.komponenten.Kennzahl
import de.aetherbruch.ui.komponenten.Kleinknopf
import de.aetherbruch.ui.komponenten.Sigillknopf
import de.aetherbruch.ui.komponenten.VerdeckteKarte
import de.aetherbruch.ui.theme.Farben

/**
 * Das Duellbrett -- gemeinsame Oberflaeche fuer KI- und Online-Duelle.
 *
 * Es kennt keine Regeln und keinen Gegner, sondern nur eine [Duellsicht] und
 * eine Liste erlaubter Aktionen. Dadurch koennen beide Spielarten dieselbe
 * Ansicht benutzen, obwohl im einen Fall die Engine im selben Prozess laeuft
 * und im anderen auf einem Server.
 *
 * Aufbau von oben nach unten: gegnerische Leiste, gegnerisches Feld, eigenes
 * Feld, eigene Hand, Steuerleiste. Alles, was man anfassen muss, liegt unten,
 * wo der Daumen ist.
 */
@Composable
fun Duellbrett(
    sicht: Duellsicht,
    auswahl: Brettauswahl,
    erlaubteAktionen: List<Aktion>,
    gegnerHandelt: Boolean,
    meldung: String?,
    aufMeldungSchliessen: () -> Unit,
    aufAktion: (Aktion) -> Unit,
    aufVerlassen: () -> Unit,
) {
    val balance = Balance.STANDARD
    var detailkarte by remember { mutableStateOf<Karte?>(null) }

    /**
     * Ist eine Handkarte gewaehlt, die ein Ziel verlangt, so waehlt ein Tippen
     * auf ein Monster genau dieses Ziel. Ohne diesen Weg waeren Karten wie
     * „Zaesur“ oder „Brandopfer“ ueberhaupt nicht spielbar -- ihre Aktion
     * existiert nur zusammen mit einem Ziel.
     */
    fun zielaktionFuer(zielExemplarId: Int): Aktion? {
        val handkarte = auswahl.handkarte ?: return null
        return erlaubteAktionen.firstOrNull { aktion ->
            when (aktion) {
                is Aktion.ZauberSpielen ->
                    aktion.handExemplarId == handkarte && aktion.zielExemplarId == zielExemplarId
                is Aktion.MonsterBeschwoeren ->
                    aktion.handExemplarId == handkarte && aktion.zielExemplarId == zielExemplarId
                else -> false
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Farben.Tiefschwarz)) {
        Column(Modifier.fillMaxSize()) {

            Spielerleiste(sicht.gegner, balance, istAmZug = sicht.amZug == sicht.gegner.seite)

            Monsterreihe(
                zone = sicht.gegner.monsterzone,
                eigenes = false,
                hervorgehoben = emptyList(),
                zielbar = auswahl.angreifer != null,
                aufKarte = { karte ->
                    val angreifer = auswahl.angreifer
                    val zielaktion = zielaktionFuer(karte.exemplarId)
                    when {
                        angreifer != null -> {
                            aufAktion(Aktion.Angreifen(angreifer, karte.exemplarId))
                            auswahl.zuruecksetzen()
                        }
                        zielaktion != null -> {
                            auswahl.zuruecksetzen()
                            aufAktion(zielaktion)
                        }
                        else -> karte.karte?.let { detailkarte = it }
                    }
                },
            )

            ZauberFallenReihe(sicht.gegner) { it.karte?.let { k -> detailkarte = k } }

            Mittelband(
                phase = sicht.phase,
                runde = sicht.runde,
                spielerAmZug = sicht.amZug == sicht.ich.seite,
                gegnerHandelt = gegnerHandelt,
                eigenerFeldzauber = sicht.ich.feldzauber,
                gegnerFeldzauber = sicht.gegner.feldzauber,
                aufFeldzauber = { it.karte?.let { k -> detailkarte = k } },
            )

            ZauberFallenReihe(sicht.ich) { it.karte?.let { k -> detailkarte = k } }

            Monsterreihe(
                zone = sicht.ich.monsterzone,
                eigenes = true,
                hervorgehoben = listOfNotNull(auswahl.angreifer) + (auswahl.opfer?.gewaehlt ?: emptyList()),
                zielbar = auswahl.opfer != null,
                aufKarte = { karte ->
                    val zielaktion = zielaktionFuer(karte.exemplarId)
                    when {
                        auswahl.opfer != null -> {
                            val stufe = (karte.karte as? Karte.Monster)?.stufe ?: 0
                            auswahl.opferUmschalten(karte.exemplarId, stufe)
                        }
                        zielaktion != null -> {
                            auswahl.zuruecksetzen()
                            aufAktion(zielaktion)
                        }
                        sicht.phase == Phase.KAMPFPHASE && karte.kannAngreifen ->
                            auswahl.angreiferUmschalten(karte.exemplarId)
                        else -> karte.karte?.let { detailkarte = it }
                    }
                },
            )

            Spielerleiste(sicht.ich, balance, istAmZug = sicht.amZug == sicht.ich.seite)

            Handreihe(
                hand = sicht.ich.hand,
                ausgewaehlt = auswahl.handkarte,
                aufKarte = { auswahl.handkarteUmschalten(it.exemplarId) },
                aufDetail = { karte -> karte.karte?.let { detailkarte = it } },
            )

            Steuerleiste(
                sicht = sicht,
                auswahl = auswahl,
                aktionen = erlaubteAktionen,
                gegnerHandelt = gegnerHandelt,
                aufAktion = aufAktion,
            )
        }

        meldung?.let { text -> Hinweisbanner(text, aufMeldungSchliessen) }

        val entscheidung = sicht.offeneFallenentscheidung
        if (entscheidung != null && entscheidung.reagierenderSpieler == sicht.ich.seite) {
            Fallenabfrage(
                beschreibung = entscheidung.beschreibung,
                fallen = entscheidung.moeglicheFallenIds.mapNotNull { id ->
                    sicht.ich.zauberFallenZone.filterNotNull().firstOrNull { it.exemplarId == id }
                },
                aufAktivieren = { aufAktion(Aktion.FalleAktivieren(it)) },
                aufPassen = { aufAktion(Aktion.FallenPassen) },
            )
        }

        auswahl.opfer?.let { opferauswahl ->
            Opferleiste(
                auswahl = opferauswahl,
                aufAbbrechen = { auswahl.zuruecksetzen() },
                aufBestaetigen = {
                    aufAktion(
                        Aktion.MonsterBeschwoeren(
                            handExemplarId = opferauswahl.handExemplarId,
                            position = Kampfposition.ANGRIFF,
                            opferIds = opferauswahl.gewaehlt,
                        ),
                    )
                    auswahl.zuruecksetzen()
                },
            )
        }

        if (sicht.beendet) {
            Abschlussbildschirm(
                gewonnen = sicht.sieger?.let { it == sicht.eigeneSeite },
                grund = sicht.endgrund.orEmpty(),
                aufBeenden = aufVerlassen,
            )
        }
    }

    detailkarte?.let { karte ->
        Kartendetail(karte, aufSchliessen = { detailkarte = null })
    }
}

// ------------------------------------------------------------- Bausteine

@Composable
private fun Spielerleiste(spieler: Spielersicht, balance: Balance, istAmZug: Boolean) {
    val lebensanteil = spieler.lebenspunkte.toFloat() / balance.startLebenspunkte
    val animiert by animateFloatAsState(targetValue = lebensanteil, label = "leben")

    Row(
        Modifier
            .fillMaxWidth()
            .background(if (istAmZug) Farben.Schiefer else Farben.Nachtblau)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (istAmZug) {
                    Box(
                        Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(Farben.Sigillgold),
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Text(spieler.name, color = Farben.Knochenweiss, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${spieler.lebenspunkte} LP",
                    color = if (lebensanteil < 0.3f) Farben.Blutrot else Farben.Knochenweiss,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(3.dp))
            Fortschrittsbalken(
                anteil = animiert,
                farbe = when {
                    lebensanteil < 0.25f -> Farben.Blutrot
                    lebensanteil < 0.5f -> Color(0xFFD9A441)
                    else -> Farben.Giftgruen
                },
            )
        }

        Spacer(Modifier.width(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(spieler.maximalerAether.coerceAtMost(10)) { i ->
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (i < spieler.aether) Farben.Aetherblau else Farben.Aetherblau.copy(alpha = 0.22f),
                        ),
                )
            }
        }

        Spacer(Modifier.width(10.dp))
        Kennzahl("Deck", spieler.deckgroesse.toString())
        Spacer(Modifier.width(8.dp))
        Kennzahl("Hand", spieler.handgroesse.toString())
        Spacer(Modifier.width(8.dp))
        Kennzahl("Friedhof", spieler.friedhof.size.toString())
    }
}

@Composable
private fun Monsterreihe(
    zone: List<Kartensicht?>,
    eigenes: Boolean,
    hervorgehoben: List<Int>,
    zielbar: Boolean,
    aufKarte: (Kartensicht) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (eigenes) Farben.Nachtblau.copy(alpha = 0.4f) else Farben.Tiefschwarz)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        zone.forEach { karte ->
            Box(Modifier.weight(1f).aspectRatio(KARTEN_SEITENVERHAELTNIS)) {
                if (karte == null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, Farben.Schiefer, RoundedCornerShape(6.dp)),
                    )
                } else {
                    Feldkarte(
                        karte = karte,
                        hervorgehoben = karte.exemplarId in hervorgehoben,
                        zielbar = zielbar,
                        aufKlick = { aufKarte(karte) },
                    )
                }
            }
        }
    }
}

/**
 * Eine Karte auf dem Feld -- kompakter als die volle Kartenansicht. Auf fuenf
 * Zonen nebeneinander passt kein Kartentext, wohl aber die Kampfwerte, und die
 * sind das Einzige, was waehrend des Kampfes zaehlt.
 */
@Composable
private fun Feldkarte(
    karte: Kartensicht,
    hervorgehoben: Boolean,
    zielbar: Boolean,
    aufKlick: () -> Unit,
) {
    val rand = when {
        hervorgehoben -> Farben.Sigillgold
        zielbar -> Farben.Aetherblau
        karte.istWaechter -> Farben.Giftgruen
        else -> Color.Transparent
    }

    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(6.dp))
            .border(if (rand == Color.Transparent) 0.dp else 2.dp, rand, RoundedCornerShape(6.dp))
            .clickable(onClick = aufKlick),
    ) {
        val inhalt = karte.karte
        if (inhalt == null) {
            VerdeckteKarte(Modifier.fillMaxSize())
        } else {
            Kartenansicht(inhalt, Modifier.fillMaxSize(), kompakt = true)
        }

        // Eigene verdeckte Karten sieht man selbst, aber abgedunkelt -- so
        // bleibt erkennbar, was der Gegner nicht sehen kann.
        if (karte.verdeckt && inhalt != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.45f)),
            )
            Text(
                "verdeckt",
                color = Farben.Sigillgold,
                fontSize = 8.sp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp),
            )
        }

        if (karte.position == Kampfposition.VERTEIDIGUNG || karte.position == Kampfposition.VERDECKT) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF7FB4D9))
                    .padding(horizontal = 3.dp),
            ) {
                Text("VER", color = Farben.Tiefschwarz, fontSize = 7.sp, fontWeight = FontWeight.Bold)
            }
        }

        val angriff = karte.angriff
        val verteidigung = karte.verteidigung
        if (angriff != null && verteidigung != null) {
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 3.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("$angriff", color = Color(0xFFE0904F), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("$verteidigung", color = Color(0xFF7FB4D9), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (karte.kannAngreifen) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(2.dp)
                    .size(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Farben.Sigillgold),
            )
        }
    }
}

@Composable
private fun ZauberFallenReihe(spieler: Spielersicht, aufKarte: (Kartensicht) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        spieler.zauberFallenZone.forEach { karte ->
            Box(
                Modifier
                    .weight(1f)
                    .height(26.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        when {
                            karte == null -> Color.Transparent
                            karte.verdeckt -> Farben.SchieferHell
                            else -> Farben.Sigillgold.copy(alpha = 0.25f)
                        },
                    )
                    .border(
                        1.dp,
                        if (karte == null) Farben.Schiefer else Farben.Sigillgold.copy(alpha = 0.5f),
                        RoundedCornerShape(4.dp),
                    )
                    .clickable(enabled = karte != null) { karte?.let(aufKarte) },
                contentAlignment = Alignment.Center,
            ) {
                if (karte != null) {
                    Text(
                        text = karte.karte?.name ?: "verdeckt",
                        color = Farben.Knochenweiss,
                        fontSize = 7.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Mittelband(
    phase: Phase,
    runde: Int,
    spielerAmZug: Boolean,
    gegnerHandelt: Boolean,
    eigenerFeldzauber: Kartensicht?,
    gegnerFeldzauber: Kartensicht?,
    aufFeldzauber: (Kartensicht) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(listOf(Farben.Tiefschwarz, Farben.Nachtblau, Farben.Tiefschwarz)),
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Feldzauberplatz(gegnerFeldzauber, "Gegner", aufFeldzauber, Modifier.weight(1f))

        Column(Modifier.weight(1.4f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = when {
                    gegnerHandelt -> "Der Gegner zieht …"
                    spielerAmZug -> phase.anzeigename
                    else -> "Zug des Gegners"
                },
                color = if (spielerAmZug && !gegnerHandelt) Farben.Sigillgold else Farben.Gedaempft,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Text("Zug $runde", color = Farben.Gedaempft, fontSize = 9.sp)
        }

        Feldzauberplatz(eigenerFeldzauber, "Du", aufFeldzauber, Modifier.weight(1f))
    }
}

@Composable
private fun Feldzauberplatz(
    karte: Kartensicht?,
    beschriftung: String,
    aufKlick: (Kartensicht) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .height(30.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (karte == null) Color.Transparent else Farben.SchieferHell)
            .border(1.dp, Farben.Schiefer, RoundedCornerShape(5.dp))
            .clickable(enabled = karte != null) { karte?.let(aufKlick) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = karte?.karte?.name ?: "$beschriftung: kein Feldzauber",
            color = if (karte == null) Farben.Gedaempft.copy(alpha = 0.5f) else Farben.SigillgoldHell,
            fontSize = 8.sp,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 3.dp),
        )
    }
}

@Composable
private fun Handreihe(
    hand: List<Kartensicht>,
    ausgewaehlt: Int?,
    aufKarte: (Kartensicht) -> Unit,
    aufDetail: (Kartensicht) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(112.dp)
            .background(Farben.Tiefschwarz)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (hand.isEmpty()) {
            Text(
                "Deine Hand ist leer.",
                color = Farben.Gedaempft,
                fontSize = 11.sp,
                modifier = Modifier.padding(12.dp),
            )
        }
        hand.forEach { karte ->
            val inhalt = karte.karte ?: return@forEach
            val gewaehlt = karte.exemplarId == ausgewaehlt
            Box(Modifier.fillMaxHeight().padding(bottom = if (gewaehlt) 8.dp else 0.dp)) {
                Kartenansicht(
                    karte = inhalt,
                    kompakt = true,
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .border(
                            if (gewaehlt) 2.dp else 0.dp,
                            if (gewaehlt) Farben.Sigillgold else Color.Transparent,
                            RoundedCornerShape(8.dp),
                        )
                        .clickable { aufKarte(karte) },
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Farben.Schiefer.copy(alpha = 0.85f))
                        .clickable { aufDetail(karte) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("i", color = Farben.Knochenweiss, fontSize = 8.sp)
                }
            }
        }
    }
}

/**
 * Die Steuerleiste bietet genau die Aktionen an, die in [aktionen] stehen.
 *
 * Im KI-Duell ist das die echte Liste aus der Engine; online sind es
 * Kandidaten, ueber die der Server entscheidet. In beiden Faellen gibt es
 * keinen zweiten Ort, an dem Regeln nachgebildet wuerden.
 */
@Composable
private fun Steuerleiste(
    sicht: Duellsicht,
    auswahl: Brettauswahl,
    aktionen: List<Aktion>,
    gegnerHandelt: Boolean,
    aufAktion: (Aktion) -> Unit,
) {
    val amZug = sicht.amZug == sicht.eigeneSeite && !gegnerHandelt && !sicht.beendet
    val handkarte = sicht.ich.hand.firstOrNull { it.exemplarId == auswahl.handkarte }?.karte

    Column(
        Modifier.fillMaxWidth().background(Farben.Nachtblau).padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        if (handkarte != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Aetherperle(handkarte.kosten, klein = true)
                Spacer(Modifier.width(6.dp))
                Text(
                    handkarte.name,
                    color = Farben.Knochenweiss,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val gewaehlteHand = auswahl.handkarte
            if (gewaehlteHand != null && handkarte != null && amZug) {
                Handkartenaktionen(auswahl, aktionen, gewaehlteHand, handkarte, aufAktion)
            }

            if (auswahl.angreifer != null && amZug) {
                val direkt = aktionen.filterIsInstance<Aktion.Angreifen>().firstOrNull {
                    it.angreiferExemplarId == auswahl.angreifer && it.zielExemplarId == null
                }
                Kleinknopf("Direktangriff", aktiv = direkt != null) {
                    direkt?.let { aufAktion(it) }
                    auswahl.zuruecksetzen()
                }
                Kleinknopf("Abwaehlen") { auswahl.zuruecksetzen() }
            }

            if (amZug && aktionen.contains(Aktion.PhaseWeiter)) {
                Kleinknopf(
                    beschriftung = when (sicht.phase) {
                        Phase.HAUPTPHASE_1 -> "Zum Kampf"
                        Phase.KAMPFPHASE -> "Kampf beenden"
                        else -> "Weiter"
                    },
                    ausgewaehlt = true,
                ) {
                    auswahl.zuruecksetzen()
                    aufAktion(Aktion.PhaseWeiter)
                }
            }

            if (amZug && aktionen.contains(Aktion.ZugBeenden)) {
                Kleinknopf("Zug beenden") {
                    auswahl.zuruecksetzen()
                    aufAktion(Aktion.ZugBeenden)
                }
            }
        }

        if (!amZug && !sicht.beendet) {
            Text(
                "Warte, bis der Gegner fertig ist.",
                color = Farben.Gedaempft,
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun Handkartenaktionen(
    auswahl: Brettauswahl,
    aktionen: List<Aktion>,
    handExemplarId: Int,
    karte: Karte,
    aufAktion: (Aktion) -> Unit,
) {
    fun spiele(aktion: Aktion?) {
        if (aktion == null) return
        auswahl.zuruecksetzen()
        aufAktion(aktion)
    }

    when (karte) {
        is Karte.Monster -> when (karte.beschwoerungsart) {
            Beschwoerungsart.NORMAL -> {
                val beschwoerungen = aktionen.filterIsInstance<Aktion.MonsterBeschwoeren>()
                    .filter { it.handExemplarId == handExemplarId }
                val angriff = beschwoerungen.firstOrNull { it.position == Kampfposition.ANGRIFF }
                val verteidigung = beschwoerungen.firstOrNull { it.position == Kampfposition.VERTEIDIGUNG }
                val setzen = aktionen.filterIsInstance<Aktion.MonsterSetzen>()
                    .firstOrNull { it.handExemplarId == handExemplarId }
                val brauchtZiel = beschwoerungen.count { it.zielExemplarId != null } > 1

                if (brauchtZiel) {
                    Text("Ziel auf dem Feld antippen", color = Farben.Sigillgold, fontSize = 11.sp)
                }
                Kleinknopf("Angriffsposition", aktiv = angriff != null) { spiele(angriff) }
                Kleinknopf("Verteidigung", aktiv = verteidigung != null) { spiele(verteidigung) }
                Kleinknopf("Verdeckt setzen", aktiv = setzen != null) { spiele(setzen) }
            }

            Beschwoerungsart.OPFER -> {
                val moeglich = aktionen.filterIsInstance<Aktion.MonsterBeschwoeren>()
                    .any { it.handExemplarId == handExemplarId }
                Kleinknopf("Opfern (Stufensumme ${karte.geforderteOpfersumme})", aktiv = moeglich) {
                    auswahl.opferauswahlBeginnen(handExemplarId, karte.geforderteOpfersumme)
                }
            }

            Beschwoerungsart.RITUAL -> {
                val ritual = aktionen.filterIsInstance<Aktion.RitualBeschwoeren>()
                    .firstOrNull { it.monsterHandExemplarId == handExemplarId }
                Kleinknopf("Sigillbeschwoerung", aktiv = ritual != null) { spiele(ritual) }
            }

            else -> Unit
        }

        is Karte.Zauber -> {
            val ritual = aktionen.filterIsInstance<Aktion.RitualBeschwoeren>()
                .firstOrNull { it.zauberHandExemplarId == handExemplarId }
            val varianten = aktionen.filterIsInstance<Aktion.ZauberSpielen>()
                .filter { it.handExemplarId == handExemplarId }
            when {
                ritual != null -> Kleinknopf("Ritual wirken") { spiele(ritual) }
                varianten.size == 1 -> Kleinknopf("Zauber wirken") { spiele(varianten.first()) }
                varianten.size > 1 ->
                    Text("Ziel auf dem Feld antippen", color = Farben.Sigillgold, fontSize = 11.sp)
                else -> Kleinknopf("Nicht spielbar", aktiv = false) {}
            }
        }

        is Karte.Feldzauber -> {
            val aktion = aktionen.filterIsInstance<Aktion.FeldzauberSpielen>()
                .firstOrNull { it.handExemplarId == handExemplarId }
            Kleinknopf("Feldzauber aktivieren", aktiv = aktion != null) { spiele(aktion) }
        }

        is Karte.Falle -> {
            val aktion = aktionen.filterIsInstance<Aktion.FalleSetzen>()
                .firstOrNull { it.handExemplarId == handExemplarId }
            Kleinknopf("Verdeckt setzen", aktiv = aktion != null) { spiele(aktion) }
        }
    }

    aktionen.filterIsInstance<Aktion.Verschmelzen>().forEach { aktion ->
        Kleinknopf("Verschmelzen") { spiele(aktion) }
    }
}

@Composable
private fun Hinweisbanner(text: String, aufSchliessen: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Farben.Schiefer)
                .border(1.dp, Farben.Blutrot.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .padding(16.dp),
        ) {
            Text(text, color = Farben.Knochenweiss, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            Sigillknopf("Verstanden", aufKlick = aufSchliessen)
        }
    }
}

@Composable
private fun Fallenabfrage(
    beschreibung: String,
    fallen: List<Kartensicht>,
    aufAktivieren: (Int) -> Unit,
    aufPassen: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Farben.Nachtblau)
                .border(1.5.dp, Farben.Sigillgold, RoundedCornerShape(14.dp))
                .padding(18.dp),
        ) {
            Text("Falle aktivieren?", color = Farben.Sigillgold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(beschreibung, color = Farben.Gedaempft, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))

            fallen.forEach { falle ->
                Sigillknopf(
                    beschriftung = falle.karte?.name ?: "Verdeckte Karte",
                    unterzeile = falle.karte?.text,
                    betont = true,
                    aufKlick = { aufAktivieren(falle.exemplarId) },
                )
                Spacer(Modifier.height(8.dp))
            }

            Sigillknopf("Nicht aktivieren", aufKlick = aufPassen)
        }
    }
}

@Composable
private fun Opferleiste(
    auswahl: Brettauswahl.Opferauswahl,
    aufAbbrechen: () -> Unit,
    aufBestaetigen: () -> Unit,
) {
    val genug = auswahl.gewaehlteSumme >= auswahl.benoetigteStufensumme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Farben.Schiefer)
                .border(1.dp, Farben.Sigillgold, RoundedCornerShape(12.dp))
                .padding(16.dp),
        ) {
            Text("Opfer waehlen", color = Farben.Sigillgold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                "Tippe eigene Monster an. Benoetigte Stufensumme: " +
                    "${auswahl.benoetigteStufensumme} · gewaehlt: ${auswahl.gewaehlteSumme}",
                color = Farben.Gedaempft,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kleinknopf("Abbrechen", modifier = Modifier.weight(1f), aufKlick = aufAbbrechen)
                Kleinknopf(
                    "Beschwoeren",
                    modifier = Modifier.weight(1f),
                    ausgewaehlt = genug,
                    aktiv = genug,
                    aufKlick = aufBestaetigen,
                )
            }
        }
    }
}

@Composable
private fun Abschlussbildschirm(gewonnen: Boolean?, grund: String, aufBeenden: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.86f)).padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                when (gewonnen) {
                    true -> "SIEG"
                    false -> "NIEDERLAGE"
                    null -> "UNENTSCHIEDEN"
                },
                color = when (gewonnen) {
                    true -> Farben.Sigillgold
                    false -> Farben.Blutrot
                    null -> Farben.Gedaempft
                },
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 6.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(grund, color = Farben.Gedaempft, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Sigillknopf("Zurueck zum Menue", betont = true, aufKlick = aufBeenden)
        }
    }
}
