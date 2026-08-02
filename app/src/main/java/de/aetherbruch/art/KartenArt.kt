package de.aetherbruch.art

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import de.aetherbruch.model.Archetyp
import de.aetherbruch.model.Karte
import de.aetherbruch.rng.Zufall
import de.aetherbruch.rng.stabilerHash
import de.aetherbruch.ui.theme.Fraktionspalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Prozedural erzeugtes Kartenartwork.
 *
 * Jede Karte leitet ihren Startwert aus ihrer ID ab. Dadurch sieht dieselbe
 * Karte auf jedem Geraet und in jedem Duell identisch aus, ohne dass eine
 * einzige Bilddatei mitgeliefert werden muss: Die App bleibt klein, das
 * Artwork skaliert verlustfrei auf jede Aufloesung, und neue Karten bekommen
 * ihr Bild automatisch.
 *
 * Gezeichnet wird in Ebenen -- Himmel, Ferne, Mittelmotiv, Licht, Vignette --
 * damit die Bilder trotz Zufall wie aus einer Welt wirken.
 *
 * Die Geometrie wird in [Modifier.drawWithCache] einmal pro Groesse berechnet.
 * Das ist der teure Teil; das anschliessende Zeichnen ist billig genug fuer
 * fluessiges Scrollen in der Sammlung.
 */
@Composable
fun KartenArtwork(
    karte: Karte,
    modifier: Modifier = Modifier,
) {
    val palette = Fraktionspalette.fuer(karte.fraktion)
    Box(
        modifier.drawWithCache {
            val bauplan = Bauplan.erzeuge(karte, size)
            onDrawBehind { zeichneBauplan(bauplan, palette) }
        },
    )
}

/** Die Rueckseite einer verdeckten Karte -- fuer alle Karten dieselbe. */
@Composable
fun Kartenrueckseite(modifier: Modifier = Modifier) {
    Box(
        modifier.drawWithCache {
            val ringe = List(4) { i -> 0.14f + i * 0.075f }
            onDrawBehind { zeichneRueckseite(ringe) }
        },
    )
}

// --------------------------------------------------------------- Bauplan

/**
 * Die einmalig berechnete Geometrie eines Artworks.
 *
 * Getrennt vom Zeichnen, damit Rauschen, Silhouetten und Sigille nicht bei
 * jedem Frame neu entstehen.
 */
