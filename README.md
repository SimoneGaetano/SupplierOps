# SupplierOps

Backend per la gestione del processo di procurement aziendale: fornitori, catalogo prodotti,
richieste di offerta (RFQ), offerte, ordini d'acquisto con approvazione, consegne e incidenti.
Progetto portfolio per candidature **Junior Java Backend Developer**: monolite modulare, API REST,
PostgreSQL, migrazioni versionate e test su database reale.

**Stato attuale: M1 — Fondamenta e setup.** L'applicazione si avvia, applica le migrazioni Flyway
su PostgreSQL 18 ed espone solo `health` e `info` di Actuator. Le funzionalità di dominio arrivano
con M2 (utenti e accesso) e M3 (fornitori e catalogo); il piano completo è in `TASK.md`.

## Stack

- Java 21, Spring Boot 4.2.0 (Web MVC, Data JPA/Hibernate, Flyway, Actuator)
- PostgreSQL 18 in Docker Compose; lo schema è gestito solo da Flyway (`ddl-auto=validate`)
- Maven Wrapper (`mvnw`): non serve Maven installato
- JUnit 5 + Testcontainers su PostgreSQL reale (nessun H2), GitHub Actions per la CI

## Prerequisiti

- JDK 21 (`JAVA_HOME` impostato oppure `java` nel `PATH`; verificato con 21.0.10)
- Docker Desktop in esecuzione (serve per il database locale **e** per i test d'integrazione)
- Nessuna installazione di Maven: il wrapper scarica Maven 3.9.16 la prima volta

## Avvio locale

```powershell
# 1. configurazione locale (il file .env è escluso da Git)
Copy-Item .env.example .env      # bash: cp .env.example .env
#    poi sostituire POSTGRES_PASSWORD dentro .env

# 2. database PostgreSQL 18
docker compose up -d
docker compose ps                # attendere lo stato "healthy"

# 3. applicazione (Spring legge .env da solo, non serve esportare variabili)
.\mvnw spring-boot:run           # bash: ./mvnw spring-boot:run

# 4. verifica
Invoke-RestMethod http://localhost:8080/actuator/health
```

`GET /actuator/health` risponde `200` con `{"status":"UP"}` e il componente `db` in stato `UP`.
Se la porta 8080 è occupata: `.\mvnw spring-boot:run "-Dspring-boot.run.arguments=--server.port=8090"`.
Stop del database: `docker compose down` (i dati restano nel volume); `docker compose down -v` li cancella.

### Configurazione

| Variabile | Uso | Default |
|---|---|---|
| `POSTGRES_DB` | nome del database | `supplierops` |
| `POSTGRES_USER` | utente del database | `supplierops` |
| `POSTGRES_PASSWORD` | password del database | **nessuno**: obbligatoria in `.env` |
| `POSTGRES_PORT` | porta esposta dall'host | `5432` |
| `POSTGRES_HOST` | host usato dall'applicazione | `localhost` |

Le variabili di ambiente hanno precedenza su `.env`; nessuna credenziale reale è nel repository
(`.env.example` contiene solo segnaposto).

## Test

```powershell
.\mvnw -B verify        # bash: ./mvnw -B verify
```

Esegue compilazione, test e packaging. Il test d'integrazione avvia un container
`postgres:18-alpine` con Testcontainers, applica le migrazioni Flyway e verifica connessione e
`schema_history`: **Docker deve essere attivo**, altrimenti il test fallisce (non viene saltato in
silenzio). Solo i test: `.\mvnw -B test`.

## Struttura

```
src/main/java/com/supplierops
  SupplierOpsApplication.java        punto di ingresso
  common/{config,error,pagination,security}
  user  supplier  catalog  rfq  offer  order  delivery  incident  report
src/main/resources
  application.yml                    configurazione (nessun segreto)
  db/migration/V1__initial_baseline.sql
src/test/java/com/supplierops/DatabaseIntegrationTest.java
compose.yaml                         PostgreSQL 18 + volume + healthcheck
.github/workflows/ci.yml             build e test su push e pull request
```

Ogni modulo ha i sottopackage `web`, `service`, `repository`, `domain`, `dto` e non accede ai
repository degli altri moduli. Requisiti, architettura, invarianti di dominio e roadmap sono in
`TASK.md`; la documentazione degli endpoint arriva con OpenAPI/Swagger UI insieme alle prime API.
