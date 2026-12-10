# Test Report – University Library Management System

Covers all functional (FR) and non-functional (NFR) requirements of the Requirements Document.

| | |
|---|---|
| Environment | Windows 10, Java 21, Tomcat 10.1.34, MySQL 8.4.3 (InnoDB, default REPEATABLE READ), Chrome |
| Database | fresh copy of `database/library_db.sql` |

### Test runs

Only the rows marked **run at this commit** were executed on the commit named there. The other
rows are results of earlier runs, kept for reference.

| Suite | Commit tested | Date | Result | Status |
|---|---|---|---|---|
| JUnit `BorrowPolicyRaceTest` (14) + `BookEditRaceTest` (6), `mvn test` with the test DB, lock tables readable | `f710304` | 10/12/2026 | **20 / 20 passed**, 0 skipped | run at this commit |
| JUnit, repeated runs (stability) | `1f081ef` | 10/12/2026 | 6 runs, all 14 / 14 | earlier run; the borrow code has not changed since |
| End-to-end `tests/e2e-test.sh` (fresh DB, WAR built from that commit) | `f710304` | 10/12/2026 | **112 / 112 passed**; nothing in the Tomcat log during the redeploy and the run (no exception, no thread-leak warning) | run at this commit |
| NFR-01 with 10 000 books (see section 4) | `5236b93` code, measured just before the commit (only CSS changed after) | 10/12/2026 | every page and search under 0.2 s on the server | run |
| Browser check: admin Edit form, Profile details, book list pages, mobile width; catalogue window per book (member: Borrow, or Reserve with no free copy; staff: Manage), reserve through the form, borrow through the form, staff pages, mobile width | `f710304` / `5236b93` / `975d7ac` / `6fa2f6f` / `58da69b` | 10/12/2026 | no problem found (also: Log out button) | manual |
| Concurrency `tests/concurrency-test.sh`, 5 rounds, after the e2e run (section 3) | `f710304` | 10/12/2026 | **36 / 36 passed** (with the row locks removed: 12 / 36 fail) | run at this commit |

`58da69b` merged `main` (Badr's login and user pages, Othman's book permissions); `6fa2f6f`, `975d7ac`, `5236b93` and `f710304` fixed and added what section 5 lists. Commits after `f710304` change only this report.

## 1. How the tests are run

`tests/e2e-test.sh` drives the real application through HTTP, the same way a browser does:
it logs in with real accounts, submits the forms and reads the pages, then checks the database.
Every check prints `PASS` or `FAIL`.

```
mysql -u root < database/library_db.sql          # test database only
TEST_PASSWORD=<8+ characters> bash tests/e2e-test.sh
```

The script starts from an empty installation: it does the first start (`/setup`), creates the
librarian, teacher and students, then tests every module in the order of a normal library day.

## 2. End-to-end test cases

Generated from the run of `f710304` (112 cases).

### Module 1: setup, accounts, roles

| # | Test case | Result |
|---|---|---|
| 1 | FR-05 not logged in -> /login | PASS |
| 2 | first start: /setup open | PASS |
| 3 | setup: confirmation must match | PASS |
| 4 | setup: admin password saved | PASS |
| 5 | setup closed afterwards (404) | PASS |
| 6 | FR-03 password stored hashed | PASS |
| 7 | FR-02 wrong password refused | PASS |
| 8 | FR-02 admin logged in | PASS |
| 9 | FR-06 user form without CSRF token refused (403) | PASS |
| 10 | FR-06 admin adds a librarian | PASS |
| 11 | FR-06 admin adds a teacher | PASS |
| 12 | FR-06 admin adds a student | PASS |
| 13 | FR-06 duplicate username refused | PASS |
| 14 | FR-06 admin edits a member's name and email | PASS |
| 15 | FR-06 edit stored | PASS |
| 16 | FR-06 edit refuses a bad email | PASS |
| 17 | FR-01 student registers | PASS |
| 18 | FR-01 registered as STUDENT | PASS |
| 19 | FR-01 short password refused | PASS |
| 20 | FR-05 student cannot open members (403) | PASS |
| 21 | FR-05 librarian cannot open members (403) | PASS |
| 22 | FR-05 student cannot open reports (403) | PASS |
| 23 | FR-05 student cannot open returns (403) | PASS |

