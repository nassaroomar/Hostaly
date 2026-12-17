# Specifica dei Requisiti del Software — SRS (IEEE 830)

| Campo | Dettaglio |
|---|---|
| **Progetto** | Hostaly — Sistema di Gestione Hotel (Corso di Ingegneria del Software, UNIBG) |
| **Versione** | 1.5 — 16/12/2026 (revisione della v1.4 del 02/12/2026; vedi §6) |
| **Standard di riferimento** | IEEE Std 830-1998 · ISO/IEC/IEEE 29148 |
| **Team di sviluppo** | Omar (Modulo Admin) · Mohamed (Modulo Client) · Ahmed (Modulo Gestore) |

---

## 1. Introduzione

### 1.1 Scopo del documento
Il presente documento definisce la **Specifica dei Requisiti del Software (SRS)** per il sistema di gestione alberghiera **Hostaly**, secondo lo standard IEEE 830.
Esso descrive **cosa** il sistema deve fare (e non come debba essere implementato internamente) e persegue tre obiettivi principali:
1. Allineare tutti i membri del team su una visione unica e non ambigua delle funzionalità prima e durante lo sviluppo.
2. Costituire la **base formale di verifica e validazione**: ogni requisito è associato a un criterio di accettazione misurabile e ai relativi test automatici (JUnit 5).
3. Fungere da **documento contrattuale e di valutazione** per la commissione d'esame, permettendo il confronto diretto tra specifica e sistema realizzato.

### 1.2 Ambito del prodotto (Scope)
**Hostaly** è un'applicazione web gestionale per una singola struttura alberghiera che informatizza l'intero ciclo operativo di un soggiorno: ricerca di disponibilità, preventivo stagionale, richiesta di prenotazione online o registrazione diretta alla reception (*walk-in*), conferma o rifiuto motivato, *check-in*, erogazione di servizi extra durante il soggiorno, *check-out* con emissione della fattura, registrazione dell'incasso, gestione dello stato di pulizia/manutenzione delle camere e reportistica direzionale.

### 1.3 Definizioni, acronimi e abbreviazioni

| Termine / Acronimo | Definizione |
|---|---|
| **SRS** | *Software Requirements Specification* — Specifica dei Requisiti del Software |
| **Walk-in** | Prenotazione creata direttamente alla reception per un ospite presente; nasce già nello stato `CONFIRMED` |
| **PENDING** | Stato iniziale di una richiesta di prenotazione inviata dal cliente, in attesa di decisione del Gestore |
| **CONFIRMED / CHECKED_IN / CHECKED_OUT / CANCELLED / REJECTED** | Stati del ciclo di vita di una prenotazione |
| **Check-in / Check-out** | Operazioni di registrazione dell'ingresso e dell'uscita dell'ospite in struttura |
| **Prezzo snapshot** | Prezzo unitario di un servizio extra congelato al momento dell'aggiunta alla prenotazione, immune da successive modifiche al catalogo |
| **Fattore stagione** | Moltiplicatore (es. `×1.30` in alta stagione) applicato alla tariffa base della camera per le notti ricadenti nel periodo stagionale |
| **DA PULIRE / MANUTENZIONE / OCCUPATA / DISPONIBILE** | Stati operativi della camera |
| **Clock** | Istanza `java.time.Clock` iniettabile, usata per rendere deterministici e testabili tutti i controlli temporali (es. regola delle 24 ore) |
| **FR / NFR / UI / LOG / SEC / UC** | Requisito Funzionale / Non Funzionale / di Interfaccia / di Logging / di Sicurezza / Caso d'Uso |

### 1.4 Riferimenti
1. IEEE Std 830-1998 — *IEEE Recommended Practice for Software Requirements Specifications*.
2. ISO/IEC/IEEE 29148 — *Systems and software engineering — Life cycle processes — Requirements engineering*.
3. `documenti/AMO-PROJECT PLAN.pdf` — Project Plan del progetto AMO-Hostaly (organizzazione, sprint, WBS e milestone).
4. Regole di business normative `R1–R8` (sezione 3.5 del presente documento).

### 1.5 Panoramica del documento
- **Sezione 2** fornisce una descrizione generale del sistema, degli attori, dei vincoli tecnologici e delle assunzioni.
- **Sezione 3** elenca in modo analitico i requisiti funzionali (`FR-01`…`FR-34`), di interfaccia (`UI-01`…`UI-07`), di prestazione (`NFR-01`…`NFR-07`), di logging e sicurezza (`LOG`/`SEC`) e le regole di business (`R1`…`R8`).
- **Sezione 4** sintetizza i 15 casi d'uso principali (`UC-01`…`UC-15`).
- **Sezione 5** riporta la matrice di tracciabilità requisiti ↔ classi di test JUnit 5 e l'analisi dei rischi.
- **Sezione 6** raccoglie le scelte progettuali sui punti aperti e il registro delle modifiche rispetto alla v1.0.

---

## 2. Descrizione generale

