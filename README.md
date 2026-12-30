# SupplierOps

Backend per la gestione del procurement aziendale: fornitori, catalogo prodotti, richieste di
offerta (RFQ), offerte, ordini d'acquisto con approvazione, consegne, incidenti e KPI per
fornitore. Monolite modulare Java/Spring Boot con API REST, PostgreSQL, Flyway e test su database
reale; dalla M13 ha anche una SPA React/TypeScript/Tailwind servita dalla stessa origine.

**Stato attuale: M14.6 completata (29/12/2026).** Il ciclo core è coperto dall'interfaccia web
(anagrafiche, RFQ, offerte e confronto, ordini con approvazione, consegne, incidenti, utenti,
account e impostazioni); i KPI hanno grafici SVG/CSS senza librerie esterne e la Panoramica mostra
i dati reali. La sezione locale `/intake` collega il browser al workflow n8n tramite un ponte
autenticato del backend; il ramo `Webhook` manda ogni PDF valido con testo al modello configurato
(l'allowlist per impronta resta solo nel form pubblico dimostrativo). Backend **430 test**,
frontend **216 test in 49 file**; lint, formato, build e suite complete verdi.

## Demo

**Demo online:** <https://supplierops-demo.onrender.com> — Swagger UI:
<https://supplierops-demo.onrender.com/swagger-ui/index.html>. Container su Render Free (Francoforte)
con PostgreSQL 18 gestito su Neon (`aws-eu-central-1`). Il database è **usa-e-getta** e i dati sono
finti. n8n non è ospitato sulla demo pubblica (Render Free non lo tiene stabile): l'intake si
dimostra in locale e il ponte resta spento (`Solo in locale · Non attivo`).

**Credenziali demo** (password comune `Demo-Password-2026!`):

| Ruolo | Email |
|---|---|
| `PROCUREMENT_MANAGER` | `pm1@demo.supplierops.example` |
| `PROCUREMENT_MANAGER` | `pm2@demo.supplierops.example` |
| `BUYER` | `buyer@demo.supplierops.example` |
| `VIEWER` | `viewer@demo.supplierops.example` |

Con `SUPPLIEROPS_DEMO_SEED=true` il seeder crea utenti, tre fornitori, quattro prodotti e due
richieste (la prima aggiudicata con offerte, ordine approvato da un PM diverso dal buyer, consegna
parziale e incidente; la seconda `RFQ-2026-000002`, `SENT`, scadenza `31/12/2030`). È idempotente;
database vuoto: `SUPPLIEROPS_DEMO_SEED=false`.

Render Free va in cold start dopo 15 minuti (la prima richiesta può richiedere qualche minuto); il
login accetta 10 tentativi ogni 5 minuti per IP+email (`429` con `Retry-After`). Smoke test:
`.\scripts\smoke-test.ps1 -BaseUrl http://localhost:8080 -Email buyer@demo.supplierops.example -Password 'Demo-Password-2026!'`
(equiv. bash in `scripts/smoke-test.sh`). La demo pubblica non configura intake né webhook n8n;
per ricrearla si applica `render.yaml` con Neon PostgreSQL 18 in `aws-eu-central-1` (URL diretta
senza `-pooler`, `sslmode=require`, `POSTGRES_USER=neondb_owner`).

## Interfaccia web

La SPA (React, TypeScript, Tailwind, React Router, TanStack Query) è servita dal jar sulla stessa
origine dell'API. La barra laterale ha tre gruppi: **Generale** (Panoramica, Fornitori, Prodotti,
KPI fornitori), **Approvvigionamento** (Richieste di offerta, Ordini, Incidenti, Intake da PDF) e
**Amministrazione** (Utenti, solo `ADMIN`). La riga utente in fondo apre **Account e impostazioni**
(`/settings`): profilo, aspetto (tema chiaro/scuro/sistema, barra laterale, righe per pagina) e
sicurezza (password e sessioni attive con revoca). Le consegne non hanno una voce di menu: si
leggono e si registrano dalla pagina dell'ordine.

- **Sessione**: login con credenziali demo o «Usa credenziali demo»; refresh token in cookie
  `HttpOnly`/`Secure`/`SameSite=Strict`, access token solo in memoria, CSRF; uscita.
