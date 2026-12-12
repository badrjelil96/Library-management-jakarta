# System Design – University Library Management System

| | |
|---|---|
| Deliverable | System design (Member 1 – Badr Jelil, team leader) |
| Version | 1.0 · 10/12/2026 |
| Covers | FR-01 to FR-06, NFR-02, NFR-03, NFR-06, NFR-07 (Requirements Document, section 7), and the overall structure used by every module |
| Based on | Requirements Document v1.0 (`docs/`), the code of the integrated website (PR #9) |
| Next level | Detailed design of each module: [`detailed-design/`](detailed-design/) (Member 3) |

## 1. Purpose and scope

This document describes **how the system is built**: the layers, the packages, the database,
security, transactions, the pages and how the application is installed. The detailed design
then describes the rules and classes of each module.

The system is one web application used by students, teachers, librarians and one admin
inside the university network or through a normal browser (Requirements Document, section 6).

## 2. Technology stack

| Part | Choice | Why |
|---|---|---|
| Language | Java 21 | course requirement, long-term support |
| Web layer | Jakarta EE 10 Servlets + JSP (JSTL) | course requirement; simple request/response model |
| Persistence | JPA 3.1 with Hibernate 6.6 | entities and queries with parameters (NFR-02) |
| Database | MySQL 8 (InnoDB) | transactions and row locks (NFR-06, NFR-09) |
| Server | Apache Tomcat 10.1 | runs Jakarta EE 10 servlets (NFR-08) |
| Build | Maven, one WAR file | same build on every member's computer |
| Front end | HTML, one CSS file, small vanilla JavaScript files | no framework to install; works on mobile (NFR-05) |
| Source control | Git and GitHub, one branch per member, pull requests reviewed before merge | Requirements Document, section 6 |

## 3. Architecture

### 3.1 Layers (NFR-07)

```mermaid
flowchart TB
    B["Browser<br/>(HTML, CSS, JS)"] -->|HTTP| F["AuthFilter<br/>login · role · CSRF · UTF-8"]
    F --> W["web/ – Servlets<br/>read the request, call a service, choose the page"]
    W --> V["WEB-INF/views – JSP<br/>display only, all user text escaped"]
    W --> S["service/ – business rules<br/>one transaction per action"]
    S --> D["dao/ – database access<br/>JPA queries with parameters"]
    S --> M["model/ – JPA entities"]
    D --> M
    M --> H["Hibernate 6"] --> DB[("MySQL 8<br/>InnoDB")]
```

Rules between the layers:

- A servlet never writes SQL and never holds business rules; it calls a service.
- A service decides and changes data in **one transaction** (`util/Tx` or its own
  `EntityManager`). If a rule fails, nothing is written.
- JSP pages only display. They live in `WEB-INF/views`, so a browser cannot open them directly.
- Modules talk through services and interfaces, not through each other's servlets (see 8.2).

### 3.2 One request, step by step

```mermaid
sequenceDiagram
    participant B as Browser
    participant F as AuthFilter
    participant S as Servlet
    participant Sv as Service
    participant DB as MySQL
    B->>F: POST /loans/borrow (bookId, csrf)
    F->>DB: read the account again (status, role)
    F->>F: logged in? active? role allowed? CSRF token correct?
    F->>S: continue
    S->>Sv: borrow(user, bookId)
    Sv->>DB: BEGIN, lock member row, lock book row, check rules, insert loan, copies - 1, COMMIT
    Sv-->>S: no error, or the list of error messages
    S-->>B: redirect to /loans/my with a message
```

### 3.3 Packages

| Package | Content |
|---|---|
| `edu.library.model` | Entities `User`, `Book`, `BorrowRecord`, `Fine`, `Reservation`; enums `LoanStatus`, `ReservationStatus` |
| `edu.library.dao` | `UserDao`, `BookDao`, `BorrowRecordDao`, `FineDao`, `ReservationDao`, `ReportDao` |
| `edu.library.service` | `UserService` (first-run setup), `BookService`, `BorrowService`, `FineService`, `ReservationService`, `LoanPolicyHooks` (interface) and `LibraryPolicyHooks` |
| `edu.library.web` | One servlet per page group (section 7) |
| `edu.library.filter` | `AuthFilter` |
| `edu.library.util` | `JPAUtil` (one `EntityManagerFactory`), `Tx` (one transaction), `PasswordUtil`, `CurrentUser`, `UserRules`, `Json`, `AppShutdown` |

## 4. Database design

Script: [`database/library_db.sql`](../database/library_db.sql) creates the database, the five
tables, the sample books and the `admin` account (without a usable password, see section 10).

### 4.1 Entity–relationship diagram

```mermaid
erDiagram
    USERS ||--o{ BORROW_RECORDS : borrows
    BOOKS ||--o{ BORROW_RECORDS : "is borrowed in"
    BORROW_RECORDS ||--o| FINES : "late return creates"
    USERS ||--o{ FINES : owes
    USERS ||--o{ RESERVATIONS : makes
    BOOKS ||--o{ RESERVATIONS : "is reserved in"

    USERS {
        int id PK
        varchar username UK
        varchar password_hash
        varchar full_name
        varchar email
        varchar role
        varchar status
    }
    BOOKS {
        bigint id PK
        varchar title
        varchar author
        varchar isbn UK
        varchar category
        int total_copies
        int available_copies
    }
    BORROW_RECORDS {
        bigint id PK
        int user_id FK
        bigint book_id FK
        date borrow_date
        date due_date
        date return_date
        int renew_count
        varchar status
    }
    FINES {
        bigint id PK
        int user_id FK
        bigint borrow_record_id FK
        int days_late
        decimal amount
        boolean paid
        date created_at
        date paid_at
    }
    RESERVATIONS {
        bigint id PK
        int user_id FK
        bigint book_id FK
        datetime created_at
        varchar status
        date notified_at
        date expires_at
    }
```

### 4.2 Tables and constraints

| Table | Constraints in the database | Indexes |
|---|---|---|
| `users` | `username` UNIQUE; `role` ∈ {STUDENT, TEACHER, LIBRARIAN, ADMIN}; `status` ∈ {ACTIVE, DISABLED} | primary key, username |
| `books` | `isbn` UNIQUE (FR-14); `total_copies ≥ 0`; `0 ≤ available_copies ≤ total_copies` (NFR-09) | primary key, isbn, category |
| `borrow_records` | foreign keys to `users` and `books`; `status` ∈ {ACTIVE, OVERDUE, RETURNED, RETURNED_LATE}; `due_date ≥ borrow_date` | (user_id, status), (book_id, status) |
| `fines` | foreign keys to `users` and `borrow_records`; one fine per loan (`borrow_record_id` UNIQUE); `amount ≥ 0`, `days_late > 0` | (user_id, paid) |
| `reservations` | foreign keys to `users` and `books`; `status` ∈ {WAITING, READY, FULFILLED, CANCELLED, EXPIRED} | (book_id, status), (user_id, status) |

The rules are checked twice: in the services (clear message for the user) and by the database
(last protection, even against a bug or a manual SQL change).

History is kept: a book with loans or reservations cannot be deleted (the foreign keys refuse
it, and `BookService` says so first); a librarian sets its copies to 0 instead.

## 5. Roles and access (FR-04, FR-05, NFR-03)

| Page / action | Student | Teacher | Librarian | Admin |
|---|:-:|:-:|:-:|:-:|
| Log in, log out, dashboard, profile (own name, email, password) | ✔ | ✔ | ✔ | ✔ |
| Register (`/register`) – always as STUDENT | visitor | – | – | – |
| Catalogue and book list: search, filter, details | ✔ | ✔ | ✔ | ✔ |
| Add, edit, delete books; CSV export | – | – | ✔ | ✔ |
| Borrow, renew, my loans, history | ✔ 3 books, 14 days | ✔ 5 books, 30 days | – | – |
| Reserve, my reservations, my fines | ✔ | ✔ | – | – |
| Record returns, fines (mark paid), open reservations, reports | – | – | ✔ | ✔ |
| User management (`/admin/users`) | – | – | – | ✔ |

Where the check is made (always on the server, NFR-03):

1. `AuthFilter` (every request): logged in and ACTIVE, `/admin/*` only for LIBRARIAN and ADMIN,
   `/admin/users` only for ADMIN.
2. Each servlet and service: its own rule (for example only staff can save a book; only a
   STUDENT or TEACHER can borrow, checked again inside the borrow transaction).
3. The pages hide buttons a user may not use. This is only for comfort, never the protection.

## 6. Security design (FR-02, FR-03, NFR-02, NFR-03)

| Threat | Protection | Where |
|---|---|---|
| Stolen password database | PBKDF2-HMAC-SHA256, random 16-byte salt per user, 65 536 iterations, constant-time comparison (FR-03) | `util/PasswordUtil` |
| SQL injection | every query uses JPA parameters; no user text is put into SQL; `%` and `_` in searches are escaped | all DAOs (NFR-02) |
| Password guessing | 5 wrong passwords for one username **from one address** → that pair is locked 5 minutes; others can still log in; old failures expire | `LoginServlet` |
| Session fixation | new session id after login | `LoginServlet` |
| Old rights in an open session | the account is read again on every request: disabled → logged out at once; changed role → applies at once | `AuthFilter` |
| Cross-site request forgery | every POST of a logged-in user (including logout) must carry the session's random token | `AuthFilter`, hidden field `csrf` in every form |
| Cross-site scripting | all user text escaped (`<c:out>`, `esc()` in JSP, `h()` in JS) | views, `assets/js` |
| Formula injection in the CSV export | cells starting with `= + - @` are prefixed | `ExportServlet` |
| Known default password | none: the admin password is chosen once on `/setup`; the page then answers 404 | `SetupServlet` |
| Database password in the code | read from the environment variables `DB_USER`, `DB_PASSWORD` (or VM options with the same names) | `JPAUtil` |
| Bot registrations | hidden "honeypot" field on the register form | `RegisterServlet` |
| Wrong text encoding | requests read as UTF-8 before any parameter; pages declare UTF-8 | `AuthFilter`, JSP headers |

## 7. Pages and URLs

| URL | Servlet | Who | Purpose |
|---|---|---|---|
| `/login`, `/logout` (POST) | `LoginServlet`, `LogoutServlet` | everyone | FR-02 |
| `/register` | `RegisterServlet` | visitors | FR-01 |
| `/setup` | `SetupServlet` | first start only | admin password |
| `/dashboard` | `DashboardServlet` | all users | counters, alerts (reserved book ready, loans due soon, unpaid fines) |
| `/profile` | `ProfileServlet` | all users | own details and password |
| `/catalog`, `/api/*` | `CatalogServlet`, `ApiServlet` | all users | interactive catalogue (JSON for search, suggestions, statistics) |
| `/books` | `BookServlet` | all users; changes by staff | list (50 per page), details, add, edit, delete (FR-07 – FR-14) |
| `/loans/borrow`, `/loans/renew`, `/loans/my`, `/loans/history` | `LoanServlet` | members | FR-15 – FR-20 |
| `/admin/returns` | `ReturnServlet` | staff | FR-18 |
| `/fines`, `/admin/fines` | `FineServlet` | members / staff | FR-21, FR-22 |
| `/reservations`, `/admin/reservations` | `ReservationServlet` | members / staff | FR-23, FR-24 |
| `/admin/reports` | `ReportServlet` | staff | FR-25 – FR-27 |
| `/admin/export` | `ExportServlet` | staff | books as CSV |
| `/admin/users` | `AdminUsersServlet` | admin | FR-06 |

All pages share one layout (`_top.jspf` / `_bottom.jspf`): side menu built from the role,
search box, light/dark theme, and a layout that works from 375 px (phone) upwards (NFR-05).

## 8. Modules and their interfaces

### 8.1 Modules

| # | Module | Member | Main classes |
|---|---|---|---|
| 1 | Users, login, roles | Badr | `AuthFilter`, `LoginServlet`, `LogoutServlet`, `RegisterServlet`, `AdminUsersServlet`, `ProfileServlet`, `SetupServlet`, `UserService`, `UserDao` |
| 2 | Books | Othman | `BookServlet`, `CatalogServlet`, `ApiServlet`, `ExportServlet`, `BookService`, `BookDao` |
| 3 | Borrowing and returning | Aymane | `LoanServlet`, `ReturnServlet`, `BorrowService`, `BorrowRecordDao` |
| 4 | Fines and reservations | Hamza | `FineServlet`, `ReservationServlet`, `FineService`, `ReservationService`, `LibraryPolicyHooks`, `FineDao`, `ReservationDao` |
| 5 | Reports and testing | Zakaria | `ReportServlet`, `ReportDao`, `tests/`, `src/test/` |

### 8.2 How modules depend on each other

```mermaid
flowchart LR
    U["1 Users<br/>(User, session)"] --> B["2 Books"]
    U --> L["3 Borrowing"]
    B --> L
    L -- "LoanPolicyHooks" --> P["4 Fines and reservations"]
    L --> R["5 Reports"]
    P --> R
```

Borrowing (3) needs answers from module 4 (unpaid fines? is the copy kept for another
member?) and must tell module 4 about events (late return → fine; book back → next
reservation). It does this only through the interface `LoanPolicyHooks`; `LibraryPolicyHooks`
implements it with `FineService` and `ReservationService`. Each module could therefore be
written and tested on its own branch.

## 9. Transactions and concurrency (NFR-06, NFR-09)

### 9.1 One transaction per action

| Action | Written in one transaction |
|---|---|
| Borrow | new loan + available copies − 1 (+ reservation FULFILLED if the copy was kept for this member) |
| Return | loan closed + copies + 1 + fine if late + next reservation READY (copy kept) |
| Renew | new due date + renew count |
| Edit / delete a book | book row, with the borrowed count read under the lock |
| Mark fine paid, reserve, cancel | one row, checked under the lock |

A loan is never recorded without the stock (NFR-06): if any step fails, the whole
transaction is rolled back.

### 9.2 Row locks and lock order

Two requests at the same moment must not take the same last copy, pass the borrowing limit or
lose a returned copy. The services lock the rows they change (`SELECT … FOR UPDATE` through
JPA `PESSIMISTIC_WRITE`) and **always in the same order: member → loan → book**, so two
transactions never wait for each other in a circle (no deadlock). The checks (limit, overdue,
unpaid fines, reservations, role, status) are made again **after** the locks, inside the
transaction.

This is tested: `BorrowPolicyRaceTest` and `BookEditRaceTest` (JUnit, using MySQL's lock tables
to prove the wait) and `tests/concurrency-test.sh` (simultaneous HTTP requests). Without the
locks these tests fail (see `docs/testing/test-report.md`).

## 10. Installation and configuration (NFR-08)

1. MySQL 8: `mysql -u root < database/library_db.sql`, then create a user for the application
   (for example `library_user`) with rights on `library_db`.
2. Build: `mvn package` → `target/library-management-jakarta-1.0.war`.
3. Tomcat 10.1 on Java 21: set the environment variables `DB_USER` and `DB_PASSWORD`, copy the
   WAR to `webapps/library.war`, start Tomcat.
4. First start: open `/library/setup` and choose the admin password (at least 8 characters).
   The page then answers 404. Log in as `admin` and add the librarians in **Users**.

When Tomcat stops or redeploys the application, `AppShutdown` closes the JPA factory and the
MySQL driver, so nothing keeps running in the server.

## 11. Non-functional requirements in the design

| ID | Design answer |
|---|---|
| NFR-01 Performance | indexes on the searched columns; the book list is paged (50 per page); the catalogue loads 24 books at a time. Measured with 10 000 books: every page under 0.2 s on the server |
| NFR-02 Security | PBKDF2 password hashes; JPA parameters everywhere (section 6) |
| NFR-03 Security | server-side checks in `AuthFilter` and in each servlet and service (section 5) |
| NFR-04 Usability | one layout, a clear message for every refused action, the same search box on every page |
| NFR-05 Compatibility | standard HTML/CSS, responsive layout from 375 px |
| NFR-06 Reliability | one transaction per action (9.1) |
| NFR-07 Maintainability | layers web / service / dao / model; `CODING_STANDARDS.md`; one module per member |
| NFR-08 Portability | one WAR; Tomcat 10.1, Java 21; configuration by environment variables |
| NFR-09 Data integrity | database CHECK constraints + row locks (9.2) |

## 12. Traceability

| Requirement | Designed in | Coded in |
|---|---|---|
| FR-01 register | 5, 6, 7 | `RegisterServlet`, `UserRules` |
| FR-02 log in / out | 6, 7 | `LoginServlet`, `LogoutServlet` |
| FR-03 hashed passwords | 6 | `PasswordUtil` |
| FR-04 three roles | 4.2, 5 | `User.ROLES`, `users.role` CHECK |
| FR-05 access by role | 5 | `AuthFilter`, servlets |
| FR-06 admin: add, edit, disable members | 5, 7 | `AdminUsersServlet`, `UserDao` |
| NFR-02, NFR-03 | 6 | see section 6 |
| NFR-06, NFR-09 | 9 | services, `library_db.sql` |
| NFR-07 | 3 | packages, `CODING_STANDARDS.md` |