### 2.1 Prospettiva del prodotto
Hostaly è un'applicazione web monolitica strutturata secondo un'architettura a **tre livelli (3-tier)** in esecuzione su porta `8080`:
1. **Presentation Layer**: interfacce utente sviluppate interamente in Java tramite **Vaadin 25** (`@Route`), senza codice HTML o JavaScript scritto manualmente.
2. **Business / Service Layer**: servizi applicativi Spring Boot (`AuthService`, `BookingService`, `RoomService`, `PricingService`, `InvoiceService`, `ExtraServiceCatalogService`, `ReportService`) che incapsulano le regole di dominio `R1–R8` e il tracciamento su Log4j 2.
3. **Data Access Layer**: pattern DAO (Singleton) su database relazionale **SQLite** (`hostaly.db`) tramite JDBC. Lo strato è implementato (schema, DAO, seeder); il collegamento dei service ai DAO è in corso.

### 2.2 Funzioni del prodotto (sintesi)
- Autenticazione, registrazione clienti, gestione sessione e controllo accessi basato sul ruolo (RBAC).
- Gestione anagrafica camere, stati di pulizia e blocchi di manutenzione.
- Motore di prezzatura dinamica (tariffa base camera × moltiplicatore stagionale per singola notte) e calcolo preventivi.
- Gestione prenotazioni: richiesta cliente (`PENDING`), *walk-in* (`CONFIRMED`), conferma/rifiuto motivato, modifica date con riverifica conflitti.
- Politica di cancellazione con soglia a 24 ore dal check-in (ore 15:00) e calcolo automatico di eventuale penale pari alla prima notte.
- Gestione *check-in* e *check-out* con aggiornamento automatico dello stato camera e generazione fattura.
- Catalogo servizi aggiuntivi e addebito su prenotazione con prezzo *snapshot* e validazione della data nel periodo di soggiorno.
- Emissione, consultazione e incasso delle fatture.
- Dashboard operativa giornaliera per la reception e pannello di reportistica/statistiche (occupazione, ricavi, distribuzione stati) per l'amministrazione.
- Tracciamento strutturato degli eventi di business su file tramite Apache Log4j 2.

### 2.3 Caratteristiche degli utenti (Attori)

| Ruolo | Route principale | Account demo | Profilo e competenze |
|---|---|---|---|
| **CLIENT** (Cliente) | `/client` | `mario / mario123` | Ospite registrato. Utilizza il sistema occasionalmente via browser per cercare camere, richiedere prenotazioni, aggiungere servizi e consultare le proprie fatture. Non richiede formazione tecnica. |
| **GESTORE** (Reception) | `/gestore` | `gestore / gestore123` | Operatore del front-desk. Utilizza il sistema continuativamente durante il turno lavorativo per gestire arrivi, partenze, richieste in sospeso, walk-in, incassi e stato di pulizia camere. Richiede rapidità e feedback immediati. |
| **ADMIN** (Amministratore) | `/admin` | `admin / admin123` | Direzione dell'hotel. Configura l'offerta (camere, tariffe base, stagioni, catalogo servizi, account del personale) e analizza le performance economiche e di occupazione tramite i report. |

### 2.4 Vincoli generali

| ID | Vincolo | Motivazione |
|---|---|---|
| **C1** | Linguaggio **Java 21** e framework **Spring Boot 4.0** | Requisito tecnologico del corso e versioni definite nel `pom.xml` |
| **C2** | UI realizzata **esclusivamente in Vaadin 25 (Java-only)** — vietato HTML/JS manuale | Vincolo didattico obbligatorio |
| **C3** | Persistenza su database relazionale **SQLite** su file locale (`hostaly.db`). Lo strato di accesso ai dati (schema, DAO, seeder) è implementato; il collegamento dei service ai DAO è in corso | Persistenza reale senza necessità di installare un DBMS server esterno |
| **C4** | Test automatici con **JUnit 5** (v5.11.0) e logging con **Apache Log4j 2** (v2.26.1) | Requisiti obbligatori di qualità e tracciabilità del progetto |
| **C5** | Lingua dell'interfaccia utente: **Italiano** | Coerenza con il dominio applicativo e con la valutazione del corso |
| **C6** | Ambito *single-hotel* dimostrativo, senza integrazione con gateway di pagamento reali | Perimetro didattico del progetto |
| **C7** | Build gestita tramite **Maven** con file `pom.xml` unico per le dipendenze | Riproducibilità dell'ambiente tra i membri del team e progetto Eclipse Maven |

### 2.5 Assunzioni e dipendenze
- **A1**: I dati applicativi sono persistiti nel database SQLite (`hostaly.db`), che mantiene i dati tra un riavvio e l'altro dell'applicazione.
- **A2**: Al primo avvio, il componente `PopolaDatabase` popola il database SQLite a partire da `schema.sql` e `data.sql`, creando gli account demo tramite hashing delle password.
- **A3**: Non è previsto l'invio di email o SMS esterni; tutte le comunicazioni (es. motivo del rifiuto di una prenotazione) sono visibili all'interno dell'interfaccia utente.
- **A4**: Il pagamento della fattura consiste nella registrazione contabile dell'incasso da parte del Gestore (cambio stato da *Emessa* a *Pagata*).
- **A5**: Le password degli utenti sono memorizzate in forma protetta (*hash*) e mai in chiaro nei log.

---

## 3. Requisiti specifici

### 3.1 Requisiti funzionali (FR)