private class Bauplan(
    val motiv: Motivart,
    val fernPfade: List<Pfadebene>,
    val hauptPfade: List<Pfadebene>,
    val strichPfade: List<Strichebene>,
    val motes: List<Mote>,
    val lichtstrahlen: List<Strahl>,
    val horizont: Float,
) {
    class Pfadebene(val pfad: Path, val tiefe: Float, val alpha: Float)
    class Strichebene(val pfad: Path, val breite: Float, val helligkeit: Float, val alpha: Float)
    class Mote(val mitte: Offset, val radius: Float, val alpha: Float)
    class Strahl(val von: Offset, val bis: Offset, val breite: Float, val alpha: Float)

    enum class Motivart { KREATUR, SIGILL, BRUCH, LANDSCHAFT }

    companion object {
        fun erzeuge(karte: Karte, groesse: Size): Bauplan {
            if (groesse.width <= 0f || groesse.height <= 0f) {
                return Bauplan(Motivart.SIGILL, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), 0.6f)
            }
            val zufall = Zufall(stabilerHash(karte.id))
            val breite = groesse.width
            val hoehe = groesse.height

            val motiv = when (karte) {
                is Karte.Monster -> Motivart.KREATUR
                is Karte.Zauber -> Motivart.SIGILL
                is Karte.Falle -> Motivart.BRUCH
                is Karte.Feldzauber -> Motivart.LANDSCHAFT
            }

            // Feldzauber zeigen eine weite Landschaft, deshalb liegt ihr
            // Horizont tiefer und laesst mehr Himmel stehen.
            val horizont = when (motiv) {
                Motivart.LANDSCHAFT -> 0.68f
                else -> 0.60f + zufall.naechsterDouble().toFloat() * 0.1f
            }

            val fern = mutableListOf<Pfadebene>()
            val ebenen = if (motiv == Motivart.LANDSCHAFT) 4 else 3
            for (ebene in 0 until ebenen) {
                val tiefe = ebene.toFloat() / (ebenen - 1).coerceAtLeast(1)
                val basis = horizont - 0.16f + tiefe * 0.24f
                val zacken = 4 + ebene * 3
                val amplitude = (0.16f - tiefe * 0.09f) * hoehe
                fern += Pfadebene(
                    pfad = kammPfad(zufall, breite, hoehe, basis * hoehe, amplitude, zacken),
                    tiefe = tiefe,
                    alpha = 0.55f + tiefe * 0.45f,
                )
            }

            val haupt = mutableListOf<Pfadebene>()
            val striche = mutableListOf<Strichebene>()
            when (motiv) {
                Motivart.KREATUR -> {
                    val archetyp = (karte as Karte.Monster).archetyp
                    haupt += Pfadebene(kreaturPfad(zufall, breite, hoehe, archetyp), 1f, 1f)
                    augen(zufall, breite, hoehe, archetyp).forEach { auge ->
                        striche += Strichebene(auge, breite * 0.012f, 1f, 1f)
                    }
                }
                Motivart.SIGILL -> {
                    striche += sigillStriche(zufall, breite, hoehe)
                }
                Motivart.BRUCH -> {
                    haupt += bruchScherben(zufall, breite, hoehe)
                    striche += bruchRisse(zufall, breite, hoehe)
                }
                Motivart.LANDSCHAFT -> {
                    // Die Ferne traegt das Bild allein; ein Mittelmotiv wuerde
                    // die Weite kaputtmachen.
                }
            }

            val motes = List(14 + zufall.naechsterInt(12)) {
                Mote(
                    mitte = Offset(
                        zufall.naechsterDouble().toFloat() * breite,
                        zufall.naechsterDouble().toFloat() * hoehe * 0.85f,
                    ),
                    radius = breite * (0.004f + zufall.naechsterDouble().toFloat() * 0.009f),
                    alpha = 0.15f + zufall.naechsterDouble().toFloat() * 0.5f,
                )
            }

            val strahlen = List(2 + zufall.naechsterInt(3)) {
                val x = zufall.naechsterDouble().toFloat() * breite
                Strahl(
                    von = Offset(x, 0f),
                    bis = Offset(x + (zufall.naechsterDouble().toFloat() - 0.5f) * breite * 0.5f, hoehe * 0.85f),
                    breite = breite * (0.03f + zufall.naechsterDouble().toFloat() * 0.06f),
                    alpha = 0.05f + zufall.naechsterDouble().toFloat() * 0.08f,
                )
            }

            return Bauplan(motiv, fern, haupt, striche, motes, strahlen, horizont)
        }
    }
}

// ------------------------------------------------------------ Geometrie

/**
 * Ein Kamm aus geglaettetem Wertrauschen -- je nach Ebene Bergruecken,
 * Wellenkamm oder Blaetterdach.
 */
private fun kammPfad(
    zufall: Zufall,
    breite: Float,
    hoehe: Float,
    basisY: Float,
    amplitude: Float,
    zacken: Int,
): Path {
    val hoehen = FloatArray(zacken + 1) { zufall.naechsterDouble().toFloat() }
    val pfad = Path()
    pfad.moveTo(0f, hoehe)

    val schritte = 48
    for (i in 0..schritte) {
        val t = i.toFloat() / schritte
        val position = t * zacken
        val index = position.toInt().coerceIn(0, zacken - 1)
        val anteil = position - index
        // Smoothstep statt linearer Interpolation: sonst wirken die Kaemme eckig.
        val weich = anteil * anteil * (3f - 2f * anteil)
        val wert = hoehen[index] * (1f - weich) + hoehen[index + 1] * weich
        pfad.lineTo(t * breite, basisY - wert * amplitude)
    }

    pfad.lineTo(breite, hoehe)
    pfad.close()
    return pfad
}

