# Detailed Design – Module Specifications (v1.0)

> Owner: Member 3 – Aymane Aoulass (Detailed Designer)
> Status: **v1.0** – checked against the Requirements Document v1.0 (Member 2), the business
> rules in [01-business-rules.md](01-business-rules.md) and the code of the integrated website.
> Table and column names are those of `database/library_db.sql`.

For every operation this document gives: **who** can run it, the **inputs**,
the **checks** (business rules), the **result** (what changes in the database
and what the user sees), and the **errors**. Developers implement exactly these
operations; the tester (Member 5) writes one test case per check and per error.

Common conventions:
- Every operation except *Register* and *Login* requires a logged-in user
  (session attribute `currentUser`). Otherwise → redirect to `/login`.
- `/admin/*` operations require role `LIBRARIAN`. Otherwise → HTTP 403 page.
- Dates use the server date (`LocalDate.now()`).
- Error messages are shown at the top of the same page in a red box; success
  messages in a green box.

---

## Module 1 – Members, Login & Roles (Member 1 – Badr, `feature/members`)

### M1.1 Register
| | |
|---|---|
| Who | Visitor (not logged in) |
| Inputs | `username`, `fullName`, `email`, `password`, `confirmPassword`, `role` (STUDENT / TEACHER) |
| Checks | All fields required · `username` and `email` unique · valid email format · password ≥ 8 characters · `password = confirmPassword` · role cannot be LIBRARIAN (librarians are created by an admin) |
| Result | New row in `users` with `password_hash` (never the plain password), `active = true` → redirect to `/login` with "Account created" |
| Errors | "Username already taken" · "Email already used" · "Passwords do not match" · "Password too short" |

### M1.2 Login / Logout
| | |
|---|---|
| Who | Visitor |
| Inputs | `username`, `password` |
| Checks | User exists · password matches hash · account `status = 'ACTIVE'` |
| Result | Session attribute `currentUser` set → redirect to `/dashboard.jsp`. Logout invalidates the session → `/login` |
| Errors | "Wrong username or password" (same message for both cases) · "Account disabled, contact the library" |

### M1.3 Manage members (Librarian)
| | |
|---|---|
| Inputs | Search text · member id · edited fields (`fullName`, `email`, `role`) · action enable/disable |
| Checks | A librarian cannot disable their own account |
| Result | `users` row updated. A disabled member cannot log in or borrow (BR-06) |

---

## Module 2 – Book Management (Member 2 – Othman, `feature/books`)

### M2.1 Search and view books
| | |
|---|---|
| Who | Any logged-in user |
| Inputs | Optional `q` (title or author, partial match), optional `category`, page number |
| Result | Paged list (20 per page): title, author, category, `available_copies / total_copies`. Details page adds ISBN and the Borrow / Reserve button |
| Errors | None – empty result shows "No book found" |

### M2.2 Add / edit / delete a book (Librarian)
| | |
|---|---|
| Inputs | `title`, `author`, `isbn`, `category`, `totalCopies` |
| Checks | All fields required · ISBN unique · `totalCopies ≥ 1` · on edit, `totalCopies` cannot go below the number of copies currently borrowed · a book with active loans cannot be deleted |
| Result | Insert/update/delete in `books`. On add, `available_copies = total_copies`. On edit, `available_copies` changes by the same difference as `total_copies` |
| Errors | "ISBN already exists" · "Cannot reduce copies below borrowed copies" · "Book has active loans" |

---

## Module 3 – Borrowing & Returning (Member 3 – Aymane, `feature/borrowing`)

### M3.1 Borrow a book
| | |
|---|---|
| Who | STUDENT, TEACHER |
| Inputs | `bookId` (from the book details page) |
| Checks (in this order) | 1. Account active, `status = 'ACTIVE'` (BR-06) · 2. No unpaid fine (BR-04) · 3. No overdue loan (BR-05) · 4. Active loans < limit: 3 Student / 5 Teacher (BR-02) · 5. Member does not already have this book (BR-07) · 6. `available_copies > 0` (BR-01) · 7. If an active reservation exists for this book, it must belong to this member (BR-09) |
| Result | **In one transaction:** insert `borrow_records` (`borrow_date = today`, `due_date = today + 14 / 30 days`, `renew_count = 0`, `status = ACTIVE`) · `books.available_copies − 1` · if the member had a reservation for this book → reservation `status = FULFILLED`. Redirect to `/loans/my` with "Borrowed. Due date: dd/MM/yyyy" |
| Errors | "Your account is disabled" · "You have unpaid fines" · "Return your overdue book first" · "Borrowing limit reached (3)" · "You already borrowed this book" · "No copy available – you can reserve it" · "This copy is reserved for another member" |