#### A. Autenticazione, sessione e autorizzazioni

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-01** | Il sistema deve consentire il login tramite username e password, reindirizzando l'utente alla vista del proprio ruolo (`/admin`, `/gestore`, `/client`); in caso di credenziali errate o utente disattivato deve mostrare un messaggio chiaro e registrare l'evento `LOGIN_FAILED`. | P0 | Credenziali valide → accesso alla route del ruolo e log `LOGIN_SUCCESS`; credenziali errate → accesso negato e log `LOGIN_FAILED`. | `AuthServiceTest` |
| **FR-02** | Il sistema deve permettere a un visitatore non autenticato di registrarsi creando un nuovo account attivo con ruolo `CLIENT`. | P0 | Username univoco e dati validi → account creato e utilizzabile subito; username già esistente → errore esplicito. | `AuthServiceTest` |
| **FR-03** | Il sistema deve consentire il logout invalidando la sessione corrente e riportando l'utente alla pagina di login (`/`). | P0 | Dopo il logout, il tentativo di accedere a route protette reindirizza a `/`. | `AuthServiceTest` |
| **FR-04** | Il sistema deve proteggere le route per ruolo lato server, impedendo a un utente autenticato di accedere alle viste di un ruolo diverso dal proprio. | P0 | Un `CLIENT` o `GESTORE` che naviga su `/admin` viene bloccato e reindirizzato. | `AuthServiceTest` + E2E |
| **FR-05** | L'`ADMIN` deve poter creare nuovi account del personale (`GESTORE` o `ADMIN`) e attivare/disattivare gli account esistenti. | P1 | Un account disattivato non può effettuare il login né operare nel sistema. | `AuthServiceTest` |

#### B. Gestione camere e ricerca disponibilità

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-06** | L'`ADMIN` deve poter creare, modificare ed eliminare camere (numero univoco, piano, tipologia, tariffa base per notte, capienza massima, descrizione); l'eliminazione deve essere impedita se esistono prenotazioni associate alla camera. | P0 | CRUD completo funzionante; tentativo di eliminazione di camera con prenotazioni → eccezione/messaggio di blocco. | `RoomServiceTest` |
| **FR-07** | Il sistema deve gestire gli stati della camera (`DISPONIBILE`, `OCCUPATA`, `DA_PULIRE`, `MANUTENZIONE`): solo l'`ADMIN` può impostare o rimuovere `MANUTENZIONE`; lo stato `OCCUPATA` è modificabile esclusivamente tramite le operazioni di *check-in* e *check-out*. | P0 | Qualsiasi transizione manuale non autorizzata verso/da `OCCUPATA` o `MANUTENZIONE` viene rifiutata. | `RoomServiceTest` |
| **FR-08** | Il `CLIENT` (e il `GESTORE` in fase di walk-in) deve poter cercare le camere disponibili specificando data di check-in, data di check-out ed eventuale tipologia, visualizzando per ciascuna camera il preventivo totale del soggiorno comprensivo dei fattori stagionali. | P0 | L'elenco esclude camere in manutenzione o già impegnate nel periodo e mostra il totale esatto notte per notte. | `InvoicePricingTest` |
| **FR-09** | Il `GESTORE` deve poter aggiornare lo stato di housekeeping di una camera da `DA_PULIRE` a `DISPONIBILE` (camera pulita) e viceversa. | P1 | Il cambio stato è immediato e abilita la camera ai successivi check-in. | `RoomServiceTest` |

#### C. Motore di prezzatura e stagionalità

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-10** | L'`ADMIN` deve poter modificare la tariffa base per notte di ciascuna camera. | P0 | I nuovi preventivi utilizzano immediatamente la tariffa base aggiornata. | `InvoicePricingTest` |
| **FR-11** | L'`ADMIN` deve poter creare, attivare/disattivare ed eliminare stagioni caratterizzate da nome, data inizio, data fine e fattore moltiplicativo (es. `1.30` o `0.85`). | P0 | Per ogni notte del soggiorno che ricade in una stagione attiva, la tariffa notte è `tariffaBase × moltiplicatore`. | `InvoicePricingTest` |
| **FR-12** | L'`ADMIN` deve disporre di uno strumento di verifica interattiva della tariffa applicata a una camera in una data specifica. | P1 | Il calcolo mostra tariffa base, stagione applicata e prezzo finale della notte. | `InvoicePricingTest` |