/** Silhouette einer Kreatur, aus wenigen Grundformen je Archetyp zusammengesetzt. */
private fun kreaturPfad(zufall: Zufall, breite: Float, hoehe: Float, archetyp: Archetyp): Path {
    val pfad = Path()
    val mitteX = breite * (0.42f + zufall.naechsterDouble().toFloat() * 0.16f)
    val fussY = hoehe * 0.92f
    val koerperHoehe = hoehe * (0.34f + zufall.naechsterDouble().toFloat() * 0.14f)
    val koerperBreite = breite * (0.18f + zufall.naechsterDouble().toFloat() * 0.12f)
    val schulterY = fussY - koerperHoehe

    // Rumpf: zwei Kurven, die sich unten treffen.
    pfad.moveTo(mitteX - koerperBreite, fussY)
    pfad.cubicTo(
        mitteX - koerperBreite * 1.25f, fussY - koerperHoehe * 0.45f,
        mitteX - koerperBreite * 0.85f, schulterY + koerperHoehe * 0.12f,
        mitteX - koerperBreite * 0.5f, schulterY,
    )
    pfad.lineTo(mitteX + koerperBreite * 0.5f, schulterY)
    pfad.cubicTo(
        mitteX + koerperBreite * 0.85f, schulterY + koerperHoehe * 0.12f,
        mitteX + koerperBreite * 1.25f, fussY - koerperHoehe * 0.45f,
        mitteX + koerperBreite, fussY,
    )
    pfad.close()

    val kopfRadius = koerperBreite * (0.42f + zufall.naechsterDouble().toFloat() * 0.2f)
    val kopfY = schulterY - kopfRadius * 0.85f
    pfad.addOval(
        Rect(mitteX - kopfRadius, kopfY - kopfRadius, mitteX + kopfRadius, kopfY + kopfRadius),
    )

    when (archetyp) {
        Archetyp.DRACHE -> {
            // Zwei Fluegel als grosse Dreiecke hinter dem Rumpf.
            listOf(-1f, 1f).forEach { seite ->
                val spanne = koerperBreite * (2.1f + zufall.naechsterDouble().toFloat() * 0.9f)
                pfad.moveTo(mitteX + seite * koerperBreite * 0.4f, schulterY + koerperHoehe * 0.1f)
                pfad.lineTo(mitteX + seite * spanne, schulterY - koerperHoehe * 0.55f)
                pfad.lineTo(mitteX + seite * spanne * 0.72f, schulterY + koerperHoehe * 0.45f)
                pfad.close()
            }
        }

        Archetyp.BESTIE -> {
            // Vier Laeufe, damit die Gestalt tierisch statt aufrecht wirkt.
            listOf(-0.85f, -0.35f, 0.35f, 0.85f).forEach { versatz ->
                val x = mitteX + versatz * koerperBreite
                pfad.moveTo(x - koerperBreite * 0.11f, fussY - koerperHoehe * 0.32f)
                pfad.lineTo(x + koerperBreite * 0.11f, fussY - koerperHoehe * 0.32f)
                pfad.lineTo(x + koerperBreite * 0.06f, fussY)
                pfad.lineTo(x - koerperBreite * 0.06f, fussY)
                pfad.close()
            }
            // Hoerner
            listOf(-1f, 1f).forEach { seite ->
                pfad.moveTo(mitteX + seite * kopfRadius * 0.55f, kopfY - kopfRadius * 0.6f)
                pfad.lineTo(mitteX + seite * kopfRadius * 1.5f, kopfY - kopfRadius * 2.0f)
                pfad.lineTo(mitteX + seite * kopfRadius * 0.15f, kopfY - kopfRadius * 0.9f)
                pfad.close()
            }
        }

        Archetyp.HUMANOID -> {
            listOf(-1f, 1f).forEach { seite ->
                pfad.moveTo(mitteX + seite * koerperBreite * 0.5f, schulterY + koerperHoehe * 0.05f)
                pfad.lineTo(
                    mitteX + seite * koerperBreite * 1.5f,
                    schulterY + koerperHoehe * (0.35f + zufall.naechsterDouble().toFloat() * 0.3f),
                )
                pfad.lineTo(mitteX + seite * koerperBreite * 1.32f, schulterY + koerperHoehe * 0.55f)
                pfad.lineTo(mitteX + seite * koerperBreite * 0.42f, schulterY + koerperHoehe * 0.25f)
                pfad.close()
            }
        }

        Archetyp.KONSTRUKT -> {
            // Schwebende Bruchstuecke statt Gliedmassen.
            repeat(5) {
                val x = mitteX + (zufall.naechsterDouble().toFloat() - 0.5f) * koerperBreite * 3.4f
                val y = schulterY + (zufall.naechsterDouble().toFloat() - 0.3f) * koerperHoehe
                val kante = koerperBreite * (0.12f + zufall.naechsterDouble().toFloat() * 0.16f)
                pfad.moveTo(x, y - kante)
                pfad.lineTo(x + kante, y)
                pfad.lineTo(x, y + kante)
                pfad.lineTo(x - kante, y)
                pfad.close()
            }
        }

        Archetyp.GEIST -> {
            // Nach unten auslaufender Schleier statt Beinen.
            pfad.moveTo(mitteX - koerperBreite, fussY - koerperHoehe * 0.1f)
            var x = mitteX - koerperBreite
            val zipfel = 5
            val schritt = koerperBreite * 2f / zipfel
            repeat(zipfel) {
                pfad.cubicTo(
                    x + schritt * 0.25f, fussY + hoehe * 0.04f,
                    x + schritt * 0.75f, fussY - hoehe * 0.02f,
                    x + schritt, fussY - koerperHoehe * 0.1f,
                )
                x += schritt
            }
            pfad.close()
        }

        Archetyp.PFLANZE -> {
            // Ranken, die vom Rumpf aus nach aussen greifen.
            repeat(6) {
                val seite = if (zufall.naechsterBoolean()) 1f else -1f
                val startY = schulterY + zufall.naechsterDouble().toFloat() * koerperHoehe
                val laenge = koerperBreite * (1.2f + zufall.naechsterDouble().toFloat() * 1.6f)
                pfad.moveTo(mitteX, startY)
                pfad.cubicTo(
                    mitteX + seite * laenge * 0.5f, startY - koerperHoehe * 0.3f,
                    mitteX + seite * laenge * 0.8f, startY + koerperHoehe * 0.2f,
                    mitteX + seite * laenge, startY - koerperHoehe * 0.15f,
                )
                pfad.cubicTo(
                    mitteX + seite * laenge * 0.8f, startY + koerperHoehe * 0.28f,
                    mitteX + seite * laenge * 0.5f, startY - koerperHoehe * 0.22f,
                    mitteX, startY + koerperHoehe * 0.06f,
                )
                pfad.close()
            }
        }

        Archetyp.UNTOT -> {
            // Rippenbogen als waagerechte Streben.
            repeat(4) { i ->
                val y = schulterY + koerperHoehe * (0.2f + i * 0.16f)
                val spanne = koerperBreite * (0.9f - i * 0.08f)
                pfad.moveTo(mitteX - spanne, y)
                pfad.lineTo(mitteX + spanne, y)
                pfad.lineTo(mitteX + spanne, y + koerperHoehe * 0.045f)
                pfad.lineTo(mitteX - spanne, y + koerperHoehe * 0.045f)
                pfad.close()
            }
        }
    }

    return pfad
}

