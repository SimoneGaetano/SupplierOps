# SupplierOps — Documento di progetto e roadmap

**Versione:** 2.14  
**Lingua:** italiano (identificatori e terminologia tecnica in inglese)  
**Stato:** riferimento di progetto. M0 chiude soltanto le decisioni necessarie per iniziare lo sviluppo; il resto si decide nella milestone in cui serve.

---

## 1. Visione

SupplierOps è una piattaforma web per la gestione del processo di procurement aziendale: fornitori, catalogo prodotti, richieste di offerta, preventivi, ordini d'acquisto, approvazioni, consegne e incidenti.

L'obiettivo principale è realizzare un progetto portfolio credibile per candidature **Junior Java Backend Developer**, dimostrando capacità di progettare e implementare un backend aziendale con Java, Spring Boot, PostgreSQL, API REST, sicurezza, transazioni e test.

Non deve diventare un ERP generalista. Il dominio principale è il ciclo di approvvigionamento.

### Obiettivi
- Costruire un backend Java/Spring Boot completo e comprensibile.
- Modellare un dominio aziendale realistico con regole e transizioni di stato.
- Dimostrare qualità del codice, integrità dei dati, sicurezza e test.
- Rendere il progetto documentabile, dimostrabile e distribuibile online.
- Aggiungere in seguito un frontend e un'integrazione AI/n8n che abbia un'utilità reale.

### Principio guida
Il core applicativo deve essere pienamente utilizzabile senza AI e senza n8n. Queste tecnologie sono estensioni, non dipendenze del funzionamento essenziale.

---

## 2. Ruoli

Ruoli iniziali (approvati):
- `ADMIN`: amministrazione utenti e accesso amministrativo.
- `PROCUREMENT_MANAGER`: supervisione del procurement e approvazioni.
- `BUYER`: gestione operativa di fornitori, catalogo, RFQ, offerte e ordini nei limiti dei permessi.
- `VIEWER`: consultazione in sola lettura.

I permessi si definiscono per risorsa, operazione e ambito dei record (ad esempio record propri o tutti). In M0 si fissano i principi e una matrice di base; il dettaglio per risorsa si completa nella milestone del relativo modulo. Non dedurre permessi solo dai nomi dei ruoli. I controlli sono lato backend, non soltanto nell'interfaccia.

---

## 3. Ambito funzionale del core

### Moduli previsti
1. **Utenti e autenticazione** — identità, credenziali, ruoli e autorizzazioni.
2. **Fornitori** — anagrafica, contatti, stato e storico pertinente.
3. **Catalogo prodotti** — articoli acquistabili, descrizioni, unità di misura e stato.
4. **Richieste di offerta (RFQ)** — creazione, righe, quantità richieste, scadenze e invio ai fornitori selezionati/registrazione delle risposte.
5. **Offerte dei fornitori** — offerte collegate a una RFQ, prezzi, disponibilità, tempi e condizioni.
6. **Confronto offerte** — confronto trasparente dei dati; nessuna selezione AI automatica.
7. **Ordini d'acquisto (Purchase Orders)** — creazione esclusivamente da un'offerta selezionata collegata a una RFQ, approvazione e gestione del ciclo di vita.
8. **Consegne** — registrazione di consegne totali e parziali.
9. **Incidenti procurement** — ritardi, quantità mancanti, merce errata/danneggiata e contestazioni.
10. **Indicatori e report** — metriche di performance dei fornitori con formule documentate.

La lista è l'ambito funzionale di riferimento; ogni modulo viene introdotto nella milestone prevista, non in un'unica fase.

### Fuori ambito iniziale
- ERP completo, contabilità generale, pagamenti e fatturazione fiscale.
- Marketplace pubblico o portale fornitori completo.
- Microservizi e infrastruttura distribuita non necessaria.
- Motore AI che prende decisioni vincolanti di acquisto.
- Automazioni n8n indispensabili per il funzionamento del core.
- App mobile nativa.

---

## 4. Flusso di business e decisioni di prodotto

1. Un buyer gestisce fornitori e prodotti.
2. Crea una RFQ con una o più righe e quantità richieste, indirizzata a fornitori selezionati.
3. Registra o riceve le offerte dei fornitori collegate alla RFQ.
4. Confronta le offerte in base a criteri visibili e coerenti.
5. Seleziona un'offerta e crea un ordine d'acquisto collegato alla RFQ e all'offerta selezionata.
6. L'ordine segue un processo di approvazione.
7. Il fornitore effettua una o più consegne.
8. Le consegne vengono registrate e confrontate con le quantità ordinate.
9. Eventuali problemi generano incidenti collegati all'ordine/consegna/fornitore.
10. I dati storici alimentano indicatori di performance.

### Decisioni approvate
Non vanno riaperte senza una motivazione concreta e l'approvazione dell'utente.