#### D. Prenotazioni

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-13** | Il `CLIENT` deve poter inviare una richiesta di prenotazione per una camera disponibile; la prenotazione nasce nello stato `PENDING`, deve durare almeno 1 notte (`checkOut > checkIn`) e non può avere data di check-in nel passato (**Regola R1**). | P0 | Date invertite, soggiorno di 0 notti o check-in passato → richiesta rifiutata con errore di validazione. | `BookingServiceTest` |
| **FR-14** | Il sistema deve impedire qualsiasi sovrapposizione temporale sulla stessa camera considerando occupanti gli stati `PENDING`, `CONFIRMED` e `CHECKED_IN` (**Regole R2, R3**). | P0 | Due prenotazioni con intervalli `[checkIn, checkOut)` sovrapposti sulla stessa camera non possono coesistere. | `BookingServiceTest` |
| **FR-15** | Il `GESTORE` deve poter registrare una prenotazione *walk-in* alla reception; tale prenotazione nasce direttamente nello stato `CONFIRMED` (**Regola R4**). | P0 | La prenotazione walk-in è immediatamente confermata e pronta per il check-in. | `BookingServiceTest` |
| **FR-16** | Il `GESTORE` deve poter confermare (`PENDING` → `CONFIRMED`) o rifiutare (`PENDING` → `REJECTED`) una richiesta del cliente specificando obbligatoriamente un motivo in caso di rifiuto (**Regola R4**). | P0 | Il cliente visualizza lo stato aggiornato e, se rifiutata, il motivo inserito dal Gestore. Il motivo di rifiuto (o di annullamento) è salvato nel campo `note` di `bookings` con prefisso `"respinta: <motivo>"` (o `"annullata: <motivo>"`); lo username dell'operatore è salvato in `cancelled_by` e il timestamp in `cancelled_at`. I campi `cancelled_*` vengono riutilizzati anche per la tracciabilità del rifiuto (`REJECTED`) per evitare duplicazione nello schema; nessuna colonna dedicata. | `BookingServiceTest` |
| **FR-17** | Il `CLIENT` deve poter modificare le date di una propria prenotazione attiva (`PENDING` o `CONFIRMED`), previa riverifica automatica della disponibilità della camera nel nuovo intervallo e ricalcolo del preventivo. | P0 | Se il nuovo periodo è libero, date e prezzo si aggiornano; se occupato, la modifica viene annullata mantenendo le date originali. Dopo la modifica la prenotazione mantiene lo stato corrente (`PENDING` resta `PENDING`, `CONFIRMED` resta `CONFIRMED`). Se la camera non è disponibile, la modifica è rifiutata con errore di conflitto senza alterare la prenotazione. | `BookingServiceTest` |
| **FR-18** | Ogni creazione, conferma, rifiuto o modifica di prenotazione deve generare un evento strutturato in `events.log`. | P0 | Presenza della riga `event=BOOKING_*` con ID prenotazione, camera e utente. | `BookingServiceTest` + verifica del log (Log4j 2) |

#### E. Politica di cancellazione

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-19** | Il sistema deve applicare la politica di cancellazione (**Regola R5**): le richieste `PENDING` si cancellano sempre gratuitamente; le prenotazioni `CONFIRMED` si cancellano gratuitamente se mancano **almeno 24 ore** all'orario standard di check-in (ore **15:00** del giorno di arrivo, valutato tramite `Clock`), altrimenti viene applicata una penale pari alla tariffa della prima notte. | P0 | A `≥ 24h` dalle 15:00 del check-in → `penale = 0€`; a `< 24h` → `penale = tariffa prima notte` ed emissione documento/addebito di penale. L'importo è salvato in `cancellation_penalty` ed è contabilizzato con l'emissione di una `Invoice` con campo `penalty` valorizzato e stato `EMESSA`; il `Gestore` registra poi l'incasso (stato `PAGATA`). | `CancellationPolicyTest` |
| **FR-20** | Prima di confermare l'annullamento, l'interfaccia deve mostrare al cliente l'anteprima dell'esito (cancellazione gratuita oppure importo esatto della penale) e registrare l'evento con gli attributi `freeOfCharge` e `penalty`. | P1 | L'utente vede l'importo prima di confermare; l'evento `BOOKING_CANCELLED` riporta `freeOfCharge` e `penalty`. | `CancellationPolicyTest` |

#### F. Check-in e Check-out

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-21** | Il `GESTORE` deve poter effettuare il *check-in* di una prenotazione `CONFIRMED` solo a partire dalla data di check-in prevista e solo se la camera si trova nello stato `DISPONIBILE` (non `DA_PULIRE` né `MANUTENZIONE` — **Regola R6**). | P0 | Check-in anticipato o su camera sporca/in manutenzione → operazione bloccata con messaggio esplicativo. | `CheckInOutTest` |
| **FR-22** | All'atto del *check-in*, lo stato della prenotazione deve passare a `CHECKED_IN` e lo stato della camera a `OCCUPATA`. | P0 | Coerenza immediata tra stato prenotazione e stato camera. | `CheckInOutTest` |
| **FR-23** | Il `GESTORE` deve poter effettuare il *check-out* di una prenotazione `CHECKED_IN`: il sistema passa la prenotazione a `CHECKED_OUT`, emette automaticamente la fattura finale e imposta la camera nello stato `DA_PULIRE` (**Regola R7**). | P0 | Al termine del check-out esiste una fattura emessa per la prenotazione e la camera risulta `DA_PULIRE`. | `CheckInOutTest` + `InvoicePricingTest` |

