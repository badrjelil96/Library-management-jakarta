# Detailed Design – Class Diagrams (v1.0)

> Owner: Member 3 – Aymane Aoulass (Detailed Designer)
> Matches the code of the integrated website (all five modules). The first
> draft marked the classes of modules not yet written as *(planned)*; they
> all exist now.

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
        Long id
        int daysLate
        BigDecimal amount
        boolean paid
        LocalDate createdAt
        LocalDate paidAt
    }
    class Reservation {
        Long id
        ReservationStatus status
        LocalDateTime createdAt
        LocalDate notifiedAt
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
        onLateReturn(EntityManager em, BorrowRecord loan, long daysLate)
        onBookReturned(EntityManager em, Long bookId)
        onBorrowed(EntityManager em, Long bookId, Integer userId)
    }
    class LibraryPolicyHooks {
        uses FineService and ReservationService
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
    LibraryPolicyHooks ..|> LoanPolicyHooks
    BorrowRecordDao --> JPAUtil
    BorrowService --> JPAUtil : one transaction per borrow/return
```

**Why `LoanPolicyHooks`?** Borrowing depends on fines and reservations
(Member 4). `BorrowService` only talks to this interface, so the two modules
were written separately. `LibraryPolicyHooks` implements it with `FineService`
and `ReservationService`. The checks also have versions that take the
`EntityManager` of the borrow transaction, so they run again inside it, after
the member and book rows are locked. (The first version used a "no fines, no
reservations" placeholder until Member 4 was merged; it has been removed.)

## 4. Other modules (summary)

| Module | Servlet | Service | DAO | Entity |
|---|---|---|---|---|
| Members & login (M1) | `LoginServlet`, `LogoutServlet`, `RegisterServlet`, `AdminUsersServlet`, `SetupServlet`, `ProfileServlet` | `UserService` (first-run setup) | `UserDao` | `User` |
| Books (M2) | `BookServlet`, `CatalogServlet`, `ApiServlet`, `ExportServlet` | `BookService` (edit and delete lock the book row) | `BookDao` | `Book` |
| Borrowing (M3) | `LoanServlet`, `ReturnServlet` | `BorrowService` | `BorrowRecordDao` | `BorrowRecord` |
| Fines & reservations (M4) | `FineServlet`, `ReservationServlet` | `FineService`, `ReservationService` | `FineDao`, `ReservationDao` | `Fine`, `Reservation` |
| Reports (M5) | `ReportServlet` | – | `ReportDao` (read-only queries) | – |

Shared: `JPAUtil` (one `EntityManagerFactory`), `CurrentUser` (who is logged
in; Member 1's login stores the `User` in the session attribute
`currentUser`), `Tx` (one transaction, rolled back when there are errors), and
`AuthFilter`: login required, `/admin/*` for staff, `/admin/users` for the admin,
and a CSRF token on every form sent by a logged-in user.

## 5. Points to align with the team

1. **ID types:** `User.id` is `Integer` and `Book.id` is `Long`. The design
   keeps them as they are; `borrow_records.user_id` is `INT` and `book_id` is
   `BIGINT`. If the team changes `User.id` to `Long`, only `BorrowRecordDao`
   method signatures change.
2. **Role values:** the design expects `STUDENT`, `TEACHER`, `LIBRARIAN`
   (an `ADMIN` value is treated like `LIBRARIAN`).
3. **persistence.xml** must list every entity (`User`, `Book`, `BorrowRecord`, …).
