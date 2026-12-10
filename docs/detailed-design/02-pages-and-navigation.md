# Detailed Design – Pages and Navigation (v1.0)

> Owner: Member 3 – Aymane Aoulass (Detailed Designer)
> Status: **v1.0** – matches the pages of the integrated website. Each page lists its URL
> (servlet mapping), the JSP that renders it, who can open it, and the module that owns it.

---

## 1. Navigation map

```mermaid
flowchart TD
    Setup["First start /setup"] --> Login
    Register["Register /register"] -->|account created| Login["Login /login"]
    Login --> Dash["Dashboard /dashboard"]

    Dash --> Catalog["Catalogue /catalog"]
    Dash --> Books["Book list /books"]
    Catalog -->|book window| Detail["Book details /books?action=view"]
    Books --> Detail
    Detail -->|copy available| Borrow["Confirm borrow /loans/borrow"]
    Detail -->|no copy| Reserve["Reserve (POST /reservations)"]
    Borrow --> MyLoans["My loans /loans/my"]
    MyLoans -->|renew| Renew["POST /loans/renew"]
    Dash --> History["History /loans/history"]
    Dash --> MyRes["My reservations /reservations"]
    Dash --> MyFines["My fines /fines"]
    Dash --> Profile["Profile /profile"]

    Dash -->|staff| Returns["Returns /admin/returns"]
    Dash -->|staff| Manage["Manage books /books (add, edit, delete)"]
    Dash -->|staff| Fines["Fines /admin/fines"]
    Dash -->|staff| Res["Reservations /admin/reservations"]
    Dash -->|staff| Reports["Reports /admin/reports"]
    Dash -->|admin| Users["Users /admin/users"]
```

Every page after login shows the same layout: a side menu built from the role (members see
their library, staff see the staff pages, the admin also sees Users), a search box, the date,
a command palette (Ctrl+K), the light/dark switch, the user's name and role, and **Log out**.
On a small screen (800 px or less) the side menu opens with the ☰ button.

Access is checked on the server by `AuthFilter` (login, `/admin/*` for staff, `/admin/users`
for the admin) and by each servlet; the menu only hides what a role cannot use.

---

## 2. Page list

| # | Page | URL | JSP | Who | Module (owner) |
|---|---|---|---|---|---|
| P1 | Login | `/login` | `login.jsp` | Everyone | Users (M1) |
| P2 | Register | `/register` | `WEB-INF/views/register.jsp` | Visitors | Users (M1) |
| P3 | First start | `/setup` | `setup.jsp` | Only while no admin password exists, then 404 | Users (M1) |
| P4 | Dashboard | `/dashboard` | `dashboard.jsp` | All logged in | Users (M1) |
| P5 | Profile | `/profile` | `profile.jsp` | All logged in | Users (M1) |
| P6 | Log out | `/logout` (GET asks, POST logs out) | `logout.jsp` | All logged in | Users (M1) |
| P7 | User management | `/admin/users` | `users.jsp` | Admin | Users (M1) |
| P8 | Catalogue | `/catalog` (+ `/api/books`, `/api/suggest`) | `catalog.jsp` | All logged in | Books (M2) |
| P9 | Book list | `/books` | `books/list.jsp` | All logged in (staff: actions) | Books (M2) |
| P10 | Book details | `/books?action=view&id=` | `books/details.jsp` | All logged in | Books (M2) |
| P11 | Add / edit book | `/books?action=new`, `?action=edit&id=` | `books/form.jsp` | Librarian, Admin | Books (M2) |
| P12 | Confirm borrow | `/loans/borrow` | `loans/borrow.jsp` | Student, Teacher | Borrowing (M3) |
| P13 | My loans | `/loans/my` | `loans/my-loans.jsp` | Student, Teacher | Borrowing (M3) |
| P14 | Borrow history | `/loans/history` | `loans/history.jsp` | Student, Teacher | Borrowing (M3) |
| P15 | Record a return | `/admin/returns` | `loans/returns.jsp` | Librarian, Admin | Borrowing (M3) |
| P16 | My fines | `/fines` | `fines/my-fines.jsp` | Student, Teacher | Fines (M4) |
| P17 | Fines (staff) | `/admin/fines` | `fines/admin.jsp` | Librarian, Admin | Fines (M4) |
| P18 | My reservations | `/reservations` | `reservations/my-reservations.jsp` | Student, Teacher | Reservations (M4) |
| P19 | Reservations (staff) | `/admin/reservations` | `reservations/admin.jsp` | Librarian, Admin | Reservations (M4) |
| P20 | Reports | `/admin/reports` | `reports/reports.jsp` | Librarian, Admin | Reports (M5) |
| P21 | CSV export | `/admin/export` | – (file `books.csv`) | Librarian, Admin | Books (M2) |
| P22 | Error page | any 403 / 404 / 500 | `error.jsp` | – | shared |