- Le RFQ sono indirizzate a fornitori selezionati; non sono pubbliche.
- In v1 un ordine nasce solo da un'offerta selezionata collegata a una RFQ; non esiste ordine diretto/manuale.
- L'approvazione dell'ordine è a un solo livello.
- I ruoli iniziali sono `ADMIN`, `PROCUREMENT_MANAGER`, `BUYER`, `VIEWER`.

Le decisioni ancora da prendere, e la milestone in cui vanno prese, sono indicate nella roadmap (§12). Non trattarle come approvate prima della conferma dell'utente.

---

## 5. Invarianti e regole di dominio

- Usare `BigDecimal` per importi e prezzi; mai `float` o `double` per denaro.
- La valuta è esplicita. Per la prima versione può essere una sola valuta configurata; le offerte in altra valuta non vengono accettate.
- Unità di misura, precisione delle quantità, timezone e convenzioni per date/istanti sono definite una volta sola (M0) e rispettate ovunque.
- I totali degli ordini sono calcolati e verificati dal backend, non accettati dal client.
- Le righe d'ordine conservano una copia (snapshot) dei valori commerciali dell'offerta al momento della creazione: modifiche successive a catalogo o offerte non alterano lo storico.
- La quantità cumulativa ricevuta non può superare quella ordinata, salvo una regola di tolleranza esplicita.
- Le consegne parziali non devono far risultare completato un ordine prima del tempo.
- Le transizioni di stato sono validate lato backend.
- Le operazioni multi-record che devono riuscire o fallire insieme sono transazionali.
- Vincoli univoci, foreign key, nullability e indici sono definiti e motivati; i vincoli importanti stanno anche nel database, non solo nel codice Java.
- Nessuna cancellazione fisica di record con storico o relazioni rilevanti: si usano stati di disattivazione/annullamento.
- Concorrenza e aggiornamenti simultanei sono gestiti dove possono violare invarianti (ad esempio approvazioni e registrazione consegne).
- Metriche e denominatori degli indicatori sono documentati e verificabili, incluso il trattamento di ordini annullati, consegne contestate e incidenti.
- L'AI può assistere l'estrazione o la sintesi, ma non può aggirare validazioni, autorizzazioni o approvazioni umane.

Le regole non ancora definite non si inventano: si decidono nella milestone in cui servono.

---

## 6. Architettura e stack

### Backend
- Java 21 LTS.
- Spring Boot: partire dalla linea GA corrente e supportata, compatibile con Java 21, verificandola su fonti ufficiali al momento del setup. Una scelta diversa va motivata. Versione e motivazione si registrano nel registro delle decisioni tecniche interno al progetto.
- Spring Web MVC, Spring Data JPA / Hibernate, Spring Security, Bean Validation.
- PostgreSQL, Maven, Flyway.
- JUnit 5, Mockito, Spring Boot Test, Testcontainers.
- OpenAPI/Swagger UI.
- Docker e Docker Compose.
- Git, GitHub, GitHub Actions per la CI.

### Architettura
**Modular monolith** organizzato per funzionalità/dominio. Nessun microservizio.

- REST API versionate sotto `/api/v1`.
- Controller sottili: HTTP, validazione d'ingresso e delega.
- Service per logica applicativa, casi d'uso e confini transazionali.
- Repository per persistenza.
- DTO per input/output; le entity JPA non vengono esposte.
- Un modulo non accede ai repository di un altro modulo: passa dai suoi service.
- Errori API in formato uniforme (ad esempio Problem Details).
- Paginazione, ordinamento e filtri dove servono.
- Configurazione tramite properties/variabili d'ambiente; nessun segreto nel repository.
- Flyway è la fonte di verità dello schema; mai `ddl-auto=update` come gestione dello schema.
- Nessuna astrazione, dipendenza o pattern senza una ragione concreta.

### Non introdurre senza motivazione approvata
Kafka, Kubernetes, microservizi, Redis, event sourcing, CQRS complesso, service mesh o ulteriori database.

---

## 7. Sicurezza

- Autenticazione e autorizzazione gestite dal backend.
- Password con hashing adeguato tramite le primitive di Spring Security.
- La strategia di autenticazione (token o sessione) si sceglie e si documenta in M0.
- Validare input e gestire gli errori senza esporre stack trace o dettagli interni.
- Proteggere endpoint e operazioni in base ai permessi del modulo.
- Segreti e credenziali tramite variabili d'ambiente o secret manager; bootstrap sicuro del primo utente amministratore (nessuna password di default nel repository).
- Considerare CORS, CSRF, rate limiting e logging in base alla strategia scelta e al deployment.
- Non registrare password, token o dati sensibili nei log.
- I test verificano anche gli accessi non autorizzati.

---

## 8. Test e qualità

I test di integrazione girano su PostgreSQL reale, in locale e in CI (preferibilmente Testcontainers; in alternativa PostgreSQL via Docker/CI). Non usare H2 come sostituto silenzioso di PostgreSQL: se serve per test limitati, se ne documentano scopo e limiti.