#### G. Fatturazione e pagamenti

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-24** | La fattura emessa al *check-out* deve contenere il dettaglio analitico delle righe: costo del soggiorno (calcolato notte per notte con i fattori stagionali) più tutti i servizi extra associati alla prenotazione valorizzati al loro prezzo *snapshot*. | P0 | Il totale fattura coincide esattamente con `soggiorno stagionale + Σ(prezzoSnapshot × quantità)`. | `InvoicePricingTest` |
| **FR-25** | Il `GESTORE` deve poter registrare l'incasso di una fattura emessa, portandone lo stato a `PAGATA` (con metodo/data di pagamento) e generando l'evento di log `INVOICE_PAID`. | P0 | Lo stato passa a `PAGATA`, l'importo entra nei ricavi incassati e viene escluso dal "da incassare". | `InvoicePricingTest` |
| **FR-26** | Il `CLIENT` deve poter consultare l'elenco e il dettaglio delle sole fatture relative alle proprie prenotazioni. | P1 | Un cliente non può in alcun modo vedere fatture intestate ad altri clienti. | `InvoicePricingTest` |

#### H. Servizi aggiuntivi (Extra Services)

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-27** | Il `CLIENT` e il `GESTORE` devono poter aggiungere o rimuovere servizi extra solo su prenotazioni attive (`CONFIRMED` o `CHECKED_IN`), con data di fruizione compresa nell'intervallo `[checkIn, checkOut]` e congelando il prezzo unitario corrente del catalogo come prezzo *snapshot* (**Regola R8**). | P1 | Data fuori soggiorno, servizio inattivo o prenotazione chiusa/cancellata → rifiuto; una successiva modifica del prezzo a catalogo non altera le prenotazioni già caricate. | `ExtraServiceTest` |
| **FR-28** | L'`ADMIN` deve poter gestire il catalogo dei servizi aggiuntivi (creazione, modifica di nome/categoria/prezzo/descrizione, attivazione e sospensione). | P1 | I servizi sospesi non sono più selezionabili per nuove aggiunte ma restano validi sugli snapshot storici. | `ExtraServiceTest` |

#### I. Reportistica e statistiche (Admin)

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-29** | L'`ADMIN` deve poter calcolare il tasso di occupazione su un periodo selezionato secondo la formula: `notti vendute / (camere vendibili × notti del periodo)`. | P0 | Il valore percentuale calcolato coincide con i risultati attesi sui dataset di test. "Camere vendibili" = tutte le camere censite non in stato `MANUTENZIONE`; notti disponibili = camere vendibili × giorni del periodo; notti vendute = notti di prenotazioni `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`. | `ReportServiceTest` |
| **FR-30** | L'`ADMIN` deve poter visualizzare per un intervallo temporale: ricavi totali fatturati, importo ancora da incassare, ricavi mensili per anno, ricavi aggregati per camera e distribuzione delle prenotazioni per stato. | P0 | Tutti gli aggregati economici e statistici coincidono con le fatture e prenotazioni presenti. | `ReportServiceTest` |
| **FR-31** | Il `GESTORE` deve disporre di una dashboard operativa con il riepilogo immediato degli stati camera, degli arrivi/partenze del giorno (basati su `Clock`) e delle richieste `PENDING` da evadere. | P1 | I contatori della dashboard riflettono in tempo reale le modifiche effettuate. | `ReportServiceTest` |

#### J. Dati iniziali e persistenza

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-32** | Al primo avvio, con database vuoto, il sistema deve popolare il database SQLite con i dati dimostrativi: account demo (`admin`, `gestore`, `mario`), 10 camere, 3 stagioni e 7 servizi extra. Ai riavvii successivi il sistema non deve duplicare alcun dato. | P0 | Primo avvio → DB popolato; avvii successivi → nessuna duplicazione di record. | `PopolaDatabaseTest` |
| **FR-33** | Tutte le modifiche effettuate dagli utenti (prenotazioni, cambi stato, fatture, tariffe, account) devono essere salvate in modo permanente nel database SQLite (`hostaly.db`). | P0 | Dopo il riavvio dell'applicazione, tutti i dati creati nella sessione precedente sono presenti e integri. | Test di integrazione SQLite (pianificato) |

#### K. Casi particolari

| ID | Descrizione del requisito | Priorità | Criterio di accettazione | Classe di test |
|---|---|---|---|---|
| **FR-34** | Il *no-show* (ospite con prenotazione `CONFIRMED` che non si presenta) è gestito come cancellazione tardiva (**Regola R5**) senza introdurre un nuovo stato. | P0 | Il `Gestore` annulla la prenotazione con motivo `"No-Show"`; il sistema applica automaticamente la penale pari alla prima notte, imposta lo stato `CANCELLED` e libera la camera. Il check-in è bloccato se `oggi >= checkOut`. | `CancellationPolicyTest` |

---

### 3.2 Requisiti di interfaccia esterna (UI)

| ID | Requisito |
|---|---|
| **UI-01** | Tutte le viste devono essere implementate esclusivamente tramite componenti Java di **Vaadin 25**, senza template HTML o script JS personalizzati. |
| **UI-02** | Tutti i testi, le etichette, i messaggi di notifica e di errore esposti all'utente devono essere in **lingua italiana**. |
| **UI-03** | L'applicazione deve esporre le route: `/` (Login e Registrazione), `/admin` (Area Admin), `/gestore` (Area Gestore/Reception), `/client` (Area Cliente). |
| **UI-04** | Le operazioni distruttive o critiche (eliminazione camera/stagione, cancellazione prenotazione, rifiuto richiesta) devono richiedere una finestra di dialogo di conferma (*Confirm Dialog*). |
| **UI-05** | Gli errori di business devono essere presentati tramite notifiche comprensibili all'utente finale, senza mai esporre *stack trace* o dettagli tecnici interni. |
| **UI-06** | La schermata di login deve mostrare chiaramente un riquadro con le credenziali degli account dimostrativi per facilitare il collaudo e la demo d'esame. |
| **UI-07** | Il layout deve essere fruibile su schermi desktop standard a partire dalla risoluzione `1366×768`. |