### Module 2: books

| # | Test case | Result |
|---|---|---|
| 24 | FR-10 student sees the catalogue | PASS |
| 25 | FR-11 search by author | PASS |
| 26 | FR-12 filter by category | PASS |
| 27 | FR-05 student cannot open add form (403) | PASS |
| 28 | FR-05 student cannot delete (403) | PASS |
| 29 | FR-07 librarian adds a book | PASS |
| 30 | FR-14 duplicate ISBN refused | PASS |
| 31 | FR-13 available = total on add | PASS |
| 32 | copies must be a number | PASS |
| 33 | NFR-01 book list is paged (page 1 of 1 here) | PASS |

### Module 3: borrow, renew, return

| # | Test case | Result |
|---|---|---|
| 34 | FR-15 borrow | PASS |
| 35 | FR-17 due date = 14 days | PASS |
| 36 | NFR-06 copies 3 -> 2 | PASS |
| 37 | BR-07 same book twice refused | PASS |
| 38 | FR-16 4th book refused (limit 3) | PASS |
| 39 | FR-19 renew once | PASS |
| 40 | FR-19 second renew refused | PASS |
| 41 | teacher loan = 30 days | PASS |
| 42 | FR-09 book with borrowed copies cannot be deleted | PASS |
| 43 | FR-07 librarian adds and deletes a new book | PASS |
| 44 | FR-18 librarian finds the loan | PASS |
| 45 | FR-18 on-time return | PASS |
| 46 | FR-18 copies back to 3 | PASS |
| 47 | FR-20 history | PASS |

### Module 4: fines

| # | Test case | Result |
|---|---|---|
| 48 | overdue shown to the member | PASS |
| 49 | BR-05 overdue book blocks borrowing | PASS |
| 50 | FR-26 report lists the overdue loan | PASS |
| 51 | FR-21 late return creates a 50 RMB fine | PASS |
| 52 | FR-21 fine stored once | PASS |
| 53 | FR-22 member sees unpaid fine | PASS |
| 54 | FR-22 dashboard warns about fines | PASS |
| 55 | BR-04 unpaid fine blocks borrowing | PASS |
| 56 | RN-04 unpaid fine blocks renewal | PASS |
| 57 | FR-22 librarian sees unpaid fines | PASS |
| 58 | FR-22 student cannot mark paid (403) | PASS |
| 59 | FR-22 librarian marks paid | PASS |
| 60 | FR-22 cannot pay twice | PASS |
| 61 | BR-04 member can borrow again | PASS |

### Module 4: reservations

| # | Test case | Result |
|---|---|---|
| 62 | FR-23 reserve refused while a copy is free | PASS |
| 63 | borrow last copy of the test book | PASS |
| 64 | FR-23 student2 reserves | PASS |
| 65 | FR-23 reserve twice refused | PASS |
| 66 | FR-23 student1 reserves (2nd in queue) | PASS |
| 67 | queue position shown | PASS |
| 68 | RN-04 renewal refused while others wait | PASS |
| 69 | return of the reserved book | PASS |
| 70 | FR-24 first in queue is READY | PASS |
| 71 | FR-24 notification on dashboard | PASS |
| 72 | BR-09 kept copy refused to others | PASS |
| 73 | librarian sees open reservations | PASS |
| 74 | cancel READY reservation | PASS |
| 75 | next member becomes READY | PASS |
| 76 | READY member borrows the kept copy | PASS |
| 77 | reservation FULFILLED | PASS |
| 78 | RS-03 old READY reservation expires | PASS |

### Module 5: reports