/** Leuchtende Augen -- der Blickfang jeder Kreatur. */
private fun augen(zufall: Zufall, breite: Float, hoehe: Float, archetyp: Archetyp): List<Path> {
    val anzahl = if (archetyp == Archetyp.KONSTRUKT || archetyp == Archetyp.GEIST) 1 else 2
    val mitteX = breite * 0.5f
    val augenY = hoehe * (0.40f + zufall.naechsterDouble().toFloat() * 0.06f)
    val abstand = breite * 0.035f
    val radius = breite * (0.012f + zufall.naechsterDouble().toFloat() * 0.008f)

    return List(anzahl) { i ->
        val versatz = if (anzahl == 1) 0f else if (i == 0) -abstand else abstand
        Path().apply {
            addOval(
                Rect(
                    mitteX + versatz - radius,
                    augenY - radius,
                    mitteX + versatz + radius,
                    augenY + radius,
                ),
            )
        }
    }
}

/** Ein rotationssymmetrisches Sigill: das Motiv der Zauberkarten. */
private fun sigillStriche(zufall: Zufall, breite: Float, hoehe: Float): List<Bauplan.Strichebene> {
    val striche = mutableListOf<Bauplan.Strichebene>()
    val mitte = Offset(breite * 0.5f, hoehe * 0.48f)
    val grundradius = minOf(breite, hoehe) * (0.24f + zufall.naechsterDouble().toFloat() * 0.1f)
    val zaehne = 5 + zufall.naechsterInt(4)

    // Zwei bis drei konzentrische Ringe
    repeat(2 + zufall.naechsterInt(2)) { ring ->
        val radius = grundradius * (0.55f + ring * 0.28f)
        val kreis = Path().apply {
            addOval(Rect(mitte.x - radius, mitte.y - radius, mitte.x + radius, mitte.y + radius))
        }
        striche += Bauplan.Strichebene(kreis, breite * 0.006f, 0.9f, 0.55f + ring * 0.15f)
    }

    // Speichen mit einem Knick -- das gibt dem Sigill den handgezeichneten Zug.
    val speichen = Path()
    for (i in 0 until zaehne) {
        val winkel = (2.0 * PI * i / zaehne).toFloat()
        val innen = grundradius * 0.35f
        val aussen = grundradius * (1.0f + zufall.naechsterDouble().toFloat() * 0.25f)
        val knick = grundradius * 0.72f
        val knickversatz = (zufall.naechsterDouble().toFloat() - 0.5f) * 0.5f

        speichen.moveTo(mitte.x + cos(winkel) * innen, mitte.y + sin(winkel) * innen)
        speichen.lineTo(
            mitte.x + cos(winkel + knickversatz) * knick,
            mitte.y + sin(winkel + knickversatz) * knick,
        )
        speichen.lineTo(mitte.x + cos(winkel) * aussen, mitte.y + sin(winkel) * aussen)
    }
    striche += Bauplan.Strichebene(speichen, breite * 0.008f, 1f, 0.85f)

    // Runenstriche auf dem inneren Ring
    val runen = Path()
    repeat(zaehne) { i ->
        val winkel = (2.0 * PI * (i + 0.5) / zaehne).toFloat()
        val radius = grundradius * 0.44f
        val x = mitte.x + cos(winkel) * radius
        val y = mitte.y + sin(winkel) * radius
        val laenge = grundradius * 0.12f
        runen.moveTo(x - laenge * 0.5f, y - laenge * 0.5f)
        runen.lineTo(x + laenge * 0.5f, y + laenge * 0.5f)
        runen.moveTo(x + laenge * 0.4f, y - laenge * 0.5f)
        runen.lineTo(x - laenge * 0.2f, y + laenge * 0.4f)
    }
    striche += Bauplan.Strichebene(runen, breite * 0.005f, 1f, 0.7f)

    return striche
}

