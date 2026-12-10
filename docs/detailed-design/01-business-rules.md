# Detailed Design – Business Rules (v1.0)

> Owner: Member 3 – Aymane Aoulass (Detailed Designer)
> Status: **v1.0** – every rule below is enforced by the code of the integrated website and
> checked by at least one test (see `docs/testing/test-plan.md`, section 7).
> Values come from the Requirements Document v1.0 (Member 2), sections 5 and 6.

This document lists the rules the system must enforce. Every coding module
(members, books, borrowing, fines, reports) follows these rules, and the tester
(Member 5) uses them to write test cases. Each rule is checked on the server, inside the
transaction that changes the data; the database repeats the most important ones
(`UNIQUE`, `CHECK`, foreign keys in `database/library_db.sql`).

---

## 1. Actors and roles

| Role | Can borrow | Main actions |
|---|---|---|
| **Student** | Yes | Register, search books, borrow, renew, reserve, see own loans, history and fines |
| **Teacher** | Yes | Same as Student, with higher limits (account created by the admin) |
| **Librarian** | No (manager) | Manage books, record returns, mark fines as paid, see reservations and reports |
| **Admin** | No (manager) | Same as Librarian + manage user accounts |

## 2. Account rules (module: Users – Member 1)

| ID | Rule | Value |
|---|---|---|
| AC-01 | Self-registration always creates a **STUDENT** account. Teachers, librarians and admins are created by the admin. | – |
| AC-02 | Username: letters, digits, `.` `_` `-`; unique. | 3 – 30 characters |
| AC-03 | Password length (register, admin, profile, setup). | at least **8** characters |
| AC-04 | Full name required; email optional but valid (`name@domain.tld`). | name 2 – 100, email ≤ 100 characters |
| AC-05 | Wrong passwords: after 5 failures for one username from one address, that pair is locked; old failures are forgotten. | **5** tries → **5 minutes** |
| AC-06 | A **disabled** account cannot log in; if it is logged in, it is logged out at its next request. A role change applies at the next request. | – |
| AC-07 | The admin cannot change the role or status of **his own** account (no admin can lock himself out). | – |
| AC-08 | The admin password is chosen **once** on `/setup` at first start; no default password exists. | – |

## 3. Book rules (module: Books – Member 2; Requirements Document, section 5)

| ID | Rule | Value |
|---|---|---|
| BK-01 | The ISBN of a book is **unique** (FR-14). | – |
| BK-02 | `total_copies ≥ 0` and `0 ≤ available_copies ≤ total_copies` (NFR-09). | at most **1000** copies per title |
| BK-03 | When a book is added, `available_copies = total_copies`. | – |
| BK-04 | Editing the number of copies keeps the borrowed copies: total cannot go below the copies currently borrowed. | – |
| BK-05 | A book **cannot be deleted** while a copy is borrowed, nor when it has loan or reservation history (set its copies to 0 instead). | – |
| BK-06 | Only **LIBRARIAN or ADMIN** can add, edit or delete books. Everyone logged in can list, search and see details. | – |
| BK-07 | Text limits (the column sizes). | title 200, author 150, ISBN 20, category 80 |

## 4. Borrowing rules (module: Borrow & Return – Member 3)

| ID | Rule | Value |
|---|---|---|
| BR-01 | A member can borrow a book only if at least **one copy is available** (`available_copies > 0`). | – |
| BR-02 | Maximum number of books borrowed at the same time. | Student **3**, Teacher **5** |
| BR-03 | Loan period (due date = borrow date + period). | Student **14 days**, Teacher **30 days** |
| BR-04 | A member with **unpaid fines** cannot borrow or renew. | Blocked if any unpaid fine |
| BR-05 | A member with an **overdue loan** cannot borrow a new book until it is returned. | Blocked |
| BR-06 | A **disabled** account cannot borrow, renew or reserve. | – |
| BR-07 | A member cannot borrow **two copies of the same book** at the same time. | – |
| BR-08 | Borrowing a book **decreases** `available_copies` by 1, in the same transaction as the loan (NFR-06). | – |
| BR-09 | A copy kept for a member (reservation READY) can be borrowed **only by that member**. | while the reservation is READY |
| BR-10 | Only STUDENT and TEACHER can borrow; staff manage. | – |