### M3.2 Return a book (Librarian)
| | |
|---|---|
| Who | LIBRARIAN, ADMIN |
| Inputs | `loanId` (chosen from the member's active loans) |
| Checks | Loan exists and `status` is ACTIVE or OVERDUE |
| Result | **In one transaction** (locks: member, loan, book): `return_date = today` · `status = RETURNED` (on time) or `RETURNED_LATE` · `books.available_copies + 1` · if late → **M4.1 Create fine** · if the book has a waiting reservation → **M4.4** sets it READY and keeps the copy. Everything is committed together or not at all |
| Errors | "Loan already returned" |

### M3.3 Renew a loan
| | |
|---|---|
| Who | STUDENT, TEACHER (owner of the loan) |
| Inputs | `loanId` |
| Checks | Loan belongs to the member · `status = ACTIVE` and `due_date ≥ today` (RN-04) · `renew_count < 1` (RN-02) · no unpaid fine (RN-04) · no waiting reservation by another member (RN-04) |
| Result | `due_date = due_date + loan period` · `renew_count + 1` → "Renewed. New due date: dd/MM/yyyy" |
| Errors | "Loan is overdue" · "Already renewed" · "You have unpaid fines" · "Book reserved by another member" |

### M3.4 My loans / Borrow history
| | |
|---|---|
| Who | STUDENT, TEACHER (own data only) |
| Inputs | None (a date filter for the history is a possible extension) |
| Result | *My loans*: loans with status ACTIVE or OVERDUE, with a Renew button when M3.3 is allowed. *History*: RETURNED and RETURNED_LATE loans with return date and days late (the fine amount comes with Member 4) |

### M3.5 Mark overdue loans
| | |
|---|---|
| Who | System (runs each time a loan list is opened; no scheduled job is needed) |
| Result | Every loan with `status = ACTIVE` and `due_date < today` → `status = OVERDUE` |

---

## Module 4 – Fines & Reservations (Member 4 – Hamza, `feature/fines`)

### M4.1 Create fine (called by M3.2)
| | |
|---|---|
| Inputs | the returned loan, `daysLate = return_date − due_date` (> 0) |
| Result | Insert `fines` (`user_id`, `borrow_record_id`, `days_late`, `amount = daysLate × 10 RMB`, `paid = false`, `created_at`) in the **same transaction** as the return (FN-01, FN-02, FR-21). One fine per loan (`borrow_record_id` UNIQUE) |
| Code | `FineService.createForLateLoan`, called through `LoanPolicyHooks.onLateReturn` |

### M4.2 View fines
| | |
|---|---|
| Who | Member: own fines (`/fines`) · Staff: all fines (`/admin/fines`), unpaid only by default, search by member |
| Result | List: member, book, days late, amount, paid / unpaid, dates; member page shows the unpaid total and the rule (10 RMB per late day). The dashboard warns a member with unpaid fines |

### M4.3 Mark fine as paid (Librarian or Admin)
| | |
|---|---|
| Inputs | `fineId` |
| Checks | Fine exists and is unpaid (checked on the locked row) (FN-03) |
| Result | `paid = true`, `paid_at = today`. The member can borrow and renew again when no other fine is unpaid (BR-04, RN-04) |
| Errors | "Fine not found." · "This fine is already paid." |

### M4.4 Reserve a book, queue and notification
| | |
|---|---|
| Who | STUDENT, TEACHER |
| Inputs | `bookId` (Reserve button on the book's page or in the catalogue) |
| Checks | `available_copies = 0` (RS-01) · no open reservation of this member for this book · member does not already borrow it |
| Result | Insert `reservations` (`status = WAITING`, `created_at`). Members are served in order of creation (RS-02); "My reservations" shows the position in the queue |
| When a copy is returned (M3.2) | in the same transaction, the oldest WAITING reservation → `READY`, `notified_at = today`, `expires_at = today + 3 days`; the copy is **kept** for that member: others cannot borrow it (BR-09) and the loan cannot be renewed (RN-04) |
| Notification (FR-24) | the member's dashboard shows "*title* is back and kept for you until *date* – Borrow it now" |
| Borrowing the kept copy | reservation → `FULFILLED` in the borrow transaction |
| After `expires_at` | `READY` → `EXPIRED`, the copy goes to the next member in the queue (RS-03) |
| Errors | "A copy is available – you can borrow it now." · "You already reserved this book." |

### M4.5 Cancel a reservation
| | |
|---|---|
| Who | the member who made it |
| Result | `status = CANCELLED`. If it was `READY`, the kept copy goes to the next member in the queue, or back to the shelf |

### M4.6 Open reservations (Librarian or Admin)
| | |
|---|---|
| Result | `/admin/reservations`: every WAITING or READY reservation with member, book, dates and status |

### M4.7 Due-date reminders
| | |
|---|---|
| Who | STUDENT, TEACHER (dashboard) |
| Result | For each open loan due today or within 2 days: "*title* is due today / tomorrow / in 2 days". For each late loan: "*title* is N day(s) late: return it today (10 RMB per late day)". (Survey Q4: 30% of respondents forget the return date.) |

---

## Module 5 – Reports & Statistics (Member 5 – Zakaria, `feature/reports`)

| Report | Output |
|---|---|
| R1 Most borrowed books (FR-25) | Top 5: title, author, number of loans |
| R2 Most active members (FR-25) | Top 5: member, role, number of loans |
| R3 Overdue loans (FR-26) | Member, book, due date, days late |
| R4 Monthly statistics (FR-27) | Last 12 months: loans and returns per month, as a bar chart |
| Totals | open loans, overdue loans, unpaid and paid fines (RMB), open reservations, active members |

Who: LIBRARIAN and ADMIN (`/admin/reports`). Reports only read data; they never change the
database. The page can be printed (menus are hidden when printing).

---

## Dependencies between modules

```mermaid
flowchart LR
    M1[M1 Members & Login] --> M3[M3 Borrow & Return]
    M2[M2 Books] --> M3
    M3 -->|late return| M4F[M4 Fines]
    M3 -->|copy returned| M4R[M4 Reservations]
    M4F -->|unpaid fine blocks| M3
    M3 --> M5[M5 Reports]
    M4F --> M5
```

- **M3 needs** from M1: the logged-in `User` and its role; from M2: `Book` with
  `available_copies`.
- **M3 talks to** M4 only through the interface `LoanPolicyHooks`: unpaid fines? copy kept
  for another member? late return → `FineService.createForLateLoan`; copy returned →
  `ReservationService.onBookReturned`. `LibraryPolicyHooks` implements it. The checks also run
  inside the borrow transaction, with the `EntityManager` of that transaction.

---

## Traceability to the Requirements Document (Member 2, v1.0)

The Requirements Document assigns **FR-15 to FR-20** to the detailed design
(Member 3). Each one is covered as follows:

| Requirement | Priority | Covered by | Implemented in |
|---|---|---|---|
| FR-15 Borrow if at least one copy is available | High | M3.1, BR-01 | `BorrowService.borrow` |
| FR-16 Refuse a loan when the borrowing limit is reached | High | M3.1, BR-02 (3 student / 5 teacher) | `BorrowService.checkCanBorrow` |
| FR-17 Record borrow date and due date | High | M3.1, BR-03 (14 / 30 days) | `BorrowRecord.borrowDate`, `dueDate` |
| FR-18 Librarian records a return; available copies +1 | High | M3.2, RT-01, RT-02 | `BorrowService.returnLoan`, `/admin/returns` |
| FR-19 Renew a loan if not reserved by someone else | Medium | M3.3, RN-01 to RN-04 | `BorrowService.renew`, `/loans/my` |
| FR-20 Member sees borrowing history | Medium | M3.4 | `/loans/history` |
| NFR-06 A loan is never recorded without updating the stock | – | M3.1, M3.2 (one transaction) | `BorrowService.inTransaction` |
| NFR-09 Available copies never negative or above total | – | BR-01, RT-02 (row lock) | `BorrowService`, `chk_available` |

All values are confirmed by the Requirements Document (section 6 and FR-21):
3 books for students and 5 for teachers, 14-day and 30-day loans, one renewal
per loan, and a fine of 10 RMB per overdue day.
