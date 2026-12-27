# SupplierOps

Backend per la gestione del processo di procurement aziendale: fornitori, catalogo prodotti,
richieste di offerta (RFQ), offerte, ordini d'acquisto con approvazione, consegne e incidenti.
Progetto portfolio per candidature **Junior Java Backend Developer**: monolite modulare, API REST,
PostgreSQL, migrazioni versionate e test su database reale. Dalla M13 ha anche un'**interfaccia
web** (SPA React/TypeScript/Tailwind) servita dalla stessa origine dell'API.

**Stato attuale: M14.5 — Interfaccia web, parte 2b (completamento operativo)** (25/12/2026):
l'interfaccia web — SPA React/TypeScript/Tailwind servita dall'applicazione Spring sulla stessa
origine, con sessione sicura (refresh token in cookie `HttpOnly`, access token solo in memoria,
protezione CSRF), ricerca globale «mentre scrivi», temi chiaro/scuro/sistema, flussi transazionali
(richieste di offerta, offerte e confronto, ordini con approvazione) — si completa con **consegne**
(registrazione su ordini approvati, elenco nell'ordine, dettaglio), **incidenti** (elenco,
dettaglio, apertura dall'ordine, chiusura con nota obbligatoria), **gestione utenti per gli
amministratori** e **cambio password**, **scrittura delle anagrafiche** di fornitori (con contatti)
e prodotti. Il backend non cambia: le regole e i permessi restano sul server. Vedi «Interfaccia
web».

Il backend espone l'autenticazione JWT
con refresh token ruotati e revocabili, la gestione utenti riservata agli amministratori, le due
anagrafiche di dominio (**fornitori** con contatti e **prodotti**), le **richieste di offerta**
(creazione in bozza con righe e fornitori invitati, invio, chiusura e annullamento, con numero
leggibile `RFQ-anno-######`), le **offerte dei fornitori** (registrazione per conto di un fornitore
invitato, righe con prezzo unitario e tempi di consegna, presentazione con validità obbligatoria,
ritiro, **confronto** in una matrice ordinata per fornitore e **selezione della vincitrice**), gli
**ordini d'acquisto** (creazione manuale da un'offerta selezionata, numero `PO-anno-######`,
**snapshot immutabile** di descrizione, unità di misura, prezzo e tempi promessi, totali calcolati
dal server, ciclo `DRAFT → PENDING_APPROVAL → APPROVED | REJECTED` con approvazione a un solo
livello riservata a un `PROCUREMENT_MANAGER` **diverso da chi ha creato l'ordine**), **consegne**,
**incidenti** e **KPI per fornitore** con numeratore e denominatore esposti.

Il backend è **verificabile end-to-end e documentato**: OpenAPI e
Swagger UI sono attivi di default (spegnibili con `SPRINGDOC_ENABLED=false`, schema `bearer`
dichiarato), un test unico percorre l'intero ciclo dalla creazione del fornitore ai KPI finali, una
matrice di sicurezza copre tutte le aree, il `415` usa lo stesso formato `ProblemDetail` degli altri
errori, il login è protetto da un rate limit in memoria (10 tentativi ogni 5 minuti per coppia
IP+email, `429` con `Retry-After`) e un job giornaliero elimina i refresh token scaduti o revocati da
oltre 30 giorni.

Una consegna si registra **solo su un ordine approvato** e porta le quantità arrivate per riga: la
somma cumulata non supera mai la quantità ordinata, senza alcuna tolleranza (l'eccedenza risponde
`409` e non scrive nulla, nemmeno sulle righe valide dello stesso invio). L'adempimento dell'ordine
**non è un campo scrivibile**: passa a `PARTIALLY_RECEIVED` alla prima consegna parziale e a
`RECEIVED` solo quando **tutte** le righe raggiungono la quantità ordinata. Le consegne non si
annullano; un errore di registrazione si documenta con un **incidente**, collegato all'ordine e,
quando serve, a una consegna o a una riga: si apre con tipo e descrizione, si chiude con una nota, e
**non tocca quantità né stato di adempimento**. Un ordine con merce già registrata **non si annulla**
(`409 order_has_deliveries`). I totali delle offerte si calcolano in lettura, quelli degli ordini
sono memorizzati e riverificati prima dell'approvazione. Quattro indicatori per fornitore —
puntualità sulla data promessa, fill rate, lead time medio e tasso di incidenti — si calcolano a
richiesta su una finestra di date (default: ultimi 90 giorni), ogni voce espone numeratore e
denominatore, e **un denominatore zero vale `null`, non `0`**. Fornitori e prodotti non si
cancellano: si disattivano; offerte e ordini non si cancellano: si ritirano o si annullano. La
scrittura è riservata a `PROCUREMENT_MANAGER` e `BUYER`, con il `BUYER` limitato ai propri documenti;
`VIEWER` e `ADMIN` leggono tutto e non approvano. Lo schema è gestito da Flyway su PostgreSQL 18
(migrazioni `V1`–`V10`). Il piano completo è in `TASK.md`.

Dalla M11 esiste anche un **intake da documento**: un endpoint dedicato riceve i dati *estratti* da
un documento commerciale e crea una **bozza** di offerta (`source=INTAKE`), con idempotenza e
validazione stretta; un workflow n8n, esportato nel repository, trasforma un PDF in quella
chiamata. È un'estensione: **il core funziona senza** (vedi la sezione «Intake di offerte da
documento»).

## Demo

**Demo online:** <https://supplierops-demo.onrender.com> — Swagger UI:
<https://supplierops-demo.onrender.com/swagger-ui/index.html>. Gira in un container su Render
(piano Free, regione Francoforte) con PostgreSQL 18 gestito su Neon (`aws-eu-central-1`).

**Intake pubblico:** il form n8n **non è ospitato** sulla demo pubblica. È stato provato su Render Free
(512 MB): il workflow ha funzionato (bozze create, `422`, replay e rifiuti dei documenti non
riconosciuti), ma il servizio n8n non è risultato affidabile su quel piano (heap out of memory e
riavvii). Per questo l'intake resta **dimostrabile in locale** con i comandi della sezione «Intake di
offerte da documento». La demo online dell'applicazione e il database Neon dell'app restano invece
attivi: a non essere ospitata è solo l'estensione n8n, che è facoltativa e non fa parte del core.

La demo locale è la stessa applicazione:

```powershell
Copy-Item .env.example .env      # impostare POSTGRES_PASSWORD e SUPPLIEROPS_JWT_SECRET
docker compose up --build
# http://localhost:8080/swagger-ui/index.html
```

**Credenziali demo** (database e dati **finti**, il database è **usa-e-getta**: non inserire dati reali):

| Ruolo | Email | Password |
|---|---|---|
| `PROCUREMENT_MANAGER` | `pm1@demo.supplierops.example` | `Demo-Password-2026!` |
| `PROCUREMENT_MANAGER` | `pm2@demo.supplierops.example` | `Demo-Password-2026!` |
| `BUYER` | `buyer@demo.supplierops.example` | `Demo-Password-2026!` |
| `VIEWER` | `viewer@demo.supplierops.example` | `Demo-Password-2026!` |

Il seeder crea, con `SUPPLIEROPS_DEMO_SEED=true`: due `PROCUREMENT_MANAGER`, un `BUYER`, un `VIEWER`,
tre fornitori, quattro prodotti, **due richieste di offerta** — quella inviata con due offerte
presentate, selezione della vincitrice, ordine approvato da un PM diverso dal buyer, consegna parziale
(`PARTIALLY_RECEIVED`) e incidente aperto, e la richiesta dedicata all'intake `RFQ-2026-000002`
(`SENT`, righe `DEMO-001`…`DEMO-004`, tre fornitori invitati, scadenza `31/12/2030`, senza offerte) —
e i dati collegati alla prima. È idempotente: riavviare l'applicazione non duplica e non modifica
nulla (la richiesta dedicata non si tocca dopo l'invio). Se la trovasse annullata o scaduta, il seeder
si ferma e chiede di azzerare il database demo. Per un database vuoto impostare
`SUPPLIEROPS_DEMO_SEED=false`.

**Cold start:** sul piano gratuito Render spegne il servizio dopo 15 minuti senza traffico; la prima
richiesta successiva può richiedere da circa un minuto a qualche minuto (misurato **~164 s** dopo ~11 ore
di inattività; la seconda richiesta **~0,4 s**). Non è un guasto. **Rate limit:** il login accetta
dieci tentativi ogni cinque minuti per coppia IP+email; l'undicesimo risponde `429` con `Retry-After`.
Dietro il proxy di Render l'IP del client viene letto da `X-Forwarded-For` (il valore aggiunto dal
proxy), attivando `SUPPLIEROPS_TRUST_FORWARDED_FOR=true`; in locale l'opzione resta spenta.

**Smoke test** (URL, utente e password da argomenti o variabili; nessun segreto nel repository):

```powershell
# contro la demo pubblica
.\scripts\smoke-test.ps1 -BaseUrl https://supplierops-demo.onrender.com `
    -Email buyer@demo.supplierops.example -Password 'Demo-Password-2026!'

# contro il container locale
.\scripts\smoke-test.ps1 -BaseUrl http://localhost:8080 `
    -Email buyer@demo.supplierops.example -Password 'Demo-Password-2026!'
# bash: bash scripts/smoke-test.sh <base-url> buyer@demo.supplierops.example 'Demo-Password-2026!'
```

**Deploy riproducibile dell'applicazione:** la demo è già attiva su Render. Per ricrearla: creare un
progetto Neon con PostgreSQL 18 in `aws-eu-central-1` (Francoforte), applicare `render.yaml` su Render
e compilare le variabili `sync: false` con la URL JDBC **diretta** di Neon (host senza `-pooler`, con
`sslmode=require`), `POSTGRES_USER=neondb_owner` e `POSTGRES_PASSWORD`. Il segreto JWT viene generato da
Render. La connessione diretta serve a Flyway e ai lock di sessione; il pool Hikari è a 3. La demo
pubblica non configura `SUPPLIEROPS_INTAKE_API_KEY`: l'endpoint di intake resta spento (`503`) e
l'intake si dimostra in locale (vedi la sezione dedicata).

## Interfaccia web

![Cartolina di SupplierOps: composizione astratta geometrica nei colori del marchio](frontend/public/brand/supplierops-sfondo-3x2.svg)

**Aspetto e temi.** L'interfaccia ha tre stati di tema — **chiaro, scuro e sistema** (segue
`prefers-color-scheme`) — scelti dal **tasto unico** in alto a destra nella barra: un clic gira
chiaro → scuro → sistema e l'icona mostra lo stato attivo (sole, luna, schermo). La preferenza resta
nel browser (`localStorage`, chiave `so-theme`) e viene applicata **prima del primo paint**, quindi
ricaricando in scuro non si vede un lampo del tema chiaro. La palette parte dai **colori della
schermata di accesso** — i grigi del pannello (`#373737` fondo, `#4b4b4b` superfici, `#5a5a5a`
attenuate, `#6e6e6e` bordi), il bianco del testo, il rame `#A9471F` con la crema `#F9E9DF`, il blu
notte `#0B1220` del marchio. Il tema scuro è quella stessa famiglia neutra **un gradino più cupa**
(`#222222` fondo, `#2c2c2c` superfici, `#383838` attenuate, `#4c4c4c` bordi) con il testo bianco; il
tema chiaro è la versione chiara (`#F4F4F4` fondo, `#FFFFFF` superfici, `#E9E9E9` attenuate,
`#CFCFCF` bordi) con il testo blu notte. I colori sono variabili CSS in `frontend/src/index.css`: i
componenti usano solo token (`surface`, `text-muted`, `primary`, `primary-ink`, …) e nessun font
esterno (solo lo stack `system-ui`). Il rame pieno (`primary`) è solo riempimento (pulsanti primari,
la tacca del login); per il rame come testo c'è `primary-ink`, più chiaro nel tema scuro perché il
rame pieno su un grigio scuro sta a 2,4:1. Il marchio (cubo 2.5D e nome) è in SVG inline: il cubo ha
sempre gli stessi tre colori del file di marca (crema in cima, rame di lato), in chiaro come in
scuro; la favicon è il monogramma 32×32.

**Avvio.** Prima che React monti si vede una **splash** con il **cubo che si compone**: le tre facce
arrivano da fuori e si uniscono, in loop. Sparisce quando l'applicazione è pronta, mai prima di mezzo
secondo. Oltre due secondi e mezzo compare il messaggio «Sto svegliando il servizio: può richiedere
fino a un minuto la prima volta»; con `prefers-reduced-motion` resta un fotogramma statico (il cubo
già composto). Nessuna barra di progresso: il tempo di avvio del servizio non è conoscibile dal
browser. Se in una schermata una richiesta resta in attesa oltre quattro secondi compare l'avviso «Il
servizio si sta riattivando…», che sparisce da solo quando la risposta arriva.

