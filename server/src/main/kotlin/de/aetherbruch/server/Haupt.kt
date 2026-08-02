package de.aetherbruch.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

/**
 * Startet den Duellserver.
 *
 * Port ueber die Umgebungsvariable PORT einstellbar, damit derselbe Aufruf im
 * Container und auf einem Rechner im Heimnetz funktioniert. Gebunden wird an
 * 0.0.0.0, sonst waere der Server vom Telefon aus nicht erreichbar.
 */
fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val vermittlung = Vermittlung()

    println("AETHERBRUCH-Duellserver startet auf Port $port.")
    println("Die App verbindet sich mit ws://<ip-dieses-rechners>:$port/duell")

    embeddedServer(Netty, port = port, host = "0.0.0.0") {
        duellserver(vermittlung)
    }.start(wait = true)
}
