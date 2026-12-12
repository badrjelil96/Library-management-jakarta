# Test Plan – University Library Management System

| | |
|---|---|
| Deliverable | Testing (Member 5 – Zakaria): test plan and traceability |
| Version | 1.0 · 10/12/2026 |
| Covers | every functional (FR-01 – FR-27) and non-functional (NFR-01 – NFR-09) requirement of the Requirements Document v1.0 |
| Results | [`test-report.md`](test-report.md) (runs, commit tested, every case and its result) |

## 1. Objectives

1. Show that every requirement works, with at least one automated test per requirement.
2. Show that the business rules hold when users act at the same moment (NFR-06, NFR-09).
3. Find errors before the website is delivered, fix them and keep a test that would catch them
   again (section 5 of the test report lists them).

## 2. What is tested

| In scope | Out of scope |
|---|---|
| All pages and actions of the five modules, for the four roles | Load with hundreds of simultaneous users |
| Business rules (limits, periods, renewals, fines, reservations) | Email delivery (the system has no email; notifications are on the dashboard) |
| Security: login, roles, CSRF, XSS, SQL injection, passwords | Penetration testing by an external team |
| Simultaneous requests on the same book or member | Browsers other than those in section 6 |
| Performance with 10 000 books | Real network delays (measured on the server only) |

## 3. Test levels

| Level | Tool | Where | What it shows | How to run |
|---|---|---|---|---|
| 1 Unit | JUnit 5 | `src/test/java/.../BusinessRulesTest`, `SecurityUtilTest` | rules and calculations without a database (fines, limits, periods, roles, validation, passwords, input rules) | `mvn test` (no database needed) |
| 2 Integration with the database | JUnit 5 + MySQL | `BorrowPolicyRaceTest`, `BookEditRaceTest` | checks made inside the transaction; two transactions at the same moment, the wait proven with MySQL's lock tables | `DB_USER=… DB_PASSWORD=… mvn test` |
| 3 System (end to end) | bash + curl + mysql | `tests/e2e-test.sh` | every requirement through HTTP, like a browser, then a check of the database | `TEST_PASSWORD=… MYSQL="mysql -u root" bash tests/e2e-test.sh` on a fresh database |
| 4 Concurrency | bash + curl | `tests/concurrency-test.sh` | simultaneous HTTP requests: last copy, limit, returns | after level 3: `bash tests/concurrency-test.sh 5` |
| 5 Performance | SQL + curl + browser | test report, section 4 | NFR-01 with 10 000 books | see 7.3 |
| 6 Manual | browser | section 6 | look, mobile width, browsers (NFR-04, NFR-05) | checklist in section 6 |

**Mutation checks.** For the concurrency tests the protection was removed on purpose (no row
locks, not committed) and the tests were run again: they must fail. They did (test report,
section 3). A test that still passes without the protection proves nothing.

## 4. Test environment

| Item | Version |
|---|---|
| Java | 21 (Temurin 21.0.13) |
| Tomcat | 10.1.34 |
| MySQL | 8.4.3 (`performance_schema` on, test user allowed to read `data_lock_waits` / `data_locks`) |
| Build | Maven 3.9.9 |
| Database | a fresh copy of `database/library_db.sql` for every end-to-end run |
| Browsers | Chrome (desktop and 375 px); Edge installed, manual checks pending |

Test data: the script makes its own accounts (admin through `/setup`, a librarian, a teacher,
two students) with a password given in `TEST_PASSWORD`. No real or known password is stored
in the repository.

## 5. Entry and exit criteria

| | Criteria |
|---|---|
| Start testing a change | it builds (`mvn package`); the database script runs on an empty MySQL |
| A change can be merged | all tests of levels 1 to 4 pass; no exception in the Tomcat log; the test report names the commit tested |
| Delivery | every requirement of section 7 has at least one passing test; no known open error |

A failing test is never changed to pass. Either the code is fixed, or the requirement changed
and the change is written in the pull request and in this plan.

## 6. Manual checklist (NFR-04, NFR-05)

| # | Check | Chrome | Chrome 375 px | Edge |
|---|---|:-:|:-:|:-:|
| M1 | Login, register, setup pages display correctly | ✔ | ✔ | to do |
| M2 | Side menu shows only the links of the role | ✔ | ✔ (☰ button) | to do |
| M3 | Book list: one-line buttons, paging, filters | ✔ | ✔ | to do |
| M4 | Catalogue: covers, filters, book window, Borrow / Reserve / Manage | ✔ | ✔ | to do |
| M5 | Borrow from the book page, see the loan in My loans | ✔ | – | to do |
| M6 | Reserve a book with no copy; position in the queue | ✔ | – | to do |
| M7 | Dashboard alerts: reserved book ready, due tomorrow, late, unpaid fines | ✔ | – | to do |
| M8 | Staff: returns, fines (mark paid), reservations, reports, user Edit form | ✔ | ✔ | to do |
| M9 | No page wider than the screen at 375 px | ✔ | ✔ | – |
| M10 | Light / dark theme readable | ✔ | – | to do |

