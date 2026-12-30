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
- **M14.6 — Visualizzazioni e sezione locale Intake (estensione UI):** grafici animati leggeri in SVG/CSS sui KPI e sull'avanzamento delle consegne/ordini (senza librerie pesanti, con supporto `prefers-reduced-motion`) e sezione in interfaccia per provare in locale l'intake PDF tramite n8n (ponte autenticato lato backend attivato solo quando configurato; disabilitato con spiegazione chiara sulla demo pubblica). **Eseguita il 27/12/2026** (vedi §15).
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

**M15 completata (29/12/2026).** L'assistente in sola lettura: pannello fisso in basso a destra nelle
schermate autenticate (non nel login), modulo backend `assistant` senza dipendenze AI aggiunte e
senza tabelle nuove (`V10` resta l'ultima), digest breve e versionato del dominio fra le risorse,
dodici strumenti di sola lettura che applicano permessi e ambito del server con l'identità del token,
citazioni verificate sui soli record letti, spegnimento sicuro senza modello configurato
(`assistant_not_configured`) e `503 assistant_unavailable` sugli errori del provider. Domande d'oro
in JUnit, inclusi i casi di rifiuto. Backend **461 test**, frontend **223 test in 50 file**; lint,
formato, build e suite complete verdi.

**Prossima azione: nessuna milestone aperta.** Le estensioni ancora previste dalla roadmap (gestione
documentale per offerte, ordini e prove di consegna) si pianificano solo se emerge un bisogno
concreto; l'assistente resta un'estensione: il core funziona senza modello configurato.
