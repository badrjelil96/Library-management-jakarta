#!/usr/bin/env bash
# End-to-end test of the whole application through HTTP (real login, real pages).
#
# !! Use a TEST database only: the script empties loans, fines and reservations. !!
#
# Before running:
#   1. mysql -u root < database/library_db.sql      (fresh database, admin = CHANGE_ME)
#   2. deploy the WAR on Tomcat (context /library) and start it
#   3. TEST_PASSWORD=<any 8+ char password> bash tests/e2e-test.sh
#
# Optional: BASE (default http://localhost:8080/library), MYSQL (default "mysql -uroot").
# Each check prints PASS or FAIL; the last line gives the totals (see docs/testing/test-report.md).

B=${BASE:-http://localhost:8080/library}
MYSQL=${MYSQL:-mysql -uroot}
PW=${TEST_PASSWORD:?set TEST_PASSWORD (8+ characters)}
D=$(mktemp -d)
trap 'rm -rf "$D"' EXIT

sql() { $MYSQL library_db -N -e "$1" | tr -d '\r'; }
pass=0; fail=0
check() { if echo "$2" | grep -q -- "$3"; then echo "PASS  $1"; pass=$((pass+1)); else echo "FAIL  $1  (expected: $3)"; fail=$((fail+1)); fi; }
code() { curl -s -o /dev/null -w '%{http_code}' -b "$1" "$B$2"; }
get()  { curl -s -L -b "$1" -c "$1" "$B$2"; }
# Every logged-in POST carries the session's CSRF token, read from a page that has forms.
tok()  { curl -s -b "$1" -c "$1" "$B/profile" | grep -o 'name="csrf" value="[^"]*"' | head -1 | sed 's/.*value="//; s/"$//'; }
post() { curl -s -L -b "$1" -c "$1" "$B$2" --data "csrf=$(tok "$1")&$3"; }
# Same as post, but prints only the HTTP status (no redirects followed).
pcode() { curl -s -o /dev/null -w '%{http_code}' -b "$1" -c "$1" "$B$2" --data "csrf=$(tok "$1")&$3"; }
login() { rm -f "$1"; curl -s -o /dev/null -c "$1" "$B/login" --data-urlencode "username=$2" --data-urlencode "password=$PW"; }
uid() { sql "SELECT id FROM users WHERE username='$1'"; }
bid() { sql "SELECT id FROM books WHERE isbn='$1'"; }
A=$D/admin; L=$D/lib; S=$D/s1; S2=$D/s2; T=$D/t1

for i in $(seq 1 90); do [ "$(curl -s -o /dev/null -w '%{http_code}' "$B/login")" = 200 ] && break; sleep 1; done

echo "== Module 1: setup, accounts, roles"
check "FR-05 not logged in -> /login" "$(curl -s -o /dev/null -w '%{redirect_url}' "$B/loans/my")" "/login"
check "first start: /setup open" "$(code $D/x /setup)" "200"
check "setup: confirmation must match" "$(curl -s "$B/setup" --data-urlencode "password=$PW" --data-urlencode "confirm=other-pass")" "does not match"
check "setup: admin password saved" "$(curl -s "$B/setup" --data-urlencode "password=$PW" --data-urlencode "confirm=$PW")" "Admin password saved"
check "setup closed afterwards (404)" "$(code $D/x /setup)" "404"
check "FR-03 password stored hashed" "$(sql "SELECT password_hash LIKE '%:%' AND password_hash <> '$PW' FROM users WHERE username='admin'")" "^1$"
check "FR-02 wrong password refused" "$(curl -s "$B/login" --data 'username=admin&password=wrong-pass')" "Wrong username or password"
login $A admin
check "FR-02 admin logged in" "$(get $A /dashboard)" "Administrator"
# User management forms carry a CSRF token taken from the page.
csrf() { get $A /admin/users | grep -o 'name="csrf" value="[^"]*"' | head -1 | sed 's/.*value="//; s/"$//'; }
add() { post $A /admin/users "csrf=$(csrf)&action=create&username=$1&fullName=$2&email=$1@example.test&role=$3&password=$PW"; }
check "FR-06 user form without CSRF token refused (403)" "$(curl -s -o /dev/null -w '%{http_code}' -b $A "$B/admin/users" --data 'action=create&username=x9&fullName=X+Nine&role=STUDENT&password=12345678')" "403"
check "FR-06 admin adds a librarian" "$(add librarian1 'Test+Librarian' LIBRARIAN)" "User librarian1 created"
check "FR-06 admin adds a teacher" "$(add teacher1 'Test+Teacher' TEACHER)" "User teacher1 created"
check "FR-06 admin adds a student" "$(add student2 'Second+Student' STUDENT)" "User student2 created"
check "FR-06 duplicate username refused" "$(add teacher1 'Again' TEACHER)" "already taken"
check "FR-06 admin edits a member's name and email" "$(post $A /admin/users "csrf=$(csrf)&action=edit&id=$(uid teacher1)&fullName=Test+Teacher&email=teacher1%40uni.test")" "Details of Test Teacher saved"
check "FR-06 edit stored" "$(sql "SELECT email FROM users WHERE username='teacher1'")" "^teacher1@uni.test$"
check "FR-06 edit refuses a bad email" "$(post $A /admin/users "csrf=$(csrf)&action=edit&id=$(uid teacher1)&fullName=Test+Teacher&email=not-an-email")" "Email is not valid"
check "FR-01 student registers" "$(curl -s -L "$B/register" --data-urlencode username=student1 --data-urlencode 'fullName=Test Student' --data-urlencode email=s1@example.test --data-urlencode "password=$PW" --data-urlencode "confirm=$PW")" "Account created"
check "FR-01 registered as STUDENT" "$(sql "SELECT role FROM users WHERE username='student1'")" "^STUDENT$"
check "AC-01 asking for TEACHER at registration still gives STUDENT" "$(curl -s -o /dev/null "$B/register" --data "username=sneaky1&fullName=Sneaky+One&role=TEACHER&password=$PW&confirm=$PW"; sql "SELECT role FROM users WHERE username='sneaky1'")" "^STUDENT$"
check "FR-01 short password refused" "$(curl -s "$B/register" --data 'username=bad1&fullName=Bob+Short&password=short&confirm=short')" "at least 8 characters"
login $S student1; login $S2 student2; login $T teacher1; login $L librarian1
check "FR-05 student cannot open members (403)" "$(code $S /admin/users)" "403"
check "FR-05 librarian cannot open members (403)" "$(code $L /admin/users)" "403"
check "FR-05 student cannot open reports (403)" "$(code $S /admin/reports)" "403"
check "FR-05 student cannot open returns (403)" "$(code $S /admin/returns)" "403"

echo "== Module 2: books"
check "FR-10 student sees the catalogue" "$(get $S /books)" "Clean Code"
check "FR-11 search by author" "$(get $S '/books?author=Bloch')" "Effective Java"
check "FR-12 filter by category" "$(get $S '/books?category=Networks')" "Computer Networking"
check "FR-05 student cannot open add form (403)" "$(code $S '/books?action=new')" "403"
check "FR-05 student cannot delete (403)" "$(pcode $S /books "action=delete&id=1")" "403"
check "FR-07 librarian adds a book" "$(post $L /books 'action=save&title=Test+Book&author=Tester&isbn=TEST-1&category=Test&totalCopies=1')" "Book added"
check "FR-14 duplicate ISBN refused" "$(post $L /books 'action=save&title=Other&author=X&isbn=TEST-1&category=Test&totalCopies=1')" "ISBN already exists"
X=$(bid TEST-1)
check "FR-13 available = total on add" "$(sql "SELECT available_copies FROM books WHERE id=$X")" "^1$"
check "copies must be a number" "$(post $L /books 'action=save&title=Bad&author=X&isbn=BAD-1&category=Test&totalCopies=abc')" "must be a whole number"
check "NFR-01 book list is paged (page 1 of 1 here)" "$(get $S /books)" "page 1 of 1"

echo "== Module 3: borrow, renew, return"
C1=$(bid 9780132350884); C2=$(bid 9780262046305); C3=$(bid 9780132774208); C4=$(bid 9780134685991)
check "FR-15 borrow" "$(post $S /loans/borrow bookId=$C1)" "Book borrowed. Due date"
check "FR-17 due date = 14 days" "$(sql "SELECT DATEDIFF(due_date, borrow_date) FROM borrow_records WHERE book_id=$C1")" "^14$"
check "NFR-06 copies 3 -> 2" "$(sql "SELECT available_copies FROM books WHERE id=$C1")" "^2$"
check "BR-07 same book twice refused" "$(post $S /loans/borrow bookId=$C1)" "You already borrowed this book"
post $S /loans/borrow bookId=$C2 >/dev/null; post $S /loans/borrow bookId=$C3 >/dev/null
check "FR-16 4th book refused (limit 3)" "$(post $S /loans/borrow bookId=$C4)" "Borrowing limit reached (3 books)"
LID=$(sql "SELECT id FROM borrow_records WHERE book_id=$C1")
check "FR-19 renew once" "$(post $S /loans/renew loanId=$LID)" "Loan renewed"
check "FR-19 second renew refused" "$(post $S /loans/renew loanId=$LID)" "Already renewed"
check "teacher loan = 30 days" "$(get $T "/loans/borrow?bookId=$C4")" "(30 days)"
check "FR-09 book with borrowed copies cannot be deleted" "$(post $L /books "action=delete&id=$C1")" "currently borrowed"
check "FR-07 librarian adds and deletes a new book" "$(post $L /books "action=save&title=Tmp&author=T&isbn=TMP-1&category=Test&totalCopies=2" >/dev/null; post $L /books "action=delete&id=$(bid TMP-1)")" "Book deleted"
check "FR-18 librarian finds the loan" "$(get $L '/admin/returns?q=student1')" "Test Student"
check "FR-18 on-time return" "$(post $L /admin/returns loanId=$LID)" "Book returned on time"
check "FR-18 copies back to 3" "$(sql "SELECT available_copies FROM books WHERE id=$C1")" "^3$"
check "FR-20 history" "$(get $S /loans/history)" "RETURNED"

echo "== Module 4: fines"
L2=$(sql "SELECT id FROM borrow_records WHERE book_id=$C2 AND return_date IS NULL")
sql "UPDATE borrow_records SET borrow_date=DATE_SUB(CURDATE(),INTERVAL 20 DAY), due_date=DATE_SUB(CURDATE(),INTERVAL 5 DAY) WHERE id=$L2"
check "overdue shown to the member" "$(get $S /loans/my)" "5 day(s) late"
check "dashboard reminder for a late loan" "$(get $S /dashboard)" "is 5 day(s) late: return it today"
check "BR-05 overdue book blocks borrowing" "$(post $S /loans/borrow bookId=$C4)" "Return your overdue book first"
check "FR-26 report lists the overdue loan" "$(get $L /admin/reports)" "Introduction to Algorithms"
check "FR-21 late return creates a 50 RMB fine" "$(post $L /admin/returns loanId=$L2)" "Fine: 50.00 RMB"
check "FR-21 fine stored once" "$(sql "SELECT COUNT(*), MAX(amount) FROM fines WHERE borrow_record_id=$L2")" "1	50.00"
check "FR-22 member sees unpaid fine" "$(get $S /fines)" "50.00 RMB"
check "FR-22 dashboard warns about fines" "$(get $S /dashboard)" "unpaid fines"
check "BR-04 unpaid fine blocks borrowing" "$(post $S /loans/borrow bookId=$C4)" "unpaid fines"
L3=$(sql "SELECT id FROM borrow_records WHERE book_id=$C3 AND return_date IS NULL")
check "RN-04 unpaid fine blocks renewal" "$(post $S /loans/renew loanId=$L3)" "unpaid fines"
check "FR-22 librarian sees unpaid fines" "$(get $L /admin/fines)" "Test Student"
F=$(sql "SELECT id FROM fines WHERE borrow_record_id=$L2")
check "FR-22 student cannot mark paid (403)" "$(pcode $S /admin/fines "fineId=$F")" "403"
check "FR-22 librarian marks paid" "$(post $L /admin/fines fineId=$F)" "Fine marked as paid"
check "FR-22 cannot pay twice" "$(post $L /admin/fines fineId=$F)" "already paid"
check "BR-04 member can borrow again" "$(post $S /loans/borrow bookId=$C4)" "Book borrowed"

echo "== Module 4: reservations"
check "FR-23 reserve refused while a copy is free" "$(post $S2 /reservations "action=reserve&bookId=$X")" "A copy is available"
check "borrow last copy of the test book" "$(post $T /loans/borrow bookId=$X)" "Book borrowed"
sql "UPDATE borrow_records SET due_date=DATE_ADD(CURDATE(),INTERVAL 1 DAY) WHERE book_id=$X AND return_date IS NULL"
check "dashboard reminder: loan due tomorrow" "$(get $T /dashboard)" "is due tomorrow"
check "FR-23 student2 reserves" "$(post $S2 /reservations "action=reserve&bookId=$X")" "Book reserved"
check "FR-23 reserve twice refused" "$(post $S2 /reservations "action=reserve&bookId=$X")" "already reserved"
check "FR-23 student1 reserves (2nd in queue)" "$(post $S /reservations "action=reserve&bookId=$X")" "Book reserved"
check "queue position shown" "$(get $S /reservations)" "Position in queue: 2"
LT=$(sql "SELECT id FROM borrow_records WHERE book_id=$X AND return_date IS NULL")
check "RN-04 renewal refused while others wait" "$(post $T /loans/renew loanId=$LT)" "Book reserved by another member"
check "return of the reserved book" "$(post $L /admin/returns loanId=$LT)" "Book returned"
check "FR-24 first in queue is READY" "$(sql "SELECT status FROM reservations WHERE user_id=$(uid student2) AND book_id=$X")" "^READY$"
check "FR-24 notification on dashboard" "$(get $S2 /dashboard)" "is back and kept for you"
check "BR-09 kept copy refused to others" "$(post $T /loans/borrow bookId=$X)" "reserved for another member"
check "librarian sees open reservations" "$(get $L /admin/reservations)" "Second Student"
RS2=$(sql "SELECT id FROM reservations WHERE user_id=$(uid student2) AND book_id=$X")
check "cancel READY reservation" "$(post $S2 /reservations "action=cancel&id=$RS2")" "Reservation cancelled"
check "next member becomes READY" "$(sql "SELECT status FROM reservations WHERE user_id=$(uid student1) AND book_id=$X")" "^READY$"
check "READY member borrows the kept copy" "$(post $S /loans/borrow bookId=$X)" "Book borrowed"
check "reservation FULFILLED" "$(sql "SELECT status FROM reservations WHERE user_id=$(uid student1) AND book_id=$X")" "^FULFILLED$"
sql "UPDATE reservations SET status='READY', notified_at=DATE_SUB(CURDATE(),INTERVAL 5 DAY), expires_at=DATE_SUB(CURDATE(),INTERVAL 2 DAY) WHERE id=$RS2"
get $S2 /reservations >/dev/null
check "RS-03 old READY reservation expires" "$(sql "SELECT status FROM reservations WHERE id=$RS2")" "^EXPIRED$"

echo "== Module 5: reports"
R=$(get $L /admin/reports)
check "FR-25 most borrowed books" "$R" "Most borrowed books"
check "FR-25 most active members" "$R" "Most active members"
check "FR-27 monthly statistics" "$R" "Monthly borrowing"
check "reports show paid fines" "$R" "50.00 RMB paid"

echo "== Security and accounts"
check "member edits own details in Profile" "$(post $T /profile "action=details&fullName=Test+Teacher&email=t1%40uni.test")" "Your details were saved"
check "Profile details stored" "$(sql "SELECT email FROM users WHERE username='teacher1'")" "^t1@uni.test$"
check "member stats API hides the member count" "$(get $T /api/stats)" '^{"titles"'
check "staff stats API has the member count" "$(get $L /api/stats)" '^{"users":'
check "too long book title refused with a message (no 500)" "$(post $L /books "action=save&title=$(printf 'x%.0s' $(seq 1 201))&author=A&isbn=LONG-1&category=Test&totalCopies=1")" "Title is too long"
check "% in book search is text, not a wildcard" "$(get $T '/books?title=Clean%25Code' | grep -c 'Clean Code</b>')" "^0$"
check "lockout after 5 wrong passwords" "$(for i in 1 2 3 4 5; do curl -s -o /dev/null "$B/login" --data 'username=nobody1&password=wrong-pass'; done; curl -s "$B/login" --data 'username=nobody1&password=wrong-pass')" "Too many attempts"
check "CSRF: borrow without token refused (403)" "$(curl -s -o /dev/null -w '%{http_code}' -b $T "$B/loans/borrow" --data "bookId=1")" "403"
check "CSRF: borrow with a wrong token refused (403)" "$(curl -s -o /dev/null -w '%{http_code}' -b $T "$B/loans/borrow" --data "csrf=forged&bookId=1")" "403"
check "CSRF: book delete without token refused (403)" "$(curl -s -o /dev/null -w '%{http_code}' -b $L "$B/books" --data "action=delete&id=1")" "403"
P=$(get $L /books); check "CSRF: every POST form on the staff book list has the token" "$(echo "$P" | grep -ciE '<form[^>]*method="post"') $(echo "$P" | grep -c 'name="csrf"')" "^\([1-9][0-9]*\) \1$"
check "member can open book details (no 403)" "$(code $T '/books?action=view&id=1')" "200"
check "details page offers Borrow or Reserve to members" "$(get $T '/books?action=view&id=1')" "Borrow this book"
check "UTF-8 form data kept (Arabic book title)" "$(post $L /books "action=save&title=%D9%83%D8%AA%D8%A7%D8%A8&author=A&isbn=AR-1&category=Test&totalCopies=1" >/dev/null; sql "SELECT HEX(title) FROM books WHERE isbn='AR-1'")" "^D983D8AAD8A7D8A8$"
post $L /books "action=delete&id=$(bid AR-1)" >/dev/null
check "login without a session cookie works (no 500)" "$(curl -s -o /dev/null -w '%{http_code}' "$B/login" --data-urlencode username=teacher1 --data-urlencode "password=$PW")" "302"
check "no /db-test page (404)" "$(code $A /db-test)" "404"
check "pages are UTF-8 (title not garbled)" "$(get $A /dashboard)" "Dashboard · UniLibrary"
check "staff menu has no member-only links" "$(get $L /dashboard | grep -c 'href="[^"]*/loans/my"')" "^0$"
check "member menu has My fines" "$(get $T /dashboard)" 'href="[^"]*/fines"'
check "FR-06 admin disables student2" "$(post $A /admin/users "csrf=$(csrf)&action=toggle&id=$(uid student2)&to=DISABLED")" "Account disabled"
check "BR-06 disabled account is logged out at once (open session)" "$(curl -s -o /dev/null -w '%{redirect_url}' -b $S2 "$B/loans/my")" "/login"
check "BR-06 disabled account cannot log in" "$(curl -s "$B/login" --data-urlencode username=student2 --data-urlencode "password=$PW")" "Wrong username or password"
check "admin cannot disable himself" "$(post $A /admin/users "csrf=$(csrf)&action=toggle&id=$(uid admin)&to=DISABLED")" "cannot change your own account"
check "role change applies at once: librarian set to STUDENT loses /admin (403)" "$(post $A /admin/users "csrf=$(csrf)&action=role&id=$(uid librarian1)&role=STUDENT" >/dev/null; code $L /admin/fines)" "403"
post $A /admin/users "csrf=$(csrf)&action=role&id=$(uid librarian1)&role=LIBRARIAN" >/dev/null
check "role given back: librarian opens /admin again" "$(code $L /admin/fines)" "200"
check "XSS: names are escaped" "$(curl -s "$B/register" --data-urlencode username=xss1 --data-urlencode 'fullName=<script>x</script>' --data-urlencode "password=$PW" --data-urlencode "confirm=$PW" >/dev/null; get $A '/admin/users?q=xss1')" "&lt;script&gt;"
check "GET /logout only asks, it does not log out" "$(get $S /logout >/dev/null; code $S /loans/my)" "200"
check "logout without token refused (403)" "$(curl -s -o /dev/null -w '%{http_code}' -b $S "$B/logout" --data "")" "403"
pcode $S /logout "" >/dev/null
check "after logout -> /login" "$(curl -s -o /dev/null -w '%{redirect_url}' -b $S "$B/loans/my")" "/login"
check "NFR-09 copies never negative" "$(sql 'SELECT COUNT(*) FROM books WHERE available_copies < 0 OR available_copies > total_copies')" "^0$"

echo "---- $pass passed, $fail failed"
[ "$fail" = 0 ]