| # | Test case | Result |
|---|---|---|
| 79 | FR-25 most borrowed books | PASS |
| 80 | FR-25 most active members | PASS |
| 81 | FR-27 monthly statistics | PASS |
| 82 | reports show paid fines | PASS |

### Security and accounts

| # | Test case | Result |
|---|---|---|
| 83 | member edits own details in Profile | PASS |
| 84 | Profile details stored | PASS |
| 85 | member stats API hides the member count | PASS |
| 86 | staff stats API has the member count | PASS |
| 87 | too long book title refused with a message (no 500) | PASS |
| 88 | % in book search is text, not a wildcard | PASS |
| 89 | lockout after 5 wrong passwords | PASS |
| 90 | CSRF: borrow without token refused (403) | PASS |
| 91 | CSRF: borrow with a wrong token refused (403) | PASS |
| 92 | CSRF: book delete without token refused (403) | PASS |
| 93 | CSRF: every POST form on the staff book list has the token | PASS |
| 94 | member can open book details (no 403) | PASS |
| 95 | details page offers Borrow or Reserve to members | PASS |
| 96 | UTF-8 form data kept (Arabic book title) | PASS |
| 97 | login without a session cookie works (no 500) | PASS |
| 98 | no /db-test page (404) | PASS |
| 99 | pages are UTF-8 (title not garbled) | PASS |
| 100 | staff menu has no member-only links | PASS |
| 101 | member menu has My fines | PASS |
| 102 | FR-06 admin disables student2 | PASS |
| 103 | BR-06 disabled account is logged out at once (open session) | PASS |
| 104 | BR-06 disabled account cannot log in | PASS |
| 105 | admin cannot disable himself | PASS |
| 106 | role change applies at once: librarian set to STUDENT loses /admin (403) | PASS |
| 107 | role given back: librarian opens /admin again | PASS |
| 108 | XSS: names are escaped | PASS |
| 109 | GET /logout only asks, it does not log out | PASS |
| 110 | logout without token refused (403) | PASS |
| 111 | after logout -> /login | PASS |
| 112 | NFR-09 copies never negative | PASS |

## 3. Concurrency test (NFR-06, NFR-09)

`tests/concurrency-test.sh` sends requests at the same moment through HTTP, then checks the
database. Run after the e2e test on the same database:
`TEST_PASSWORD=<same> MYSQL="mysql -u root" bash tests/concurrency-test.sh 5` (5 rounds).

| Case | Expected | Result at `f710304` (5 rounds) | Row locks removed (mutation, not committed) |
|---|---|---|---|
| Six requests of one student for the same book at the same moment | 1 loan, 2 of 3 copies left | PASS ×5 | 1 loan expected, 2 or 3 created in 4 rounds |
| Two members take the last copy at the same moment | 1 loan, 0 copies left | PASS ×5 | 2 loans for 1 copy in 2 rounds |
| Two staff record returns of two copies of the same book at the same moment | both copies back | PASS ×5 | 1 copy lost in 1 round |
| Two requests of a student with 2 loans (limit 3) at the same moment | 3 open loans, not 4 | PASS ×5 | 4 open loans in all 5 rounds |
| Copies never negative or above the total (end of run) | 0 rows | PASS | – |

All 36 checks pass with the row locks; without them 12 of 36 fail. (An earlier version of these
cases was run at `c93bd92` from a script that was not committed; this script replaces it.)

### Regression tests: checks repeated inside the borrow and renew transactions

`src/test/java/edu/library/service/BorrowPolicyRaceTest.java`, JUnit 5, against the test database:
`DB_USER=… DB_PASSWORD=… mvn test`. The class is skipped when either variable is missing
(JPAUtil needs both). It creates its own users and book and deletes them afterwards.

Comparison with earlier commits: the 14 tests in the version of `98a0485` were run with the main
code of earlier commits, to check that each test catches the bug it was written for. The
current version (`1f081ef`) cannot be run on those commits, because it uses a test seam that
`BorrowService` only has since `1f081ef`. The bugs these tests target are unchanged.