---

### 3.3 Requisiti non funzionali e di prestazione (NFR)

| ID | Categoria | Descrizione e metrica obiettivo |
|---|---|---|
| **NFR-01** | Tempi di risposta UI | Le interazioni utente e i cambi di vista devono completarsi in **< 2 secondi** in ambiente locale dopo l'inizializzazione di Vaadin. |
| **NFR-02** | Performance query | La verifica di disponibilità delle camere su un intervallo di date deve rispondere in **< 50 ms** fino a 1.000 prenotazioni in archivio. |
| **NFR-03** | Tempo di avvio | L'avvio dell'applicazione Spring Boot (incluso il caricamento dei dati dimostrativi) deve completarsi in **< 30 secondi**. |
| **NFR-04** | Portabilità | Il sistema deve funzionare senza modifiche su Windows, macOS e Linux disponendo del solo JDK 21 e della configurazione Maven contenuta nel `pom.xml`. |
| **NFR-05** | Testabilità | Tutte le regole dipendenti dalla data/ora corrente devono leggere il tempo da un bean `java.time.Clock` iniettabile, così da permettere test deterministici al 100%. |
| **NFR-06** | Manutenibilità | Il codice deve essere organizzato in package separati per responsabilità: `model`, `enums`, `dao`, `database`, `util` e, nelle fasi successive, `controller`, `pattern`, `service`, `ui`, senza dipendenze cicliche tra package. |
| **NFR-07** | Copertura dei test | I test automatici devono garantire una copertura **superiore all'80%** sulle classi di core business logic (`Booking`, `Invoice`, `Room` e, una volta implementati, i service corrispondenti), come indicato nel Project Plan (sezione 9, Garanzia di Qualità). I nomi devono restare allineati alle classi effettivamente presenti nel codice (dominio e logica di gestione), non a denominazioni non presenti nel repository. |

---

### 3.4 Requisiti di logging e sicurezza (LOG / SEC)

| ID | Descrizione |
|---|---|
| **LOG-01** | Ogni evento di business rilevante (login riuscito/fallito, creazione/conferma/rifiuto/cancellazione prenotazione, check-in, check-out, emissione/pagamento fattura, cambio stato camera) deve essere registrato con **Apache Log4j 2** nel file `logs/events.log` nel formato chiave-valore `event=<TIPO_EVENTO> ...`. |
| **LOG-02** | I log tecnici applicativi devono essere scritti su console e nel file `logs/hotel.log` con rotazione configurata in `log4j2.xml`. |
| **SEC-01** | Il controllo dei permessi deve essere applicato lato server prima dell'apertura di qualsiasi vista Vaadin e all'interno dei metodi di servizio sensibili. |
| **SEC-02** | Le password non devono mai comparire nei file di log né nelle viste di amministrazione; devono essere memorizzate nel database SQLite tramite hashing sicuro con salt (nel progetto Hostaly: `PBKDF2WithHmacSHA256`, come implementato in `util/PasswordHasher`). |
| **SEC-03** | Tutte le query SQL verso SQLite devono utilizzare *Prepared Statements* / parametri associati per prevenire qualsiasi vulnerabilità di tipo *SQL Injection*. |

---

### 3.5 Regole di business normative (R1–R8)

| Codice | Regola di dominio |
|---|---|
| **R1** | Una prenotazione deve avere durata minima di **1 notte** (`checkOut > checkIn`) e la data di `checkIn` non può essere antecedente alla data odierna fornita dal `Clock`. |
| **R2** | Una camera è prenotabile su un intervallo `[checkIn, checkOut)` solo se è libera per l'intero periodo e non si trova in stato `MANUTENZIONE`. |
| **R3** | Gli stati di prenotazione che impegnano la disponibilità di una camera sono: `PENDING`, `CONFIRMED` e `CHECKED_IN`. Gli stati `CANCELLED`, `REJECTED` e `CHECKED_OUT` liberano il periodo. Una richiesta `PENDING` non può andare direttamente in check-in. Se viene respinta dal `Gestore` passa a `REJECTED`; se viene ritirata dal cliente o non viene confermata/gestita entro la data di check-in passa a `CANCELLED`. In entrambi i casi la penale è `0,00 €` e la camera viene liberata immediatamente. |
| **R4** | Le richieste create dal `CLIENT` nascono `PENDING` e richiedono conferma o rifiuto motivato del `GESTORE`; le prenotazioni *walk-in* create dal `GESTORE` nascono direttamente `CONFIRMED`. |
| **R5** | La cancellazione di una richiesta `PENDING` è sempre gratuita. La cancellazione di una prenotazione `CONFIRMED` è gratuita se effettuata almeno **24 ore prima** delle ore **15:00** del giorno di check-in; sotto le 24 ore comporta una penale pari alla tariffa della prima notte. |
| **R6** | Il *check-in* è consentito solo a partire dalla data di `checkIn` della prenotazione e solo se la camera è nello stato `DISPONIBILE` (vietato se `DA_PULIRE` o `MANUTENZIONE`). |
| **R7** | Il *check-out* genera automaticamente la fattura finale del soggiorno e imposta lo stato della camera a `DA_PULIRE`. |
| **R8** | I servizi extra possono essere aggiunti o rimossi solo su prenotazioni `CONFIRMED` o `CHECKED_IN`, per una data compresa in `[checkIn, checkOut]`, salvando il prezzo unitario corrente del catalogo come **prezzo snapshot**. |