/** Bruchglas-Scherben -- das Motiv der Fallenkarten. */
private fun bruchScherben(zufall: Zufall, breite: Float, hoehe: Float): List<Bauplan.Pfadebene> {
    val mitte = Offset(breite * 0.5f, hoehe * 0.47f)
    val scherben = 7 + zufall.naechsterInt(5)
    return List(scherben) { i ->
        val winkel = (2.0 * PI * i / scherben).toFloat() + zufall.naechsterDouble().toFloat() * 0.3f
        val innen = minOf(breite, hoehe) * (0.05f + zufall.naechsterDouble().toFloat() * 0.08f)
        val aussen = minOf(breite, hoehe) * (0.28f + zufall.naechsterDouble().toFloat() * 0.22f)
        val spreizung = (0.35f + zufall.naechsterDouble().toFloat() * 0.4f)

        val pfad = Path().apply {
            moveTo(mitte.x + cos(winkel) * innen, mitte.y + sin(winkel) * innen)
            lineTo(mitte.x + cos(winkel - spreizung) * aussen, mitte.y + sin(winkel - spreizung) * aussen)
            lineTo(mitte.x + cos(winkel + spreizung * 0.6f) * aussen, mitte.y + sin(winkel + spreizung * 0.6f) * aussen)
            close()
        }
        Bauplan.Pfadebene(pfad, i.toFloat() / scherben, 0.25f + zufall.naechsterDouble().toFloat() * 0.4f)
    }
}

/** Die Risse zwischen den Scherben. */
private fun bruchRisse(zufall: Zufall, breite: Float, hoehe: Float): List<Bauplan.Strichebene> {
    val mitte = Offset(breite * 0.5f, hoehe * 0.47f)
    val pfad = Path()
    repeat(9 + zufall.naechsterInt(6)) {
        val winkel = (zufall.naechsterDouble() * 2.0 * PI).toFloat()
        val laenge = minOf(breite, hoehe) * (0.2f + zufall.naechsterDouble().toFloat() * 0.45f)
        val knickWinkel = winkel + (zufall.naechsterDouble().toFloat() - 0.5f) * 0.8f
        pfad.moveTo(mitte.x, mitte.y)
        pfad.lineTo(mitte.x + cos(winkel) * laenge * 0.55f, mitte.y + sin(winkel) * laenge * 0.55f)
        pfad.lineTo(mitte.x + cos(knickWinkel) * laenge, mitte.y + sin(knickWinkel) * laenge)
    }
    return listOf(Bauplan.Strichebene(pfad, breite * 0.005f, 1f, 0.75f))
}

// -------------------------------------------------------------- Zeichnen

