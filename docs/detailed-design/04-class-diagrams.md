# Detailed Design – Class Diagrams (DRAFT v0.1)

> Owner: Member 3 – Aymane Aoulass (Detailed Designer)
> Based on the code already in the repository: `User` (Member 1),
> `Book`, `BookDAO`, `BookService`, `BookServlet`, `JPAUtil` (Member 2).
> Classes marked *(planned)* do not exist yet; their owners may rename them,
> but should keep the responsibilities.

## 1. Architecture and packages

The project uses four layers. A class only calls the layer directly below it.

| Layer | Package | Responsibility | Example |
|---|---|---|---|
| Web | `edu.library.web` | Servlets: read the request, call a service, forward to a JSP | `LoanServlet` |
| View | `src/main/webapp/WEB-INF/views/<module>/` | JSP pages with JSTL; no business logic | `loans/my-loans.jsp` |
| Service | `edu.library.service` | Business rules and validation, transactions | `BorrowService` |
| Data access | `edu.library.dao` | JPA queries, one DAO per entity | `BorrowRecordDao` |
| Model | `edu.library.model` | JPA entities mapped to the tables | `BorrowRecord` |
| Utilities | `edu.library.util` | Shared helpers | `JPAUtil` |

Packages and names follow `CODING_STANDARDS.md` as updated by Member 4 in PR #5
(`model`, `dao`, `service`, `web`, `util`; DAO classes end with `Dao`).

There is one database helper, `JPAUtil`. It reads the database user and
password from the environment variables `DB_USER` and `DB_PASSWORD`, so no
password is stored in the repository.

Conventions taken from the existing code: services return a `List<String>` of
error messages (empty list = success); servlets put a `flash` message in the
session and redirect after a successful POST.

## 2. Entities (model)

```mermaid
classDiagram
    direction LR
    class User {
        Integer id
        String username
        String passwordHash
        String fullName
        String email
        String role  %% STUDENT / TEACHER / LIBRARIAN
        String status  %% ACTIVE or disabled
        isActive() boolean
    }
    class Book {
        Long id
        String title
        String author
        String isbn
        String category
        int totalCopies
        int availableCopies
        getBorrowedCopies() int
    }
    class BorrowRecord {
        Long id
        LocalDate borrowDate
        LocalDate dueDate
        LocalDate returnDate
        int renewCount
        LoanStatus status
        isOverdue(LocalDate today) boolean
        daysLate(LocalDate day) long
    }
    class LoanStatus {
        <<enumeration>>
        ACTIVE
        OVERDUE
        RETURNED
        RETURNED_LATE
    }
    class Fine {
        <<planned>>
        Long id
        BigDecimal amount
        boolean paid
        LocalDate createdAt
        LocalDate paidAt
    }
    class Reservation {
        <<planned>>
        Long id
        ReservationStatus status
        LocalDate createdAt
        LocalDate expiresAt
    }

    User "1" --> "0..*" BorrowRecord : borrows
    Book "1" --> "0..*" BorrowRecord : is borrowed in
    BorrowRecord --> LoanStatus
    BorrowRecord "1" --> "0..1" Fine : late return creates
    User "1" --> "0..*" Fine
    User "1" --> "0..*" Reservation
    Book "1" --> "0..*" Reservation
```

## 3. Borrow & Return module (Member 3)

