# DOCUMENTO — Gestione del Progetto

| | |
|---|---|
| **Progetto** | AMO - Hostaly (Hotel Room Booking System) |
| **Corso** | Software Engineering — A. A. 2026/2027, Università di Bergamo |
| **Team (Gruppo AMO)** | Ahmed Sabri Azab Mohamed (1100748), Mohamed Zayan (1092257), Omar Nassar (1088703) |
| **Repository** | [github.com/nassaroomar/Hostaly](https://github.com/nassaroomar/Hostaly) |
| **Last Update** | 10 dicembre 2026 |

---

## 1. Software Life Cycle

### 1.1 Tipo di processo di sviluppo

Il processo di sviluppo adottato dal team è **Agile Scrum**, come definito nel Project Plan, integrato con il workflow ufficiale **GitHub Flow** per la gestione tecnica delle modifiche. In sintesi:

- **Sprint a timebox definito** con date fisse (sezione 1.2): alla fine di ogni iterazione il team produce un incremento verificabile del prodotto.
- **Tracciamento del lavoro su una board Kanban** (GitHub Projects) con le colonne *To Do → In Progress → Code Review → Done*; ogni task è collegato a un GitHub Issue.
- **Cerimonie di sincronizzazione**: Sprint Planning all'inizio di ogni iterazione (i requisiti vengono trasformati in task), Stand-up settimanale, Code Review sui Pull Request prima del merge.
- **Consegna incrementale**: il rilascio finale v1.0.0 è previsto come tag al termine dello Sprint 3.

### 1.2 Sprints / Timebox con date

Le date degli sprint sono quelle pianificate nell'AMO-PROJECT PLAN (v1.1). La colonna *Commit realizzati* riporta i commit effettivamente presenti su `main` nella finestra temporale di ogni sprint.

| Sprint | Arco temporale | Attività principali & milestone | Deliverable |
|---|---|---|---|
| **Sprint 1 — Analisi & Setup** | **01/11/2026 – 14/11/2026** | Elicitazione requisiti (IEEE 830), Use Case e Class Diagram; setup repository GitHub, progetto Maven (Spring Boot/Vaadin) in Eclipse | Project Plan, Schema StarUML, `pom.xml` | 
| **Sprint 2 — Architettura & Core** | **15/11/2026 – 28/11/2026** | Forward Engineering, implementazione del Database locale, logica di backend, sviluppo delle tre interfacce Web (Client, Gestore, Admin) con Vaadin | Codice sorgente Java compilabile, UI basate collegate al database, `log4j2.xml` | 
| **Sprint 3 — Testing & Release** | **29/11/2026 – 31/12/2026** *(in corso)* | Rifinitura procedure di Check-in/Check-out, suite di test JUnit 5, Code Review, assemblaggio documentazione finale | Relazione finale PDF, test JUnit superati, Tag Release v1.0.0 |  


### 1.3 Fasi del progetto (F0 – F5) e stato di avanzamento

Le fasi corrispondono al campo *Fase* della board Kanban, con cui sono etichettati tutti i ticket.

| Fase | Contenuto | Stato al 10/12/2026 | 
|---|---|---|
| **F0** | Inizializzazione del lavoro e Project Plan | ✅ Completata |
| **F1** | Diagrammi UML (Use Case, Class, Component, Package, State Machine, Sequence, Communication, Activity) e documenti (SRS, documenti richiesti) | 🔄 In corso  |
| **F2** | Backend, logica di business e test JUnit | 🔄 In corso | 
| **F3** | UI Vaadin e interfaccia front-end (tre esperienze utente) | ⏳ Pianificata |
| **F4** | Qualità, test e sicurezza + DOCUMENTO: TESTING | ⏳ Pianificata |
| **F5** | Documentazione e consegna: Release finale v1.0, README + screenshot, documentazione e presentazione | ⏳ Pianificata |

---

## 2. Configuration Management

### 2.1 Sistema e workflow adottato

Il configuration management è gestito con **Git** + **GitHub** ([nassaroomar/Hostaly](https://github.com/nassaroomar/Hostaly)), seguendo il workflow definito nel Project Plan:

1. Ogni modifica parte da un **feature branch** separato (ES: `feature/<nome-task>`, `docs/<nome-task>`).
2. Nessun membro può effettuare un **merge diretto sul branch `main`**: ogni modifica richiede una **Pull Request** approvata da almeno un altro membro del team (**Code Review**).
3. **Commit** e frequenti operazioni di `git pull` per mantenere allineato il lavoro del team.
4. Ogni task è tracciato da un **GitHub Issue** con i campi personalizzati *Fase*, *Tipo* e *Branch*, e con lo stato Kanban (ToDo / In progress / 
In review
/ Done).

### 2.2 Statistiche Git e GitHub (al 10/12/2026)

| Metrica | Valore |
|---|---|
| Commit su `main` | **28** |
| Branch su origin | **8** ( 7 rami `docs/` e `feature/`) |
| Pull Request | **12** — 11 merged, 1 aperto (#22) |
| Issues | **19** — 12 chiuse, 7 aperte |
| Progetto Kanban | Board GitHub Projects con campi *Fase*, *Tipo*, *Branch* |


**Ramificazioni (`git branch -a`):**

| Branch | Tipo | Origine |
|---|---|---|
| `main` | ramo principale (protetto, solo via PR) | origin |
| `docs/srs`, `docs/class-diagram`, `docs/uml-class`, `docs/uml-deploy`, `docs/uml-stateMachine` | rami di documentazione (F1) | origin |
| `feature/core-auth`, `feature/core-ExportCodeClassDiagram` | rami di feature (F1/F2) | origin |

![Elenco dei branch del repository](img/branches.png)

*Fig. 1 — Pagina Branches*

### 2.3 Tracciamento con le Issues

Tutte le attività sono tracciate da **19 GitHub Issue** , etichettati con i campi *Fase*, *Tipo* e *Branch* e mossi sulle colonne della board Kanban.

![Lista delle issue del repository con campi Fase/Tipo e stato](img/issues.png)

*Fig. 2 — Pagina Issues con i campi personalizzati Fase / Tipo / Branch e lo stato Kanban di ogni task.*

### 2.4 Pull Request e Code Review

Tutte le modifiche sono entrate su `main` tramite Pull Request. In **11 merge** , attestando il flusso di revisione incrociata previsto dalla regola di code review del Project Plan.
per esempio:

| PR | Titolo | Autore | Merge eseguito da | Data merge | Stato |
|---|---|---|---|---|---|
| #21 | Configurazione database e modello dati | Omar | **Ahmed** | 25/11/2026 | ✅ Merged |
| #22 | Diagramma dei Componenti | Ahmed | — | — | 🟠 Aperto |
| #26 | Add state machine diagram | Mohamed | **Omar** | 30/11/2026 | ✅ Merged |
| #27 | Create IEEE830 (SRS).md | Ahmed | **Omar** | 03/12/2026 | ✅ Merged |
| #28 | Docs/class diagram | Mohamed | **Omar** | 07/12/2026 | ✅ Merged |
| #29 | Export & Configuration class diagram code | Omar | stesso autore | 08/12/2026 | ✅ Merged |
| #30 | Aggiunge modulo di autenticazione | Ahmed | **Omar** | 08/12/2026 | ✅ Merged |

![Lista delle pull request merged ](img/pull-requests.png)

*Fig. 3 — Pagina Pull requests: 12 PR (11 merged, 1 aperto), ciascuno con branch di origine, autore e data.*

![Conversazione di una pull request con merge approvato da un altro membro](img/code-review.png)

*Fig. 4 — Conversazione di una PR (es. #28): Docs/class diagram*

### 2.5 Board Kanban del progetto

Il lavoro è organizzato sulla **GitHub Projects Board** del repository con le colonne previste dal Project Plan: **To Do → In Progress → Code Review → Done**. Ogni card corrisponde a un GitHub Issue ufficiale e riporta i campi *Fase* (F0…F5), *Tipo* (docs / backend / database) e *Branch* di lavoro.

![Board Kanban del progetto con colonne To Do, In Progress, Code Review, Done](img/kanban-board.png)

*Fig. 6 — Board Kanban: stato di avanzamento di tutte le attività per fase e per membro.*

---

## 3. People Management e organizzazione del lavoro

### 3.1 Team e ruoli

Il team (Gruppo AMO) è composto da 3 membri con responsabilità definite, come riportato nel Project Plan:

| Membro | Matricola | Ruolo principale | Responsabilità specifiche | Account GitHub |
|---|---|---|---|---|
| **Ahmed Sabri Azab Mohamed** | 1100748 | Requirements Manager & **Gestore** Dev | Sviluppo del pannello Gestore/Staff Analisi requisiti (IEEE 830) |  `amohamed8-pixel` |
| **Mohamed Zayan** | 1092257 | SCM, Quality & **Client**  Dev | (logica check-in/out, stato camere), sviluppo dell'interfaccia Cliente (ricerca camere) | `Mozayan2005` |
| **Omar Nassar** | 1088703 | Lead Architect & **Admin** Dev | Gestione GitHub (Issues, PR), sviluppo del pannello Admin (gestione tariffe, configurazione) | `nassaroomar`  |

### 3.2 Distribuzione del lavoro

La ripartizione del lavoro è verificabile direttamente da GitHub: assegnazioni delle issue, PR proposti e commit realizzati.



I ruoli di riferimento (Admin / Client / Gestore) sono stati mantenuti per l'intero progetto; la distribuzione delle issue è stata in parte ridistribuita in corso d'opera in base alla disponibilità di ciascun membro, senza alterare le responsabilità di area.

### 3.3 Cerimonie e sincronizzazione

- **Sprint Planning & Task Assignment** — all'inizio di ogni iterazione i requisiti vengono trasformati in task, etichettati con Fase/Tipo/Branch e assegnati sui GitHub Issue.
- **Stand-up bisettimanali** — meeting per verificare lo stato di avanzamento, risolvere blocchi tecnici  e coordinare il lavoro della settimana.
- **Code Review** — revisione dei Pull Request da parte prima del merge su `main`.
- **Tracciamento asincrono** — discussioni, stati e decisioni restano registrati su GitHub Issue e Pull Request, accessibili a tutti i membri in qualsiasi momento.

### 3.4 Regole di collaborazione

1. **Nessun merge diretto su `main`**.
2. **Feature branch separati** (`feature/<nome-task>`, `docs/<nome-task>`), commit e frequenti `git pull`.
3. **Un task = un GitHub Issue**, mosso sulle colonne della board Kanban.


---