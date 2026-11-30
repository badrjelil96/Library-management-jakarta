# Detailed Design – Sequence Diagrams (DRAFT v0.1)

> Owner: Member 3 – Aymane Aoulass (Detailed Designer)
> The four key flows from the team plan: **log in, borrow, return, pay fine**.
> Rule IDs (BR-xx, RT-xx, …) refer to [01-business-rules.md](01-business-rules.md).

## 1. Log in (Member 1)

```mermaid
sequenceDiagram
    actor M as Member
    participant S as AuthServlet
    participant US as UserService
    participant D as UserDAO
    participant DB as MySQL

    M->>S: POST /login (username, password)
    S->>US: login(username, password)
    US->>D: findByUsername(username)
    D->>DB: SELECT * FROM users WHERE username = ?
    DB-->>D: user row
    D-->>US: User
    alt user not found or wrong password
        US-->>S: error "Wrong username or password"
        S-->>M: login.jsp with error
    else account disabled
        US-->>S: error "Account disabled"
        S-->>M: login.jsp with error
    else OK
        US-->>S: User
        S->>S: session.setAttribute("currentUser", user)
        S-->>M: redirect /home (member) or /admin (librarian)
    end
```

## 2. Borrow a book (Member 3)

```mermaid
sequenceDiagram
    actor M as Student / Teacher
    participant S as LoanServlet
    participant BS as BorrowService
    participant H as LoanPolicyHooks
    participant D as BorrowRecordDao
    participant DB as MySQL

    M->>S: GET /loans/borrow?bookId=1
    S-->>M: borrow.jsp (book, due date, loans used / limit)
    M->>S: POST /loans/borrow (bookId)
    S->>BS: borrow(currentUser, bookId)
    BS->>H: hasUnpaidFines(userId)
    BS->>D: hasOverdue(userId, today)
    BS->>D: countOpenByUser(userId)
    BS->>D: hasOpenLoan(userId, bookId)
    BS->>H: isReservedForAnotherMember(bookId, userId)
    alt a rule fails (BR-02, BR-04, BR-05, BR-07, BR-09)
        BS-->>S: [error message]
        S-->>M: borrow.jsp with error
    else all checks pass
        BS->>DB: BEGIN
        BS->>DB: SELECT user ... FOR UPDATE, re-check BR-02 and BR-07
        BS->>DB: SELECT book ... FOR UPDATE (lock the row)
        alt available_copies = 0 (BR-01)
            BS->>DB: ROLLBACK
            BS-->>S: ["No copy available – you can reserve it"]
        else copy available
            BS->>DB: UPDATE books SET available_copies = available_copies - 1
            BS->>DB: INSERT borrow_records (ACTIVE, due = today + 14/30)
            BS->>DB: COMMIT
            BS-->>S: [] (success)
            S-->>M: redirect /loans/my + "Borrowed. Due date: …"
        end
    end
```

The book row is locked during the transaction so that two members cannot take
the last copy at the same time.

## 3. Return a book (Member 3, librarian)

```mermaid
sequenceDiagram
    actor L as Librarian
    participant S as ReturnServlet
    participant BS as BorrowService
    participant H as LoanPolicyHooks
    participant DB as MySQL

    L->>S: GET /admin/returns?q=ayman
    S->>BS: openLoans("ayman")
    BS-->>S: open loans (ACTIVE / OVERDUE)
    S-->>L: returns.jsp (table with Return buttons)
    L->>S: POST /admin/returns (loanId)
    S->>BS: returnLoan(loanId)
    BS->>DB: BEGIN
    BS->>DB: SELECT loan, book FOR UPDATE
    alt loan already returned
        BS->>DB: ROLLBACK
        BS-->>S: ["Loan already returned"]
    else open loan
        BS->>DB: UPDATE borrow_records SET return_date = today, status = RETURNED / RETURNED_LATE
        BS->>DB: UPDATE books SET available_copies = available_copies + 1
        BS->>DB: COMMIT
        opt returned late (RT-03)
            BS->>H: onLateReturn(loan, daysLate)  → Member 4 creates the fine
        end
        BS->>H: onBookReturned(bookId)  → Member 4 notifies the next reservation (RT-04)
        BS-->>S: [] (success)
        S-->>L: redirect + "Book returned (late by N days)"
    end
```

## 4. Pay a fine (Member 4, librarian)

```mermaid
sequenceDiagram
    actor L as Librarian
    participant S as FineServlet
    participant FS as FineService
    participant D as FineDAO
    participant DB as MySQL

    L->>S: GET /admin/fines?unpaid=true
    S->>FS: unpaidFines()
    FS->>D: findUnpaid()
    D->>DB: SELECT * FROM fines WHERE paid = false
    S-->>L: fines.jsp (member, book, days late, amount)
    L->>S: POST /admin/fines (fineId, action=pay)
    S->>FS: markPaid(fineId)
    alt fine not found or already paid (FN-03)
        FS-->>S: error
    else unpaid fine
        FS->>D: update(paid = true, paid_at = today)
        D->>DB: UPDATE fines SET paid = 1, paid_at = ?
        FS-->>S: success
    end
    S-->>L: redirect + "Fine marked as paid"
    Note over L,DB: The member can borrow again if no other fine is unpaid (BR-04)
```

## 5. Renew a loan (Member 3)

```mermaid
sequenceDiagram
    actor M as Student / Teacher
    participant S as LoanServlet
    participant BS as BorrowService
    participant H as LoanPolicyHooks
    participant DB as MySQL

    M->>S: POST /loans/renew (loanId)
    S->>BS: renew(currentUser, loanId)
    BS->>DB: find loan
    BS->>H: hasUnpaidFines(userId)
    BS->>H: isReservedForAnotherMember(bookId, userId)
    alt not owner / overdue / already renewed / fine / reserved (RN-02, RN-04)
        BS-->>S: [error]
    else allowed
        BS->>DB: UPDATE borrow_records SET due_date = due_date + period, renew_count = renew_count + 1
        BS-->>S: [] (success)
    end
    S-->>M: redirect /loans/my + message
```