All JSPs except `login.jsp` live in `WEB-INF/views/`, so they can only be reached through
their servlet. The old addresses `/index.jsp` and `/dashboard.jsp` only redirect to `/dashboard`.

---

## 3. What each role sees on the dashboard

| Role | Counters | Alerts | Quick actions |
|---|---|---|---|
| Student, Teacher | book titles, copies, borrowed now, usage gauge, books by category, most borrowed now, new arrivals | reserved book kept for you (with *Borrow it now*), loan due today / tomorrow / in 2 days, late loan with the fine per day, unpaid fines | Catalogue, Borrow, My loans, History, Reservations |
| Librarian, Admin | the same + number of members | – | Catalogue, Returns, Fines, Reports (+ Users for the admin) |

---

## 4. Borrow & Return pages (Member 3)

### P10 → P12 Book details and Confirm borrow

```
┌──────────────────────────────────────────────────────────────┐
│ ☰  Book details                         🔎 Search books…  🌓 │
├──────────────────────────────────────────────────────────────┤
│  Clean Code                                                  │
│  Author: Robert C. Martin     ISBN: 9780132350884            │
│  Category: Programming                                       │
│  Total copies 3 · Available 2 · Borrowed 1                   │
│                                                              │
│  [← Back to list]  [Borrow this book]                        │
│                    (or [No copy available – Reserve])        │
└──────────────────────────────────────────────────────────────┘
            │ click Borrow
            ▼
┌──────────────────────────────────────────────────────────────┐
│  Confirm borrowing                                           │
│  Book:      Clean Code                                       │
│  Due date:  24/12/2026  (14 days)                            │
│  Your loans: 1 of 3 books borrowed                           │
│                                                              │
│  [ Confirm ]   [ Cancel ]                                    │
└──────────────────────────────────────────────────────────────┘
```

**Errors shown on this page** (from the business rules): no copy available (BR-01), limit
reached (BR-02), unpaid fines (BR-04), overdue loan (BR-05), account disabled (BR-06), already
borrowed this book (BR-07), copy kept for another member (BR-09).

### P13 My loans

```
┌──────────────────────────────────────────────────────────────────────┐
│  1 of 3 books borrowed.                                              │
├───────────────┬────────────┬────────────┬─────────┬──────┬───────────┤
│ Book          │ Borrowed   │ Due date   │ Status  │ Ren. │ Action    │
├───────────────┼────────────┼────────────┼─────────┼──────┼───────────┤
│ Clean Code    │ 10/12/2026 │ 24/12/2026 │ ACTIVE  │ 0    │ [Renew]   │
│ Java in Depth │ 01/11/2026 │ 15/11/2026 │ OVERDUE │ 0    │ –         │
└───────────────┴────────────┴────────────┴─────────┴──────┴───────────┘
  Overdue loans are shown in red with the days late. Renew is shown only
  when renewal is allowed (RN-02, RN-04).
```

### P14 Borrow history

Same table as P13 for the **returned** loans, with the return date, the days late and the
status RETURNED or RETURNED_LATE.

### P15 Record a return (Librarian, Admin)

```
┌──────────────────────────────────────────────────────────────────┐
│  Search member: [ username or name      ] [Search]               │
├───────────────┬───────────┬────────────┬────────────┬────────────┤
│ Book          │ Member    │ Borrowed   │ Due date   │ Action     │
├───────────────┼───────────┼────────────┼────────────┼────────────┤
│ Java in Depth │ ayman     │ 01/11/2026 │ 15/11/2026 │ [Return]   │
└───────────────┴───────────┴────────────┴────────────┴────────────┘
  After [Return]: "Book returned, late by 8 day(s). Fine: 80.00 RMB." The
  fine is created and the next reservation becomes READY in the same
  transaction; the book's available copies go up by 1.
```

---

## 5. Messages

- Success messages are shown in a green box, refusals in a red box, reminders in a yellow
  box, at the top of the page.
- After a POST the servlet redirects (Post/Redirect/Get), so reloading the page never sends
  the form twice; the message is carried in the session once.
- Every form of a logged-in user carries the CSRF token; a form without it is refused (403).