| Test | What it simulates | `c93bd92` | `8e6c643` | `98a0485` |
|---|---|---|---|---|
| borrow / renew re-check fines (2) | fine committed after the first check, before the transaction | FAIL | PASS | PASS |
| borrow / renew re-check reservations (2) | reservation committed after the first check | FAIL | PASS | PASS |
| borrow / renew re-check role (2) | role changed to LIBRARIAN after the first check | FAIL | FAIL | PASS |
| expired READY does not block borrow / renew (2) | READY reservation past its 3 days, not yet marked EXPIRED | PASS | FAIL | PASS |
| overlap: fine blocks borrow / renew (2) | two transactions, see below | FAIL | PASS | PASS |
| overlap: reservation blocks borrow / renew (2) | two transactions, see below | FAIL | PASS | PASS |
| normal borrow / renew still work (2) | no race | PASS | PASS | PASS |
| **total failed** | | **10** | **4** | **0** |

What these tests establish, and what they do not:

- The 6 **re-check** tests are sequential. The blocking row is committed before the transaction
  starts, so they show that the check inside the transaction is made and sees committed data.
  They say nothing about locks.
- The 4 **overlap** tests run two transactions at the same time:
  1. Transaction A (the writer) records its own `PS_CURRENT_THREAD_ID()`, then takes the lock the
     real code takes: the member row for a fine, the book row for a promoted reservation, or the
     member and book rows for a new reservation. It writes the row and does not commit.
  2. The borrow or renewal request runs on a `BorrowService` in a worker thread. A package-private
     test seam of `BorrowService` (called right after its transaction begins, before any lock or
     table read; a no-op in the application) records `PS_CURRENT_THREAD_ID()` of **the worker's
     own transaction**. The request's first check cannot see the uncommitted row.
  3. The test reads `performance_schema.data_lock_waits` joined with `data_locks`. It accepts a row
     only if `REQUESTING_THREAD_ID` is the worker's thread **and** `BLOCKING_THREAD_ID` is the
     writer's thread. It then asserts that the requested lock is on the expected table (`users`
     for a fine, `books` for a reservation).
  4. Only then does the writer commit. The request must return the refusal message, and no loan,
     copy or renewal may change.

  The test fails if the worker finishes without being blocked by the writer, if it is blocked on
  another table, or if MySQL reports no such wait within 20 s. No sleep and no elapsed-time
  threshold is used. So these tests verify, from MySQL's own lock instrumentation, that **the
  worker's borrow or renewal transaction** was blocked by **the writer's transaction**. They also
  verify that after the wait it sees the committed row and refuses.
- The tests do not check which row inside the table was waited on, or which statement of the
  worker's transaction was waiting. They check the thread pair and the table.
- Skip rules: the 4 overlap tests are skipped (not passed) only when the lock instrumentation is
  unavailable:
  - MySQL error 1142, 1227 or 1044 (no privilege; needs `SELECT` on
    `performance_schema.data_lock_waits` and `performance_schema.data_locks`),
  - error 1146 (lock tables missing, MySQL before 8.0),
  - error 1305 (`PS_CURRENT_THREAD_ID()` missing, MySQL before 8.0.16),
  - `performance_schema` OFF.

  The reason and MySQL's message appear in the Surefire report. Any other error is rethrown and
  fails the test.
- Checks made at `1f081ef`:
  - With the grant: 0 skipped.
  - Grant removed: the 4 overlap tests were skipped with the privilege message, and the build
    succeeded.
  - Wrong DB password: 14 errors, 0 skipped (it is not mistaken for a missing grant).
- Mutation checks, on test copies only, not committed:
  - Member lock removed from `borrow`: both borrow overlap tests fail. One fails with "waited on a
    lock of the wrong table" (it waited on `books`). The other fails because the borrow went
    through: the transaction read its snapshot before taking the book lock and missed the new
    reservation.
  - Wrong worker id recorded (real id + 100000): all 4 overlap tests fail with "no wait of worker
    thread …". The failure message lists the waits MySQL did report, and their requesting thread is
    exactly the real worker id. So the correlation is enforced, and the recorded id matches the
    thread MySQL sees waiting.
