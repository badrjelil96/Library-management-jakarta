# Detailed Design – Business Rules (DRAFT v0.2)

> Owner: Member 3 – Aymane Aoulass (Detailed Designer)
> Status: **Draft v0.2** – values are **proposed defaults** used by the design;
> the team can change them (see section 8)
> (requirements from Member 2, database from Member 1).
>
> **Not enforced by the code yet:** BR-04, BR-09, RT-03, RT-04 and the
> fine/reservation parts of RN-04 are called through `LoanPolicyHooks` but do
> nothing until Member 4 implements it. BR-06 uses `users.status = 'ACTIVE'`
> from Member 1's login module.

This document lists the rules the system must enforce. Every coding module
(members, books, borrowing, fines, reports) follows these rules, and the tester
(Member 5) uses them to write test cases.

---

## 1. Actors and roles

| Role | Can borrow | Main actions |
|---|---|---|
| **Student** | Yes | Search books, borrow, return, renew, reserve, see own history and fines |
| **Teacher** | Yes | Same as Student, with higher limits |
| **Librarian / Admin** | No (manager) | Manage books and members, record returns, mark fines as paid, view reports |

---

## 2. Borrowing rules (module: Borrow & Return – Member 3)

| ID | Rule | Proposed value |
|---|---|---|
| BR-01 | A member can borrow a book only if at least **one copy is available** (`available_copies > 0`). | – |
| BR-02 | Maximum number of books borrowed at the same time. | Student **3**, Teacher **5** |
| BR-03 | Loan period (due date = borrow date + period). | Student **14 days**, Teacher **30 days** |
| BR-04 | A member with **unpaid fines** cannot borrow or renew. | Blocked if any unpaid fine |
| BR-05 | A member with an **overdue loan** cannot borrow a new book until it is returned. | Blocked |
| BR-06 | A **disabled** account cannot borrow, renew or reserve. | – |
| BR-07 | A member cannot borrow **two copies of the same book** at the same time. | – |
| BR-08 | Borrowing a book **decreases** `available_copies` by 1. | – |
| BR-09 | If the book has an active reservation by **another** member, only that member can borrow the returned copy (while the reservation is valid). | – |

## 3. Returning rules

| ID | Rule | Proposed value |
|---|---|---|
| RT-01 | A return is recorded by the **librarian** (not by the member). | Librarian only |
| RT-02 | Returning a book **increases** `available_copies` by 1 and sets `return_date`. | – |
| RT-03 | If `return_date > due_date`, a **fine** is created automatically (see section 5). | – |
| RT-04 | If the book has a waiting reservation, the first member in the queue is **notified** (module: Fines & Reservations – Member 4). | – |

## 4. Renewal rules

| ID | Rule | Proposed value |
|---|---|---|
| RN-01 | A loan can be renewed **online** by the member before the due date. | – |
| RN-02 | Maximum number of renewals per loan. | **1** renewal |
| RN-03 | Renewal extends the due date by one loan period (BR-03). | – |
| RN-04 | A loan **cannot be renewed** if it is overdue, if the member has unpaid fines, or if another member reserved the book. | – |

## 5. Fine rules (module: Fines & Reservations – Member 4)

| ID | Rule | Proposed value |
|---|---|---|
| FN-01 | Fine per late day. | **1 MAD / day** |
| FN-02 | Maximum fine per loan. | **50 MAD** per loan |
| FN-03 | Only the librarian can mark a fine as **paid**. | – |

## 6. Reservation rules (module: Fines & Reservations – Member 4)

| ID | Rule | Proposed value |
|---|---|---|
| RS-01 | A member can reserve a book only when **no copy is available**. | – |
| RS-02 | Reservations are served in **order of creation** (first come, first served). | – |
| RS-03 | After notification, the member has a limited time to borrow the book, then the reservation expires. | **3 days** |

## 7. Loan statuses

```
ACTIVE ──(return on time)──────────▶ RETURNED
   │
   ├──(due date passes)──▶ OVERDUE ──(return)──▶ RETURNED_LATE (+ fine)
   │
   └──(renew)──▶ ACTIVE (new due date, renew_count + 1)
```

---

## 8. Open questions for the team

These answers are needed before the detailed design can be finalized.

**For Member 2 (Requirements) – Othman**
1. Limits: the Requirements Document (section 6) **suggests** 3 / 5 books; the team must still confirm (BR-02).
2. Loan period: it suggests 14 days and says teachers get longer (1.3) without a number; is 30 days right (BR-03)? How many renewals (RN-02)?
3. Answered by FR-18: the librarian records the return (RT-01).

**For Member 1 (System design / database) – Badr**
4. Answered by `database/books.sql` (Member 2): one row per title with counters.
5. Which columns will `borrow_records` have? Proposal:
   `id, user_id, book_id, borrow_date, due_date, return_date, renew_count, status`.
6. `database/library_db.sql` is still empty – when will the first version be pushed?

**For Member 4 (Fines & Reservations) – Hamza**
7. Fine amount per day and maximum (FN-01, FN-02)?
8. How will "notify when the book returns" work: message on the user's dashboard, or email?

**For everyone**
9. Is a member with unpaid fines fully blocked (BR-04), or only above a certain amount?