```mermaid
classDiagram
    direction TB
    class LoanServlet {
        <<WebServlet /loans/my, /loans/history, /loans/borrow, /loans/renew>>
        doGet(req, resp)
        doPost(req, resp)
    }
    class ReturnServlet {
        <<WebServlet /admin/returns>>
        doGet(req, resp)
        doPost(req, resp)
    }
    class BorrowService {
        -BorrowRecordDao dao
        -LoanPolicyHooks hooks
        +borrow(User, Long bookId) List~String~
        +returnLoan(Long loanId) List~String~
        +renew(User, Long loanId) List~String~
        +canRenew(User, BorrowRecord) boolean
        +myActiveLoans(User) List~BorrowRecord~
        +myHistory(User) List~BorrowRecord~
        +openLoans(String memberSearch) List~BorrowRecord~
        +markOverdueLoans() int
        +maxLoansFor(User) int
        +loanDaysFor(User) int
    }
    class BorrowRecordDao {
        +findById(Long) BorrowRecord
        +findOpenByUser(Integer userId) List~BorrowRecord~
        +findClosedByUser(Integer userId) List~BorrowRecord~
        +findOpen(String memberSearch) List~BorrowRecord~
        +countOpenByUser(Integer userId) long
        +hasOverdue(Integer userId, LocalDate today) boolean
        +hasOpenLoan(Integer userId, Long bookId) boolean
        +markOverdue(LocalDate today) int
    }
    class LoanPolicyHooks {
        <<interface>>
        hasUnpaidFines(Integer userId) boolean
        isReservedForAnotherMember(Long bookId, Integer userId) boolean
        onLateReturn(BorrowRecord loan, long daysLate)
        onBookReturned(Long bookId)
    }
    class NoOpLoanPolicyHooks {
        default until Member 4 is merged
    }
    class CurrentUser {
        <<util>>
        +get(HttpServletRequest) User
        +isLibrarian(User) boolean
    }

    LoanServlet --> BorrowService
    ReturnServlet --> BorrowService
    LoanServlet --> CurrentUser
    ReturnServlet --> CurrentUser
    BorrowService --> BorrowRecordDao
    BorrowService --> LoanPolicyHooks
    NoOpLoanPolicyHooks ..|> LoanPolicyHooks
    BorrowRecordDao --> JPAUtil
    BorrowService --> JPAUtil : one transaction per borrow/return
```

**Why `LoanPolicyHooks`?** Borrowing depends on fines and reservations
(Member 4), but Member 4's module is not written yet. `BorrowService` only
talks to this interface. Today it uses `NoOpLoanPolicyHooks` (no fines, no
reservations). When Member 4 is ready, they provide a class that implements
the interface with `FineService` and `ReservationService`, and nothing in the
borrowing code changes.

## 4. Other modules (summary)

| Module | Servlet | Service | DAO | Entity |
|---|---|---|---|---|
| Members & login (M1) | `LoginServlet`, `LogoutServlet`, `SetupServlet`; `MemberServlet` *(planned)* | `UserService` *(planned)* | `UserDao` | `User` |
| Books (M2) | `BookServlet` | `BookService` | `BookDAO` | `Book` |
| Borrowing (M3) | `LoanServlet`, `ReturnServlet` | `BorrowService` | `BorrowRecordDao` | `BorrowRecord` |
| Fines & reservations (M4) | `FineServlet`, `ReservationServlet` *(planned)* | `FineService`, `ReservationService` *(planned)* | `FineDao`, `ReservationDao` *(planned)* | `Fine`, `Reservation` *(planned)* |
| Reports (M5) | `ReportServlet` *(planned)* | `ReportService` *(planned)* | read-only queries | – |

Shared: `JPAUtil` (one `EntityManagerFactory`), `CurrentUser` (who is logged
in; Member 1's login stores the `User` in the session attribute
`currentUser`), and an authentication filter for `/admin/*` *(planned, M1)*.

## 5. Points to align with the team

1. **ID types:** `User.id` is `Integer` and `Book.id` is `Long`. The design
   keeps them as they are; `borrow_records.user_id` is `INT` and `book_id` is
   `BIGINT`. If the team changes `User.id` to `Long`, only `BorrowRecordDao`
   method signatures change.
2. **Role values:** the design expects `STUDENT`, `TEACHER`, `LIBRARIAN`
   (an `ADMIN` value is treated like `LIBRARIAN`).
3. **persistence.xml** must list every entity (`User`, `Book`, `BorrowRecord`, …).
