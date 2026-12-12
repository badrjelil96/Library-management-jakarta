# University Library Management System

Web application for a university library: book catalogue, members and roles,
borrowing and returning, fines, reservations and reports.

Java 21 · Jakarta EE 10 (Servlet/JSP, JSTL) · JPA (Hibernate 6) · MySQL 8 · Tomcat 10.1 · Maven

## Features

| Role | Can do |
|---|---|
| Student / Teacher | Register (students), log in, search the catalogue (interactive Catalogue page with filters and favourites, or the Books list), borrow, renew once, see loans and history, reserve a book with no free copy, see fines, edit their name and email, change password |
| Librarian | Everything about books (add, edit, delete, CSV export), record returns, fines (mark as paid), open reservations, reports |
| Admin | Same as librarian + manage users (add, edit name and email, change role, disable/enable, temporary password); a disabled account or a changed role applies at once, even to an open session |

Rules (from the Requirements Document): students 3 books / 14 days, teachers 5 books / 30 days,
one renewal per loan, fine 10 RMB per overdue day. A reserved book that comes back is kept 3 days
for the first member in the queue.

## Run it

1. **Database** (MySQL 8):
   ```
   mysql -u root -p < database/library_db.sql
   ```
   Create an application user (choose your own password):
   ```sql
   CREATE USER 'library_user'@'localhost' IDENTIFIED BY '<password>';
   GRANT SELECT, INSERT, UPDATE, DELETE ON library_db.* TO 'library_user'@'localhost';
   ```
2. **Build**: `mvn package` → `target/library-management-jakarta-1.0.war`
3. **Deploy** on Tomcat 10.1 as `library.war`, with the environment variables
   `DB_USER` and `DB_PASSWORD` set for the Tomcat process (no password is stored in the code).
   In IntelliJ you can use VM options instead: `-DDB_USER=library_user -DDB_PASSWORD=<password>`.
4. **First start**: open `http://localhost:8080/library/setup` and choose the admin password.
   The page closes itself after that. Log in as `admin`, then add librarians and teachers
   in **Users**; students can also create their own account on the login page.

## Project structure

```
database/        library_db.sql (full schema, the only script)
docs/            requirements, system design, detailed design, test report
src/main/java/edu/library/
  model/         JPA entities (User, Book, BorrowRecord, Fine, Reservation)
  dao/           database access
  service/       business rules (BorrowService, FineService, ReservationService, UserService)
  web/           servlets (one per page group)
  filter/        AuthFilter (login and role check for every page)
  util/          JPAUtil, PasswordUtil, CurrentUser, Tx
src/main/webapp/ JSP pages (WEB-INF/views), CSS, JS
tests/           e2e-test.sh (end-to-end test of every requirement), concurrency-test.sh (simultaneous requests); plan: docs/testing/test-plan.md
src/test/        JUnit: unit tests of the rules (no database) and transaction tests (need DB_USER/DB_PASSWORD)
```

## Documents

- [Requirements Document](docs/) (survey and FR/NFR list)
- [System design](docs/system-design.md) – architecture, database, roles
- [Detailed design](docs/detailed-design/) – rules, pages, modules, class and sequence diagrams
- [Test report](docs/testing/test-report.md) – test cases and results

## Team

| Member | Part |
|---|---|
| Badr Jelil (leader) | System design, members, login and roles |
| Othman | Survey and requirements, book management |
| Aymane Aoulass | Detailed design, borrowing and returning |
| Hamza Filali Mouhib | Coding standards, fines and reservations |
| Zakaria | Testing, reports |
