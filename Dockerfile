# Zweistufiger Build: Das fertige Abbild enthaelt nur die Laufzeit und den
# Server-Jar, nicht den Gradle-Cache und die Quellen.
FROM eclipse-temurin:17-jdk AS bauen
WORKDIR /bau
COPY gradle gradle
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY core core
COPY protocol protocol
COPY server server
# Ohne ANDROID_HOME bindet settings.gradle.kts das Modul :app nicht ein --
# genau deshalb braucht dieses Abbild kein Android SDK.
RUN chmod +x gradlew && ./gradlew --no-daemon :server:installDist

FROM eclipse-temurin:17-jre
WORKDIR /dienst
COPY --from=bauen /bau/server/build/install/server ./
ENV PORT=8080
EXPOSE 8080
ENTRYPOINT ["./bin/server"]
