# System Design – University Library Management System

Covers FR-01 to FR-06, NFR-02, NFR-03, NFR-06 and NFR-07 of the Requirements Document.
The detailed rules of each module are in [detailed-design/](detailed-design/).

## 1. Architecture

Layered web application (NFR-07), one WAR deployed on Tomcat 10.1 (NFR-08):

```
Browser (HTML/CSS/JS, responsive)
   │  HTTP
   ▼
AuthFilter ── checks login and role for every request (NFR-03, FR-05)
   │
web/       Servlets: read the request, call a service, forward to a JSP
   │
service/   Business rules and transactions (BorrowService, FineService,
   │       ReservationService, UserService, BookService)
dao/       Database access with JPA queries and parameters (NFR-02: no SQL injection)
   │
model/     JPA entities ── Hibernate 6 ── MySQL 8 (InnoDB, transactions, NFR-06)
```

- One `EntityManagerFactory` for the whole application (`util/JPAUtil`); database user and
  password come from the environment variables `DB_USER` / `DB_PASSWORD`.
- Changes that touch several rows (a loan and the book stock, a return, a reservation queue)
  run in one transaction with row locks, so two requests at the same moment cannot take the
  same last copy or go past the borrowing limit (NFR-06, NFR-09).
- JSP pages live in `WEB-INF/views` (not reachable directly) and share one layout
  (`_top.jspf` / `_bottom.jspf`). All text from users is escaped (`<c:out>`).

## 2. Database

Script: [`database/library_db.sql`](../database/library_db.sql)

```
users 1───* borrow_records *───1 books
  │              │                 │
  │              1                 │
  │              │                 │
  1───* fines ───┘ (one per late loan)
  │
  1───* reservations *─────────────1
```

| Table | Main columns | Notes |
|---|---|---|
| `users` | id, username (unique), password_hash, full_name, email, role, status | role: STUDENT, TEACHER, LIBRARIAN, ADMIN · status: ACTIVE, DISABLED |
| `books` | id, title, author, isbn (unique), category, total_copies, available_copies | CHECK 0 ≤ available ≤ total |
| `borrow_records` | id, user_id, book_id, borrow_date, due_date, return_date, renew_count, status | status: ACTIVE, OVERDUE, RETURNED, RETURNED_LATE |
| `fines` | id, user_id, borrow_record_id (unique), days_late, amount, paid, created_at, paid_at | amount = days late × 10 RMB |
| `reservations` | id, user_id, book_id, created_at, status, notified_at, expires_at | status: WAITING, READY, FULFILLED, CANCELLED, EXPIRED |

## 3. Roles and access (FR-04, FR-05)

| Page / action | Student | Teacher | Librarian | Admin |
|---|:-:|:-:|:-:|:-:|
| Log in, dashboard, profile, change password | ✔ | ✔ | ✔ | ✔ |
| Register (`/register`) | ✔ (new students) | – | – | – |
| Catalogue: list, search, details | ✔ | ✔ | ✔ | ✔ |
| Add / edit / delete books | – | – | ✔ | ✔ |
| Borrow, renew, my loans, history | ✔ (3 books, 14 days) | ✔ (5 books, 30 days) | – | – |
| Reserve, my reservations, my fines | ✔ | ✔ | – | – |
| Record returns, fines (mark paid), reservations, reports | – | – | ✔ | ✔ |
| Members (`/admin/users`) | – | – | – | ✔ |

The check is done on the server: `AuthFilter` for login and `/admin/*`, and each servlet for its
own role rule. Hidden buttons in the pages are only for comfort.

## 4. Login and accounts (FR-01 to FR-03, FR-06)

- Passwords are stored as PBKDF2-HMAC-SHA256 hashes with a random salt (65 536 iterations)
  – `util/PasswordUtil` (FR-03, NFR-02).
- After login the session id is renewed (protection against session fixation) and the user is
  stored in the session under `CurrentUser.SESSION_KEY`.
- A disabled account cannot log in; if it is disabled while logged in, borrowing and renewing
  are refused because the status is read again from the database.
- First start: `library_db.sql` creates the `admin` account without a usable password
  (`CHANGE_ME`). `/setup` lets the installer choose it once, then answers 404.
- The admin adds, edits, disables members and resets passwords in **Members**; an admin cannot
  disable his own account or remove his own admin role.

## 5. Modules

| Module | Member | Main classes | Pages |
|---|---|---|---|
| 1 Members, login, roles | Badr | `AuthFilter`, `LoginServlet`, `RegisterServlet`, `AdminUsersServlet`, `SetupServlet` (+ `UserService`), `ProfileServlet`, `UserDao` | /login, /register, /setup, /dashboard, /profile, /admin/users |
| 2 Books | Othman | `BookService`, `BookDao`, `BookServlet` | /books |
| 3 Borrowing and returning | Aymane | `BorrowService`, `BorrowRecordDao`, `LoanServlet`, `ReturnServlet` | /loans/*, /admin/returns |
| 4 Fines and reservations | Hamza | `FineService`, `ReservationService`, `LibraryPolicyHooks` | /fines, /reservations, /admin/fines, /admin/reservations |
| 5 Reports and testing | Zakaria | `ReportDao`, `ReportServlet`, `tests/e2e-test.sh` | /admin/reports |

Module 3 talks to module 4 only through the interface `LoanPolicyHooks`
(unpaid fines? book kept for someone else? late return → fine, return → next reservation).
