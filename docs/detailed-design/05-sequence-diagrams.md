# Detailed Design – Sequence Diagrams (v1.0)

> Owner: Member 3 – Aymane Aoulass (Detailed Designer)
> Status: **v1.0** – the key flows as the code runs them: **log in, borrow, return, renew,
> reserve, pay a fine**. Rule IDs (BR-xx, RT-xx, …) refer to [01-business-rules.md](01-business-rules.md).

Every request first passes `AuthFilter` (not repeated below): it reads the account again from
the database (a disabled account is logged out, a new role applies at once), checks the role
for `/admin/*`, and for a POST checks the CSRF token. Locks are always taken in the order
**member → loan → book**.

## 1. Log in (Member 1)

```mermaid
sequenceDiagram
    actor M as User
    participant S as LoginServlet
    participant D as UserDao
    participant P as PasswordUtil
    participant DB as MySQL

    M->>S: POST /login (username, password)
    alt 5 failures for this username from this address in the last 5 minutes (AC-05)
        S-->>M: login.jsp "Too many attempts. Try again in N min."
    else
        S->>D: findByUsername(username)
        D->>DB: SELECT … FROM users WHERE username = ?
        DB-->>D: user row (or none)
        S->>P: verify(password, password_hash)
        alt no user, wrong password or account DISABLED
            S->>S: count the failure (username + address)
            S-->>M: login.jsp "Wrong username or password"
        else OK
            S->>S: new session id (if a session exists), store the User in the session
            S-->>M: redirect /dashboard
        end
    end
```

## 2. Borrow a book (Member 3)

```mermaid
sequenceDiagram
    actor M as Student / Teacher
    participant S as LoanServlet
    participant BS as BorrowService
    participant H as LoanPolicyHooks
    participant DB as MySQL

    M->>S: GET /loans/borrow?bookId=1
    S->>BS: checkCanBorrow(user, bookId)  (fast answer for the page)
    S-->>M: borrow.jsp (book, due date, loans used / limit, or the reasons it is refused)
    M->>S: POST /loans/borrow (bookId, csrf)
    S->>BS: borrow(user, bookId)
    BS->>BS: checkCanBorrow again (no database lock yet)
    BS->>DB: BEGIN
    BS->>DB: SELECT user … FOR UPDATE, then SELECT book … FOR UPDATE
    Note over BS,DB: every rule again, under the locks:<br/>role and ACTIVE (BR-10, BR-06), unpaid fines (BR-04),<br/>overdue loan (BR-05), limit (BR-02), same book (BR-07),<br/>copy kept for another member (BR-09), a copy left (BR-01)
    BS->>H: hasUnpaidFines(em, userId) · isReservedForAnotherMember(em, bookId, userId)
    alt a rule fails
        BS->>DB: ROLLBACK
        BS-->>S: [error message]
        S-->>M: borrow.jsp again with the message
    else all rules pass
        BS->>DB: UPDATE books SET available_copies = available_copies - 1 (BR-08)
        BS->>DB: INSERT borrow_records (ACTIVE, due = today + 14 / 30 days)
        BS->>H: onBorrowed(em, bookId, userId) → reservation FULFILLED if it was READY for him
        BS->>DB: COMMIT
        BS-->>S: [] (success)
        S-->>M: redirect /loans/my "Book borrowed. Due date: …"
    end
```

Two members asking for the last copy at the same moment: the second one waits for the book
lock, then sees `available_copies = 0` and is refused (tested by `tests/concurrency-test.sh`).

## 3. Return a book (Member 3, librarian or admin)