- **Panoramica**: saluto, pulsanti per ruolo (`Gestione utenti` ADMIN, `+ Nuova richiesta di
  offerta` PM/BUYER), quattro contatori reali con lineetta neutra a zero, «Ordini da gestire»
  (numero, fornitore, badge stato/adempimento, importo), «Incidenti aperti e prossime richieste»
  (tipo, ordine, descrizione, badge, RFQ in scadenza), mini-card fornitori/prodotti/KPI/Intake.
- **Anagrafiche**: fornitori con contatti, prodotti con SKU maiuscolo, ricerca/filtri/paginazione;
  scrittura PM/BUYER, lettura per tutti i ruoli autenticati.
- **RFQ e offerte**: bozze con righe e invitati, invio/chiusura/annullamento, numero
  `RFQ-anno-######`; offerte per conto di un fornitore invitato, presentazione/ritiro, confronto
  neutro in matrice e selezione della vincitrice.
- **Ordini, consegne e incidenti**: ordine dall'offerta selezionata (`PO-anno-######`, snapshot
  righe, approvazione PM diverso dal creatore, annullamento); consegne su ordini `APPROVED` con
  residuo per riga; incidenti aperti dall'ordine e chiusi con nota obbligatoria.
- **KPI fornitori**: elenco con card per fornitore (avatar, quattro indicatori, barrette animate da
  zero) e dettaglio con quattro card, anelli e scala lead time animati da zero, «Flusso ordini» a
  tre nodi e «Incidenti per tipo» a chip; `null` = «—», mai `0%`.
- **Intake da PDF**: `/intake` e card in Panoramica sempre presenti; ponte spento = card oscurata e
  non cliccabile con «Solo in locale · Non attivo»; ponte attivo = «Apri ›» e upload per PM/BUYER.
- **Ricerca globale**: `Ctrl/⌘K` o `/search?q=…`; parte da **1 carattere** ovunque (campo e API),
  con attesa di battitura, chip di sezione, risultati cliccabili e ricerca nelle pagine dell'app.
- **Assistente in sola lettura**: pannello fisso in basso a destra (presente in tutte le schermate
  autenticate, non nel login). Risponde su ordini, confronto offerte, incidenti e KPI citando i
  documenti con collegamenti alle loro pagine; non crea, non modifica e non approva nulla. Si chiude
  con `Esc` o con la X, la conversazione resta nella sessione del browser cambiando pagina. Con
  l'assistente spento il pannello spiega che non è configurato e non invia nulla.

Il server resta l'autorità su permessi, stati, quantità e ambito («solo proprie» per il `BUYER`):
`VIEWER` e `ADMIN` leggono soltanto, «Approva»/«Rifiuta» sono solo per `PROCUREMENT_MANAGER`, la
gestione utenti solo per `ADMIN`. Gli errori arrivano con il codice vero (`ProblemDetail`).

## Architettura e stack

- Java 21, Spring Boot 4.2.0 (Web MVC, Data JPA/Hibernate, Flyway, Actuator), Spring Security 7
  (resource server JWT HS256), Bean Validation, springdoc OpenAPI 3 / Swagger UI.
- PostgreSQL 18, schema solo Flyway (`ddl-auto=validate`), migrazioni `V1`–`V10`. Moduli `user`,
  `supplier`, `catalog`, `rfq`, `offer`, `order`, `delivery`, `incident`, `report`, `search`,
  `intake`, `assistant`, con `web`, `service`, `repository`, `domain`, `dto` senza accesso ai
  repository altrui; `demo` è infrastruttura e scrive solo tramite i service.
- Docker multi-stage (fase Node per la SPA, JRE 21 Temurin non root, healthcheck), Docker Compose e
  Blueprint Render.
- Frontend: Vite, React, TypeScript, Tailwind, React Router, TanStack Query, react-hook-form,
  ESLint, Prettier, Vitest + Testing Library; grafici SVG/CSS senza librerie.
- Test: JUnit 5, Mockito, Testcontainers su PostgreSQL reale; CI GitHub Actions (Maven + frontend).
  Swagger UI attiva di default (`SPRINGDOC_ENABLED=false` la spegne).

## Avvio locale