Firefox is in NFR-05 but was not installed on the test computer: it is **not tested yet**.
Edge uses the same engine as Chrome; the Edge column is filled when it is checked by hand.

## 7. Traceability: requirement → tests

Test names are those printed by the scripts (`PASS  <name>`) and the JUnit method names.

### 7.1 Functional requirements

| ID | Requirement | Tests |
|---|---|---|
| FR-01 | Register an account | e2e: "FR-01 student registers", "FR-01 registered as STUDENT", "AC-01 asking for TEACHER at registration still gives STUDENT", "FR-01 short password refused"; unit: `nameAndEmailRules`, `usernameRule` |
| FR-02 | Log in and log out | e2e: "FR-02 wrong password refused", "FR-02 admin logged in", "login without a session cookie works (no 500)", "lockout after 5 wrong passwords", "GET /logout only asks, it does not log out", "after logout -> /login" |
| FR-03 | Passwords hashed | e2e: "FR-03 password stored hashed"; unit: `passwordIsStoredHashedAndSalted`, `unusableStoredValuesNeverMatch` |
| FR-04 | Three roles | unit: `onlyMembersBorrowAndOnlyStaffManage`; e2e: the FR-06 cases create each role |
| FR-05 | Pages restricted by role | e2e: every "FR-05 …" case (members, reports, returns, add form, delete), "staff menu has no member-only links", "role change applies at once …" |
| FR-06 | Admin adds, edits, disables members | e2e: "FR-06 admin adds a librarian / teacher / student", "FR-06 duplicate username refused", "FR-06 admin edits a member's name and email", "FR-06 edit refuses a bad email", "FR-06 admin disables student2", "admin cannot disable himself", "FR-06 user form without CSRF token refused (403)" |
| FR-07 | Librarian adds a book | e2e: "FR-07 librarian adds a book", "copies must be a number", "too long book title refused …"; unit: `validBookHasNoError`, `bookFieldsAreChecked` |
| FR-08 | Librarian edits a book | JUnit: `editDuringBorrowKeepsTheBorrowedCopy`, `editDuringBorrowRefusesTotalBelowBorrowed`, `tooLongTextIsRefusedWithAMessage`; unit: `totalCannotGoBelowBorrowedCopies` |
| FR-09 | Delete a book (not while borrowed) | e2e: "FR-09 book with borrowed copies cannot be deleted", "FR-07 librarian adds and deletes a new book"; JUnit: `deleteDuringBorrowIsRefused`, `deleteOfBookWithHistoryIsRefused` |
| FR-10 | List and details of books | e2e: "FR-10 student sees the catalogue", "member can open book details (no 403)", "details page offers Borrow or Reserve to members" |
| FR-11 | Search by title, author, category | e2e: "FR-11 search by author", "% in book search is text, not a wildcard"; JUnit: `percentAndUnderscoreInSearchAreText` |
| FR-12 | Filter by category | e2e: "FR-12 filter by category" |
| FR-13 | Total, available, borrowed copies | e2e: "FR-13 available = total on add", "NFR-06 copies 3 -> 2", "FR-18 copies back to 3" |
| FR-14 | Unique ISBN | e2e: "FR-14 duplicate ISBN refused" |
| FR-15 | Borrow if a copy is available | e2e: "FR-15 borrow", "BR-07 same book twice refused"; concurrency: "two members take the last copy -> 1 loan" |
| FR-16 | Refuse at the borrowing limit | e2e: "FR-16 4th book refused (limit 3)"; unit: `limitsAndLoanPeriodsByRole`; concurrency: "two requests at the limit (2 of 3) -> 3 open loans, not 4" |
| FR-17 | Borrow date and due date | e2e: "FR-17 due date = 14 days", "teacher loan = 30 days"; unit: `limitsAndLoanPeriodsByRole` |
| FR-18 | Librarian records a return | e2e: "FR-18 librarian finds the loan", "FR-18 on-time return", "FR-18 copies back to 3"; concurrency: "two staff record two returns …"; JUnit: `returnIsRolledBackWhenTheFineCannotBeCreated` |
| FR-19 | Renew once if not reserved | e2e: "FR-19 renew once", "FR-19 second renew refused", "RN-04 renewal refused while others wait", "RN-04 unpaid fine blocks renewal"; JUnit: renew re-check tests |
| FR-20 | Borrowing history | e2e: "FR-20 history" |
| FR-21 | Automatic fine, 10 RMB per day | e2e: "FR-21 late return creates a 50 RMB fine", "FR-21 fine stored once"; unit: `fineIsTenRmbPerLateDayWithoutMaximum`, `noFineWithoutLateDays`, `overdueAndDaysLate` |
| FR-22 | See unpaid fines; librarian marks paid | e2e: "FR-22 member sees unpaid fine", "FR-22 dashboard warns about fines", "FR-22 librarian sees unpaid fines", "FR-22 student cannot mark paid (403)", "FR-22 librarian marks paid", "FR-22 cannot pay twice", "BR-04 unpaid fine blocks borrowing", "BR-04 member can borrow again" |
| FR-23 | Reserve a book with no free copy | e2e: "FR-23 reserve refused while a copy is free", "FR-23 student2 reserves", "FR-23 reserve twice refused", "FR-23 student1 reserves (2nd in queue)", "queue position shown", "cancel READY reservation" |
| FR-24 | Notify when a reserved book is back | JUnit: `lateReturnWritesFineAndKeptCopyInTheSameTransaction`; e2e: "FR-24 first in queue is READY", "FR-24 notification on dashboard", "BR-09 kept copy refused to others", "next member becomes READY", "READY member borrows the kept copy", "reservation FULFILLED", "RS-03 old READY reservation expires", "dashboard reminder for a late loan", "dashboard reminder: loan due tomorrow" |
| FR-25 | Most borrowed books, most active members | e2e: "FR-25 most borrowed books", "FR-25 most active members" |
| FR-26 | Overdue loans | e2e: "FR-26 report lists the overdue loan", "overdue shown to the member", "BR-05 overdue book blocks borrowing" |
| FR-27 | Monthly statistics | e2e: "FR-27 monthly statistics", "reports show paid fines" |