private fun DrawScope.zeichneBauplan(bauplan: Bauplan, palette: Fraktionspalette) {
    // 1 -- Himmel
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(palette.tief, palette.mittel, palette.hell.copy(alpha = 0.75f)),
            startY = 0f,
            endY = size.height * bauplan.horizont,
        ),
    )
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, palette.tief),
            startY = size.height * bauplan.horizont * 0.85f,
            endY = size.height,
        ),
    )

    // 2 -- Lichtstrahlen aus dem Himmel
    bauplan.lichtstrahlen.forEach { strahl ->
        drawLine(
            color = palette.leuchten,
            start = strahl.von,
            end = strahl.bis,
            strokeWidth = strahl.breite,
            alpha = strahl.alpha,
        )
    }

    // 3 -- Ferne Silhouetten, hintere Ebenen heller (Luftperspektive)
    bauplan.fernPfade.forEach { ebene ->
        val farbe = mischen(palette.mittel, palette.silhouette, ebene.tiefe)
        drawPath(ebene.pfad, farbe, alpha = ebene.alpha)
    }

    // 4 -- Mittelmotiv
    bauplan.hauptPfade.forEach { ebene ->
        val farbe = when (bauplan.motiv) {
            Bauplan.Motivart.BRUCH -> palette.hell
            else -> palette.silhouette
        }
        drawPath(ebene.pfad, farbe, alpha = ebene.alpha)
    }

    // Ein Gegenlichtsaum hebt die Silhouette vom Hintergrund ab.
    if (bauplan.motiv == Bauplan.Motivart.KREATUR) {
        bauplan.hauptPfade.forEach { ebene ->
            drawPath(
                ebene.pfad,
                palette.leuchten,
                alpha = 0.35f,
                style = Stroke(width = size.width * 0.006f),
            )
        }
    }

    bauplan.strichPfade.forEach { ebene ->
        val farbe = mischen(palette.hell, palette.leuchten, ebene.helligkeit)
        drawPath(ebene.pfad, farbe, alpha = ebene.alpha, style = Stroke(width = ebene.breite))
    }

    // Sigille bekommen zusaetzlich einen weichen Schein.
    if (bauplan.motiv == Bauplan.Motivart.SIGILL) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.leuchten.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.48f),
                radius = minOf(size.width, size.height) * 0.45f,
            ),
            radius = minOf(size.width, size.height) * 0.45f,
            center = Offset(size.width * 0.5f, size.height * 0.48f),
        )
    }

    // 5 -- Schwebende Lichtpunkte
    bauplan.motes.forEach { mote ->
        drawCircle(
            color = palette.leuchten,
            radius = mote.radius,
            center = mote.mitte,
            alpha = mote.alpha,
        )
    }

    // 6 -- Vignette: zieht den Blick zur Bildmitte
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)),
            center = Offset(size.width * 0.5f, size.height * 0.45f),
            radius = maxOf(size.width, size.height) * 0.78f,
        ),
    )
}

private fun DrawScope.zeichneRueckseite(ringe: List<Float>) {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF1B1730), Color(0xFF0B0A12)),
        ),
    )
    val mitte = Offset(size.width * 0.5f, size.height * 0.5f)
    val kurz = minOf(size.width, size.height)

    ringe.forEachIndexed { i, anteil ->
        drawCircle(
            color = Color(0xFFD9A441),
            radius = kurz * anteil,
            center = mitte,
            alpha = 0.10f + i * 0.05f,
            style = Stroke(width = kurz * 0.012f),
        )
    }

    // Das gebrochene Sigill: acht Speichen, eine fehlt.
    repeat(8) { i ->
        if (i == 5) return@repeat
        rotate(degrees = i * 45f, pivot = mitte) {
            drawLine(
                color = Color(0xFFD9A441),
                start = Offset(mitte.x, mitte.y - kurz * 0.09f),
                end = Offset(mitte.x, mitte.y - kurz * 0.34f),
                strokeWidth = kurz * 0.015f,
                alpha = 0.5f,
            )
        }
    }

    drawCircle(
        color = Color(0xFFD9A441),
        radius = kurz * 0.055f,
        center = mitte,
        alpha = 0.75f,
        style = Fill,
    )
}

/** Lineare Farbmischung; [anteil] 0 = [von], 1 = [bis]. */
private fun mischen(von: Color, bis: Color, anteil: Float): Color {
    val t = anteil.coerceIn(0f, 1f)
    return Color(
        red = von.red + (bis.red - von.red) * t,
        green = von.green + (bis.green - von.green) * t,
        blue = von.blue + (bis.blue - von.blue) * t,
        alpha = von.alpha + (bis.alpha - von.alpha) * t,
    )
}