Prerequisiti: JDK 21, Docker Desktop attivo (database e test d'integrazione), nessuna installazione
di Maven (wrapper `mvnw`); Node LTS 24 (`frontend/.nvmrc`) solo per la SPA.

```powershell
Copy-Item .env.example .env      # impostare POSTGRES_PASSWORD e SUPPLIEROPS_JWT_SECRET (>= 32 byte)
docker compose up --build
docker compose ps                # attendere "healthy"
# SPA: http://localhost:8080/login · Swagger UI: http://localhost:8080/swagger-ui/index.html
```

`GET /actuator/health` risponde `200` con `{"status":"UP"}`. Se la porta 8080 è occupata:
`$env:APP_PORT=8090; docker compose up --build`. Stop: `docker compose down` (dati nel volume);
`docker compose down -v` cancella il database. Solo database: `docker compose up -d postgres` e
`.\mvnw spring-boot:run`. Sviluppo SPA: `cd frontend; npm install; npm run dev` (Vite su
`http://localhost:5173`, proxy `/api` e `/actuator` verso `http://localhost:8080`). Senza
`SUPPLIEROPS_JWT_SECRET` l'applicazione non parte; al primo avvio, con database vuoto e
`SUPPLIEROPS_BOOTSTRAP_ADMIN_EMAIL`/`PASSWORD`, viene creato un admin BCrypt.

## Configurazione

Le variabili d'ambiente hanno precedenza su `.env`; `.env.example` contiene solo segnaposto.

| Variabile | Uso | Default |
|---|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | database, utente, password | `supplierops`, `supplierops`, **obbligatoria** |
| `POSTGRES_PORT`, `POSTGRES_HOST` | porta/host del database | `5432`, `localhost` (`postgres` in Compose) |
| `SPRING_DATASOURCE_URL` | URL JDBC completo (database gestito con TLS) | composto da host/porta/nome |
| `SUPPLIEROPS_JWT_SECRET` | segreto HMAC degli access token (≥ 32 byte) | **obbligatorio**: l'avvio fallisce senza |
| `SUPPLIEROPS_BOOTSTRAP_ADMIN_EMAIL`, `_PASSWORD` | primo admin su database vuoto | vuote: nessun bootstrap |
| `SPRINGDOC_ENABLED` | Swagger UI e `/v3/api-docs` | `true`; con `false` rispondono `404` |
| `SUPPLIEROPS_DEMO_SEED`, `SUPPLIEROPS_DEMO_PASSWORD` | dati dimostrativi e password comune | `false` (`true` in Compose), password demo |
| `SUPPLIEROPS_INTAKE_API_KEY` | chiave `X-Intake-Key` dell'endpoint di intake | assente: endpoint `503` |
| `SUPPLIEROPS_N8N_INTAKE_WEBHOOK_URL` | URL webhook n8n del ponte `/intake` | assente: ponte spento (`enabled:false`) |
| `SUPPLIEROPS_ASSISTANT_URL`, `_MODEL`, `_API_KEY` | base del provider OpenAI-compatibile (Groq, Gemini, OpenAI, Ollama), modello e chiave | vuoti: assistente spento (`enabled:false`, chat `503`) |
| `SUPPLIEROPS_BUSINESS_ZONE` | fuso delle date di business e anno dei numeri | `UTC` (IANA, es. `Europe/Rome`) |
| `SUPPLIEROPS_WEB_COOKIE_SECURE` | attributo `Secure` del cookie refresh SPA | `true`; profilo `dev` lo spegne |
| `SPRING_PROFILES_ACTIVE` | profilo Spring (`dev` per cookie senza `Secure` in HTTP) | vuoto |
| `SUPPLIEROPS_TRUST_FORWARDED_FOR`, `_TRUSTED_PROXY_COUNT` | IP client dietro proxy per il rate limit | `false`, `1` |
| `APP_PORT`, `PORT`, `DB_POOL_MAX_SIZE`, `DB_POOL_MIN_IDLE` | porte e pool Hikari | `8080`, `8080`, `5`, `1` |

Durate dei token, issuer, audience, rate limit e pulizia dei refresh token sono in `application.yml`
sotto `supplierops.security`. Su Render il pool è a 3 e la connessione Neon è diretta (senza
`-pooler`) per Flyway e i lock di sessione.

## API

Tutte le API sono sotto `/api/v1`; gli errori usano `ProblemDetail` (RFC 9457) con `code` stabile e
`errors[]` per i campi. Schemi ed esempi completi: Swagger UI `/swagger-ui/index.html`, JSON
`/v3/api-docs`.

| Area | Endpoint principali | Note |
|---|---|---|
| Autenticazione | `/auth/login`, `/refresh`, `/logout`, `/auth/me`; `/auth/web/login`, `/refresh`, `/logout`, `/csrf` | JWT 15 min, refresh 7 giorni con rotazione; cookie SPA e CSRF |
| Utenti e account | `/users` (ADMIN), `/users/me`, `/users/me/preferences`, `/users/me/sessions`, `PUT /users/me/password` | ruoli, attivazione, profilo, preferenze, revoca sessioni |
| Anagrafiche | `/suppliers`, `/suppliers/{id}/contacts`, `/products` | ricerca, filtri, paginazione; scrittura PM/BUYER |
| RFQ | `/rfqs`, `/rfqs/{id}/send`, `/close`, `/cancel`, `/lines`, `/suppliers` | numero `RFQ-anno-######`, stato e inviti |
| Offerte | `/rfqs/{id}/offers`, `/offers/comparison`, `/selection`; `/offers/{id}` | confronto neutro, selezione unica |
| Ordini | `/orders`, `/orders/{id}/submit`, `/approve`, `/reject`, `/cancel` | approvazione a un livello, PM diverso dal creatore |
| Consegne | `/orders/{id}/deliveries`, `/deliveries/{id}` | solo ordini `APPROVED`, residuo per riga |
| Incidenti | `/incidents`, `/incidents/{id}/resolve`, `/reject`, `/orders/{id}/incidents` | nota obbligatoria, stato e tipo |
| KPI | `/reports/suppliers`, `/reports/suppliers/{id}` | `value`, `numerator`, `denominator`; `denominator=0` → `null` |
| Ricerca | `GET /search?q=<testo>&types=...` | cinque sezioni, al massimo 5 voci ciascuna + `total` |
| Intake | `POST /intake/offers` (`X-Intake-Key`); ponte `/intake/bridge`, `/intake/bridge/offers` | intake da documento e sezione locale |
| Assistente | `GET /assistant/status`, `POST /assistant/chat` | sola lettura, citazioni verificate, `503 assistant_not_configured` / `assistant_unavailable` |
| Pubblico | `/actuator/health`, `/swagger-ui/**`, `/v3/api-docs/**` | stato complessivo; Swagger disattivabile |

**Ricerca globale.** `q` richiede da **1 a 100 caratteri** dopo gli spazi esterni; `%`, `_` e `!`
sono letterali. Sezioni: `suppliers`, `products`, `rfqs`, `orders`, `incidents` (un nome sconosciuto
risponde `400`). La risposta ha sempre cinque sezioni con al massimo 5 voci e il `total`; l'ordine
mette prima chi inizia con il termine, poi chi lo contiene. È ricerca testuale (`ILIKE`), non
paginata, senza utenti né offerte; rispetta l'ambito del `BUYER` anche nel `total`. L'interfaccia
parte dal primo carattere con attesa di battitura e cerca anche nelle pagine dell'app.

## Intake locale con n8n

`POST /api/v1/intake/offers` (`X-Intake-Key`) valida una bozza con idempotenza per impronta. La
sezione `/intake` usa il ponte autenticato: `GET /api/v1/intake/bridge` restituisce solo
`{ "enabled": boolean }`; `POST /api/v1/intake/bridge/offers` (PM/BUYER) verifica il PDF (≤ 1 MB,
firma `%PDF-`), lo inoltra come multipart al webhook configurato con
`SUPPLIEROPS_N8N_INTAKE_WEBHOOK_URL` e traduce l'esito in `201`/`200`, `422` con `errors[]`, `409`,
`413` o `503` (`intake_bridge_not_configured` / `intake_bridge_unavailable`). Con il ponte spento
card e pagina restano visibili ma disabilitate.

Il workflow in `n8n/workflows/smart-offer-intake.json` (senza credenziali) ha tre ingressi:

- **Form pubblico** (dimostrativo, senza modello): controlla il PDF, calcola l'impronta e cerca
  l'estrazione in `n8n/replay/extractions.json`; solo i cinque PDF sintetici in `n8n/samples/` sono
  accettati (allowlist per impronta), gli altri sono «documento non accettato».
- **Avvio manuale** (locale, con modello): legge il PDF da `/files`, estrae il testo e chiama il
  modello configurato (`cloud` compatibile Anthropic Messages, `ollama` o `openai` compatibile).
- **Webhook** (ponte `/intake`, JSON): stessi controlli con nodi propri ma **nessuna allowlist**;
  ogni PDF valido con testo arriva al modello configurato (senza testo o illeggibile →
  `document_not_accepted`). Richiede `EXTRACTION_MODEL` (altrimenti `503` dal ponte); il lettore
  normalizza VAT, `rfqNumber` in maiuscolo, valuta, date, SKU e prezzi (anche `1.234,56`) e degrada
  una risposta non JSON in `issues[]` con `field: "body"`, che il backend riporta nel `422` insieme
  ai motivi per campo (`modelIssues`). Il form pubblico non raggiunge i nodi modello né il ponte.

```powershell
docker build -t supplierops-n8n:local -f n8n/Dockerfile n8n
docker run -d --name supplierops-n8n --memory=512m -p 5680:10000 -v supplierops-n8n-data:/home/node/.n8n `
  -e SUPPLIEROPS_BASE_URL=http://host.docker.internal:8080 -e SUPPLIEROPS_INTAKE_API_KEY=<chiave> `
  -e WEBHOOK_URL=http://localhost:5680/ -e N8N_HOST=localhost -e N8N_PROTOCOL=http -e N8N_SECURE_COOKIE=false `
  supplierops-n8n:local
# Per il ponte: EXTRACTION_MODEL + provider cloud|ollama|openai (EXTRACTION_CLOUD_URL/API_KEY o OLLAMA_URL)
docker exec supplierops-n8n n8n import:workflow --input=/files/workflows/smart-offer-intake.json
docker exec supplierops-n8n n8n publish:workflow --id=supplieropsIntak; docker restart supplierops-n8n
```

`scripts/n8n-use.ps1 -Profile ollama|groq|anthropic` ricrea il container con i file locali ignorati
`.env.n8n-*`. Webhook per l'app in locale: `http://host.docker.internal:5680/webhook/intake-offerta-webhook`
(in Compose con n8n sulla rete interna: `http://n8n:10000/webhook/intake-offerta-webhook`). Senza
n8n il progetto si avvia, si testa e passa la CI; il workflow **non gira in CI**.

## Assistente in sola lettura

`GET /api/v1/assistant/status` dice se l'assistente è configurato (`{ "enabled": boolean }`, nessun
segreto né indirizzo). `POST /api/v1/assistant/chat` accetta `{ "message": "...", "history": [...] }`
(domanda 1–1000 caratteri, al massimo 6 turni precedenti con ruolo `user`/`assistant`) e risponde
`{ "answer", "citations": [{ "id", "type", "label", "href" }], "toolCallsUsed" }`.

