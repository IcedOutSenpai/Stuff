pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "aetherbruch"

include(":core")
include(":protocol")
include(":server")

// Das Android-Modul wird nur eingebunden, wenn ein Android SDK vorhanden ist.
// Ohne SDK (z. B. in einer reinen JVM-Umgebung) laesst sich das Android Gradle
// Plugin nicht aufloesen und wuerde die gesamte Konfiguration scheitern lassen --
// auch fuer :core, :protocol und :server, die davon voellig unabhaengig sind.
// Android Studio und die CI setzen ANDROID_HOME bzw. legen local.properties an
// und bekommen dadurch den vollstaendigen Build inklusive App.
val androidSdkVerfuegbar =
    !System.getenv("ANDROID_HOME").isNullOrBlank() ||
        !System.getenv("ANDROID_SDK_ROOT").isNullOrBlank() ||
        file("local.properties").exists()

if (androidSdkVerfuegbar) {
    include(":app")
} else {
    logger.lifecycle(
        "Kein Android SDK gefunden (ANDROID_HOME/ANDROID_SDK_ROOT/local.properties) -- " +
            "Modul :app wird uebersprungen. :core, :protocol und :server bauen normal."
    )
}
