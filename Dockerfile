# syntax=docker/dockerfile:1

# =====================================================================
# Fase Node: costruisce la SPA (Vite + React + TypeScript + Tailwind).
# Il lockfile è versionato: `npm ci` installa esattamente quelle versioni.
# Gli artefatti finiscono in `dist/`, che la fase Maven copia nelle
# risorse statiche dell'applicazione (classpath:/spa/).
# =====================================================================
FROM node:24-alpine AS frontend

WORKDIR /workspace/frontend

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci

COPY frontend/ ./
RUN npm run build

# =====================================================================
# Immagine di build: JDK 21 Temurin, stessa distribuzione della CI.
# Il build usa il Maven Wrapper versionato nel repository: nessuna
# versione di Maven scritta a mano e nessuna installazione esterna.
# =====================================================================
FROM eclipse-temurin:21-jdk AS build

WORKDIR /workspace

# Il wrapper e il pom si copiano prima del codice: se cambia solo il codice
# Docker riusa lo strato con le dipendenze già scaricate.
COPY mvnw ./
COPY .mvn .mvn
COPY pom.xml ./
# Su Windows il bit di esecuzione può non essere registrato nel checkout.
RUN chmod +x mvnw

# Il primo build scarica Maven e tutte le dipendenze: è lento per costruzione.
# I test non compilano nell'immagine: girano nella CI, non nel build di deployment.
RUN ./mvnw -B -Dmaven.test.skip=true -DskipTests dependency:go-offline

COPY src ./src
# La SPA costruita nella fase Node entra nelle risorse statiche del jar:
# l'applicazione la serve dalla stessa origine dell'API (nessun CORS).
COPY --from=frontend /workspace/frontend/dist ./src/main/resources/spa
RUN ./mvnw -B -Dmaven.test.skip=true -DskipTests package

# =====================================================================
# Immagine di runtime: solo JRE 21 Temurin, processo non root e healthcheck.
# =====================================================================
FROM eclipse-temurin:21-jre

WORKDIR /app

# curl serve solo all'HEALTHCHECK; l'utente applicativo non ha privilegi.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 supplierops \
    && useradd --system --uid 10001 --gid supplierops --home-dir /app \
       --shell /usr/sbin/nologin supplierops

COPY --from=build /workspace/target/supplierops-*.jar /app/app.jar
RUN chown -R supplierops:supplierops /app

USER 10001:10001

# La piattaforma può impostare PORT (Render usa 10000 di default); in locale 8080.
ENV PORT=8080
EXPOSE 8080

# Il piano gratuito ha poca memoria: la JVM usa una percentuale del limite del
# container, non un valore assoluto che cambierebbe con il piano.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]

# Flyway, il seed e un database con scale-to-zero possono richiedere tempo al
# primo avvio: il periodo di grazia evita di dichiarare "unhealthy" troppo presto.
HEALTHCHECK --interval=30s --timeout=5s --start-period=120s --retries=3 \
    CMD curl --fail --silent --show-error "http://127.0.0.1:${PORT}/actuator/health" \
        > /dev/null || exit 1