- Cleanup, also on failure: the writer is rolled back if still open, the worker thread is awaited
  (MySQL's lock wait timeout is the last resort), and both EntityManagers are closed. If a worker
  were still running, its test rows are kept rather than deleted under it. After all runs,
  including the failing ones above, no test rows and no open InnoDB transactions were left.
- Not covered: a role change made at the same time as the request (only the sequential case is
  tested), and more than two simultaneous requests for these rules. Section 3 covers that only for
  copies and limits, at an earlier commit.

Lock order used everywhere: member row → loan row → book row. Fine creation locks the member.
Reserving locks the member, then the book. Promoting or expiring reservations locks the book
(in id order).

### Editing or deleting a book during a borrow (`BookEditRaceTest`, `975d7ac`)

Same method as the overlap tests above (lock tables, worker thread matched, no sleep).
Transaction A does what a borrow does: it locks the book row, takes one copy and writes the loan,
without committing. The librarian's edit or delete runs in a worker thread and must wait for A.

| Test | Expected | Without the lock (mutation, not committed) | `975d7ac` |
|---|---|---|---|
| edit during a borrow keeps the borrowed copy (3 copies, 1 borrowed → 2 available) | 2 available | FAIL: 3 available, the borrow was lost | PASS |
| edit to 0 copies during a borrow | refused: total below borrowed | FAIL: accepted | PASS |
| delete during a borrow | refused: 1 copy borrowed | PASS | PASS |
| title longer than 200 characters | clear message | – | PASS |
| delete a book with loan history | refused | – | PASS |
| `%` and `_` in the search | searched as text | – | PASS |

### Fine amount (decided)

The code and the tests use **10 RMB per overdue day, no maximum** (`FineService.FINE_PER_DAY`;
e2e case 51 expects 50 RMB for 5 days late). This value comes from the Requirements Document in
`docs/` (FR-21, page 6, repeated on page 8).

The earlier design draft on `main` (`docs/detailed-design/01-business-rules.md`, FN-01/FN-02)
proposed **1 MAD per day, at most 50 MAD per loan**. That draft labelled the values as proposals.
They were replaced by the Requirements Document value in commit `9ec613f`.

**Decision (10/12/2026):** the team keeps 10 RMB per overdue day, no maximum, as in the
Requirements Document (decision D-01 in `docs/decisions.md`). The 1 MAD/day proposal is dropped,
and the fine tests check the final rule.

## 4. Non-functional requirements

| ID | How it was checked | Result |
|---|---|---|
| NFR-01 Performance | Measured with 10 008 books (10 000 added by SQL), server times with curl: dashboard 0.01 s, catalogue API page 0.02 s, catalogue search 0.03 s, `/books` search by title / author / category 0.01–0.02 s, reports 0.01 s, CSV export of all books 0.05 s. `/books` without a filter first sent all 10 008 rows (11.7 MB, 1.6 s to render in the browser on the same machine); it is now paged, 50 books per page: 64 KB and 0.03 s for any page. Not measured over a real network. | PASS |
| NFR-02 Security | Passwords hashed with PBKDF2 + salt (test "FR-03"); all queries use JPA parameters, no string-built SQL with user input. | PASS |
| NFR-03 Security | Every protected page refuses users without the right role (403) or without login (redirect) – tests "FR-05 …". Every form sent by a logged-in user needs the session's CSRF token (tests "CSRF: …"). | PASS |
| NFR-04 Usability | Each refused action shows a clear message (limit reached, unpaid fines, reserved, …) – checked in the tests above. | PASS |
| NFR-05 Compatibility | Pages checked in Chrome at desktop and mobile width (menu button, scrolling tables). | PASS |
| NFR-06 Reliability | Loan + stock in one transaction; concurrency test. | PASS |
| NFR-07 Maintainability | Layers model / dao / service / web; team coding standards. | PASS |
| NFR-08 Portability | Runs on Tomcat 10.1 with Java 21. | PASS |
| NFR-09 Data integrity | CHECK constraints + row locks; last test case checks no negative or too-high stock. | PASS |

## 5. Bugs found and fixed during testing

| Bug | Fix |
|---|---|
| Login returned HTTP 500 when the request had no session yet | session id renewed only when a session exists |
| Sidebar icons showed as `ð` | `pageEncoding="UTF-8"` in the shared layout |
| Members could add, edit and delete books | server-side role check in `BookServlet` |
| Deleting a book with loan history crashed (foreign key) | refused with a clear message |
| Two simultaneous requests could pass the borrowing limit or lose a returned copy | row locks and checks inside the transaction |
| Librarians saw member links that answered 403 | menus depend on the role |
| A fine or reservation created just before a borrow/renewal transaction was not seen (found in review) | fine and reservation checks repeated inside the transaction, after locking member and book (`8e6c643`) |
| Role not re-checked inside the borrow/renewal transaction (found in review) | `canBorrow` checked on the locked member (`02ccb0b`) |
| An expired READY reservation could block borrowing until `expireOld()` ran (found in review) | expired READY reservations no longer keep a copy (`02ccb0b`) |
| Overlap tests used elapsed time, which did not prove a lock wait (found in review) | they wait for MySQL to report the lock wait, and clean up on failure (`98a0485`) |
| Overlap tests did not check that the waiting thread was the worker; any error skipped them (found in review) | worker and writer thread ids matched in `data_lock_waits`; skip only for instrumentation errors (`1f081ef`) |
| After the merge, `/admin/users` was mapped by two servlets, so Tomcat refused to deploy | one user-management servlet kept (Badr's, with CSRF) (`58da69b`) |
| Login could be locked for any account by anyone typing its username | failed attempts counted per username and client address (`58da69b`) |
| Members got 403 on a book's page, so they could not reach Borrow / Reserve there | details open to every logged-in user; edit and delete stay staff only (`6fa2f6f`) |
| Only the user-management forms were protected against CSRF | token checked for every POST of a logged-in user, field added to every form (`6fa2f6f`) |
| Form data read before UTF-8 was set would turn Arabic text into `?` | the filter sets UTF-8 before reading any parameter; tested with an Arabic title (`6fa2f6f`) |
| Editing a book while a member borrowed it lost the borrow (available count written back from an old read) | edit and delete lock the book row and read the borrowed count from it (`975d7ac`) |
| Book title, author, ISBN or category longer than the column gave HTTP 500 | clear message with the maximum length (`975d7ac`) |
| Catalogue: "Borrow" went to the borrow page without the book; no Reserve; staff saw Borrow | button per book: Borrow / Reserve / Manage this book (`975d7ac`) |
| Trying 10 000 made-up usernames cleared every login lockout | only quiet, unlocked entries are dropped; old failures expire (`975d7ac`) |
| `/api/stats` gave the number of members to every user | staff only (`975d7ac`) |
| A disabled member, or a librarian set back to STUDENT, kept the old access in an open session until logout | the account is read again on every request: disabled → logged out, role change → applies at once (`5236b93`) |
| FR-06: the admin could not edit a member's name or email | "Edit" per user; members edit their own details in Profile (`5236b93`) |
| `/books` sent every book (11.7 MB with 10 000 books) | 50 books per page, filters kept (`5236b93`) |
| `GET /logout` logged the member out, so any website could do it with a link or an image | logout is a POST with the CSRF token; GET only asks (`f710304`) |
| Number of copies that is not a whole number was saved as 0 | refused with a message; at most 1000 copies per title (`5236b93`) |
| Each redeploy left the JPA pool and the MySQL driver thread running (memory leak) | closed when the application stops (`975d7ac`) |