## 5. Returning rules

| ID | Rule | Value |
|---|---|---|
| RT-01 | A return is recorded by the **librarian or admin** (not by the member). | – |
| RT-02 | Returning a book **increases** `available_copies` by 1 and sets `return_date`. | – |
| RT-03 | If `return_date > due_date`, a **fine** is created automatically, in the same transaction (section 7). | – |
| RT-04 | If the book has a waiting reservation, the returned copy is **kept** for the first member in the queue and that member is notified (section 8). | – |

## 6. Renewal rules

| ID | Rule | Value |
|---|---|---|
| RN-01 | A loan can be renewed **online** by the member. | – |
| RN-02 | Maximum number of renewals per loan. | **1** renewal |
| RN-03 | Renewal extends the due date by one loan period (BR-03). | – |
| RN-04 | A loan **cannot be renewed** if it is overdue, if the member has unpaid fines, or if another member reserved the book. | – |

## 7. Fine rules (module: Fines & Reservations – Member 4)

| ID | Rule | Value (final) |
|---|---|---|
| FN-01 | Fine per late day. | **10 RMB / day** (FR-21) |
| FN-02 | Maximum fine per loan. | No maximum (none in the Requirements Document) |
| FN-03 | Only staff (**LIBRARIAN** or **ADMIN**) can mark a fine as **paid**. | – |
| FN-04 | One fine per late loan; a paid fine cannot be paid again. | – |

> **Decided (10/12/2026):** FN-01/FN-02 follow the Requirements Document (FR-21: 10 RMB per
> overdue day, no maximum). An earlier draft of this design proposed 1 MAD per day with a 50 MAD
> maximum; that proposal is dropped (decision D-01 in `docs/decisions.md`).

## 8. Reservation and reminder rules (module: Fines & Reservations – Member 4)

| ID | Rule | Value |
|---|---|---|
| RS-01 | A member can reserve a book only when **no copy is available**, and not a book he already borrows or already reserved. | – |
| RS-02 | Reservations are served in **order of creation** (first come, first served); the member sees his position in the queue. | – |
| RS-03 | When a copy comes back, the first member's reservation becomes READY and the copy is kept for him; if he does not borrow it in time, the reservation expires and the copy goes to the next member. | **3 days** |
| RS-04 | A member can cancel his reservation; if it was READY, the kept copy goes to the next member (or back to the shelf). | – |
| RM-01 | The member's dashboard reminds him of loans due soon, and of late loans with the fine per day. | due within **2 days** |

Reservation statuses:

```
WAITING ──(copy returned, first in queue)──▶ READY ──(member borrows)──▶ FULFILLED
   │                                           │
   └──(member cancels)──▶ CANCELLED ◀──────────┤
                                               └──(3 days pass)──▶ EXPIRED
```

## 9. Loan statuses

```
ACTIVE ──(return on time)──────────▶ RETURNED
   │
   ├──(due date passes)──▶ OVERDUE ──(return)──▶ RETURNED_LATE (+ fine)
   │
   └──(renew)──▶ ACTIVE (new due date, renew_count + 1)
```

Loans past their due date are marked OVERDUE when the member's or the staff's loan pages
and the reports are opened.

---

## 10. Decisions confirmed by the team

The Requirements Document (v1.0, section 6) confirms the values used in this design:

| Question | Answer | Source |
|---|---|---|
| Borrowing limit (BR-02) | 3 books for students, 5 for teachers | Requirements Document, section 6 |
| Loan period (BR-03) | 14 days for students, 30 days for teachers | Requirements Document, section 6 |
| Renewals per loan (RN-02) | 1 | Requirements Document, section 6 / FR-19 |
| Who records a return (RT-01) | The librarian (or the admin) | FR-18 |
| Fine (FN-01, FN-02) | 10 RMB per overdue day, no maximum | FR-21; team decision D-01, 10/12/2026 |
| Reservation hold (RS-03) | 3 days | team decision (no value in the Requirements Document) |
| Tables and columns | as in `database/library_db.sql` | System design, section 4 |

Notifications are shown on the member's dashboard and on "My reservations"; the system sends
no email.