- **Sola lettura per costruzione**: il modulo non espone alcuno strumento di scrittura. Le dodici
  letture disponibili (ricerca globale, ordini e loro consegne/incidenti, RFQ con offerte e
  confronto, offerta, fornitore, prodotto, KPI per fornitore, incidenti) passano dai service
  esistenti con l'identità del token: permessi e ambito «solo proprie» del `BUYER` valgono come
  nelle API, e un documento fuori ambito resta invisibile. Nessuno strumento sugli utenti.
- **Citazioni verificate dal server**: `citations[]` contiene solo record restituiti dagli
  strumenti in quel turno, con la rotta dell'interfaccia (`/orders/:id`, `/reports/:supplierId`, …).
  Un identificativo inventato dal modello non diventa una citazione e viene sostituito nel testo.
- **Digest del dominio**: le regole (ruoli, stati, vincoli v1, KPI, errori) stanno in
  `src/main/resources/assistant/domain-digest.md`, breve e versionato, letto dal classpath.
- **Configurazione**: `SUPPLIEROPS_ASSISTANT_URL` (base del provider, il client aggiunge
  `/chat/completions`), `SUPPLIEROPS_ASSISTANT_MODEL` e `SUPPLIEROPS_ASSISTANT_API_KEY` (facoltativa
  per un Ollama locale). Senza indirizzo o modello l'assistente è spento: `503
  assistant_not_configured`; provider irraggiungibile, `500`/`429`, timeout o risposta illeggibile
  danno `503 assistant_unavailable`. Al massimo 4 passaggi di lettura per domanda, 20 domande al
  minuto per utente e IP (`429 too_many_attempts` con `Retry-After`).
- **Nessuna dipendenza nuova**: la chiamata al modello è un `RestClient` con il protocollo Chat
  Completions OpenAI-compatibile; nessuna tabella, nessuna migrazione, nessuna conversazione salvata.

```powershell
# Ollama locale, esempio
docker run -d -p 11434:11434 ollama/ollama
# poi, nell'app: SUPPLIEROPS_ASSISTANT_URL=http://localhost:11434/v1 e SUPPLIEROPS_ASSISTANT_MODEL=qwen2.5-coder:7b
```

## Test

```powershell
.\mvnw.cmd -B verify      # backend: 461 test (unitari, API, Testcontainers PostgreSQL 18)
cd frontend
npm run lint; npm run format:check; npm run test; npm run build   # 223 test in 50 file
```

I test API e d'integrazione usano HTTP reale e `postgres:18-alpine` con Testcontainers: **Docker deve
essere attivo**. La suite backend include matrice di sicurezza, test end-to-end, concorrenza,
seeder, ricerca globale, ponte intake (`IntakeBridgeApiTest`, 10 test), guardia del workflow
(`N8nWorkflowStructureTest`, 10 test: tre ingressi, un solo validatore/normalizzatore/endpoint,
`Webhook` senza allowlist, nessun nodo modello raggiungibile dal form pubblico) e l'assistente con un
provider finto in-process (`AssistantApiTest` 9, `AssistantGoldenQuestionsTest` 8 con le domande
d'oro, `AssistantScopeApiTest` 3 sull'ambito di due buyer, `AssistantDisabledApiTest` 2,
`AssistantRateLimitApiTest` 1, `AssistantToolContextTest` 6). La CI (`.github/workflows/ci.yml`)
esegue job Maven e frontend (lint, formato, test, build); il workflow n8n non è richiesto e i test
non chiamano modelli esterni.

## Struttura

```text
src/main/java/com/supplierops/  common, user, supplier, catalog, rfq, offer, order, delivery,
                                 incident, report, search, intake, assistant, demo
