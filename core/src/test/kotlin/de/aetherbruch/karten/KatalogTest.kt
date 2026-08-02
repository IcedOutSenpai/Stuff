package de.aetherbruch.karten

import de.aetherbruch.engine.benoetigteZielwahl
import de.aetherbruch.model.Ausloeser
import de.aetherbruch.model.Beschwoerungsart
import de.aetherbruch.model.Effekt
import de.aetherbruch.model.Fraktion
import de.aetherbruch.model.Karte
import de.aetherbruch.model.Zauberart
import de.aetherbruch.model.pruefeDeck
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class KatalogTest {

    @Test
    fun `alle Karten-IDs sind eindeutig`() {
        val doppelte = Katalog.alle.groupingBy { it.id }.eachCount().filterValues { it > 1 }
        assertTrue(doppelte.isEmpty(), "Doppelte IDs: ${doppelte.keys}")
    }

    @Test
    fun `Katalog hat den geplanten Umfang`() {
        assertTrue(
            Katalog.alle.size >= 65,
            "Der Katalog sollte mindestens 65 Karten enthalten, hat aber ${Katalog.alle.size}.",
        )
        Fraktion.entries.forEach { fraktion ->
            assertTrue(
                Katalog.vonFraktion(fraktion).isNotEmpty(),
                "Fraktion ${fraktion.anzeigename} hat keine Karten.",
            )
        }
    }

    @Test
    fun `jede Fraktion hat Monster, Zauber, Feldzauber und Fallen`() {
        Fraktion.entries.filter { it.istFraktionsgebunden }.forEach { fraktion ->
            val karten = Katalog.vonFraktion(fraktion)
            assertTrue(karten.any { it is Karte.Monster }, "${fraktion.anzeigename}: keine Monster")
            assertTrue(karten.any { it is Karte.Zauber }, "${fraktion.anzeigename}: keine Zauber")
            assertTrue(karten.any { it is Karte.Feldzauber }, "${fraktion.anzeigename}: kein Feldzauber")
            assertTrue(karten.any { it is Karte.Falle }, "${fraktion.anzeigename}: keine Fallen")
        }
    }

    @Test
    fun `jede Fraktion bietet alle drei Beschwoerungswege oder mindestens eine Verschmelzung`() {
        Fraktion.entries.filter { it.istFraktionsgebunden }.forEach { fraktion ->
            val monster = Katalog.vonFraktion(fraktion).filterIsInstance<Karte.Monster>()
            assertTrue(
                monster.any { it.beschwoerungsart == Beschwoerungsart.NORMAL },
                "${fraktion.anzeigename}: keine Normalbeschwoerung",
            )
            assertTrue(
                monster.any { it.beschwoerungsart == Beschwoerungsart.OPFER },
                "${fraktion.anzeigename}: keine Opferbeschwoerung",
            )
            assertTrue(
                monster.any { it.beschwoerungsart == Beschwoerungsart.VERSCHMELZUNG },
                "${fraktion.anzeigename}: keine Verschmelzung",
            )
        }
    }

    @Test
    fun `Verschmelzungen nennen ausschliesslich existierende Materialien`() {
        Katalog.alle.filterIsInstance<Karte.Monster>()
            .filter { it.beschwoerungsart == Beschwoerungsart.VERSCHMELZUNG }
            .forEach { fusion ->
                assertTrue(fusion.materialien.isNotEmpty(), "„${fusion.name}“ nennt keine Materialien.")
                fusion.materialien.forEach { materialId ->
                    val material = Katalog[materialId]
                    assertNotNull(material, "„${fusion.name}“ verlangt unbekanntes Material $materialId")
                    assertTrue(
                        material is Karte.Monster && material.beschwoerungsart != Beschwoerungsart.VERSCHMELZUNG,
                        "Material „${material.name}“ von „${fusion.name}“ ist selbst keine regulaer " +
                            "beschwoerbare Monsterkarte.",
                    )
                }
            }
    }

    @Test
    fun `Ritualzauber und Ritualmonster passen zusammen`() {
        val ritualzauber = Katalog.alle.filterIsInstance<Karte.Zauber>()
            .filter { it.zauberart == Zauberart.RITUAL }
        assertTrue(ritualzauber.isNotEmpty(), "Es gibt keinen einzigen Ritualzauber.")

        ritualzauber.forEach { zauber ->
            val monsterId = zauber.ritualmonsterId
            assertNotNull(monsterId, "„${zauber.name}“ nennt kein Ritualmonster.")
            val monster = Katalog[monsterId] as? Karte.Monster
            assertNotNull(monster, "„${zauber.name}“ verweist auf unbekanntes Monster $monsterId")
            assertEquals(
                Beschwoerungsart.RITUAL,
                monster.beschwoerungsart,
                "„${monster.name}“ ist als Ritualziel eingetragen, aber nicht als Ritualmonster markiert.",
            )
            assertTrue(
                monster.ritualStufensumme > 0,
                "„${monster.name}“ verlangt keine Opfer-Stufensumme.",
            )
        }

        // Umgekehrt: Jedes Ritualmonster braucht einen Zauber, der es beschwoert.
        Katalog.alle.filterIsInstance<Karte.Monster>()
            .filter { it.beschwoerungsart == Beschwoerungsart.RITUAL }
            .forEach { monster ->
                assertTrue(
                    ritualzauber.any { it.ritualmonsterId == monster.id },
                    "Fuer „${monster.name}“ gibt es keinen Ritualzauber.",
                )
            }
    }

    /**
     * Fallen und automatisch ausloesende Monstereffekte werden ohne Spielerdialog
     * aufgeloest. Verlangten sie ein waehlbares Ziel, koennte die Engine es nicht
     * bestimmen und der Effekt wuerde stillschweigend verpuffen.
     */
    @Test
    fun `automatisch ausloesende Effekte verlangen keine Zielwahl`() {
        Katalog.alle.filterIsInstance<Karte.Falle>().forEach { falle ->
            assertEquals(
                null,
                benoetigteZielwahl(falle.effekt),
                "Falle „${falle.name}“ verlangt eine Zielwahl, die niemand treffen kann.",
            )
        }

        Katalog.alle.filterIsInstance<Karte.Monster>()
            .filter { it.ausloeser != null && it.effekt != null }
            .forEach { monster ->
                assertEquals(
                    null,
                    benoetigteZielwahl(monster.effekt!!),
                    "„${monster.name}“ loest automatisch aus, verlangt aber eine Zielwahl.",
                )
            }
    }

    @Test
    fun `Fallen tragen immer einen Ausloeser mit passendem Kontext`() {
        Katalog.alle.filterIsInstance<Karte.Falle>().forEach { falle ->
            val ausloeser = falle.ausloeser
            assertTrue(
                ausloeser is Ausloeser.BeiGegnerischemAngriff ||
                    ausloeser is Ausloeser.BeiGegnerischerBeschwoerung,
                "Falle „${falle.name}“ hat einen Ausloeser, der im gegnerischen Zug nie greift.",
            )
            // Nur Angriffs-Fallen duerfen den Angriff abbrechen.
            if (enthaelt(falle.effekt) { it is Effekt.AngriffAbbrechen }) {
                assertTrue(
                    ausloeser is Ausloeser.BeiGegnerischemAngriff,
                    "„${falle.name}“ bricht einen Angriff ab, loest aber nicht bei einem Angriff aus.",
                )
            }
            // Nur Beschwoerungs-Fallen duerfen eine Beschwoerung annullieren.
            if (enthaelt(falle.effekt) { it is Effekt.BeschwoerungAnnullieren }) {
                assertTrue(
                    ausloeser is Ausloeser.BeiGegnerischerBeschwoerung,
                    "„${falle.name}“ annulliert eine Beschwoerung, loest aber nicht bei einer aus.",
                )
            }
        }
    }

    @Test
    fun `Kartenwerte bleiben im vorgesehenen Rahmen`() {
        Katalog.alle.forEach { karte ->
            assertTrue(karte.kosten in 0..10, "„${karte.name}“ kostet ${karte.kosten} Aether.")
            assertTrue(karte.name.isNotBlank(), "Karte ${karte.id} hat keinen Namen.")
            assertTrue(karte.text.isNotBlank(), "„${karte.name}“ hat keinen Kartentext.")
        }
        Katalog.alle.filterIsInstance<Karte.Monster>().forEach { monster ->
            assertTrue(monster.stufe in 1..5, "„${monster.name}“ hat Stufe ${monster.stufe}.")
            assertTrue(monster.angriff in 0..3500, "„${monster.name}“ hat ${monster.angriff} ANG.")
            assertTrue(monster.verteidigung in 0..3500, "„${monster.name}“ hat ${monster.verteidigung} VER.")
        }
    }

    @Test
    fun `alle Starterdecks sind regelkonform`() {
        Starterdecks.alle.forEach { deck ->
            val fehler = pruefeDeck(deck, Katalog.nachId)
            assertTrue(
                fehler.isEmpty(),
                "Starterdeck „${deck.name}“ ist nicht spielbar:\n" +
                    fehler.joinToString("\n") { " - ${it.meldung}" },
            )
        }
    }

    @Test
    fun `jede Fraktion hat genau ein Starterdeck`() {
        Fraktion.entries.filter { it.istFraktionsgebunden }.forEach { fraktion ->
            assertEquals(
                1,
                Starterdecks.alle.count { it.fraktion == fraktion },
                "Fraktion ${fraktion.anzeigename} braucht genau ein Starterdeck.",
            )
        }
    }

    private fun enthaelt(effekt: Effekt, praedikat: (Effekt) -> Boolean): Boolean = when {
        praedikat(effekt) -> true
        effekt is Effekt.Folge -> effekt.effekte.any { enthaelt(it, praedikat) }
        effekt is Effekt.Wenn ->
            enthaelt(effekt.dann, praedikat) || (effekt.sonst?.let { enthaelt(it, praedikat) } ?: false)
        else -> false
    }
}
