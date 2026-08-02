package de.aetherbruch.rng

/**
 * Deterministischer Zufallsgenerator (SplitMix64).
 *
 * Bewusst nicht [kotlin.random.Random]: dessen Algorithmus ist nicht als Teil
 * der API garantiert und darf sich zwischen Kotlin-Versionen aendern. Fuer uns
 * ist exakte Reproduzierbarkeit aber eine Anforderung an zwei Stellen:
 *
 *  - Duelle muessen bei gleichem Startwert identisch verlaufen (Tests, Replays,
 *    und der Server, der ein Duell nachvollziehbar halten muss).
 *  - Das prozedurale Artwork leitet sich aus einem Kartenseed ab und muss auf
 *    jedem Geraet dasselbe Bild ergeben.
 */
class Zufall(startwert: Long) {

    private var zustand: Long = startwert

    fun naechsterLong(): Long {
        zustand += GOLDENER_SCHNITT
        var z = zustand
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    /** Gleichverteilter Wert in `[0, grenze)`. */
    fun naechsterInt(grenze: Int): Int {
        require(grenze > 0) { "Grenze muss positiv sein, war $grenze" }
        // Modulo-Bias vermeiden: Werte oberhalb des groessten vollstaendigen
        // Vielfachen von `grenze` werden verworfen und neu gezogen.
        val schwelle = (0x1_0000_0000L / grenze) * grenze
        while (true) {
            val wert = naechsterLong() ushr 32
            if (wert < schwelle) return (wert % grenze).toInt()
        }
    }

    /** Gleichverteilter Wert in `[von, bis]`, beide Grenzen eingeschlossen. */
    fun naechsterIntIm(von: Int, bis: Int): Int {
        require(bis >= von) { "Ungueltiger Bereich $von..$bis" }
        return von + naechsterInt(bis - von + 1)
    }

    /** Gleitkommawert in `[0.0, 1.0)`. */
    fun naechsterDouble(): Double = (naechsterLong() ushr 11) * (1.0 / (1L shl 53))

    fun naechsterBoolean(): Boolean = naechsterLong() < 0

    /** Fisher-Yates auf einer Kopie -- die Eingabeliste bleibt unveraendert. */
    fun <T> gemischt(liste: List<T>): List<T> {
        val ergebnis = liste.toMutableList()
        for (i in ergebnis.lastIndex downTo 1) {
            val j = naechsterInt(i + 1)
            val zwischen = ergebnis[i]
            ergebnis[i] = ergebnis[j]
            ergebnis[j] = zwischen
        }
        return ergebnis
    }

    fun <T> zufaelligesElement(liste: List<T>): T? =
        if (liste.isEmpty()) null else liste[naechsterInt(liste.size)]

    /** Abgeleiteter Generator -- fuer unabhaengige, aber reproduzierbare Stroeme. */
    fun abzweigen(kennung: Long): Zufall = Zufall(zustand xor mische(kennung))

    private companion object {
        const val GOLDENER_SCHNITT = -0x61c8864680b583ebL

        fun mische(wert: Long): Long {
            var z = wert + GOLDENER_SCHNITT
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
            return z xor (z ushr 31)
        }
    }
}

/**
 * Stabiler 64-Bit-Hash fuer Zeichenketten (FNV-1a).
 *
 * [String.hashCode] ist zwar spezifiziert, liefert aber nur 32 Bit und
 * verteilt bei aehnlichen Karten-IDs schlecht. Diese Funktion liefert den
 * Startwert fuer das Artwork einer Karte und muss deshalb ueber Plattformen
 * und Versionen hinweg gleich bleiben.
 */
fun stabilerHash(text: String): Long {
    var hash = -0x340d631b7bdddcdbL
    for (zeichen in text) {
        hash = hash xor zeichen.code.toLong()
        hash *= 0x100000001b3L
    }
    return hash
}