src/main/resources/              application.yml, db/migration/V1..V10, assistant/domain-digest.md, spa/ (nell'immagine)
src/test/java/com/supplierops/   test unitari, API, integrazione e guardie del workflow
frontend/                        api, auth, components, pages, preferences, theme, lib, test
n8n/                             workflow, prompt, schema, replay, samples, Dockerfile
Dockerfile · compose.yaml · render.yaml · scripts/ · .github/workflows/ci.yml
```

Ogni modulo espone `web`, `service`, `repository`, `domain`, `dto` senza accedere ai repository
altrui; l'OpenAPI è generato dal codice su `/v3/api-docs`.

## Limiti noti principali

- **Demo gratuita**: Render Free va in cold start dopo 15 minuti; Neon Free ha limiti di spazio,
  connessioni e ore di calcolo; database usa-e-getta e credenziali demo pubbliche per scelta.
- **Rate limit e ruoli**: contatori in memoria per istanza (logout/riavvio li azzerano; IP da
  `X-Forwarded-For` solo con `SUPPLIEROPS_TRUST_FORWARDED_FOR=true`); modifiche a ruoli o
  disattivazione valgono entro l'access token (15 min); `app_user` senza `@Version`.
- **Ricerca e KPI**: ricerca `ILIKE` senza full-text/rilevanza/accenti, massimo 5 voci per sezione,
  nessun utente/offerta, incidenti senza filtro `q`; KPI senza `EXPLAIN ANALYZE` né indice su
  `approved_at`.
- **Intake**: n8n non è ospitato sulla demo pubblica; il form pubblico accetta solo i cinque PDF
  sintetici (allowlist), il ponte `Webhook` manda ogni PDF valido con testo al modello. Rate limit
  in memoria, idempotenza legata al corpo della bozza (`409` se cambia), solo PDF sintetici.
- **Interfaccia web**: consegne dall'ordine, nessuna registrazione dalla login, preferenze salvate
  per utente; splash rimossa dopo 15 s se il bundle non parte; pulizia refresh token oltre 30 giorni
  è l'unica cancellazione fisica (solo sicurezza).
- **Assistente**: risponde solo con un provider configurato (senza chiave o modello resta spento);
  al massimo 4 passaggi di lettura per domanda, contatore del rate limit in memoria per istanza,
  conversazione non salvata (si perde ricaricando la pagina); digest del dominio da aggiornare a mano
  quando cambiano le regole; la qualità della sintesi dipende dal modello scelto, mentre sola
  lettura, ambito e citazioni non dipendono da lui.