---

## 4. Modelli di sistema: Casi d'Uso (Use Cases)

| ID | Titolo del Caso d'Uso | Attore primario | Flusso principale (sintesi) | Requisiti collegati |
|---|---|---|---|---|
| **UC-01** | Login e controllo ruolo | Client, Gestore, Admin | L'utente inserisce le credenziali su `/` → il sistema autentica, crea la sessione, registra `LOGIN_SUCCESS` e reindirizza alla vista del ruolo. | FR-01, FR-03, FR-04 |
| **UC-02** | Registrazione nuovo cliente | Visitatore | Compilazione form di registrazione → validazione unicità username → creazione account `CLIENT` attivo. | FR-02 |
| **UC-03** | Ricerca camere e richiesta prenotazione | Client | Selezione date e tipologia → calcolo preventivo stagionale → invio richiesta → creazione prenotazione `PENDING`. | FR-08, FR-13, FR-14 |
| **UC-04** | Modifica o cancellazione prenotazione | Client | Selezione prenotazione propria → modifica date (con verifica conflitti) oppure cancellazione con anteprima penale 24h. | FR-17, FR-19, FR-20 |
| **UC-05** | Gestione servizi extra della prenotazione | Client / Gestore | Selezione prenotazione attiva → scelta servizio dal catalogo e data nel soggiorno → salvataggio con prezzo *snapshot*. | FR-27 |
| **UC-06** | Consultazione fatture cliente | Client | Apertura sezione fatture → visualizzazione righe (soggiorno + servizi) e stato di pagamento delle proprie fatture. | FR-24, FR-26 |
| **UC-07** | Conferma o rifiuto richiesta `PENDING` | Gestore | Esame elenco richieste in attesa → conferma (`CONFIRMED`) oppure rifiuto (`REJECTED`) con inserimento obbligatorio del motivo. | FR-16, FR-18 |
| **UC-08** | Prenotazione diretta (*Walk-in*) | Gestore | Inserimento dati cliente, date e camera alla reception → creazione immediata della prenotazione in stato `CONFIRMED`. | FR-08, FR-15 |
| **UC-09** | Registrazione *Check-in* | Gestore | Selezione prenotazione `CONFIRMED` del giorno su camera `DISPONIBILE` → stato prenotazione `CHECKED_IN` e camera `OCCUPATA`. | FR-21, FR-22 |
| **UC-10** | Registrazione *Check-out* ed emissione fattura | Gestore | Selezione soggiorno `CHECKED_IN` → passaggio a `CHECKED_OUT`, emissione automatica fattura e camera impostata a `DA_PULIRE`. | FR-23, FR-24 |
| **UC-11** | Incasso fattura | Gestore | Selezione fattura emessa → registrazione pagamento → stato `PAGATA` e aggiornamento log/ricavi. | FR-25 |
| **UC-12** | Gestione housekeeping camere | Gestore | Visualizzazione dashboard stati camera → passaggio camera da `DA_PULIRE` a `DISPONIBILE` dopo la pulizia. | FR-07, FR-09, FR-31 |
| **UC-13** | Gestione anagrafica camere e manutenzione | Admin | Creazione/modifica/eliminazione protetta di camere e attivazione/chiusura dello stato `MANUTENZIONE`. | FR-06, FR-07 |
| **UC-14** | Configurazione tariffe, stagioni, staff e catalogo | Admin | Modifica tariffa base, gestione periodi stagionali con moltiplicatore, gestione account staff e catalogo servizi extra. | FR-05, FR-10, FR-11, FR-12, FR-28 |
| **UC-15** | Analisi report e statistiche | Admin | Selezione periodo → calcolo occupazione, ricavi incassati, da incassare, andamento mensile, ricavi per camera e distribuzione stati. | FR-29, FR-30 |

---

## 5. Analisi, Tracciabilità e Rischi

### 5.1 Matrice di tracciabilità (Requisiti ↔ Test JUnit 5)

Mapping preliminare tra requisiti e classi di test. Nomi definitivi e numero dei test saranno definiti durante l'implementazione (la colonna "Classe di test" della sezione 3 indica solo la classe prevista); la matrice verrà aggiornata a ogni test scritto.

