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
| JUnit `BorrowPolicyRaceTest` (14 tests, `mvn package` with the test DB, lock tables readable) | `98a0485` | 10/12/2026 | **14 / 14 passed**, 0 skipped (and 5 more runs, all passed) | run at this commit |
| End-to-end `tests/e2e-test.sh` (fresh DB, WAR built from that commit) | `98a0485` | 10/12/2026 | **83 / 83 passed**, no exception in the Tomcat log | run at this commit |
| Concurrency script (section 3) | `c93bd92` | 08/12/2026 | 25 / 25 passed | earlier run; **not re-run** since, and the script is not in the repository |
| Browser check of all pages, desktop and mobile width | `c93bd92` | 08/12/2026 | no problem found | earlier run, manual |

Commits after `98a0485` change only this report.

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
| 9 | FR-06 admin adds a librarian | PASS |
| 10 | FR-06 admin adds a teacher | PASS |
| 11 | FR-06 admin adds a student | PASS |
| 12 | FR-06 duplicate username refused | PASS |
| 13 | FR-01 student registers | PASS |
| 14 | FR-01 registered as STUDENT | PASS |
| 15 | FR-01 short password refused | PASS |
| 16 | FR-05 student cannot open members (403) | PASS |
| 17 | FR-05 librarian cannot open members (403) | PASS |
| 18 | FR-05 student cannot open reports (403) | PASS |
| 19 | FR-05 student cannot open returns (403) | PASS |

### Module 2: books

| # | Test case | Result |
|---|---|---|
| 20 | FR-10 student sees the catalogue | PASS |
| 21 | FR-11 search by author | PASS |
| 22 | FR-12 filter by category | PASS |
| 23 | FR-05 student cannot open add form (403) | PASS |
| 24 | FR-05 student cannot delete (403) | PASS |
| 25 | FR-07 librarian adds a book | PASS |
| 26 | FR-14 duplicate ISBN refused | PASS |
| 27 | FR-13 available = total on add | PASS |

### Module 3: borrow, renew, return

| # | Test case | Result |
|---|---|---|
| 28 | FR-15 borrow | PASS |
| 29 | FR-17 due date = 14 days | PASS |
| 30 | NFR-06 copies 3 -> 2 | PASS |
| 31 | BR-07 same book twice refused | PASS |
| 32 | FR-16 4th book refused (limit 3) | PASS |
| 33 | FR-19 renew once | PASS |
| 34 | FR-19 second renew refused | PASS |
| 35 | teacher loan = 30 days | PASS |
| 36 | FR-09 book with borrowed copies cannot be deleted | PASS |
| 37 | FR-07 librarian adds and deletes a new book | PASS |
| 38 | FR-18 librarian finds the loan | PASS |
| 39 | FR-18 on-time return | PASS |
| 40 | FR-18 copies back to 3 | PASS |
| 41 | FR-20 history | PASS |

### Module 4: fines

| # | Test case | Result |
|---|---|---|
| 42 | overdue shown to the member | PASS |
| 43 | BR-05 overdue book blocks borrowing | PASS |
| 44 | FR-26 report lists the overdue loan | PASS |
| 45 | FR-21 late return creates a 50 RMB fine | PASS |
| 46 | FR-21 fine stored once | PASS |
| 47 | FR-22 member sees unpaid fine | PASS |
| 48 | FR-22 dashboard warns about fines | PASS |
| 49 | BR-04 unpaid fine blocks borrowing | PASS |
| 50 | RN-04 unpaid fine blocks renewal | PASS |
| 51 | FR-22 librarian sees unpaid fines | PASS |
| 52 | FR-22 student cannot mark paid (403) | PASS |
| 53 | FR-22 librarian marks paid | PASS |
| 54 | FR-22 cannot pay twice | PASS |
| 55 | BR-04 member can borrow again | PASS |

### Module 4: reservations

| # | Test case | Result |
|---|---|---|
| 56 | FR-23 reserve refused while a copy is free | PASS |
| 57 | borrow last copy of the test book | PASS |
| 58 | FR-23 student2 reserves | PASS |
| 59 | FR-23 reserve twice refused | PASS |
| 60 | FR-23 student1 reserves (2nd in queue) | PASS |
| 61 | queue position shown | PASS |
| 62 | RN-04 renewal refused while others wait | PASS |
| 63 | return of the reserved book | PASS |
| 64 | FR-24 first in queue is READY | PASS |
| 65 | FR-24 notification on dashboard | PASS |
| 66 | BR-09 kept copy refused to others | PASS |
| 67 | librarian sees open reservations | PASS |
| 68 | cancel READY reservation | PASS |
| 69 | next member becomes READY | PASS |
| 70 | READY member borrows the kept copy | PASS |
| 71 | reservation FULFILLED | PASS |
| 72 | RS-03 old READY reservation expires | PASS |

