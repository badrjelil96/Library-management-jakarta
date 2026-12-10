# Coding Standards

Rules every member follows (NFR-07). A pull request that breaks them is changed before merge.

## Package structure

```
edu.library
├── model     JPA classes (User, Book, BorrowRecord, Fine, Reservation)
├── dao       database access (BookDao, FineDao ...)
├── service   business logic (FineService, BorrowService ...)
├── web       servlets (FineServlet ...)
├── filter    AuthFilter (login, roles, CSRF)
└── util      shared helpers (JPAUtil, Tx, PasswordUtil ...)
```

JSP pages go in `src/main/webapp/WEB-INF/views/<module>/` (never directly in `webapp/`, so a
browser cannot open them without the servlet).

## Naming

- Classes: PascalCase (`BorrowRecord`)
- Methods and variables: camelCase (`calculateFine`)
- Constants: UPPER_SNAKE_CASE (`FINE_PER_DAY`)
- Database tables and columns: snake_case (`borrow_records`, `due_date`)
- Servlets end with `Servlet`, services with `Service`, DAOs with `Dao`

## Layers

- A servlet reads the request, calls **one** service method, then forwards to a JSP or redirects.
  No SQL and no business rule in a servlet.
- Business rules and their numbers live in the service as constants (`STUDENT_MAX_LOANS`,
  `FINE_PER_DAY`, `HOLD_DAYS`), with the rule ID from the design in a comment (`// BR-02`).
- A service method that checks rules returns a `List<String>` of error messages: empty = success.
  The servlet shows them; it does not invent its own messages.
- Modules use each other through services or interfaces (`LoanPolicyHooks`), not through
  another module's servlet or DAO.

## Database and transactions

- Every change that touches more than one row runs in **one transaction** (`Tx.run(...)`):
  commit when there is no error, roll back otherwise.
- A check that decides a change (copies left, borrowing limit, unpaid fines) is made **inside**
  that transaction, after locking the rows with `LockModeType.PESSIMISTIC_WRITE`.
- Lock order is always **member → loan → book**, to avoid deadlocks.
- Queries always use parameters (`:name` or `?1`). Never build SQL by adding user text.
- Always close the `EntityManager` (`try (EntityManager em = ...)` or `finally`).
- Database rules are also written in `database/library_db.sql` (`UNIQUE`, `CHECK`, foreign keys).

## Security

- Every POST form used by a logged-in user contains
  `<input type="hidden" name="csrf" value="${sessionScope.csrf}">` (`AuthFilter` refuses it
  otherwise). Only login, register and setup have none: nobody is logged in there yet.
- Escape every value that comes from a user: `<c:out value="..."/>` in JSTL, `esc(...)` in
  scriptlets, `h(...)` in JavaScript.
- Role checks are made on the server (servlet or service), even when the page hides the button.
- No password, API key or database password in the code or on GitHub: the database user comes
  from `DB_USER` / `DB_PASSWORD`; the admin password is chosen on `/setup`.

## Pages

- Every page includes `_top.jspf` and `_bottom.jspf` and sets `pageTitle` and `active`.
- `contentType="text/html;charset=UTF-8" pageEncoding="UTF-8"` at the top of every JSP.
- Success messages in `alert ok`, errors in `alert err`. A refused action always says why.
- Pages must work at 375 px width (phone): wide tables go inside `<div class="table-wrap">`.

## Comments

- Javadoc on every public method in service and dao classes
- Comment the "why", not the obvious "what"

## Tests

- A new rule gets a test: a check in `tests/e2e-test.sh` (through HTTP), or a JUnit test in
  `src/test/java` when it is about transactions or calculations.
- Run `tests/e2e-test.sh` (and `mvn test` with the test database) before opening a pull request.
- Never weaken a test to make it pass; fix the code or explain the change in the pull request.

## Git rules

- One branch per member, never push directly to `main`
- Pull from `main` before you start working each day
- Small commits with clear messages, e.g. "Add book search by title"
- Open a Pull Request when a feature works; the leader reviews and merges

## Other

- Java 21, UTF-8, 4 spaces for indentation
- No passwords or secrets in the code or on GitHub