| Classe di Test prevista (`src/test/java`) | Requisiti coperti | Regole di business | Stato |
|---|---|---|---|
| `AuthServiceTest` | FR-01, FR-02, FR-03, FR-04, FR-05 | — | Pianificato |
| `BookingServiceTest` | FR-13, FR-14, FR-15, FR-16, FR-17, FR-18 | R1, R2, R3, R4 | Implementato |
| `PreventivoTest` | FR-08, FR-10, FR-11, FR-12 | — | Implementato |
| `CancellationPolicyTest` | FR-19, FR-20, FR-34 | R5 | Pianificato |
| `CheckInOutTest` | FR-21, FR-22, FR-23 | R6, R7 | Pianificato |
| `InvoicePricingTest` | FR-08, FR-10, FR-11, FR-12, FR-24, FR-25, FR-26 | R7 | Pianificato |
| `ExtraServiceTest` | FR-27, FR-28 | R8 | Pianificato |
| `ReportServiceTest` | FR-29, FR-30, FR-31 | — | Pianificato |
| `RoomServiceTest` | FR-06, FR-07, FR-09 | R2, R6, R7 | Pianificato |
| `PopolaDatabaseTest` | FR-32 | — | Pianificato |
| Test di integrazione SQLite | FR-33 | — | Pianificato |


### 5.2 Analisi dei rischi

| Rischio | Impatto | Strategia di mitigazione |
|---|---|---|
| Conflitti di merge su Git durante il lavoro parallelo dei 3 membri | Alto | Strategia *1 Task = 1 Branch = 1 PR* con durata massima di 3 giorni e revisione incrociata prima del merge su `main`. |
| Differenze di ambiente tra i PC del team ("funziona solo sulla mia macchina") | Medio | Configurazione unica tramite `pom.xml` e progetto Eclipse Maven condiviso su GitHub; dipendenze gestite esclusivamente dal `pom.xml`. |
| Regressioni sulle regole temporali (`R1`, `R5`, `R6`) durante lo sviluppo | Alto | Uso di un `Clock` fisso di riferimento (es. `20/11/2026 10:00`) nella suite JUnit 5 come rete di sicurezza ad ogni commit. |

---

---

## 6. Scelte progettuali e registro delle modifiche

### 6.1 Scelte progettuali sui punti aperti

| # | Argomento | Requisito | Scelta |
|---|---|---|---|
| 1 | Incasso penale di cancellazione | FR-19, R5 | `cancellation_penalty` + `Invoice` con `penalty`, stato `EMESSA`, poi `PAGATA` all'incasso. |
| 2 | Scadenza richieste `PENDING` | R3 | Non confermata entro il check-in, respinta o ritirata: `REJECTED`/`CANCELLED`, penale 0 €. |
| 3 | Modifica date | FR-17 | Lo stato resta invariato. |
| 4 | No-show | FR-34 | Cancellazione tardiva con motivo "No-Show", penale prima notte, `CANCELLED`. |
| 5 | Camere vendibili | FR-29 | Tutte le camere non in `MANUTENZIONE`. |
| 6 | Motivo del rifiuto | FR-16 | Campo `note` con prefisso, più `cancelled_by` e `cancelled_at`. |

### 6.2 Modifiche rispetto alla v1.0

- §1.5: rimosso il riferimento a scenari di sequence diagram (la sezione 4 contiene solo la tabella dei casi d'uso); aggiunta la sezione 6.
- §3.1 e §5.1: rimossi i numeri di test tra parentesi (il §5.1 dice che nomi e numero saranno definiti in implementazione); FR-18 allineato a `BookingServiceTest` come nel §5.1.
- §5.1: aggiunte le righe per FR-32 e FR-33, prima assenti dalla matrice.
- §3.3: aggiunto NFR-07 (copertura test > 80% su `Reservation`, `Invoice`, `HotelManager`), tratto dal Project Plan.
- Stato: indicati come ancora da completare `log4j2.xml` e `Clock`.
- v1.3: i punti 1-6 del §6.1 sono stati compilati con le scelte progettuali concordate; FR-34 aggiunto alla riga `CancellationPolicyTest` del §5.1 e stato delle righe del §5.1 portato a "Pianificato".
- v1.4: allineamento con il progetto Hostaly corrente (repository `codice/AMO_Hostaly`): NFR-07 aggiornato con nomi di classi coerenti con il codice (`Booking`, `Invoice`, `Room`); R3 chiarito distinguendo `REJECTED` (rifiuto Gestore) da `CANCELLED` (ritiro cliente/scadenza PENDING) con penale 0,00 €; FR-16 esplicita il riutilizzo dei campi `cancelled_*` anche per `REJECTED`; FR-34 normalizzato al formato standard dei requisiti; FR-33/§5.1 resi coerenti (stato pianificato); SEC-02 precisa l'hashing PBKDF2WithHmacSHA256 come in `util/PasswordHasher`. |
- v1.5: §5.1 — `BookingServiceTest` (FR-13..FR-18, regole R1-R4) e nuovo `PreventivoTest` (FR-08, FR-10..FR-12) passati da "Pianificato" a "Implementato", in seguito all'implementazione del motore di prezzatura con generazione del preventivo per date specifiche (interfaccia `MotorePrezzatura` + Adattatore `PrezzaturaAdapter` su `PricingService`) e della logica di prenotazione con controllo disponibilità/conflitti e notifica degli eventi (soggetto `Prenotazione`, osservatore `NotificaClienteObserver`). |

*Documento redatto in conformità allo standard IEEE 830 per il progetto Hostaly — Università degli Studi di Bergamo (UNIBG).*