### Module 5: reports

| # | Test case | Result |
|---|---|---|
| 73 | FR-25 most borrowed books | PASS |
| 74 | FR-25 most active members | PASS |
| 75 | FR-27 monthly statistics | PASS |
| 76 | reports show paid fines | PASS |

### Security and accounts

| # | Test case | Result |
|---|---|---|
| 77 | FR-06 admin disables student2 | PASS |
| 78 | BR-06 disabled account cannot borrow | PASS |
| 79 | BR-06 disabled account cannot log in | PASS |
| 80 | admin cannot disable himself | PASS |
| 81 | XSS: names are escaped | PASS |
| 82 | after logout -> /login | PASS |
| 83 | NFR-09 copies never negative | PASS |

## 3. Concurrency test (NFR-06, NFR-09)

Five rounds of simultaneous requests, each followed by a check of the database:

| Case | Expected | Result |
|---|---|---|
| Six requests of one student for the same book at the same moment | only 1 loan | PASS ×5 |
| Two members take the last copy at the same moment | 1 loan, 0 copies left | PASS ×5 |
| Two librarians record two returns of the same book at the same moment | both copies back | PASS ×5 |
| Two requests of a student with 2 loans (limit 3) at the same moment | 3 open loans, not 4 | PASS ×5 |

Without the row locks in `BorrowService`, 7 of these 25 checks failed (copies lost or limit passed).

### Regression tests: checks repeated inside the borrow and renew transactions

`src/test/java/edu/library/service/BorrowPolicyRaceTest.java`, JUnit 5, against the test database:
`DB_USER=… DB_PASSWORD=… mvn test`. The class is skipped when either variable is missing
(JPAUtil needs both). It creates its own users and book and deletes them afterwards.

The same 14 tests (version of `98a0485`) were also run with the main code of earlier commits,
to check that each test catches the bug it was written for. The main code of `98a0485` is the
same as `02ccb0b`; only the tests changed.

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
  1. Transaction A takes the lock the real code takes: the member row for a fine, the book row
     for a promoted reservation, or the member and book rows for a new reservation. It writes the
     row and does not commit.
  2. The borrow or renewal request starts in a worker thread. Its first check cannot see the
     uncommitted row.
  3. The test reads `performance_schema.data_lock_waits` and `data_locks` until MySQL reports a lock
     request **blocked by A's thread**. It asserts that the requested lock is on the expected table
     (`users` for a fine, `books` for a reservation).
  4. Only then does A commit. The request must return the refusal message, and no loan, copy or
     renewal may change.

  The test fails if the request finishes without being blocked, if it is blocked on another table,
  or if MySQL reports no wait within 20 s. No sleep and no elapsed-time threshold is used.
  So these tests verify, through MySQL's own lock instrumentation, that the request was blocked by
  the conflicting transaction. They also verify that after the wait it sees the committed row and
  refuses.
- The tests do not check which row inside the table was waited on, or which exact statement of
  the request was waiting. They check that it was blocked by A on the expected table.
- Requirement for the overlap tests: the DB user needs `SELECT` on
  `performance_schema.data_lock_waits` and `performance_schema.data_locks`. Without it the 4 tests
  are **skipped** (not passed), with that message in the Surefire report. The run above had the
  grant: 0 skipped. The skip was also checked by removing the grant: 4 skipped, build succeeds.
- Mutation check: with the member lock removed from `borrow` (test copy only, not committed), both
  borrow overlap tests fail. One fails with "waited on a lock of the wrong table" (it waited on
  `books`). The other fails because the borrow went through: the transaction read its snapshot
  before taking the book lock and missed the new reservation.
- Cleanup, also on failure: A is rolled back if still open, the worker thread is awaited (MySQL's
  lock wait timeout is the last resort), and both EntityManagers are closed. If a worker were still
  running, its test rows are kept rather than deleted under it. After the runs, including the
  failing ones above, no test rows and no open InnoDB transactions were left.
- Not covered: a role change made at the same time as the request (only the sequential case is
  tested), and more than two simultaneous requests for these rules. Section 3 covers that only for
  copies and limits, at an earlier commit.

Lock order used everywhere: member row → loan row → book row. Fine creation locks the member.
Reserving locks the member, then the book. Promoting or expiring reservations locks the book
(in id order).

## 4. Non-functional requirements

| ID | How it was checked | Result |
|---|---|---|
| NFR-01 Performance | All pages answered in well under 1 s on the test machine; book search uses indexed columns and JPA queries. Not measured with 10 000 books. | PASS (small data) |
| NFR-02 Security | Passwords hashed with PBKDF2 + salt (test "FR-03"); all queries use JPA parameters, no string-built SQL with user input. | PASS |
| NFR-03 Security | Every protected page refuses users without the right role (403) or without login (redirect) – tests "FR-05 …". | PASS |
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