**Struttura.** Barra laterale con tre gruppi: **Generale** (Panoramica, Fornitori, Prodotti, KPI
fornitori), **Approvvigionamento** (Richieste di offerta, Ordini, Incidenti) e **Amministrazione**
(Utenti, solo per chi ha il ruolo `ADMIN`), comprimibile a sole icone e a scomparsa su schermo
stretto (pannello con la X per chiuderlo); in fondo l'utente con i ruoli, il collegamento «Cambia
password» e l'uscita, in alto a destra il tasto del tema. Solo le aree che esistono: le consegne non
hanno una voce di menu perché l'API non offre un elenco generale — si registrano dall'ordine
approvato e si leggono nella pagina dell'ordine e in `/deliveries/:id`. In alto la **ricerca
globale** si apre con **Ctrl/⌘K** (o dal pulsante): pannello con campo, chip di sezione (Tutte,
Fornitori, Prodotti, RFQ, Ordini, Incidenti, inviati all'API come `types`) e le cinque sezioni con i
totali. Le voci di fornitori, prodotti, richieste, ordini e incidenti aprono il dettaglio; «Vedi
tutti» porta all'elenco filtrato con lo stesso `q` per fornitori, prodotti, richieste e ordini
(l'elenco incidenti non accetta un filtro testuale e resta il conteggio del resto). Le schermate
condividono lo stesso stampo — intestazione,
filtri in una scheda, risultati, paginazione — con skeleton durante il caricamento, stato vuoto con
l'azione per togliere i filtri ed errori che mostrano il **codice reale** dell'API (`internal_error`,
`not_found`, `version_conflict`, `self_approval_forbidden`, …) con il pulsante «Riprova». Le azioni
irreversibili chiedono conferma in un pannello dedicato; dopo ogni azione le risorse coinvolte
vengono rilette dal server (nessun aggiornamento ottimistico).

**Accesso.** Schermata a due colonne con un **tema suo, fisso** (non cambia con la preferenza
chiaro/scuro/sistema dell'app): a sinistra il blu notte del marchio con il logo a colori, il titolo
«Ogni fornitore, offerta e consegna al suo posto.», il sottotitolo «Ordini, approvazioni e incidenti
in un unico filo.» e l'**illustrazione animata del processo d'acquisto** (un SVG con animazioni CSS,
nessuno script: richiesta, offerte, confronto, selezione, ordine, approvazione, consegne, KPI); a
destra, su pannello grigio, il modulo di accesso con campi bianchi. Su desktop (puntatore preciso)
restano sempre le due colonne, su telefono e tablet diventano una sola con il logo in cima. Il
riquadro **«Usa credenziali demo»** compila i campi e invia con l'utente di demo
`buyer@demo.supplierops.example` / `Demo-Password-2026!`. Non c'è registrazione: gli utenti si creano
dall'API o dal seeder.


**Indirizzo della demo:** <https://supplierops-demo.onrender.com> — si apre sulla schermata di
accesso (`/login`); le credenziali demo sono le stesse della sezione «Demo» (per esempio
`buyer@demo.supplierops.example` / `Demo-Password-2026!`). Swagger UI resta su
`/swagger-ui/index.html`. Il primo accesso può richiedere il cold start descritto in «Demo».

**Che cosa si può fare in questa versione** (tutto il ciclo core, dalla consultazione alla
scrittura):

| Area | Che cosa si trova |
|---|---|
| Accesso | login con le credenziali demo (o con «Usa credenziali demo»), occhietto per mostrare la password, uscita, ricostruzione della sessione ricaricando la pagina; senza sessione ogni rotta protetta porta al login |
| Tema | chiaro, scuro o sistema: la preferenza è salvata per utente (`PATCH /api/v1/users/me/preferences`) e tenuta in copia locale per applicarla prima del primo paint; il tasto unico in barra in alto la cambia e salva subito, mentre il selettore a tre vie in «Account e impostazioni» si conferma con «Salva modifiche» insieme a barra laterale e righe per pagina |
| Ricerca globale | pannello aperto con Ctrl/⌘K in tutte le schermate: mentre si scrive (attesa dopo l'ultimo tasto; parte già dal primo carattere, anche una sola lettera) chiama `GET /api/v1/search` per i record, con chip di sezione (`types`), cinque sezioni con i totali, «nessun risultato», «Vedi tutti» verso l'elenco filtrato (`?q=`) e gli errori dell'API che non rompono la pagina; in più cerca nel browser **pagine e sezioni dell'app** (`Pagine e impostazioni`: per esempio «impostazioni», «cambio password», «tema», «sessioni attive», «utenti» solo per gli amministratori) e porta alla pagina o alla sezione indicata; la pagina `/search?q=…` mostra lo stesso pannello; richieste, ordini e incidenti aprono il dettaglio (per gli incidenti non c'è «Vedi tutti»: l'elenco non ha un filtro testuale) |
| Fornitori | elenco con filtro `q`, stato attivo/inattivo, ordinamento e paginazione; dettaglio con i contatti; per `PROCUREMENT_MANAGER` e `BUYER`: creazione, modifica, disattivazione/riattivazione, aggiunta e modifica dei contatti, eliminazione di un contatto con conferma (è l'unico dato che si cancella davvero: un recapito, non un fatto storico) |
| Prodotti | elenco con filtro `q`, stato, unità di misura, ordinamento e paginazione; dettaglio; per `PROCUREMENT_MANAGER` e `BUYER`: creazione e modifica con SKU (salvato in maiuscolo), unità di misura e disattivazione/riattivazione |
| KPI | elenco per fornitore e dettaglio con numeratore e denominatore; un valore `null` (denominatore zero) si vede come «—», mai come `0`; le date di business si vedono come date (`gg/mm/aaaa`) |
| Richieste di offerta | elenco con filtro `q` (numero o titolo), stato, ordinamento e paginazione; creazione in bozza con titolo, descrizione, scadenza, righe (prodotto attivo, quantità, nota) e fornitori invitati attivi; dettaglio con righe, invitati e offerte ricevute; modifica della bozza (intestazione, righe, invitati); invio, chiusura e annullamento con conferma; «Registra offerta» e «Confronta offerte» |
| Offerte e confronto | registrazione di un'offerta per un fornitore invitato (valuta `EUR`, validità, nota e per ogni riga della richiesta prezzo unitario, giorni di consegna e nota); dettaglio con stato, fonte «Da documento» e riferimento per le bozze create dall'intake, righe, totale, validità e «Scaduta»; modifica righe della bozza; presentazione e ritiro con conferma; **confronto neutro** in matrice righe × offerte (prezzi, tempi, totali, stato, scadenza) senza classifica e **selezione** con conferma (solo offerte presentate e non scadute) |
| Ordini | elenco con filtro `q` (numero o fornitore), stato, ordinamento e paginazione; creazione dall'offerta selezionata con il solo `offerId` (i totali li calcola il server); dettaglio con snapshot delle righe, totali, riferimenti a richiesta e offerta, date e approvazione; «Invia in approvazione», «Approva» e «Rifiuta» con motivazione obbligatoria, «Annulla ordine» (l'annullamento di un ordine con consegne risponde `409 order_has_deliveries`) |
| Consegne | nel dettaglio dell'ordine: elenco delle consegne con data, righe e quantità totale; per `PROCUREMENT_MANAGER` e `BUYER` su un ordine **approvato**: «Registra consegna» con una riga per riga dell'ordine (ordinata, ricevuta, residuo) e invio delle sole righe compilate; dettaglio `/deliveries/:id` con le quantità di quella consegna. Un'eccedenza risponde `409 quantity_exceeds_ordered`, un ordine non approvato `409 order_not_deliverable` |
| Incidenti | elenco `/incidents` con filtri per stato e tipo, ordinamento e paginazione; dettaglio `/incidents/:id` con tipo, ordine, consegna contestata (con link), chi e quando ha aperto e chiuso, nota di chiusura; per chi scrive, su un incidente aperto: «Segna come risolto» e «Respingi» con **nota obbligatoria** (`409 resolution_note_required`); apertura dall'ordine con tipo, descrizione e consegna facoltativa |
| Utenti (ADMIN) | `/users` con filtro `q` sulla email e sul nome, ordinamento e paginazione; la modifica di ruoli e attivazione si apre in una finestra (chiusa da Esc) e la disattivazione chiede conferma; un admin non può disattivare se stesso e nessuna operazione può lasciare il sistema senza admin attivi (`409 self_deactivation_forbidden` e `409 last_admin_protected`); `/users/new` con email, nome, password di almeno 12 caratteri e almeno un ruolo. A chi non è amministratore la pagina dice che è riservata e non chiama l'API |
| Account e impostazioni | la riga utente in fondo alla barra laterale (pallino con le iniziali e nome) apre `/settings`: **profilo** (si modifica il nome con `PATCH /api/v1/users/me`, il resto in sola lettura, sintesi dei permessi del ruolo, collegamento a `/users` solo per gli amministratori), **aspetto e interfaccia** (tema a tre vie, barra laterale espansa o compressa, righe per pagina di default 10/20/50 — scelte nel modulo e salvate insieme per utente), **sicurezza** (cambio password con avviso di revoca e ritorno al login con conferma, **sessioni attive** con «Questa sessione», date e revoca singola o di tutte le altre dopo conferma). **Ogni sezione ha il proprio salvataggio**: «Salva modifiche» nel profilo, «Salva modifiche» in aspetto (un solo `PATCH` per le tre preferenze e «Annulla» per tornare ai valori salvati; il tema si applica solo dopo il salvataggio), «Cambia password» nella sicurezza |
| Ruoli | le azioni di scrittura compaiono a `PROCUREMENT_MANAGER` e `BUYER`; `VIEWER` e `ADMIN` leggono soltanto; «Approva» e «Rifiuta» solo a `PROCUREMENT_MANAGER`; la gestione utenti solo ad `ADMIN`. Chi ha creato l'ordine non può approvarlo: l'interfaccia non conosce il creatore e mostra il codice vero `self_approval_forbidden`; la pagina `/users` è riservata agli amministratori (per gli altri è il server a rispondere `403 access_denied` alle chiamate dirette) |
| Rotta sconosciuta | pagina «non trovata» dentro la struttura dell'applicazione |

Le azioni sui documenti sono sempre validate dal backend: l'interfaccia nasconde i pulsanti e le
voci che il ruolo non consente, ma il server resta l'autorità su permessi, stati, quantità e ambito
dei record («solo proprie» per il `BUYER`), e gli errori arrivano con il loro codice vero.

**Sessione del browser.** Il login della pagina usa gli endpoint dedicati
`/api/v1/auth/web/login`, `/refresh` e `/logout` (più `GET /api/v1/auth/web/csrf` per il bootstrap
del token CSRF): il **refresh token vive in un cookie `HttpOnly`, `Secure`, `SameSite=Strict`,
`Path=/api/v1/auth/web`** che il JavaScript non può leggere, mentre l'**access token sta solo in
memoria** (nessuna scrittura in `localStorage`, `sessionStorage` o cookie). Refresh e logout
pretendono il **token CSRF a doppio invio**: cookie `XSRF-TOKEN` leggibile dal client e header
`X-XSRF-TOKEN` con lo stesso valore; senza o con un valore errato rispondono `403
invalid_csrf_token`. Su un `401` la pagina prova **una sola volta** il refresh (una richiesta sola
anche con più chiamate scadute insieme, perché la rotazione invalida il refresh precedente); se il
refresh fallisce si torna al login. Gli endpoint storici `/api/v1/auth/login|refresh|logout` con il
token nel corpo restano invariati per Swagger e gli altri client.

**Nota CORS.** La pagina è servita dalla **stessa origine** dell'API: non c'è configurazione CORS,
nessun preflight e nessun cookie cross-site. Se un giorno la pagina andasse su un'altra origine
servirebbe un'**allowlist esplicita** di origini (mai `*`, credenziali consentite solo per
quell'origine): oggi non è necessario e non è configurato.

**Fuso delle date di business.** La proprietà `supplierops.business-zone` (variabile
`SUPPLIEROPS_BUSINESS_ZONE`, default `UTC`) decide il «today» del dominio: scadenze, validità, anno
dei numeri leggibili e limite predefinito della finestra dei KPI. Un identificatore IANA come
`Europe/Rome` sposta il giorno di business; un valore sconosciuto ferma l'avvio con un messaggio
esplicito. La finestra dei KPI resta applicata alle date di approvazione in UTC. La pagina mostra le
**date di business come sono** e gli **istanti nel fuso locale del browser** (data e ora).

**Sviluppo locale.**

```powershell
# 1. backend (database con: docker compose up -d postgres)
$env:SPRING_PROFILES_ACTIVE='dev'   # spegne il flag Secure del cookie per http://localhost
.\mvnw spring-boot:run

# 2. frontend, in un altro terminale (Node LTS, versione in frontend/.nvmrc)
cd frontend
npm ci
npm run dev
# http://localhost:5173 — Vite inoltra /api e /actuator verso http://localhost:8080
```

Il profilo Spring `dev` (o `SUPPLIEROPS_WEB_COOKIE_SECURE=false`) serve perché su `http://localhost`
alcuni client non rimandano un cookie `Secure`; in produzione l'attributo resta attivo. Senza il
proxy di Vite, la SPA e l'API devono comunque condividere l'origine: con la stessa origine non
serve CORS.

**Build e file statici nell'immagine.** Il `Dockerfile` ha una fase Node (`node:24-alpine`) che
esegue `npm ci` e `npm run build`; il risultato (`frontend/dist`) viene copiato in
`src/main/resources/spa` prima del package Maven e finisce nel jar. L'applicazione serve la SPA e fa
da **fallback su `index.html`** per le rotte del browser (`/`, `/login`, `/search`,
`/suppliers/<id>`, …) **mai** per `/api/**`, `/actuator/**`, `/swagger-ui/**`, `/v3/api-docs/**` o
per un file mancante: un percorso API sconosciuto resta il `404` nel formato Problem Details
dell'API. `index.html` non ha cache lunga, gli asset con hash in `/assets/` sì. Non serve Maven per
il frontend: `npm run build` da solo produce `frontend/dist`.

| Comando (in `frontend/`) | Uso |
|---|---|
| `npm ci` | installa le versioni esatte del `package-lock.json` |
| `npm run dev` | server di sviluppo con proxy verso l'API |
| `npm run lint` | ESLint (TypeScript, React) |
| `npm run format:check` / `npm run format` | Prettier |
| `npm run test` | Vitest + Testing Library (login, ricerca con debounce e dal primo carattere, guardia delle rotte, `null` → «—») |
| `npm run build` | controllo dei tipi (`tsc --noEmit`) e build Vite in `dist/` |

La CI ha due job: `build` (Maven, `./mvnw -B verify`) e `frontend` (`npm ci`, lint, formato, test,
build con Node fissato da `frontend/.nvmrc`).

## Intake di offerte da documento (estensione facoltativa)

Un fornitore manda la sua offerta in PDF: invece di ricopiarla a mano, una pipeline esterna (n8n)
fa leggere il documento a un modello, normalizza il risultato e chiama un endpoint dedicato che
crea la **bozza**. SupplierOps valida e scrive: il modello propone, il backend decide, il buyer
conferma. Nulla di tutto questo è necessario per usare l'applicazione.

### L'endpoint

`POST /api/v1/intake/offers` — non usa un token utente ma una chiave API dedicata (`X-Intake-Key`,
valore in `SUPPLIEROPS_INTAKE_API_KEY`, confronto in tempo costante, valida solo su questo
percorso, con un rate limit proprio di 30 chiamate al minuto per IP). Se la variabile non è
impostata l'endpoint risponde `503` e resta spento: il resto dell'applicazione funziona
normalmente.

| Header | Obbligatorio | Note |
|---|---|---|
| `X-Intake-Key` | sì | `401` se assente, `403` se errata |
| `Idempotency-Key` | sì | SHA-256 esadecimale del documento, al massimo 64 caratteri |
| `Content-Type` | sì | `application/json`; altro → `415` |

```json
{
  "rfqNumber": "RFQ-2026-000002",
  "supplierVatNumber": "IT11111111111",
  "currency": "EUR",
  "validUntil": "2030-12-31",
  "lines": [ { "sku": "DEMO-001", "unitPrice": "1.1000", "leadTimeDays": 10 } ]
}
```

| Caso | Status | Che cosa torna |
|---|---|---|
| bozza creata | `201` | `{offerId, status:"DRAFT", source:"INTAKE", rfqNumber, supplierVatNumber, lineCount}` |
| stessa chiave, stesso corpo | `200` | la stessa offerta, nessun duplicato |
| stessa chiave, corpo diverso | `409` | `idempotency_key_reused` |
| dati incoerenti | `422` | `intake_validation_failed` con **tutti** i problemi in `errors[]` e nessuna scrittura |
| troppe chiamate | `429` | con `Retry-After` |

Il corpo non può contenere `status`, `totalAmount`, `subtotal`, `offerId`, `source`: stato e
importi li decide il server. L'offerta nasce **`DRAFT`**: la presentazione resta un atto del buyer
con `POST /api/v1/offers/{id}/submit`.

### Perché l'intake resta dimostrabile in locale

Il form n8n è stato provato su Render Free (512 MB) con database Neon dedicato: il flusso ha
funzionato (bozze create per i campioni 01–03, `422` per 04 e 05, replay idempotente, rifiuto dei PDF
diversi senza chiamare l'endpoint), ma il servizio non è stabile su quel piano: n8n ha esaurito la
memoria (`heap out of memory`, `exit 134`; poi `exit 137` / SIGKILL) anche dopo la pulizia delle
esecuzioni e la riduzione dei limiti. Per non piegare l'architettura (l'estrazione non entra in
Spring), la conclusione è: **l'intake resta dimostrabile in locale**. `render.yaml` non contiene più
il servizio n8n e la demo pubblica non espone il form.

Le alternative a Render Free sono state valutate e non adottate: le VM always-free (Oracle, Google
Cloud) richiedono account e carta di verifica e hanno vincoli di capacità o costi accessori (per
esempio l'IPv4 esterno su Google Cloud); n8n Cloud è a pagamento e richiede di adattare il workflow
(che in locale legge `/files` e usa `$env`); gli altri PaaS gratuiti hanno gli stessi limiti di
memoria e riavvio. La demo dell'app su Render e il database Neon dell'app restano attivi; il servizio
Render n8n e il progetto Neon dedicato a n8n non fanno più parte della configurazione e vanno dismessi.

In locale il ramo pubblico del workflow si prova con l'immagine `n8n/Dockerfile` e l'applicazione
avviata su `:8080` (vedi sotto). Il riconoscimento usa l'impronta SHA-256 e l'estrazione canonica
registrata in `n8n/replay/extractions.json`: nessun modello viene chiamato nel ramo del form, la
chiave dell'endpoint sta solo nelle variabili d'ambiente e non compare nella pagina del form né nel
workflow esportato. Il form locale accetta solo i cinque PDF di esempio (massimo 1 MB), crea al
massimo cinque bozze (una per impronta, idempotenza) e non richiede un modello.

| Caricamento nel form locale | Esito mostrato |
|---|---|
| `01-offerta-tabella-semplice.pdf` | bozza creata per Officina Meccanica Alfa (`201` la prima volta, `200` le volte successive con lo stesso `offerId`) |
| `02-offerta-intestazione.pdf` | bozza creata per Metalli Beta |
| `03-offerta-due-colonne.pdf` | bozza creata per Forniture Gamma |
| `04-offerta-dato-ambiguo.pdf` | `422` con `validUntil` fra i problemi (la validità è dichiarata due volte) |
| `05-offerta-sku-inesistente.pdf` | `422` con `lines[2].sku` (DEMO-005) e la copertura mancante |
| un PDF diverso | «Documento non accettato»: nessuna chiamata all'endpoint |

### Il workflow n8n

In `n8n/`:

| Percorso | Contenuto |
|---|---|
| `workflows/smart-offer-intake.json` | il workflow esportato: nessuna credenziale, nessuna chiave, due ingressi (manuale e form pubblico) |
| `prompts/extraction.md` | il prompt canonico che riceve il modello |
| `schema/extraction-result.schema.json` | lo schema JSON della risposta attesa |
| `replay/extractions.json` | le cinque estrazioni canoniche registrate, indicizzate per impronta SHA-256: è l'allowlist del form locale |
| `samples/*.pdf` | cinque PDF **sintetici** con layout diversi e validità 31/12/2030, più il generatore (`GenerateSamples.java`) |
| `Dockerfile` | immagine n8n per la prova locale del form: immagine ufficiale 2.17.7 con `n8n/` copiato in `/files` |

Il flusso è uno solo con due punti di ingresso. Dal **form pubblico**: controlla il file (PDF, fino a
1 MB), calcola l'impronta SHA-256, cerca l'estrazione in `replay/extractions.json`; se non la trova
risponde «documento non accettato» senza chiamare l'endpoint; se la trova passa per
`Valida lo schema dell'estrazione`, `Normalizza al contratto di intake` e `Invia a SupplierOps`, gli
stessi nodi del percorso locale. Dal **ramo manuale** (per la prova in locale con un modello): legge
il PDF dal disco, ne calcola l'impronta, estrae il testo, chiede l'estrazione al modello (**un solo
punto** del workflow, con due implementazioni intercambiabili — cloud o Ollama — scelte da una
variabile), valida lo schema della risposta, normalizza i dati nel contratto dell'endpoint e lo
chiama. Se il modello restituisce una forma sbagliata il workflow si ferma lì e non produce la
chiamata. I campi che il modello (o l'estrazione registrata) dichiara mancanti o ambigui (`null` più
una voce in `issues[]`) vengono inviati come `null`: è il backend a rifiutarli con l'elenco dei
problemi, e l'esito resta visibile nell'esecuzione.

**Avvio in locale.** L'immagine n8n si costruisce da `n8n/Dockerfile` (immagine ufficiale più `n8n/`
in `/files`) e si avvia con alcune variabili. **Per il form con il replay non serve alcun modello**
(né Ollama né un provider cloud): quelle variabili sono usate solo dal percorso manuale con il
modello, se lo si vuole provare. Per il solo form/replay i comandi sono:

```powershell
docker build -t supplierops-n8n:local -f n8n/Dockerfile n8n
docker run -d --name supplierops-n8n --memory=512m -p 5680:10000 `
  -v supplierops-n8n-data:/home/node/.n8n `
  -e SUPPLIEROPS_BASE_URL=http://host.docker.internal:8080 `
  -e SUPPLIEROPS_INTAKE_API_KEY=<la stessa chiave configurata nell'applicazione> `
  -e WEBHOOK_URL=http://localhost:5680/ -e N8N_HOST=localhost -e N8N_PROTOCOL=http `
  -e N8N_SECURE_COOKIE=false `
  supplierops-n8n:local
```

Per il **percorso manuale con il modello** (facoltativo; non serve al form/replay) aggiungere al
`docker run` una delle due configurazioni:

```powershell
# opzione A: provider cloud con API compatibile Anthropic Messages (EXTRACTION_PROVIDER=cloud è il default)
# il workflow manda gli header x-api-key (dalla chiave) e anthropic-version: 2023-06-01
-e EXTRACTION_MODEL=<modello> -e EXTRACTION_CLOUD_URL=<url> -e EXTRACTION_CLOUD_API_KEY=<chiave>
# opzione B: Ollama locale
-e EXTRACTION_PROVIDER=ollama -e EXTRACTION_MODEL=qwen2.5-coder:7b `
-e OLLAMA_URL=http://host.docker.internal:11434
```

| Variabile | Uso |
|---|---|
| `SUPPLIEROPS_INTAKE_DIR` | la cartella `n8n/` vista da n8n (`/files`, già impostata nell'immagine): da lì si leggono prompt, schema e replay |
| `SUPPLIEROPS_INTAKE_PDF` | il PDF da elaborare nel percorso manuale |
| `SUPPLIEROPS_BASE_URL` | l'applicazione SupplierOps (per esempio `http://localhost:8080`) |
| `SUPPLIEROPS_INTAKE_API_KEY` | la chiave dell'endpoint, la stessa configurata nell'applicazione |
| `EXTRACTION_PROVIDER` | `cloud` (default) oppure `ollama` |
| `EXTRACTION_MODEL` | il nome del modello, di un provider che segua le istruzioni |
| `EXTRACTION_CLOUD_URL`, `EXTRACTION_CLOUD_API_KEY` | endpoint e chiave del provider cloud, usati solo con `cloud` |
| `OLLAMA_URL` | endpoint di Ollama, usato solo con `ollama` (default `http://localhost:11434`) |
| `N8N_PORT` | porta di ascolto di n8n: `10000` nell'immagine (quella attesa da Render); in locale `-p 5680:10000` |
| `WEBHOOK_URL`, `N8N_HOST`, `N8N_PROTOCOL` | indirizzo pubblico con cui n8n costruisce l'URL del form (`/form/intake-offerta`) |
| `N8N_RESTRICT_FILE_ACCESS_TO=/files`, `NODE_FUNCTION_ALLOW_BUILTIN=crypto`, `N8N_BLOCK_ENV_ACCESS_IN_NODE=false` | già impostate nell'immagine: servono al workflow per leggere i file, calcolare l'hash e usare le variabili |

La stessa `SUPPLIEROPS_INTAKE_API_KEY` va impostata nell'applicazione (in `.env`, usato da Compose e
da `mvnw spring-boot:run`, oppure come variabile d'ambiente); senza, l'endpoint resta spento con `503`.

Poi si importa e si pubblica il workflow e si riavvia n8n (in locale):

```powershell
docker exec supplierops-n8n n8n import:workflow --input=/files/workflows/smart-offer-intake.json
docker exec supplierops-n8n n8n publish:workflow --id=supplieropsIntak
docker restart supplierops-n8n
# form locale: http://localhost:5680/form/intake-offerta
# percorso manuale con il modello (il PDF si legge da /files):
docker exec -e SUPPLIEROPS_INTAKE_PDF=/files/samples/01-offerta-tabella-semplice.pdf `
  supplierops-n8n n8n execute --id=supplieropsIntak
```

**Richiesta di prova.** I campioni citano `RFQ-2026-000002`: con il seed dimostrativo attivo il seeder
crea la richiesta dedicata (`SENT`, righe `DEMO-001`…`DEMO-004`, tre fornitori invitati, scadenza
`31/12/2030`) e non la modifica più. Su un database che conteneva già i dati della M11 il seeder la
aggiunge al primo avvio successivo; se la trovasse annullata o scaduta si fermerebbe chiedendo di
azzerare il database demo.

| Campione | Esito atteso |
|---|---|
| `01-offerta-tabella-semplice.pdf` | `201`: bozza per Officina Meccanica Alfa |
| `02-offerta-intestazione.pdf` | `201`: bozza per Metalli Beta |
| `03-offerta-due-colonne.pdf` | `201`: bozza per Forniture Gamma |
| `04-offerta-dato-ambiguo.pdf` | `422` con `validUntil` fra i problemi (la validità è dichiarata due volte) |
| `05-offerta-sku-inesistente.pdf` | `422` con `lines[2].sku` (DEMO-005) e la copertura mancante |

Il campione 4 contiene **di proposito** un dato ambiguo: la validità dell'offerta compare due volte
con date diverse. Il modello dichiara il problema, il valore non viene usato e la richiesta viene
rifiutata elencando il campo. Un modello piccolo può sbagliare il formato dei numeri (in Italia i
prezzi si scrivono con la virgola): in quel caso il `422` lo dice, campo per campo.

**Senza n8n** il progetto si avvia, si testa e passa la CI come sempre: l'endpoint si chiama anche
a mano (per esempio da Swagger UI: lo schema `bearer` non gli si applica, la sua credenziale è
`X-Intake-Key`) e i test automatici coprono contratto, validazione, idempotenza e rate limit.

## Stack

- Java 21, Spring Boot 4.2.0 (Web MVC, Data JPA/Hibernate, Flyway, Actuator)
- Spring Security 7 come resource server JWT (HS256) + Bean Validation
- PostgreSQL 18 in Docker Compose; lo schema è gestito solo da Flyway (`ddl-auto=validate`)
- Docker multi-stage (fase Node per la SPA, JRE 21 Temurin, utente non root, healthcheck) e Docker Compose
- Demo pubblica attiva su Render (container) con PostgreSQL 18 gestito su Neon
- OpenAPI 3 / Swagger UI con springdoc 3.2.1, schema `bearer` documentato
- Maven Wrapper (`mvnw`): non serve Maven installato
- JUnit 5 + Mockito + Testcontainers su PostgreSQL reale (nessun H2), GitHub Actions per la CI
- Frontend in `frontend/`: Vite, React, TypeScript, Tailwind CSS, React Router, TanStack Query,
  react-hook-form; ESLint + Prettier; Vitest + Testing Library (nessuna libreria di componenti pesante)

## Prerequisiti

- JDK 21 (`JAVA_HOME` impostato oppure `java` nel `PATH`; verificato con 21.0.10)
- Docker Desktop in esecuzione (serve per il database locale **e** per i test d'integrazione)
- Nessuna installazione di Maven: il wrapper scarica Maven 3.9.16 la prima volta
- Node.js LTS (versione in `frontend/.nvmrc`, 24; `engines` richiede ≥ 22.12) con npm, per
  sviluppare o costruire l'interfaccia; non serve per usare l'API né per la build Maven

## Avvio locale

```powershell
# 1. configurazione locale (il file .env è escluso da Git)
Copy-Item .env.example .env      # bash: cp .env.example .env
#    poi impostare POSTGRES_PASSWORD e SUPPLIEROPS_JWT_SECRET dentro .env

# 2. database PostgreSQL 18 + applicazione (un solo comando)
docker compose up --build
docker compose ps                # attendere lo stato "healthy"

# 3. verifica
Invoke-RestMethod http://localhost:8080/actuator/health
# interfaccia web (SPA servita dalla stessa origine; l'immagine la costruisce nella fase Node)
#   http://localhost:8080/login
# documentazione interattiva
#   http://localhost:8080/swagger-ui/index.html
#   http://localhost:8080/v3/api-docs
```

`GET /actuator/health` risponde `200` con `{"status":"UP"}`: lo stato complessivo è pubblico, i
dettagli dei componenti non vengono esposti. Swagger UI e la descrizione OpenAPI sono pubbliche
finché `SPRINGDOC_ENABLED` non vale `false`.

Se la porta 8080 è occupata, cambiare solo la porta dell'host:
`$env:APP_PORT=8090; docker compose up --build` (la porta interna resta 8080).
Stop: `docker compose down` (i dati restano nel volume); `docker compose down -v` li cancella.

**Solo database**, per lanciare l'applicazione fuori da Docker:

```powershell
docker compose up -d postgres
.\mvnw spring-boot:run           # bash: ./mvnw spring-boot:run
```

**Costruzione dell'immagine senza Compose:**

```powershell
docker build -t supplierops-app:local .
# il container richiede le stesse variabili d'ambiente dell'applicazione
```

**Senza `SUPPLIEROPS_JWT_SECRET` (almeno 32 byte) l'applicazione non parte**: è una scelta
deliberata, per non firmare token con un segreto debole o assente. Al primo avvio, se il database
non contiene utenti e sono impostate `SUPPLIEROPS_BOOTSTRAP_ADMIN_EMAIL` e
`SUPPLIEROPS_BOOTSTRAP_ADMIN_PASSWORD`, viene creato un amministratore con password BCrypt.
Nessuna credenziale è presente nel repository.

### Configurazione

| Variabile | Uso | Default |
|---|---|---|
| `POSTGRES_DB` | nome del database | `supplierops` |
| `POSTGRES_USER` | utente del database | `supplierops` |
| `POSTGRES_PASSWORD` | password del database | **nessuno**: obbligatoria in `.env` |
| `POSTGRES_PORT` | porta del database (host in locale, interna in Compose) | `5432` |
| `POSTGRES_HOST` | host usato dall'applicazione | `localhost`; in Compose `postgres` |
| `SPRING_DATASOURCE_URL` | URL JDBC completo, per un database gestito con TLS | composto da host/porta/nome |
| `SUPPLIEROPS_JWT_SECRET` | segreto HMAC degli access token (≥ 32 byte) | **nessuno**: l'avvio fallisce senza |
| `SUPPLIEROPS_BOOTSTRAP_ADMIN_EMAIL` | email del primo admin | vuota: nessun bootstrap |
| `SUPPLIEROPS_BOOTSTRAP_ADMIN_PASSWORD` | password del primo admin (≥ 12 caratteri) | vuota: nessun bootstrap |
| `SPRINGDOC_ENABLED` | espone `/v3/api-docs` e Swagger UI | `true`; con `false` entrambi rispondono `404` |
| `SUPPLIEROPS_DEMO_SEED` | crea i dati dimostrativi all'avvio | `false`; in Compose `true` |
| `SUPPLIEROPS_DEMO_PASSWORD` | password comune delle utenze demo | vuota: valore dimostrativo del README |
| `SUPPLIEROPS_INTAKE_API_KEY` | chiave dell'endpoint di intake (`X-Intake-Key`) | **nessuno**: senza, l'endpoint risponde `503` |
| `APP_PORT` | porta host dell'app in Compose | `8080` |
| `DB_POOL_MAX_SIZE` | connessioni massime Hikari | `5`; nel Blueprint Render `3` |
| `DB_POOL_MIN_IDLE` | connessioni minime inattive | `1` |
| `SUPPLIEROPS_TRUST_FORWARDED_FOR` | legge `X-Forwarded-For` per l'IP del rate limit | `false`; su Render `true` |
| `SUPPLIEROPS_BUSINESS_ZONE` | fuso delle date di business (`supplierops.business-zone`): scadenze, validità, anno dei numeri, finestra predefinita dei KPI | `UTC`; identificatore IANA, per esempio `Europe/Rome` |
| `SUPPLIEROPS_WEB_COOKIE_SECURE` | attributo `Secure` sul cookie del refresh della SPA | `true`; il profilo Spring `dev` lo spegne per lo sviluppo su `http://localhost` |
| `SPRING_PROFILES_ACTIVE` | profilo Spring; `dev` include `application-dev.yml` (cookie senza `Secure`) | vuoto (profilo di default) |
| `SUPPLIEROPS_TRUSTED_PROXY_COUNT` | numero di proxy fidati davanti all'app | `1` |
| `PORT` | porta di ascolto dell'applicazione | `8080`; Render la imposta |

Le variabili di ambiente hanno precedenza su `.env`; nessuna credenziale reale è nel repository
(`.env.example` contiene solo segnaposto). Per un database gestito che richiede TLS si imposta
`SPRING_DATASOURCE_URL` con `?sslmode=require`; in locale resta l'URL costruito da host, porta e nome.
Durate dei token, issuer, audience, rate limit del login, proxy e schedulazione della pulizia dei
refresh token si trovano in `src/main/resources/application.yml` sotto `supplierops.security`.

## API

Tutte le API sono sotto `/api/v1` e parlano JSON. Gli errori usano il formato Problem Details
(RFC 9457) con i campi aggiuntivi `code` e `errors[]`, anche per 401, 403, 415 e 429. Due codici
dedicati distinguono i conflitti che il client tratta in modo diverso: `version_conflict` (il
documento è stato modificato da un'altra operazione: rileggere e ritentare) e `order_already_exists`
(l'offerta ha già un ordine, anche quando la seconda creazione arriva insieme alla prima); ogni
altro vincolo di integrità resta `conflict`.

```powershell
# login: restituisce access token (15 minuti) e refresh token (7 giorni)
$login = Invoke-RestMethod -Method Post http://localhost:8080/api/v1/auth/login `
  -ContentType 'application/json' `
  -Body '{"email":"admin@example.com","password":"la-tua-password"}'

# utente corrente
Invoke-RestMethod http://localhost:8080/api/v1/auth/me `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# refresh con rotazione (il refresh token precedente smette di funzionare)
$rotated = Invoke-RestMethod -Method Post http://localhost:8080/api/v1/auth/refresh `
  -ContentType 'application/json' `
  -Body "{`"refreshToken`":`"$($login.refreshToken)`"}"

# logout: revoca la sessione (204 anche se il token è già sconosciuto)
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/auth/logout `
  -ContentType 'application/json' `
  -Body "{`"refreshToken`":`"$($rotated.refreshToken)`"}"

# rate limit del login: 10 tentativi ogni 5 minuti per la stessa coppia IP+email.
# L'undicesimo risponde 429 con l'header Retry-After (secondi) e code "too_many_attempts";
# un login riuscito azzera il contatore della propria email.
try {
  Invoke-RestMethod -Method Post http://localhost:8080/api/v1/auth/login `
    -ContentType 'application/json' `
    -Body '{"email":"admin@example.com","password":"password-sbagliata"}'
} catch {
  $_.Exception.Response.StatusCode.value__      # 401 finché si è sotto soglia
  $_.ErrorDetails.Message                         # ProblemDetail JSON
}

# utenti (solo ADMIN): elenco paginato, creazione, modifica di ruoli e stato attivo
# q filtra su email e nome (senza distinzione di maiuscole; % e _ restano testo letterale)
Invoke-RestMethod 'http://localhost:8080/api/v1/users?page=0&size=20&sort=email,asc' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }
Invoke-RestMethod 'http://localhost:8080/api/v1/users?q=rossi&page=0&size=20' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# fornitori: ricerca, filtri e paginazione (la P.IVA viene normalizzata dal server)
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/suppliers `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" } `
  -ContentType 'application/json' `
  -Body '{"name":"Acme S.p.A.","vatNumber":"it 123 456 78901","email":"acquisti@acme.example","city":"Milano","countryCode":"it"}'

Invoke-RestMethod 'http://localhost:8080/api/v1/suppliers?q=acme&active=true&page=0&size=20&sort=name,asc' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# prodotti: filtro per unità di misura
Invoke-RestMethod 'http://localhost:8080/api/v1/products?active=true&unitOfMeasure=PIECE' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# richieste di offerta: creazione in bozza con righe e fornitori invitati
# (il numero RFQ-anno-###### e lo stato DRAFT li assegna il server)
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/rfqs `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" } `
  -ContentType 'application/json' `
  -Body '{"title":"Viti per officina","dueDate":"2027-01-15","lines":[{"productId":"<uuid-prodotto>","quantity":20}],"suppliers":["<uuid-fornitore>"]}'

# invio: richiede almeno una riga, almeno un fornitore attivo e una scadenza non passata
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/rfqs/<uuid>/send `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# elenco con ricerca su numero/titolo, filtro di stato e ordinamento in whitelist
Invoke-RestMethod 'http://localhost:8080/api/v1/rfqs?status=DRAFT&q=RFQ-2026&page=0&size=20&sort=createdAt,desc' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# offerte: registrazione per conto di un fornitore invitato (lo stato DRAFT lo assegna il server)
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/rfqs/<uuid-rfq>/offers `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" } `
  -ContentType 'application/json' `
  -Body '{"supplierId":"<uuid-fornitore>","validUntil":"2027-02-28"}'

# righe d'offerta: prezzo unitario (4 decimali) e tempi per ogni riga della richiesta
# (la quantità NON si invia: viene dalla riga della richiesta)
Invoke-RestMethod -Method Put http://localhost:8080/api/v1/offers/<uuid-offerta>/lines `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" } `
  -ContentType 'application/json' `
  -Body '{"lines":[{"rfqLineId":"<uuid-riga-rfq>","unitPrice":12.3456,"leadTimeDays":3}]}'

# presentazione (richiede tutte le righe e una validità non passata) e ritiro
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/offers/<uuid-offerta>/submit `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# confronto: matrice per riga della richiesta, offerte ordinate per nome del fornitore
Invoke-RestMethod http://localhost:8080/api/v1/rfqs/<uuid-rfq>/offers/comparison `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# selezione della vincitrice: richiesta AWARDED, offerta SELECTED, le altre REJECTED
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/rfqs/<uuid-rfq>/selection `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" } `
  -ContentType 'application/json' `
  -Body '{"offerId":"<uuid-offerta>"}'

# ordini: creazione manuale dall'offerta selezionata
# (numero PO-anno-######, stato DRAFT, righe e totali li assegna il server)
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/orders `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" } `
  -ContentType 'application/json' `
  -Body '{"offerId":"<uuid-offerta-selezionata>"}'

# elenco: ricerca su numero e fornitore, filtro di stato, ordinamento in whitelist
Invoke-RestMethod 'http://localhost:8080/api/v1/orders?status=PENDING_APPROVAL&q=PO-2026&page=0&size=20&sort=createdAt,desc' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# invio in approvazione; poi approvazione o rifiuto con la motivazione
# (serve un PROCUREMENT_MANAGER diverso da chi ha creato l'ordine)
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/orders/<uuid-ordine>/submit `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

Invoke-RestMethod -Method Post http://localhost:8080/api/v1/orders/<uuid-ordine>/approve `
  -Headers @{ Authorization = "Bearer $($managerToken)" }

Invoke-RestMethod -Method Post http://localhost:8080/api/v1/orders/<uuid-ordine>/reject `
  -Headers @{ Authorization = "Bearer $($managerToken)" } `
  -ContentType 'application/json' `
  -Body '{"reason":"Prezzo fuori mercato"}'

# annullamento: da DRAFT, PENDING_APPROVAL o APPROVED
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/orders/<uuid-ordine>/cancel `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# consegne: solo su un ordine APPROVED; le quantità sono quelle di QUESTO invio,
# il totale cumulato per riga non può superare l'ordinato (409 e nessuna scrittura)
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/orders/<uuid-ordine>/deliveries `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" } `
  -ContentType 'application/json' `
  -Body '{"lines":[{"purchaseOrderLineId":"<uuid-riga-ordine>","quantity":4,"note":"Un collo ammaccato"}],"note":"Prima consegna parziale"}'

# elenco delle consegne dell'ordine (data, numero di righe, quantità totale) e dettaglio
Invoke-RestMethod http://localhost:8080/api/v1/orders/<uuid-ordine>/deliveries `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }
Invoke-RestMethod http://localhost:8080/api/v1/deliveries/<uuid-consegna> `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# incidenti: tipo e descrizione obbligatori; consegna e riga facoltative ma dello stesso ordine
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/orders/<uuid-ordine>/incidents `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" } `
  -ContentType 'application/json' `
  -Body '{"type":"DAMAGED_GOODS","description":"Due colli su quattro sono ammaccati","deliveryId":"<uuid-consegna>"}'

# ricerca degli incidenti: filtri facoltativi e ordinamento in whitelist
Invoke-RestMethod 'http://localhost:8080/api/v1/incidents?status=OPEN&type=LATE_DELIVERY&page=0&size=20&sort=openedAt,desc' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# chiusura con nota obbligatoria (resolve oppure reject)
Invoke-RestMethod -Method Post http://localhost:8080/api/v1/incidents/<uuid-incidente>/resolve `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" } `
  -ContentType 'application/json' `
  -Body '{"note":"Il fornitore ha sostituito i colli danneggiati"}'

# KPI per fornitore: senza date vale l'ultimo trimestre (90 giorni, estremi inclusi)
# ogni voce espone value, numerator e denominator; denominator 0 => value null
Invoke-RestMethod 'http://localhost:8080/api/v1/reports/suppliers?page=0&size=20&sort=supplierName,asc' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# finestra esplicita su data di approvazione (UTC, estremi inclusi): from > to risponde 400
Invoke-RestMethod 'http://localhost:8080/api/v1/reports/suppliers?from=2026-09-01&to=2026-11-30' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# dettaglio: le stesse metriche più i conteggi (ordini approvati, completati, con consegna,
# righe sommate dal fill rate, incidenti per tipo e incidenti aperti)
Invoke-RestMethod 'http://localhost:8080/api/v1/reports/suppliers/<uuid-fornitore>?from=2026-09-01&to=2026-11-30' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }
```

| Endpoint | Chi può | Note |
|---|---|---|
| `POST /api/v1/auth/login` | pubblico | 401 indistinguibile per password errata, email inesistente o utente disattivato; **429** (`too_many_attempts`, `Retry-After`) oltre 10 tentativi in 5 minuti per coppia IP+email |
| `POST /api/v1/auth/refresh` | pubblico | rotazione; un token già usato revoca l'intera sessione |
| `POST /api/v1/auth/logout` | pubblico (con refresh token) | `204`, revoca la sessione |
| `POST /api/v1/auth/web/login` | pubblico | sessione del browser: `200` con il solo `accessToken` nel corpo e `Set-Cookie` `supplierops_refresh` (`HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/v1/auth/web`) più il cookie CSRF `XSRF-TOKEN`; rate limit del login condiviso con `/api/v1/auth/login` |
| `POST /api/v1/auth/web/refresh` | cookie di sessione + CSRF | ruota il refresh nel cookie e restituisce un nuovo `accessToken`; senza o con CSRF errato → `403 invalid_csrf_token`; senza cookie → `401 invalid_refresh_token` |
| `POST /api/v1/auth/web/logout` | cookie di sessione + CSRF | `204`: revoca la famiglia, cancella i cookie di sessione e CSRF |
| `GET /api/v1/auth/web/csrf` | pubblico | `204` con il cookie `XSRF-TOKEN` leggibile dal client (bootstrap dopo un ricaricamento) |
| `GET /api/v1/auth/me` | autenticato | profilo e ruoli |
| `PATCH /api/v1/users/me` | autenticato | modifica il proprio nome (`fullName`, 1–150 caratteri dopo il trim); email, ruoli e stato attivo non sono modificabili da qui |
| `PUT /api/v1/users/me/password` | autenticato | richiede la password attuale e revoca tutte le sessioni (`400 invalid_current_password`, `400 weak_password`) |
| `GET/PATCH /api/v1/users/me/preferences` | autenticato | preferenze per utente: tema (`LIGHT`/`DARK`/`SYSTEM`), barra laterale compressa, righe per pagina (`10`/`20`/`50`); valori di default per chi non ha ancora salvato, `PATCH` parziale con upsert |
| `GET /api/v1/users/me/sessions` | autenticato | sessioni attive (famiglie di refresh token non revocate e non scadute): `id`, `userAgent`, `createdAt`, `lastUsedAt`, `expiresAt`, `current` (quella da cui arriva la richiesta, dal claim `sid` dell'access token); mai token né hash |
| `DELETE /api/v1/users/me/sessions/{id}` | autenticato | revoca una propria sessione (`204`); una sessione altrui o inesistente risponde `404`, mai `403` |
| `DELETE /api/v1/users/me/sessions/others` | autenticato | revoca tutte le proprie sessioni tranne quella corrente (`204`) |
| `GET/POST /api/v1/users`, `PATCH /api/v1/users/{id}` | ADMIN | elenco con `q` (email, nome) e ordinamento in whitelist; niente reset password né cancellazione. Un admin non può disattivare se stesso (`409 self_deactivation_forbidden`) né lasciare il sistema senza admin attivi, disattivandolo o togliendogli il ruolo (`409 last_admin_protected`) |
| `GET /api/v1/suppliers`, `GET /api/v1/suppliers/{id}` | tutti i ruoli autenticati | lista paginata con `q` e `active`; il dettaglio include i contatti |
| `POST /api/v1/suppliers`, `PATCH /api/v1/suppliers/{id}` | `PROCUREMENT_MANAGER`, `BUYER` | la P.IVA è normalizzata e unica; nessun `DELETE`: si usa `active=false` |
| `POST /api/v1/suppliers/{id}/contacts`, `PATCH …/contacts/{contactId}`, `DELETE …/contacts/{contactId}` | `PROCUREMENT_MANAGER`, `BUYER` | al più un contatto primario per fornitore; i contatti sono l'unica entità cancellabile |
| `GET /api/v1/products`, `GET /api/v1/products/{id}` | tutti i ruoli autenticati | filtri `q`, `active`, `unitOfMeasure` |
| `POST /api/v1/products`, `PATCH /api/v1/products/{id}` | `PROCUREMENT_MANAGER`, `BUYER` | SKU unico, salvato con spazi esterni rimossi e in maiuscolo (la ricerca resta insensibile alle maiuscole); nessun `DELETE`: si usa `active=false` |
| `GET /api/v1/rfqs`, `GET /api/v1/rfqs/{id}` | tutti i ruoli autenticati | lista paginata con `q` (numero e titolo) e `status`; il dettaglio include righe e fornitori invitati, la lista no. Il `BUYER` vede solo le proprie RFQ: quelle di un altro utente rispondono `404` |
| `POST /api/v1/rfqs` | `PROCUREMENT_MANAGER`, `BUYER` | crea bozza, righe e invitati nella stessa transazione; `number` e `status` li assegna il server |
| `PUT /api/v1/rfqs/{id}`, `PUT …/lines`, `PUT …/suppliers` | `PROCUREMENT_MANAGER`, `BUYER` | solo in `DRAFT`: fuori dalla bozza rispondono `409 rfq_not_editable` |
| `POST …/send`, `POST …/close`, `POST …/cancel` | `PROCUREMENT_MANAGER`, `BUYER` | invio con righe, invitati attivi e scadenza futura; transizioni validate (`409 invalid_state_transition`) |
| `POST /api/v1/rfqs/{id}/offers`, `GET /api/v1/rfqs/{id}/offers` | scrittura: `PROCUREMENT_MANAGER`, `BUYER`; lettura: tutti | registra l'offerta di un fornitore **invitato e attivo** (`409 supplier_not_invited`, `409 inactive_supplier`, `409 offer_already_exists`, `409 rfq_not_accepting_offers`); la lista è leggera (fornitore, stato, totale, valuta, validità) |
| `GET /api/v1/rfqs/{id}/offers/comparison` | tutti i ruoli autenticati | matrice per riga della richiesta con quantità, prezzo unitario, tempi e totali; ordine per fornitore, **nessuna classifica**; solo offerte presentate, selezionate o rifiutate |
| `GET /api/v1/offers/{id}`, `PUT /api/v1/offers/{id}`, `PUT …/lines` | dettaglio: tutti; scrittura: `PROCUREMENT_MANAGER`, `BUYER` | dettaglio con righe e totale calcolato; nota, validità e righe si modificano solo in `DRAFT` (`409 offer_not_editable`) |
| `POST …/offers/{id}/submit`, `POST …/offers/{id}/withdraw` | `PROCUREMENT_MANAGER`, `BUYER` | presentazione con copertura completa, validità non passata e RFQ aperta; ritiro prima dell'aggiudicazione. Nessun `DELETE`: l'offerta si ritira |
| `POST /api/v1/rfqs/{id}/selection` | `PROCUREMENT_MANAGER`, `BUYER` proprietario | aggiudica la richiesta all'offerta indicata: `AWARDED` + `SELECTED` + le altre `REJECTED` in un'unica transazione; offerta scaduta `409 offer_expired`, doppia selezione `409` |
| `GET /api/v1/orders`, `GET /api/v1/orders/{id}` | tutti i ruoli autenticati | lista leggera (numero, fornitore, stato, totale, data) con `q` su numero e fornitore e filtro `status`; il dettaglio include le righe con lo snapshot. Il `BUYER` vede solo i propri ordini: quelli di un altro utente rispondono `404` |
| `POST /api/v1/orders` | `PROCUREMENT_MANAGER`, `BUYER` | crea l'ordine da un'offerta `SELECTED`: numero, stato, righe e totali li assegna il server (`409 offer_not_selected`, `409 order_already_exists`); `subtotal` e `totalAmount` inviati dal client sono ignorati |
| `POST /api/v1/orders/{id}/submit` | `PROCUREMENT_MANAGER`, `BUYER` | `DRAFT` → `PENDING_APPROVAL`; richiede righe e totali coerenti (`409 order_not_submittable`, `409 order_totals_mismatch`), altrimenti `409 invalid_state_transition` |
| `POST /api/v1/orders/{id}/approve`, `POST /api/v1/orders/{id}/reject` | solo `PROCUREMENT_MANAGER` | approvazione a un solo livello: chi ha creato l'ordine non può approvarlo (`409 self_approval_forbidden`); il rifiuto richiede una motivazione (`400 rejection_reason_required`); stato diverso da `PENDING_APPROVAL` → `409` |
| `POST /api/v1/orders/{id}/cancel` | `PROCUREMENT_MANAGER`, `BUYER` | da `DRAFT`, `PENDING_APPROVAL` o `APPROVED` e **solo senza consegne registrate** (`409 order_has_deliveries`); da `REJECTED` o `CANCELLED` → `409`. Un ordine annullato non è più modificabile e resta leggibile |
| `POST /api/v1/orders/{id}/deliveries`, `GET /api/v1/orders/{id}/deliveries` | scrittura: `PROCUREMENT_MANAGER`, `BUYER`; lettura: tutti i ruoli autenticati | solo ordini `APPROVED` (`409 order_not_deliverable`); quantità `> 0` e cumulata entro l'ordinato (`409 quantity_exceeds_ordered`, nessuna scrittura parziale); aggiorna `quantity_received` e deriva `PARTIALLY_RECEIVED`/`RECEIVED`. Nel payload non esistono `fulfillmentStatus` né `quantityReceived` |
| `GET /api/v1/deliveries/{id}` | tutti i ruoli autenticati | dettaglio con righe, prodotto, quantità di questa consegna e note |
| `POST /api/v1/orders/{id}/incidents`, `GET /api/v1/orders/{id}/incidents` | scrittura: `PROCUREMENT_MANAGER`, `BUYER`; lettura: tutti i ruoli autenticati | `type` e `description` obbligatori; `deliveryId`/`deliveryLineId` facoltativi ma dello **stesso ordine** (`404`/`400` altrimenti); l'incidente nasce `OPEN` e non tocca le quantità |
| `GET /api/v1/incidents`, `GET /api/v1/incidents/{id}` | tutti i ruoli autenticati | lista paginata con `orderId`, `status`, `type` e ordinamento in whitelist (default `openedAt,desc`) |
| `POST /api/v1/incidents/{id}/resolve`, `POST /api/v1/incidents/{id}/reject` | `PROCUREMENT_MANAGER`, `BUYER` | nota obbligatoria (`400 resolution_note_required`) → `RESOLVED`/`REJECTED` con chi e quando; da stato diverso da `OPEN` → `409 invalid_state_transition` |
| `GET /api/v1/reports/suppliers` | tutti i ruoli autenticati | elenco paginato, una voce per fornitore, ordinato **solo** per `supplierName`; finestra `from`/`to` inclusiva su `approved_at` (UTC), default ultimi 90 giorni; `from > to` e `sort` fuori whitelist → `400`; `value` è `null` quando il denominatore è zero |
| `GET /api/v1/reports/suppliers/{id}` | tutti i ruoli autenticati | le quattro metriche più i conteggi che le compongono (ordini approvati, completati, con consegna, righe, incidenti per tipo, incidenti aperti); fornitore inesistente → `404`. Il modulo è in sola lettura: nessun `POST`, `PUT`, `PATCH` o `DELETE` |
| `GET /actuator/health`, `GET /actuator/info` | pubblico | `health` espone solo lo stato complessivo |
| `POST /api/v1/intake/offers` | chiave `X-Intake-Key` | crea una **bozza** dai dati estratti da un documento: `201` con la bozza, `200` se la stessa chiave ripropone lo stesso contenuto, `409 idempotency_key_reused` se il contenuto è diverso, `422 intake_validation_failed` con tutti i problemi elencati e nessuna scrittura, `429` con `Retry-After`. Rate limit proprio (30 al minuto per IP). Vedi «Intake di offerte da documento» |
| `GET /api/v1/search` | tutti i ruoli autenticati | ricerca globale a cinque sezioni: `q` obbligatoria (1–100 caratteri dopo il trim: anche una lettera sola), `types` facoltativo; al massimo 5 voci per sezione più `total`; l'ambito di RFQ, ordini e incidenti non cambia; vedi «Ricerca globale» |
| `GET /v3/api-docs`, `GET /swagger-ui/index.html` | pubblico | descrizione OpenAPI e interfaccia Swagger; schema `bearer` globale. Con `SPRINGDOC_ENABLED=false` entrambe rispondono `404` |

## Ricerca globale

Una barra di ricerca unica cerca insieme fornitori, prodotti, richieste di offerta, ordini e
incidenti, senza intelligenza artificiale e senza permessi nuovi: un risultato compare solo se
l'utente potrebbe già aprirlo con l'endpoint di lettura della sua area.

`GET /api/v1/search?q=<testo>[&types=<sezioni>]`

| Parametro | Obbligatorio | Significato |
|---|---|---|
| `q` | sì | Testo cercato: dopo gli spazi esterni deve avere fra 2 e 100 caratteri; `%`, `_` e `!` sono trattati come testo letterale |
| `types` | no | Sezioni da cercare, separate da virgola (`suppliers,products,rfqs,orders,incidents`) oppure ripetute; assente o vuoto = tutte. Un nome sconosciuto risponde `400` |

La risposta ha sempre cinque sezioni — `suppliers`, `products`, `rfqs`, `orders`, `incidents` — ognuna
con `items` (al massimo **5** voci) e `total` (quanti risultati l'utente può leggere in tutto). Le
sezioni non richieste con `types` arrivano vuote (`items: []`, `total: 0`), così la forma non cambia
mai. Ogni voce ha `id`, `kind`, `label`, `detail`, `status`: per i fornitori `label` è il nome e
`detail` la P.IVA; per i prodotti nome e SKU; per le RFQ numero e titolo; per gli ordini numero e
nome del fornitore; per gli incidenti descrizione e nota di risoluzione (assente finché aperti).
L'ordine mette prima chi **inizia** con il termine, poi chi lo contiene, poi in ordine alfabetico o
per numero.

Campi cercati: fornitori (nome, P.IVA), prodotti (SKU, nome), RFQ (numero, titolo), ordini (numero,
nome del fornitore), incidenti (descrizione, nota di risoluzione). Utenti e offerte non sono inclusi.
RFQ, ordini e incidenti rispettano l'ambito abituale: un `BUYER` vede solo i propri documenti e
nemmeno il `total` li conta.

```powershell
Invoke-RestMethod 'http://localhost:8080/api/v1/search?q=officina' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# solo le richieste di offerta
Invoke-RestMethod 'http://localhost:8080/api/v1/search?q=officina&types=rfqs' `
  -Headers @{ Authorization = "Bearer $($login.accessToken)" }
```

```json
{
  "query": "officina",
  "suppliers": {"items": [{"id": "…", "kind": "SUPPLIER", "label": "Officina Meccanica Alfa S.r.l.", "detail": "IT11111111111", "status": "ACTIVE"}], "total": 1},
  "products": {"items": [{"id": "…", "kind": "PRODUCT", "label": "Guanti da officina", "detail": "DEMO-003", "status": "ACTIVE"}], "total": 1},
  "rfqs": {"items": [{"id": "…", "kind": "RFQ", "label": "RFQ-2026-000001", "detail": "[DEMO] Fornitura officina - dicembre 2026", "status": "AWARDED"}], "total": 1},
  "orders": {"items": [{"id": "…", "kind": "ORDER", "label": "PO-2026-000001", "detail": "Officina Meccanica Alfa S.r.l.", "status": "APPROVED"}], "total": 1},
  "incidents": {"items": [], "total": 0}
}
```

Limiti: la ricerca è testuale semplice (`ILIKE`, nessun full-text né rilevanza) e non ignora gli
accenti (`ronchi` non trova «Rònchi»); non è paginata (massimo 5 voci per sezione, il `total` dice
quanto resta); non cerca utenti né offerte. `q` mancante, vuota, di soli spazi, più corta di 2 o più
lunga di 100 caratteri risponde `400 validation_failed` con il formato Problem Details degli altri
errori.

## Test

```powershell
.\mvnw -B verify        # bash: ./mvnw -B verify
```

Esegue compilazione, test e packaging (**409 test**). I test unitari coprono rotazione e reuse detection
dei refresh token, generazione e hash dei token, policy della password, normalizzazione della partita
IVA, l'invariante del contatto primario, le macchine a stati, il formato condiviso dei numeri di RFQ e
ordini e la traduzione in `ProblemDetail` dei conflitti di versione e del doppio ordine,
il calcolo degli importi (`HALF_UP` a due decimali e totale come somma delle righe), la derivazione
dell'adempimento dalle quantità, l'escaping del termine di ricerca, gli arrotondamenti dei KPI
(quattro decimali, denominatore zero → `null`), il rate limiter del login (soglia, chiave e scadenza
della finestra con un orologio controllato), il confronto della chiave dell'intake (in tempo costante)
e il parser del contratto di intake (campi mancanti, tipi, formato, campi non ammessi), l'etichetta
della sessione (troncamento dello User-Agent, copia al refresh) e il claim `sid` del token. I test API e
d'integrazione avviano un container
`postgres:18-alpine` con Testcontainers e usano HTTP reale (porta
casuale), quindi attraversano davvero la catena dei filtri di sicurezza: **Docker deve essere attivo**,
altrimenti i test falliscono e non vengono saltati in silenzio. Un unico **test end-to-end** percorre
fornitore → prodotto → RFQ → due offerte → confronto → selezione → ordine → invio → approvazione da
un secondo PM → due consegne (parziale e completa) → `RECEIVED` → incidente aperto e chiuso → KPI
finali, e verifica gli stati intermedi. Una **matrice di sicurezza** tabellare copre il `401` anonimo
su tutti gli endpoint protetti e il `403` di un ruolo sbagliato su utenti, fornitori, prodotti, RFQ,
offerte, ordini, consegne e incidenti; i report sono in sola lettura per tutti i ruoli autenticati,
quindi una scrittura risponde `405`. Altri test API dedicati coprono l'**area personale**: preferenze
con default e upsert (`validation_failed` sui valori fuori insieme), `PATCH /api/v1/users/me` che
tocca solo il nome anche se il client manda email/ruoli/attivo, sessioni attive con «corrente» e
`404` su una sessione altrui, `DELETE …/sessions/others`, e il cambio password che svuota l'elenco.
Un test dedicato verifica il `415` in `ProblemDetail`. I cicli
critici sono coperti anche da **test di concorrenza**: due selezioni della stessa richiesta, due
approvazioni dello stesso ordine, due consegne simultanee, due invii e due annullamenti dello stesso
ordine devono produrre un solo esito positivo; l'esito è verificato sul database, non solo sui codici,
senza `Thread.sleep`. Il rate limit è provato con dieci tentativi e l'undicesimo `429` senza attendere
cinque minuti; la pulizia dei refresh token è provata chiamando direttamente il metodo del service
con token costruiti. Il **seeder dimostrativo** è provato su PostgreSQL 18 reale con il seed attivo:
conta le entità (due richieste di offerta: quella aggiudicata e la dedicata all'intake, `SENT`, con
scadenza `31/12/2030` e righe `DEMO-001`…`DEMO-004`), verifica gli stati (RFQ `AWARDED`, offerta
`SELECTED`, ordine `APPROVED`, adempimento `PARTIALLY_RECEIVED`, incidente `OPEN`) e lo esegue altre
due volte per dimostrare l'idempotenza e l'immutabilità della richiesta dedicata; una classe separata
verifica che una richiesta dedicata annullata o scaduta faccia fermare il seeder con un messaggio
esplicito. Le guardie dell'intake pubblico verificano che le impronte SHA-256 dei cinque PDF in
`n8n/samples/` coincidano con le chiavi di `n8n/replay/extractions.json`, che il workflow abbia due
ingressi ma un solo validatore, un solo normalizzatore e una sola chiamata all'endpoint, che il ramo
pubblico non raggiunga alcun nodo modello e che l'esportazione non contenga credenziali né estrazioni
registrate. Il
**resolver dell'IP** del rate limit è coperto da unit test: header assente, valore falsificato dal
client, un proxy e due proxy. L'**intake** è coperto da test propri: autenticazione con la chiave e
non con un token (401, 403, 400, 415), validazione stretta con più problemi elencati insieme e
nessuna scrittura verificata sul database, campi che deciderebbero stato o importi rifiutati,
idempotenza (stessa chiave e stesso corpo → `200` con la stessa offerta; contenuto diverso → `409`;
due chiamate simultanee → una sola offerta), bozza che il buyer presenta e ritrova nel confronto,
rate limit dell'endpoint indipendente da quello del login. La **ricerca globale** è coperta da
`SearchApiTest`: cinque sezioni con al massimo cinque voci, ordinamento stabile prefisso → contiene,
jolly letterali, `types`, incidenti per descrizione e nota di risoluzione, ambito di due buyer
(anche nel `total`), validazione di `q` e `types`, numero di query misurato con le statistiche
Hibernate (10 con tutte le sezioni, 2 con `types=rfqs`, 4 con due sezioni). Le **rifiniture backend**
sono coperte da test propri: regole dell'amministratore (auto-disattivazione, ultimo admin, due
disattivazioni simultanee che non lasciano zero admin attivi), filtro `q` sugli utenti (maiuscole,
jolly letterali, paginazione, `403` per i non amministratori), conflitto di versione e corsa fra due
creazioni dello stesso ordine. L'**interfaccia web** ha i test propri sul backend: sessione web
(`WebAuthApiTest`: cookie `HttpOnly`/`Secure`/`SameSite=Strict`/`Path`, refresh token mai nel corpo,
rotazione, CSRF mancante o errato → `403`, logout `204` con cookie scartati e famiglia revocata,
login storico invariato), fallback della SPA (`SpaFallbackApiTest`: `/`, `/login`, `/search`,
`/suppliers/<id>` → `index.html`; `/api/v1/unknown` resta il `404` Problem Details; Swagger UI e
actuator invariati; asset mancante non catturato) e fuso delle date di business
(`BusinessClockTest` e `ReportServiceBusinessZoneTest` con orologio fissato: lo stesso istante in
`Pacific/Kiritimati` sposta il «today» di un giorno). Il **workflow n8n** non è un requisito:
non entra in CI e la suite non lo esegue. I test che ragionano sulle scadenze usano la data **UTC**
dell'applicazione, non quella del fuso locale: la suite resta verde anche fra mezzanotte e l'una.
La build dà lo stesso esito su ogni macchina: i valori che decidono l'esito dei test sono fissati
nella configurazione di Surefire (`systemPropertyVariables`), che nessuna variabile d'ambiente del
termine può scavalcare, e un test verifica che quel blocco ci sia. Solo i test:
`.\mvnw -B test`.

**Test del frontend** (in `frontend/`): `npm run test` esegue **185 test** in 44 file con Vitest e
Testing Library su jsdom: login (chiamata con le credenziali, errore `ProblemDetail` con codice,
campi vuoti, «Usa credenziali demo» che compila e invia, illustrazione del processo (SVG animato)
senza testo alternativo e nessuna registrazione), ricerca globale (nessuna chiamata sotto i 2
caratteri, attesa di battitura con una sola chiamata, sezioni e totali, «Vedi tutti» verso l'elenco
filtrato, chip che passano `types`, «nessun risultato», errore dell'API che non rompe la pagina,
richieste, ordini e incidenti collegati al dettaglio), barra laterale e ricerca (i gruppi Generale e
Approvvigionamento con le sette voci di un `BUYER`, il gruppo Amministrazione con Utenti solo per
`ADMIN`, la riga utente (pallino con le iniziali e nome) che apre «Account e impostazioni» (`/settings`) con `aria-current` sulla voce attiva, il logo a colori in
alto a sinistra nella barra laterale e in quella in alto, utente e ruoli, uscita verso il login,
Ctrl+K che apre il pannello ed Esc che lo chiude, barra compressa ricordata con i `title`, menu a
scomparsa che si apre dal pulsante in alto e si chiude con la X, **tasto unico del tema** nella barra
in alto con la sola icona dello stato attivo e nessun tasto tema nella barra laterale), tema (chiaro,
scuro e sistema;
un clic gira chiaro → scuro → sistema; preferenza in `so-theme`; segue `prefers-color-scheme`;
riparte dalla preferenza salvata), avvio (loader senza barra di progresso, cubo a tre facce,
messaggio «Sto svegliando il servizio…» solo oltre ~2,5 s, splash mai rimossa prima di 500 ms),
attesa lunga («Il servizio si sta riattivando…» oltre ~4 s), errori (`internal_error` col codice
vero e «Riprova», `version_conflict` nel riquadro dedicato), guardia delle rotte (`RequireAuth`:
anonimo → login, autenticato → pagina, sessione in caricamento), formattazione (valore `null` → «—»
mai `0`, importi e quantità con la virgola italiana, date di business senza conversione di fuso,
istanti locali), numeri digitati (virgola o punto, interi non negativi) e client HTTP (refresh
single-flight su chiamate parallele, `ProblemDetail` → errore con codice, token solo in memoria
senza scritture in storage). Per i flussi transazionali: **richieste di offerta** (elenco con filtro
e stato vuoto, «Nuova richiesta di offerta» solo a PM e BUYER, creazione con righe e fornitori,
validazione, aggiunta e rimozione righe, errori del server sotto i campi, modifica con intestazione,
righe e invitati, dettaglio con azioni per stato, conferma, annullamento e conflitto di versione),
**offerte e confronto** (registrazione con una riga per ogni riga della richiesta, fornitore già
risposto disabilitato, bozza creata ma righe non salvate, dettaglio con fonte `INTAKE` e
riferimento, scaduta e collegamento all'ordine, presentazione e ritiro, confronto in matrice con
selezione confermata e offerte scadute o rifiutate senza azione), **ordini** (elenco con filtri,
dettaglio con invio in approvazione, approvazione, rifiuto con motivazione obbligatoria,
auto-approvazione rifiutata `self_approval_forbidden`, annullamento con consegne
`order_has_deliveries`) e **ruoli** (VIEWER e ADMIN senza pulsanti di scrittura, BUYER senza
«Approva», PROCUREMENT_MANAGER con «Approva» e «Rifiuta»). Per il completamento operativo:
**consegne** (invio delle sole righe compilate e navigazione al dettaglio, quantità non valida,
eccedenza `quantity_exceeds_ordered`, ordine non approvato senza modulo, dettaglio e 404),
**incidenti** (elenco con filtri e stato vuoto, dettaglio, azioni solo su incidente aperto e per chi
scrive, nota obbligatoria e `resolution_note_required`, apertura dall'ordine con tipo e consegna),
**utenti** (elenco e modifica di ruoli e attivazione, almeno un ruolo, `self_deactivation_forbidden`,
`403 access_denied` per i non amministratori, creazione con `email_already_exists`), **cambio
password** (conferma diversa, password corta, `invalid_current_password`, ritorno al login), **fornitori,
contatti e prodotti** (validazione, payload con campi facoltativi vuoti, `supplier_vat_already_exists`,
`product_sku_already_exists`, azioni nascoste a VIEWER e ADMIN, eliminazione del contatto solo dopo
la conferma). Per l'area personale: **impostazioni** (profilo in sola lettura e cambio del nome che
aggiorna la sessione, collegamento «Gestione utenti» solo ADMIN, tema/barra laterale/righe per
pagina salvati con `PATCH`, sessioni attive con «Questa sessione» e revoca singola o di tutte le
altre dopo conferma, cambio password con `invalid_current_password` e ritorno al login con avviso),
**utenti** (finestra di modifica chiusa da Esc, conferma della disattivazione, non amministratori
senza chiamate all'API), **disattivazione rapida** di fornitore e prodotto con conferma,
**consegna** su una riga già ricevuta interamente, **riconoscimento dello User-Agent**.
`npm run lint` e `npm run format:check` restano puliti.

## Struttura

```
src/main/java/com/supplierops
  SupplierOpsApplication.java        punto di ingresso
  common/{config,error,money,number,pagination,persistence,search,security,time}
  user/{domain,dto,repository,service,web}
  supplier/{domain,dto,repository,service,web}
  catalog/{domain,dto,repository,service,web}
  rfq/{domain,dto,repository,service,web}
  offer/{domain,dto,repository,service,web}
  order/{domain,dto,repository,service,web}
  delivery/{domain,dto,repository,service,web}
  incident/{domain,dto,repository,service,web}
  report/{domain,dto,repository,service,web}
  search/{dto,repository,service,web} ricerca globale a cinque sezioni, in sola lettura
  intake/{dto,service,web}            intake da documento: chiave API, validazione, idempotenza
  demo/                              seeder dimostrativo (infrastruttura, non dominio)
src/main/resources
  application.yml                    configurazione (nessun segreto)
  db/migration/V1__initial_baseline.sql
  db/migration/V2__users_auth.sql     utenti, ruoli e refresh token
  db/migration/V3__suppliers_catalog.sql fornitori, contatti e prodotti
  db/migration/V4__rfq.sql           richieste di offerta, righe e fornitori invitati
  db/migration/V5__offers.sql        offerte, righe d'offerta e selezione unica
  db/migration/V6__purchase_orders.sql ordini, righe con snapshot e approvazione
  db/migration/V7__deliveries_incidents.sql consegne, righe di consegna e incidenti
  db/migration/V8__kpi_support.sql   tempi promessi nelle righe e istante di annullamento
  db/migration/V9__offer_intake.sql  provenienza dell'offerta e chiave di idempotenza dell'intake
  db/migration/V10__user_sessions_and_preferences.sql etichetta della sessione (User-Agent) e preferenze utente
src/test/java/com/supplierops         unit test e test API/Testcontainers
src/main/resources/spa/             SPA costruita (creata dalla fase Node dell'immagine, non versionata)
frontend/                             SPA React/TypeScript/Tailwind
  index.html                          script del tema prima del primo paint, splash con il cubo che si compone
  public/brand/                       illustrazione SVG animata del login e sfondo del README; favicon.svg monogramma
  src/api/                            tipi dei DTO, client HTTP (token in memoria, refresh single-flight,
                                      CSRF), chiamate agli endpoint
  src/auth/                           contesto di sessione, ricostruzione dal cookie, guardia delle rotte,
                                      permessi di interfaccia (canWrite, isManager, isAdmin)
  src/components/brand/               logo e monogramma in SVG inline (nessun font esterno)
  src/components/ui/                  pulsanti e LinkButton, campi, badge di stato dei documenti, avvisi,
                                      schede, skeleton, stato vuoto, conflitto di versione, pannello di
                                      conferma, selettore del tema, icone a tratto
  src/components/layout/              barra laterale a tre gruppi (Generale, Approvvigionamento,
                                      Amministrazione con Utenti solo ADMIN), barra in alto, pannello di
                                      ricerca, avviso di attesa
  src/components/search/              pannello di ricerca (campo, chip, sezioni) e risultati
  src/components/rfqs/                modulo della richiesta di offerta (righe, fornitori invitati)
  src/components/offers/              modulo dell'offerta (validità, nota, righe con prezzo e tempi)
  src/components/orders/              «Crea ordine» / «Apri ordine» dall'offerta selezionata
  src/components/suppliers/           moduli del fornitore e del contatto
  src/components/products/            modulo del prodotto
  src/components/                     loader di marca e attesa a tutta pagina
  src/theme/                          tre temi (chiaro, scuro, sistema), preferenza in localStorage
  src/pages/                          login, panoramica, ricerca, fornitori (+ dettaglio, nuovo/modifica,
                                      contatti), prodotti (+ dettaglio, nuovo/modifica), KPI, non trovata
  src/pages/rfqs/                     elenco, creazione, dettaglio, modifica, confronto e selezione
  src/pages/offers/                   registrazione, dettaglio, modifica righe
  src/pages/orders/                   elenco e dettaglio con approvazione, rifiuto, annullamento,
                                      consegne e incidenti dell'ordine
  src/pages/deliveries/               registrazione consegna e dettaglio consegna
  src/pages/incidents/                elenco e dettaglio degli incidenti (chiusura con nota)
  src/pages/users/                    elenco utenti (ADMIN) e nuovo utente
  src/pages/settings/                 «Account e impostazioni»: profilo, aspetto, sicurezza (password e sessioni)
  src/preferences/                    preferenze utente (query, salvataggio, sincronizzazione del tema e copia locale)
  src/pages/suppliers/                nuovo fornitore, modifica, contatto nuovo e modifica
  src/pages/products/                 nuovo prodotto e modifica
  src/lib/                            formattazione (date di business, istanti, importi, quantità, "—" per
                                      i null), numeri digitati, errori di campo, etichette di stato,
                                      collegamento offerta → ordine, testo vuoto → null, debounce, splash,
                                      attesa lunga
  src/test/                           setup di Vitest + Testing Library, helper di render e dati di prova
  .nvmrc, package.json, package-lock.json, vite.config.ts, tsconfig.json
  eslint.config.js, .prettierrc.json
n8n/workflows/smart-offer-intake.json  workflow n8n esportato (due ingressi, senza credenziali)
n8n/prompts/extraction.md           prompt canonico dell'estrazione
n8n/schema/extraction-result.schema.json schema JSON della risposta del modello
n8n/replay/extractions.json         estrazioni canoniche registrate (allowlist per impronta SHA-256)
n8n/samples/                        cinque PDF sintetici con layout diversi e il generatore
n8n/Dockerfile                      immagine n8n per la prova locale dell'intake (n8n/ in /files)
Dockerfile                          immagine multi-stage (fase Node per la SPA, JRE 21 Temurin, non root, healthcheck)
.dockerignore                       contesto di build senza segreti, docs, target e node_modules
compose.yaml                        PostgreSQL 18 + applicazione + volume + healthcheck
render.yaml                         Blueprint Render (container + variabili, nessun segreto)
scripts/smoke-test.ps1              smoke test PowerShell (health, login, chiamata protetta, KPI)
scripts/smoke-test.sh               smoke test bash equivalente
.github/workflows/ci.yml            build e test Maven + job frontend (install, lint, formato, test, build)
```

Ogni modulo ha i sottopackage `web`, `service`, `repository`, `domain`, `dto` e non accede ai
repository degli altri moduli; `demo` è infrastruttura e scrive solo passando dai service. Requisiti,
architettura, invarianti di dominio e roadmap sono in `TASK.md`; la descrizione OpenAPI è generata dal
codice e disponibile su `/v3/api-docs`.

## Limiti noti

- **SKU e dati storici.** Lo SKU si salva con spazi esterni rimossi e in maiuscolo dalla creazione e
  dalla modifica; eventuali codici salvati in minuscolo prima di questa regola non vengono riscritti
  (nessuna migrazione), ma unicità e ricerca ignorano le maiuscole, quindi non si possono duplicare.
- **Ricerca globale testuale, senza full-text.** `GET /api/v1/search` usa `ILIKE` con escaping come
  le liste: nessuna rilevanza, nessuno stemming, nessuna ricerca per accenti (`ronchi` non trova
  «Rònchi»). Restituisce al massimo cinque voci per sezione con il `total` complessivo, senza
  paginazione, e non cerca utenti né offerte. Per l'elenco completo di un modulo si usa la sua lista.
- **Interfaccia web: solo le aree che esistono.** La barra laterale mostra Generale (Panoramica,
  Fornitori, Prodotti, KPI fornitori), Approvvigionamento (Richieste di offerta, Ordini, Incidenti) e
  Amministrazione (Utenti, solo per gli amministratori). Le consegne non hanno una voce di menu:
  l'API non ha un elenco generale e si leggono e si registrano dalla pagina dell'ordine. L'elenco
  incidenti non ha una ricerca testuale (l'endpoint filtra per ordine, stato e tipo): dalla ricerca
  globale si apre il dettaglio. Non c'è registrazione: gli utenti si creano dall'API, dal seeder o
  dalla pagina Utenti dell'amministratore.
- **Tema e preferenze.** Tema, barra laterale e righe per pagina sono salvati per utente sul server
  (`/api/v1/users/me/preferences`) e restano quindi anche cambiando browser; in `localStorage`
  (`so-theme`, `so-sidebar`, `so-page-size`) ne resta una copia per applicarli prima del primo
  paint. Sono preferenze di visualizzazione, non credenziali. Con «sistema» il tema segue
  `prefers-color-scheme` anche mentre l'applicazione è aperta. Se il bundle JavaScript non si carica
  la splash di avvio si toglie comunque dopo 15 secondi (rete di sicurezza).
- **Rate limit per istanza.** Il contatore del login vive in memoria: con più repliche il conteggio
  non è condiviso e si azzera al riavvio. È una scelta deliberata per non introdurre Redis o un
  reverse proxy in una demo a istanza singola. L'IP è `request.getRemoteAddr()`; dietro un proxy
  fidato si legge `X-Forwarded-For` solo con `SUPPLIEROPS_TRUST_FORWARDED_FOR=true` e si prende il
  valore aggiunto dal proxy (a destra). Se l'app fosse raggiungibile direttamente, un client potrebbe
  falsificare l'header: per questo l'opzione è spenta di default.
- **Cold start della demo.** Sul piano gratuito Render spegne il servizio dopo 15 minuti senza
  traffico e la prima richiesta può richiedere circa un minuto. Non è un guasto.
- **Form pubblico dell'intake non ospitato.** Il form n8n non è attivo sulla demo pubblica: il piano
  Render Free (512 MB) non tiene n8n in modo stabile (crash per memoria, riavvii e cold start lunghi
  anche dopo la pulizia delle esecuzioni). L'intake resta dimostrabile in locale; il form accetta solo
  i cinque PDF di esempio, fino a 1 MB, e può creare al massimo cinque bozze (una per impronta, per
  idempotenza). Il file viene letto solo per calcolare l'impronta SHA-256 e accettato se è fra i
  cinque campioni; nessun documento arbitrario raggiunge SupplierOps.
- **Demo e database free.** La demo pubblica è attiva su Render con il database PostgreSQL gestito su
  Neon; il database free ha limiti di spazio, connessioni e ore di calcolo. I dati sono finti e il
  database è usa-e-getta. Le credenziali demo sono pubbliche per scelta: non proteggono dati reali e
  chiunque può modificare i dati della demo.
- **Immagine e primo build.** Il primo build scarica Maven, le dipendenze e (dalla M13) i pacchetti
  npm della SPA: la fase Node allunga la build e ingrandisce leggermente l'immagine, che ora contiene
  anche il bundle della pagina. Su Render la cache Maven non esiste al primo deploy, quindi la prima
  build è più lenta. I file statici sono serviti dal jar (`classpath:/spa/`): in locale, senza
  costruire il frontend, `/` risponde `404` finché la cartella non esiste.
- **Pulizia dei refresh token.** Il job giornaliero elimina i token scaduti o revocati da più di 30
  giorni. È l'unica cancellazione fisica del progetto: riguarda dati di sicurezza, non documenti di
  business.
- **Ruoli nel token.** Il claim `roles` resta nel JWT: una modifica dei ruoli o la disattivazione di
  un utente hanno effetto entro la durata dell'access token (15 minuti). Un lookup per richiesta
  aggiungerebbe una query a ogni chiamata per guadagnare freschezza già documentata come compromesso.
- **`app_user` senza `@Version`.** Due modifiche simultanee allo stesso utente seguono il
  last-write-wins: è un'anagrafica, non un invariante economico come l'approvazione di un ordine.
  Il limite è dichiarato, non nascosto.
- **KPI non misurati con `EXPLAIN ANALYZE`.** Le query sono aggregate e il numero di query non
  dipende dai fornitori; non esiste un indice dedicato su `purchase_order.approved_at`. Con i volumi
  della demo non serve, e la prima cosa da misurare sarebbe proprio questa.
- **Intake: limiti dichiarati.** Il rate limit dell'endpoint è in memoria e per IP, quindi per
  istanza come quello del login; la chiave API non scade e si revoca cambiando la variabile e
  riavviando. L'idempotenza confronta il corpo con l'offerta già creata: se il buyer modifica la
  bozza, un retry dello stesso documento riceve `409` invece di `200` (il documento va reinviato con
  una chiave nuova). Un modello che non segue il formato richiesto (per esempio i prezzi con la
  virgola) riceve un `422` leggibile: l'errore è visibile, non silenzioso. Il workflow n8n è
  orchestrato e provato in locale; **non gira in CI** e nessun test dipende da n8n o da un modello.
  Si lavora solo su **PDF sintetici**: nessun documento reale va inviato a un provider esterno senza
  una valutazione di privacy, costi e trattamento dati.
- **Interfaccia web: fuori da questa versione.** Dalla M14.5 l'interfaccia copre l'intero ciclo core:
  anagrafiche (lettura e scrittura), richieste di offerta, offerte e confronto con selezione, ordini
  con approvazione, consegne, incidenti, utenti e cambio password, KPI. Restano fuori, come
  estensioni opzionali, i grafici sulle pagine KPI e la sezione per provare in locale l'intake PDF
  (milestone successiva) e l'assistente in sola lettura. «Ricevuta da», «Aperto da» e «Chiuso da»
  sono mostrati come identificativi (l'elenco utenti è riservato agli amministratori) e la pagina
  Utenti non ha una pagina di dettaglio: la modifica avviene in linea nell'elenco.
- **Ordine e offerta: collegamento ricordato dal browser.** L'API non ha una lettura «ordine
  dell'offerta»: l'ordine si crea dall'offerta selezionata e restituisce il proprio identificativo.
  La pagina ricorda in `localStorage` (`so-order-links`) gli ordini creati da quel browser, così
  l'offerta selezionata offre «Apri ordine»; se l'ordine è stato creato altrove, «Crea ordine»
  risponde `409 order_already_exists` col codice vero, e un collegamento non più valido porta al
  `404 not_found` del dettaglio. Il legame non è un dato di dominio e non viene salvato altrove.
- **Modifiche in più chiamate.** La modifica di una bozza di richiesta usa i tre `PUT` dell'API
  (intestazione, righe, invitati) in sequenza, quella di un'offerta due (`PUT` e `PUT /lines`): se
  una chiamata fallisce dopo una riuscita, la parte già salvata resta scritta e la pagina mostra
  l'errore col codice vero; il form permette di ripetere il salvataggio. I campi numerici accettano
  virgola o punto e inviano sempre numeri con il punto; i totali non sono mai nel payload.
- **Cookie `Secure` e sviluppo locale.** In produzione il cookie del refresh è `Secure`; su
  `http://localhost` alcuni client HTTP non lo rimandano, quindi esiste il profilo Spring `dev`
  (o `SUPPLIEROPS_WEB_COOKIE_SECURE=false`). `SameSite=Strict` significa che il cookie non
  accompagna navigazioni che arrivano da altri siti: con la SPA sulla stessa origine va bene, ma è
  il motivo per cui la pagina non funzionerebbe servita da un altro dominio senza cambiare politica.
- **Fuso delle date di business.** Il fuso configurabile decide il «today» del dominio e il limite
  predefinito della finestra dei KPI; la finestra resta applicata alle date di approvazione in UTC,
  come sempre, e gli istanti di audit restano UTC. La pagina mostra le date di business così come
  arrivano e converte gli istanti nel fuso locale del browser: due browser in fusi diversi vedono
  orari locali diversi per lo stesso istante.
- **Sessione web e logout.** L'access token vive in memoria e non è revocabile prima della sua
  scadenza (15 minuti), come per l'API; il logout revoca il refresh e cancella i cookie. Il token
  CSRF non ruota a ogni refresh: resta lo stesso finché il cookie esiste (viene emesso a login e
  refresh, scartato al logout).
- **Fuori dalla v1.** Resi e note di credito, riapertura di una RFQ chiusa, ruolo operativo
  dell'ADMIN, test end-to-end nel browser, PWA, multilingua e librerie di componenti pesanti non
  fanno parte di questa versione; i grafici, la sezione locale dell'intake e l'assistente in sola
  lettura sono estensioni successive, opzionali. La demo è online su Render con Neon PostgreSQL 18
  (vedi sezione Demo).