```mermaid
sequenceDiagram
    actor L as Librarian
    participant S as ReturnServlet
    participant BS as BorrowService
    participant H as LoanPolicyHooks
    participant FS as FineService
    participant RS as ReservationService
    participant DB as MySQL

    L->>S: GET /admin/returns?q=ayman
    S->>BS: openLoans("ayman")
    S-->>L: returns.jsp (open loans with Return buttons)
    L->>S: POST /admin/returns (loanId, csrf)
    S->>BS: returnLoan(loanId)
    BS->>DB: BEGIN
    BS->>DB: lock member, then loan, then book (FOR UPDATE)
    alt loan not found or already returned
        BS->>DB: ROLLBACK
        BS-->>S: ["Loan already returned."]
    else open loan
        BS->>DB: UPDATE borrow_records SET return_date = today, status = RETURNED / RETURNED_LATE (RT-02)
        BS->>DB: UPDATE books SET available_copies = available_copies + 1
        opt returned late (RT-03)
            BS->>H: onLateReturn(em, loan, daysLate)
            H->>FS: createForLateLoan(em, …) → INSERT fines (days × 10 RMB)
        end
        BS->>H: onBookReturned(em, bookId)
        H->>RS: onBookReturned(em, bookId) → oldest WAITING → READY, expires in 3 days (RT-04)
        BS->>DB: COMMIT
        BS-->>S: [] (success)
        S-->>L: redirect "Book returned, late by N day(s). Fine: … RMB" or "Book returned on time."
    end
```

The return, the fine and the READY reservation are committed **together**. There is no moment
where the copy is free but not yet kept for the member who reserved it, and a late return can
never be saved without its fine (NFR-06). Tested by
`BorrowPolicyRaceTest.returnIsRolledBackWhenTheFineCannotBeCreated` and
`lateReturnWritesFineAndKeptCopyInTheSameTransaction`.

## 4. Renew a loan (Member 3)

```mermaid
sequenceDiagram
    actor M as Student / Teacher
    participant S as LoanServlet
    participant BS as BorrowService
    participant H as LoanPolicyHooks
    participant DB as MySQL

    M->>S: POST /loans/renew (loanId, csrf)
    S->>BS: renew(user, loanId)
    BS->>BS: renewBlocker(user, loan)  (fast check)
    BS->>DB: BEGIN · lock member, loan, book
    BS->>H: hasUnpaidFines(em, …) · isReservedForAnotherMember(em, …)
    alt not owner / returned / overdue / already renewed / fine / reserved (RN-02, RN-04)
        BS->>DB: ROLLBACK
        BS-->>S: [reason]
    else allowed
        BS->>DB: UPDATE borrow_records SET due_date = due_date + period, renew_count = renew_count + 1 (RN-03)
        BS->>DB: COMMIT
        BS-->>S: [] (success)
    end
    S-->>M: redirect /loans/my with the message
```

## 5. Reserve a book (Member 4)

```mermaid
sequenceDiagram
    actor M as Student / Teacher
    participant S as ReservationServlet
    participant RS as ReservationService
    participant DB as MySQL

    M->>S: POST /reservations (action=reserve, bookId, csrf)
    S->>RS: reserve(user, bookId)
    RS->>DB: BEGIN · lock member, then book
    alt not a member / disabled / already reserved / already borrowed / a copy is free (RS-01)
        RS->>DB: ROLLBACK
        RS-->>S: [error]
    else
        RS->>DB: INSERT reservations (WAITING, created_at = now)
        RS->>DB: COMMIT
        RS-->>S: [] (success)
    end
    S-->>M: redirect /reservations ("Book reserved…", position in the queue)
    Note over M,DB: When a copy comes back, flow 3 sets it READY and the dashboard shows<br/>"… is back and kept for you until …". Not borrowed in 3 days → EXPIRED, next member (RS-03).
```

## 6. Pay a fine (Member 4, librarian or admin)

```mermaid
sequenceDiagram
    actor L as Librarian
    participant S as FineServlet
    participant FS as FineService
    participant DB as MySQL

    L->>S: GET /admin/fines (unpaid only, optional member search)
    S->>FS: search(unpaidOnly, member)
    S-->>L: fines/admin.jsp (member, book, days late, amount, Mark as paid)
    L->>S: POST /admin/fines (fineId, csrf)
    S->>FS: markPaid(fineId)
    FS->>DB: BEGIN · SELECT fine … FOR UPDATE
    alt fine not found or already paid (FN-04)
        FS->>DB: ROLLBACK
        FS-->>S: ["This fine is already paid."]
    else unpaid fine
        FS->>DB: UPDATE fines SET paid = 1, paid_at = today
        FS->>DB: COMMIT
        FS-->>S: [] (success)
    end
    S-->>L: redirect "Fine marked as paid."
    Note over L,DB: The member can borrow and renew again when no other fine is unpaid (BR-04)
```
