# Detailed Design – Pages and Navigation (DRAFT v0.1)

> Owner: Member 3 – Aymane Aoulass (Detailed Designer)
> Status: **Draft** – page sketches for review by the team.
> Each page lists its URL (Servlet mapping), the JSP that renders it, who can
> open it, and the module that owns it.

---

## 1. Navigation map

```mermaid
flowchart TD
    Login["Login /login"] -->|student / teacher| Home["Member dashboard /home"]
    Login -->|librarian| Admin["Librarian dashboard /admin"]
    Register["Register /register"] --> Login

    Home --> Catalog["Book catalog /books"]
    Catalog --> Detail["Book details /books?action=view"]
    Detail -->|copy available| Borrow["Confirm borrow /loans/borrow"]
    Detail -->|no copy| Reserve["Reserve /reservations/new"]
    Home --> MyLoans["My loans /loans/my"]
    MyLoans -->|renew| Renew["/loans/renew"]
    Home --> History["Borrow history /loans/history"]
    Home --> MyFines["My fines /fines/my"]

    Admin --> ManageBooks["Manage books /admin/books"]
    Admin --> ManageMembers["Manage members /admin/members"]
    Admin --> Returns["Record a return /admin/returns"]
    Admin --> Overdue["Overdue loans /admin/loans/overdue"]
    Admin --> Fines["Fines /admin/fines"]
    Admin --> Reports["Reports /admin/reports"]
```

Every page shows a top menu with the user's name, role and a **Logout** link.
Pages under `/admin/*` are only accessible to the Librarian role; other pages
require a logged-in user (checked by an authentication filter).

---

## 2. Page list

| # | Page | URL | JSP | Who | Module (owner) |
|---|---|---|---|---|---|
| P1 | Login | `/login` | `login.jsp` | Everyone | Members (M1) |
| P2 | Register | `/register` | `register.jsp` | Everyone | Members (M1) |
| P3 | Member dashboard | `/home` | `home.jsp` | Student, Teacher | Members (M1) |
| P4 | Book catalog | `/books` | `books/list.jsp` | All logged in | Books (M2) |
| P5 | Book details | `/books?action=view&id=` | `books/details.jsp` | All logged in | Books (M2) |
| P6 | Confirm borrow | `/loans/borrow` | `loans/borrow.jsp` | Student, Teacher | **Borrowing (M3)** |
| P7 | My loans | `/loans/my` | `loans/my-loans.jsp` | Student, Teacher | **Borrowing (M3)** |
| P8 | Borrow history | `/loans/history` | `loans/history.jsp` | Student, Teacher | **Borrowing (M3)** |
| P9 | Record a return | `/admin/returns` | `loans/returns.jsp` | Librarian | **Borrowing (M3)** |
| P10 | Reserve a book | `/reservations/new` | `reservations/new.jsp` | Student, Teacher | Reservations (M4) |
| P11 | My fines | `/fines/my` | `fines/my-fines.jsp` | Student, Teacher | Fines (M4) |
| P12 | Librarian dashboard | `/admin` | `admin/dashboard.jsp` | Librarian | Members (M1) |
| P13 | Manage books | `/admin/books` | `admin/books.jsp` | Librarian | Books (M2) |
| P14 | Manage members | `/admin/members` | `admin/members.jsp` | Librarian | Members (M1) |
| P15 | Fines | `/admin/fines` | `admin/fines.jsp` | Librarian | Fines (M4) |
| P16 | Reports | `/admin/reports` | `admin/reports.jsp` | Librarian | Reports (M5) |
| P17 | Overdue loans | `/admin/loans/overdue` | `admin/overdue.jsp` | Librarian | Reports (M5) |

---

## 3. Sketches of the Borrow & Return pages (Member 3)

### P5 → P6 Book details and Confirm borrow

```
┌──────────────────────────────────────────────────────────────┐
│ Library System        Catalog | My loans | Fines   Ayman ▾   │
├──────────────────────────────────────────────────────────────┤
│  Clean Code                                                  │
│  Author: Robert C. Martin     ISBN: 978-0132350884           │
│  Category: Software engineering                              │
│  Copies: 2 available / 5 total                               │
│                                                              │
│  [ Borrow this book ]        (or [ Reserve ] if 0 available) │
└──────────────────────────────────────────────────────────────┘
            │ click Borrow
            ▼
┌──────────────────────────────────────────────────────────────┐
│  Confirm borrowing                                           │
│  Book:      Clean Code                                       │
│  Borrowed:  23/11/2026                                       │
│  Due date:  07/12/2026  (14 days)                            │
│  You have 1 of 3 books borrowed.                             │
│                                                              │
│  [ Confirm ]   [ Cancel ]                                    │
└──────────────────────────────────────────────────────────────┘
```

**Errors shown on this page** (from the business rules): no copy available
(BR-01), limit reached (BR-02), unpaid fines (BR-04), overdue loan (BR-05),
already borrowed this book (BR-07).

### P7 My loans

```
┌──────────────────────────────────────────────────────────────┐
│  My loans                                                    │
├───────────────┬────────────┬────────────┬─────────┬──────────┤
│ Book          │ Borrowed   │ Due date   │ Status  │ Action   │
├───────────────┼────────────┼────────────┼─────────┼──────────┤
│ Clean Code    │ 23/11/2026 │ 07/12/2026 │ ACTIVE  │ [Renew]  │
│ Java in Depth │ 01/11/2026 │ 15/11/2026 │ OVERDUE │ –        │
└───────────────┴────────────┴────────────┴─────────┴──────────┘
  Overdue loans are shown in red. Renew is hidden when renewal is
  not allowed (RN-02, RN-04).
```

### P8 Borrow history

Same table as P7, but lists all **returned** loans with the return date and
the days late. The fine amount is added with Member 4's module.

### P9 Record a return (Librarian)

```
┌──────────────────────────────────────────────────────────────┐
│  Record a return                                             │
│  Search member: [ username or name      ] [Search]           │
├───────────────┬───────────┬────────────┬─────────┬───────────┤
│ Book          │ Member    │ Due date   │ Late    │ Action    │
├───────────────┼───────────┼────────────┼─────────┼───────────┤
│ Java in Depth │ ayman     │ 15/11/2026 │ 8 days  │ [Return]  │
└───────────────┴───────────┴────────────┴─────────┴───────────┘
  After [Return]: "Book returned, late by 8 day(s)." Member 4's
  module then creates the fine. The book's available copies go up by 1.
```

---

## 4. Next steps

1. Team reviews the page list and the URLs (each owner checks their pages).
2. Once the database (Member 1) is pushed, the class diagrams and sequence
   diagrams (login, borrow, return, pay fine) are added in
   `03-class-diagrams.md` and `04-sequence-diagrams.md`.
