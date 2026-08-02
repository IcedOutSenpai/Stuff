// Bewusst kein `plugins {}`-Block mit Android-Plugins hier: ein `apply false`
// wuerde das Android Gradle Plugin bereits waehrend der Root-Konfiguration
// aufloesen und damit auch reine JVM-Builds ohne Android SDK scheitern lassen.
// Die Plugins werden ausschliesslich in den Modulen deklariert, die sie brauchen.

tasks.register("engineTest") {
    group = "verification"
    description = "Fuehrt die Tests aller reinen JVM-Module aus (ohne Android)."
    dependsOn(
        subprojects
            .filter { it.name != "app" }
            .map { "${it.path}:test" }
    )
}