Si prevedono, in proporzione al rischio:
- unit test per logica di dominio e servizi;
- test di integrazione per repository e flussi critici;
- test API per status code, validazione, autenticazione e autorizzazione;
- test per transizioni di stato, consegne parziali, calcoli monetari ed error handling;
- test di concorrenza sulle invarianti critiche;
- test di regressione per i bug corretti.

La qualità non coincide con la compilazione. Un test non eseguito non si dichiara superato.

---

## 9. Documentazione

- OpenAPI/Swagger UI aggiornato.
- README con obiettivo, stack, requisiti, avvio locale, configurazione, test e panoramica architetturale; esempi per gli endpoint principali.
- documentazione pubblica limitata a `README.md` e a questo file (vedi §14); OpenAPI/Swagger UI documenta gli endpoint reali.
- Nessuna documentazione che contraddica il comportamento reale del codice.

---

## 10. Frontend, documenti, AI e automazioni: evoluzioni successive

### Frontend
React, TypeScript e Tailwind CSS, serviti dalla stessa origine dell'API. Il frontend non ritarda il backend; prima del frontend, il backend è utilizzabile tramite Swagger UI/Postman. Comprende:
- consultazione e operatività completa su tutto il ciclo core (fornitori e contatti, catalogo prodotti, richieste di offerta, offerte e confronto, ordini con approvazione, consegne, incidenti, gestione utenti per gli amministratori, ricerca globale e KPI);
- visualizzazioni grafiche leggere in SVG/CSS (su KPI e avanzamento ordini/consegne), nel rispetto di `prefers-reduced-motion` e senza librerie pesanti;
- una sezione opzionale in interfaccia per provare in locale il flusso n8n di intake PDF passando dal backend (disabilitata negli ambienti senza n8n configurato; nessuna chiave applicativa o AI esposta al browser);
- l'accesso all'assistente in sola lettura, integrato nell'interfaccia senza duplicare la ricerca globale (`Ctrl/⌘K`).

### Gestione documentale
Possibile estensione successiva per offerte, ordini e prove di consegna:
- storage oggetti privato S3-compatibile (da rivalutare al momento);
- metadati e object key in PostgreSQL;
- provider storage dietro un'interfaccia;
- autorizzazione e accesso ai documenti controllati dal backend;
- evitare Cloudinary come scelta predefinita per documenti aziendali.

Non implementare finché non c'è una necessità concreta e una milestone dedicata.

### AI + n8n — estensione opzionale: Smart Offer Intake
Acquisizione assistita delle offerte.

Scenario:
1. un documento commerciale (ad esempio PDF) viene ricevuto tramite un canale definito;
2. n8n orchestra i passaggi del workflow;
3. OCR e/o un modello AI estrae fornitore, riferimento RFQ, righe, quantità, prezzo unitario, valuta, tempi e validità;
4. il workflow normalizza e controlla la presenza dei campi;
5. n8n invia i dati a un endpoint dedicato di Spring Boot;
6. Spring Boot valida formato, riferimenti, permessi e regole di dominio;
7. viene creata una **bozza** di offerta, mai un'offerta confermata automaticamente;
8. il buyer verifica, corregge e conferma manualmente.

Responsabilità:
- **n8n:** orchestrazione e chiamate API.
- **AI/OCR:** estrazione assistita; output potenzialmente errato o incompleto.
- **Spring Boot:** autenticazione, autorizzazione, validazione, regole aziendali, persistenza e stato ufficiale.
- **Buyer:** revisione e conferma.

Vincoli:
- SupplierOps funziona integralmente senza n8n e AI; l'inserimento manuale delle offerte è sempre disponibile.
- L'AI non seleziona né approva fornitori e non conferma ordini.
- L'output AI è un dato non attendibile; si prevedono errori, campi mancanti, duplicati, retry e idempotenza.
- Nessun documento o dato aziendale a provider esterni senza valutazione esplicita di privacy, costi e trattamento dati. Il self-hosting di n8n non garantisce da solo conformità GDPR.
- Se l'estensione risulta sproporzionata o poco affidabile, può essere ridotta o rinviata senza compromettere il core.
- I documenti commerciali sono **eterogenei**: layout, intestazioni, tabelle e modi di presentare i dati cambiano da fornitore a fornitore. L'estrazione deve interpretarli, non cercare posizioni fisse. Quando un dato obbligatorio non è identificabile con sufficiente affidabilità, va dichiarato **mancante o ambiguo**, mai inventato: la validazione deterministica resta di SupplierOps.
- L'eventuale sezione in interfaccia web per provare l'intake funge solo da ponte autenticato verso il workflow n8n locale quando configurato sul backend: non contiene chiavi API né credenziali AI nel browser e resta chiaramente disattivata negli ambienti in cui n8n non è attivo (come la demo pubblica).