### 7.2 Non-functional requirements

| ID | Requirement | Tests |
|---|---|---|
| NFR-01 | Pages < 3 s, search < 2 s with 10 000 books | measurement in the test report, section 4; e2e: "NFR-01 book list is paged" |
| NFR-02 | Hashed passwords, parameters against SQL injection | unit: `passwordIsStoredHashedAndSalted`; e2e: "FR-03 password stored hashed", "% in book search is text, not a wildcard" |
| NFR-03 | Access control on the server | e2e: all "FR-05 …" and "CSRF: …" cases (requests sent directly, not through the page), "BR-06 disabled account is logged out at once (open session)", "role change applies at once …", "member stats API hides the member count" |
| NFR-04 | Usable without training; clear errors | every refusal test checks the message shown; manual checklist M1 – M8 |
| NFR-05 | Chrome, Firefox, Edge, mobile | manual checklist (section 6); e2e: "pages are UTF-8 (title not garbled)" |
| NFR-06 | Loan never recorded without the stock | e2e: "NFR-06 copies 3 -> 2"; JUnit: all 22 database tests, in particular `returnIsRolledBackWhenTheFineCannotBeCreated` and `lateReturnWritesFineAndKeptCopyInTheSameTransaction`; concurrency script |
| NFR-07 | Layered code, coding standards | review of each pull request against `CODING_STANDARDS.md` |
| NFR-08 | Tomcat 10.1, Java 21 | every run uses Tomcat 10.1.34 and Java 21 (section 4) |
| NFR-09 | Copies never negative or above total | e2e: "NFR-09 copies never negative"; concurrency: all cases and the final NFR-09 check; JUnit: `BookEditRaceTest` |

### 7.3 How NFR-01 is measured

1. Fresh database, then add 10 000 books with one SQL statement (recursive CTE).
2. Log in with curl and time each page twice (the second time is recorded): dashboard,
   catalogue, catalogue search, book list (first and last page), book search by title, author
   and category, reports, CSV export.
3. Open the book list in the browser and read the load time from the browser's timing API.

Pass: every page under 3 s and every search under 2 s.

## 8. Roles in testing

| Who | Task |
|---|---|
| Member 5 | this plan, the scripts, running them before each merge, the test report |
| Each member | a test for every rule they add (`CODING_STANDARDS.md`, section Tests) |
| Leader (Member 1) | merges only when the test report shows all tests passing on the commit merged |