### Assistente in sola lettura (estensione successiva, dopo il frontend)
Un assistente conversazionale integrato nell'interfaccia (pannello discreto in basso a destra) risponde a domande sui dati del progetto (stato degli ordini, KPI, confronto offerte, incidenti aperti, contenuto di una RFQ) e spiega le regole e i blocchi di dominio (es. perché un'azione è rifiutata). Non sostituisce e non duplica la ricerca globale (`Ctrl/⌘K`): mentre la ricerca trova record per testo, l'assistente sintetizza situazioni su più record, spiega il dominio e cita i documenti con collegamenti diretti. Vincoli: è **in sola lettura per costruzione** — non crea, modifica, conferma, approva né seleziona nulla; risponde citando i record su cui si basa; quando i dati non bastano (o se il servizio LLM non è configurato) lo dichiara invece di stimare; non esprime giudizi automatici sui fornitori né classifiche. Ogni affermazione numerica deve rimandare a un record o a un endpoint. L'efficacia si misura su un insieme di domande con risposta attesa, non sull'impressione.

Non si addestra un modello sui documenti del progetto: la conoscenza del dominio entra in un **digest breve e versionato**, i permessi sono applicati **dal server** (l'assistente usa l'identità dell'utente e riceve i rifiuti, traducendoli in una spiegazione), gli strumenti sono **pochi, in sola lettura e con parametri tipizzati**. Un'operazione che non esiste come strumento non può essere eseguita. Le domande d'oro includono anche casi di rifiuto.

### AI locale
È possibile sperimentare con Ollama in locale. Non presumere che un modello locale sia raggiungibile dal deployment cloud. Il core non dipende da Ollama.

---

## 11. Deployment

Prevedere una demo online, verificando condizioni e costi al momento dell'implementazione.

Opzioni da rivalutare:
- backend Spring Boot su Render o servizio equivalente;
- PostgreSQL gestito (provider da scegliere dopo verifica);
- GitHub Actions per build e test;
- Docker per riproducibilità locale e, se opportuno, deployment.

Verificare prezzi, limiti gratuiti, sleep, scadenza o persistenza del database, limiti di connessione, regioni, backup e disponibilità. Non promettere hosting gratuito permanente. La strategia per il database della demo va scelta prima di M10.

---

## 12. Roadmap

Ogni milestone viene pianificata quando è il momento di realizzarla, sulla base dello stato reale del repository e delle decisioni già prese. La chat di pianificazione mantiene la visione d'insieme senza anticipare i dettagli delle milestone future. Ordine e contenuto sostanziale della roadmap non cambiano senza motivazione e approvazione dell'utente.

- **M0 — Definizione essenziale** (una o due sessioni, nella chat di pianificazione, senza codice). Chiude soltanto ciò che serve per iniziare M1–M3 senza decisioni implicite:
  - versioni dello stack, struttura dei package, convenzioni API ed errori, strategia di test su PostgreSQL reale;
  - modello concettuale del dominio (entità e relazioni di tutti i moduli, snapshot dei valori commerciali) e scelta fra selezione dell'offerta intera o per riga;
  - stati e transizioni di RFQ, offerta e ordine a livello base;
  - regole trasversali: denaro, quantità, tempo, identificativi, cancellazione/archiviazione, strategia di concorrenza;
  - strategia di autenticazione, ambito dei record e matrice permessi di base.
  
  Le decisioni sono proposte in blocco, ciascuna con raccomandazione; l'utente approva o modifica. Tutto il resto è rimandato alla milestone pertinente.
- **M1 — Fondamenta e setup:** verifica e sistemazione dell'ambiente locale (JDK, Maven/Wrapper, Docker, Git), repository, Spring Boot, configurazione, Docker Compose/PostgreSQL, Flyway, struttura modulare minima, health check, CI di build e test, un primo test d'integrazione su PostgreSQL reale, avvio riproducibile.
- **M2 — Utenti, autenticazione e autorizzazioni:** modello utenti/ruoli, strategia di autenticazione scelta in M0, Spring Security, bootstrap sicuro dell'admin, endpoint essenziali e test di autenticazione. L'autorizzazione sulle risorse si aggiunge insieme a ogni modulo di dominio.
- **M3 — Fornitori e catalogo:** entità, repository, servizi, API, validazioni, paginazione/filtri pertinenti e test.
- **M4 — RFQ:** RFQ e righe, selezione dei fornitori destinatari, lifecycle e validazioni.
- **M5 — Offerte e confronto:** offerte ricevute in risposta alle RFQ, prezzi/condizioni, confronto deterministico e selezione secondo la regola scelta in M0.
- **M6 — Ordini e approvazione:** ordine derivato dall'offerta selezionata, totali calcolati lato server, approvazione a un solo livello (regole di dettaglio, come il divieto per chi crea di approvare, decise qui), transizioni, autorizzazioni, transazioni e concorrenza.
- **M7 — Consegne e incidenti:** consegne parziali, quantità cumulative, contestazioni/incidenti e collegamenti ai record interessati; regole di consegna, contestazione e resi, ed eventuale storico dettagliato delle transizioni, decisi qui.
- **M8 — KPI e report essenziali:** poche metriche di procurement. Formule, denominatori ed esclusioni si definiscono e approvano all'inizio della milestone; query motivate e test approfonditi. Nessun sistema di analytics esteso.
- **M9 — Consolidamento backend:** test sui flussi end-to-end/integration, sicurezza, gestione errori, OpenAPI, README, refactoring motivato e verifica di completezza.
- **M10 — Deployment e demo:** configurazione ambiente, database gestito, deployment, smoke test, dati dimostrativi e documentazione della demo. Docker Compose resta la demo locale riproducibile.
- **M11 — Smart Offer Intake (n8n + AI/OCR, opzionale):** soltanto dopo M10 e con il core stabile, testato e deployabile. Il backend di intake è testabile senza modello; il workflow n8n è orchestrazione, esportato nel repository. Non blocca il completamento del progetto.
- **M11.5 — Intake nella demo pubblica (facoltativo):** rendere il processo provabile dalla demo pubblica senza costi ricorrenti. Si valuta n8n ospitato su un servizio gratuito misurando persistenza, risorse, cold start e limiti; l'attivazione pubblica non passa da strumenti che richiedono permessi di scrittura sul repository; chiavi AI e chiave d'intake non arrivano mai al browser; l'architettura non si piega a un piano gratuito (se nessuna opzione gratuita regge, l'intake resta dimostrabile in locale). **Conclusa il 19/12/2026 con il ripiego: l'intake resta dimostrabile in locale** (un piano gratuito da 512 MB non regge n8n in modo stabile).
- **M12 — Ricerca globale (senza AI):** endpoint di ricerca con filtri e ordinamenti su fornitori, prodotti, RFQ, ordini e incidenti; l'esperienza "mentre scrivi" arriva con il frontend. Deterministica e testabile.
- **M12.5 — Rifiniture backend:** piccoli debiti chiusi in blocco prima della UI, senza funzionalità nuove: regole dell'amministratore (niente auto-disattivazione né disattivazione dell'ultimo admin attivo), filtro di ricerca sull'elenco utenti, codici d'errore dedicati (conflitto di versione dell'offerta, vincolo di unicità fra ordine e offerta), generalizzazione del formato dei numeri leggibili, normalizzazione dello SKU.
- **M13 — Frontend React/TypeScript/Tailwind (parte 1, fondamenta e consultazione):** applicazione servita dalla stessa origine dell'API; accesso con sessione nel cookie `HttpOnly` (access token solo in memoria) e protezione CSRF; layout, ricerca globale "mentre scrivi", anagrafiche di fornitori e prodotti, KPI. Include il fuso delle date di business configurabile lato server; il CORS non è necessario con la stessa origine.
- **M13.5 — Redesign (aspetto e design system):** rifare la pelle dell'interfaccia senza funzionalità nuove: palette con tema chiaro, scuro e sistema; logo e loader di marca; struttura con barra laterale e ricerca globale; template di pagina (elenco, dettaglio, ricerca) e stati (caricamento, vuoto, errore); login a due colonne con le credenziali demo. Nessuna modifica al backend. **Chiusa il 23/12/2026** (commit `7c11feb` pushato in `main`).
- **M14 — Frontend (parte 2a, flussi transazionali core):** richieste di offerta, offerte e confronto, selezione, ordini con approvazione. **Chiusa il 23/12/2026.**
- **M14.5 — Frontend (parte 2b, completamento operativo):** consegne (registrazione su ordini approvati, elenco e dettaglio), incidenti (elenco, apertura da ordine, dettaglio e chiusura con nota obbligatoria), gestione utenti per gli amministratori e cambio password, scrittura delle anagrafiche di fornitori (inclusi contatti) e prodotti, più l'area personale `/settings` (profilo, preferenze salvate per utente, sessioni attive) con il piccolo supporto backend (migrazione `V10`).
- **M14.6 — Visualizzazioni e sezione locale Intake (estensione UI):** grafici animati leggeri in SVG/CSS sui KPI e sull'avanzamento delle consegne/ordini (senza librerie pesanti, con supporto `prefers-reduced-motion`) e sezione in interfaccia per provare in locale l'intake PDF tramite n8n (ponte autenticato lato backend attivato solo quando configurato; disabilitato con spiegazione chiara sulla demo pubblica).
- **M15 — Assistente in sola lettura:** pannello discreto in basso a destra nella SPA, backend dedicato in sola lettura con digest breve e versionato del dominio, pochi tool tipizzati che applicano permessi e ambito sul server (`CurrentActor` / `RecordScope`), citazioni cliccabili ai record, gestione esplicita dell'assenza di chiave LLM e test di accettazione su un insieme di domande d'oro (inclusi casi di rifiuto).
- **Gestione documentale:** estensione successiva separata, soltanto se emerge un bisogno concreto.

### Criteri di uscita di M0
M0 è conclusa quando l'utente approva la documentazione interna di definizione (stato del progetto, modello di dominio, registro delle decisioni) e il prompt operativo di M1.

Le decisioni rimandate sono annotate nello stato del progetto interno, con la milestone in cui verranno prese.

---

## 13. Definizione di completamento di una milestone

Una milestone è completata quando:
- i criteri di accettazione stabiliti all'avvio sono soddisfatti;
- le modifiche sono coerenti con architettura e requisiti;
- i test pertinenti sono stati eseguiti e i risultati riportati;
- non restano problemi bloccanti nascosti;
- la documentazione interna di stato è aggiornata e il report finale della milestone è consegnato;
- eventuali scostamenti sono dichiarati.

"Codice generato" e "compila" non equivalgono a "milestone completata".

---

## 14. Documenti del repository

Il repository pubblico contiene due documenti, ognuno con un solo scopo:

- `TASK.md` (questo file): visione, ambito, invarianti, stack, architettura, roadmap e decisioni approvate di prodotto.
- `README.md`: obiettivo, stack, requisiti, avvio locale, configurazione, test e panoramica della struttura.

La documentazione di lavoro — stato del progetto, registro delle decisioni tecniche, modello di dominio esteso, report delle milestone, regole operative di sviluppo — è materiale interno: non è pubblicata e non serve per compilare, eseguire o testare il progetto.

Un nuovo documento pubblico si aggiunge solo con una decisione esplicita dell'utente e deve essere autonomo: nessun documento pubblico rimanda a materiale interno.

---

## 15. Stato del progetto e prossima azione

Il progetto è alla **M14.5 eseguita** (25/12/2026, in attesa di verifica della chat di pianificazione;
interfaccia web, parte 2b — completamento operativo: consegne registrate dagli ordini approvati con
residuo e quantità per riga, elenco nell'ordine e dettaglio; incidenti con elenco, dettaglio,
apertura dall'ordine e chiusura con nota obbligatoria; gestione utenti per gli amministratori e
cambio della propria password; scrittura di fornitori con contatti e prodotti, con eliminazione del
contatto; **Account e impostazioni** `/settings` con profilo, preferenze salvate per utente (tema,
barra laterale, righe per pagina) e **sessioni attive** con revoca, raggiungibile dalla riga utente
della barra laterale — piccolo blocco backend con `V10`: `user_agent` sul refresh token, claim `sid`
nell'access token, tabella `user_preferences`, `PATCH /api/v1/users/me` e gli endpoint
`/api/v1/users/me/preferences` e `/api/v1/users/me/sessions`; **409 test** del backend più **185
test** del frontend con Vitest e Testing Library in 44 file, nessuna dipendenza npm nuova; README
allineato e violazioni della policy di pubblicazione ripulite). **Commit dell'utente e push da
fare: CI da verificare al primo push.**

**Prossima azione: M14.6 — Visualizzazioni e sezione locale Intake**: grafici animati leggeri in
SVG/CSS su KPI e avanzamento di ordini e consegne (senza librerie pesanti, con
`prefers-reduced-motion`) e sezione in interfaccia per provare in locale l'intake PDF tramite n8n
(ponte autenticato lato backend, attivato solo quando configurato; disabilitato con spiegazione
chiara sulla demo pubblica).

**Tappe successive già tracciate nella roadmap:**
1. **M15 — Assistente in sola lettura:** bot discreto in basso a destra nella SPA, basato su digest
   versionato e tool in sola lettura con permessi lato server.

Prima: la **M14 chiusa** (eseguita il 23/12/2026 e verificata dalla chat di pianificazione;
interfaccia web, parte 2a: dalla richiesta all'ordine approvato — elenco, creazione e modifica delle
richieste di offerta con righe e fornitori invitati, invio, chiusura e annullamento; registrazione,
dettaglio, modifica righe, presentazione e ritiro delle offerte; confronto neutro e selezione;
ordini con invio in approvazione, approvazione o rifiuto con motivazione e annullamento; azioni
secondo i ruoli — **390 test** del backend invariati più **109 test** del frontend).

Prima: la **M13.5 chiusa** (redesign dell'interfaccia, eseguita il 22/12/2026 e verificata
dalla chat di pianificazione il 23/12/2026; commit `7c11feb` pushato in `main`, CI del push da
confermare; nessuna funzionalità nuova e nessuna modifica al backend: design system in variabili CSS
con la palette presa dai colori della schermata di accesso — riferimento: grigi
`#373737`/`#4B4B4B`/`#5A5A5A`/`#6E6E6E`, bianco, rame `#A9471F`, crema `#F9E9DF`, blu notte
`#0B1220`; il tema scuro dell'app un gradino più cupo (`#222222`/`#2C2C2C`/`#383838`/`#4C4C4C`) —
tre temi chiaro / scuro / sistema scelti da un tasto unico in barra in alto con la preferenza
applicata prima del primo paint, logo e favicon dal marchio, splash di avvio con il cubo che si
compone, barra laterale con le sole aree esistenti, ricerca globale in un pannello con Ctrl/⌘K e chip
di sezione, template di elenco, dettaglio e ricerca con skeleton, stato vuoto, errore col codice
vero e conflitto di versione pronto, login a due colonne con «Usa credenziali demo»; **390 test** del
backend invariati più **46 test** del frontend con Vitest e Testing Library; nessuna dipendenza npm
nuova, nessun font esterno, nessun endpoint nuovo).

Prima: la **M13** (commit `bb165a5`, CI verde; interfaccia web, parte 1: SPA React/TypeScript/Tailwind
servita dalla stessa origine dell'API, sessione con refresh in cookie `HttpOnly` + `Secure` +
`SameSite=Strict` e CSRF a doppio invio, access token solo in memoria, ricerca globale «mentre
scrivi», anagrafiche di fornitori e prodotti, KPI con i valori `null` mostrati come «—», fuso delle
date di business configurabile con `supplierops.business-zone`; nessuna migrazione, `V9` resta
l'ultima, nessuna dipendenza nuova nel `pom`, nessun CORS; **390 test** del backend in locale più
**22 test** del frontend con Vitest e Testing Library, job CI `frontend` accanto a Maven).

Prima: la **M12.5** ha eseguito le rifiniture backend (niente auto-disattivazione dell'admin né
sistema senza amministratori attivi, filtro `q` sull'elenco utenti, codici `version_conflict` e
`order_already_exists`, numeri leggibili in una sola classe, SKU salvato in maiuscolo; nessuna
funzionalità nuova, nessuna migrazione; **370 test** verdi in locale, CI da verificare al primo push).
Prima: M12 eseguita (ricerca globale, senza AI: un endpoint `GET /api/v1/search` a cinque sezioni,
`ILIKE` con escaping, visibilità invariata; 359 test), M11 chiusa e pubblicata (commit `faca844`, CI
verde) e M11.5 conclusa il 19/12/2026 con il ripiego **«l'intake resta dimostrabile in locale»**
perché il piano gratuito Render Free da 512 MB non regge n8n in modo stabile (commit del ripiego
`f998bf4`, CI verde). L'applicazione è Spring Boot 4.2.0 su Java 21
con PostgreSQL 18, migrazioni Flyway V1–V9, autenticazione JWT con refresh token ruotati e revocabili,
bootstrap sicuro dell'amministratore, moduli di dominio da fornitori a ordini, consegne, incidenti e
KPI per fornitore, ricerca globale, errori uniformi in Problem Details, health/info pubblici senza
dettagli, OpenAPI e Swagger UI attivi di default con interruttore, rate limit del login e pulizia
periodica dei refresh token scaduti. La suite di test (unitaria, API su PostgreSQL reale, end-to-end e
di concorrenza) è verde con **370 test**.

La **M12.5** ha chiuso in blocco i piccoli debiti rimandati dalle milestone precedenti, senza
funzionalità nuove. Un amministratore non può più disattivare il proprio account
(`409 self_deactivation_forbidden`) e nessuna operazione — disattivazione o rimozione del ruolo
`ADMIN` — può lasciare il sistema senza amministratori attivi (`409 last_admin_protected`), nemmeno
con due richieste simultanee: le righe degli amministratori attivi vengono bloccate prima di
contarle. L'elenco utenti accetta `?q=` su email e nome (senza distinzione di maiuscole, `%` e `_`
letterali). Un conflitto di versione su richiesta di offerta, offerta o ordine risponde `409
version_conflict`; la corsa fra due creazioni dell'ordine della stessa offerta risponde `409
order_already_exists` anche quando a intervenire è il vincolo unico del database. I numeri leggibili
di richieste di offerta e ordini vivono in una sola classe condivisa, con formato e numeri invariati
(`RFQ-2026-000001`, `PO-2026-000001`). Lo SKU si salva con spazi esterni rimossi e in maiuscolo, in
creazione e in modifica; la ricerca resta insensibile alle maiuscole. Nessuna migrazione (`V9` resta
l'ultima), nessuna dipendenza nuova, nessun permesso nuovo.

La **M12** aggiunge la **ricerca globale** richiesta dalla roadmap: un unico endpoint
`GET /api/v1/search?q=…[&types=…]` che cerca insieme fornitori (nome, P.IVA), prodotti (SKU, nome),
richieste di offerta (numero, titolo), ordini (numero, nome del fornitore) e incidenti (descrizione,
nota di risoluzione) e restituisce cinque sezioni, ognuna con al massimo 5 voci e il conteggio
completo di ciò che l'utente può leggere. Il termine deve avere fra 2 e 100 caratteri dopo il trim;
`%`, `_` e `!` restano testo letterale (`ILIKE` con escaping come le liste); l'ordine è deterministico
(prima chi inizia con il termine, poi chi lo contiene, poi etichetta o numero). La visibilità è quella
di sempre — un `BUYER` vede solo i propri documenti e il `total` non conta quelli altrui — senza nuovi
permessi; ogni sezione costa una query e un conteggio, senza query per riga. Nessuna migrazione
(`V9` resta l'ultima), nessuna dipendenza nuova, nessuna AI. La risposta ha sempre le cinque sezioni
(quelle escluse da `types` arrivano vuote) e un esempio è in Swagger UI e nel `README.md`.

La M11 aggiunge l'**intake da documento** (estensione facoltativa: il core funziona senza): un endpoint
dedicato `POST /api/v1/intake/offers` che riceve i dati estratti da un documento commerciale e crea una
**bozza** di offerta (`DRAFT`, `source=INTAKE`), con chiave API dedicata (`X-Intake-Key`), idempotenza
sulla chiave del documento (SHA-256) e validazione stretta che elenca tutti i problemi in un `422`
senza scrivere nulla. Un workflow n8n esportato nel repository (`n8n/`), con prompt canonico, schema
JSON e cinque PDF sintetici con impaginazioni diverse, trasforma un PDF in quella chiamata; la chiamata
al modello sta in un solo punto e si può sostituire il provider senza toccare il backend. La
presentazione dell'offerta resta un atto del buyer. La M11 è completa: **336 test** verdi, CI verde sul
commit `faca844`, e nessun test dipende più dalla shell di chi lancia la build.

La **M11.5** ha valutato l'intake nella demo pubblica senza costi ricorrenti. Il form n8n (replay
delle estrazioni canoniche riconosciute dall'impronta SHA-256, stessa validazione, stesso
normalizzatore, stessa chiamata all'endpoint) ha funzionato durante le prove: bozze create per i
campioni 01–03, `422` per 04 e 05, replay idempotente, rifiuto dei PDF diversi senza chiamare
l'endpoint. **La misura sul piano gratuito Render Free (512 MB) però non regge**: n8n è andato in
`heap out of memory` (`exit 134`) e poi in `SIGKILL` (`exit 137`) anche dopo la pulizia delle
esecuzioni e la riduzione dei limiti; la dashboard non espone una serie di memoria utilizzabile.
La conclusione scritta è quindi **«l'intake resta dimostrabile in locale»**, senza piegare
l'architettura (nessuna estrazione in Spring): `render.yaml` non contiene più il servizio n8n e la
demo pubblica non espone il form. La demo dell'app su Render e il database Neon dell'app restano
attivi; il servizio Render n8n e il progetto Neon dedicato a n8n sono stati dismessi il 20/12/2026. Valutate e scartate
le alternative: VM always-free (Oracle/Google richiedono carta e verifica; GCP addebita l'IPv4
esterno), n8n Cloud (a pagamento e richiede modifiche al workflow), altri PaaS gratuiti (stessi
limiti). Restano nel repository il `Dockerfile` n8n, il workflow a due ingressi, l'allowlist
`n8n/replay/extractions.json`, i cinque campioni con validità `31/12/2030`, la RFQ demo dedicata
(`RFQ-2026-000002`, `SENT`, creata una volta e mai modificata) e le guardie automatiche; l'intake si
prova in locale con i comandi del `README.md`.

La M10 aggiunge il deployment e la demo: un `Dockerfile` multi-stage con JRE 21 Temurin, utente non root
e healthcheck; un `docker compose up` che avvia database e applicazione con un comando, mentre
`docker compose up postgres` avvia il solo database per lo sviluppo; un seeder dimostrativo idempotente
attivabile con `SUPPLIEROPS_DEMO_SEED=true` (due PM, un buyer, un viewer, tre fornitori, quattro
prodotti, una richiesta di offerta con due offerte, selezione, ordine approvato, consegna parziale e
incidente aperto) che passa dai service e non da una migrazione; due script di smoke test; un Blueprint
`render.yaml` per il deployment su Render con PostgreSQL 18 gestito su Neon. **La demo è online su
<https://supplierops-demo.onrender.com>** (container Render, piano Free, Francoforte; Swagger UI su
`/swagger-ui/index.html`), con lo smoke test pubblico superato (health, OpenAPI, login, chiamata
protetta, KPI) e i dati demo presenti. Il cold start misurato dopo ~11 ore di inattività è di circa
**164 secondi**; la seconda richiesta risponde in meno di mezzo secondo. La **CI è verde** sul commit
`3097159` (run `49181126558`). I dati dimostrativi sono finti e il database è usa-e-getta: le
credenziali demo sono pubblicate nel `README.md`, insieme al cold start e al rate limit. Dopo il
redeploy su Render i conteggi demo sono rimasti invariati (3 fornitori, 1 RFQ, 1 ordine, 1 incidente
aperto) e lo smoke test pubblico è ancora verde.

Lo stato aggiornato del lavoro è indicato nel `README.md`.