#!/usr/bin/env bash
# Concurrency test (NFR-06, NFR-09): simultaneous HTTP requests, then a check of the database.
# Run it AFTER tests/e2e-test.sh on the same database (it uses the admin and librarian1 accounts
# made there, and registers its own students). Same variables as the e2e test:
#   TEST_PASSWORD=<the e2e password> MYSQL="mysql -u root" bash tests/concurrency-test.sh [rounds]
set -u
B=${BASE_URL:-http://localhost:8080/library}
PW=${TEST_PASSWORD:?set TEST_PASSWORD}
MYSQL=${MYSQL:-mysql -u root}
ROUNDS=${1:-5}
D=$(mktemp -d)
pass=0; fail=0

sql() { $MYSQL library_db -N -e "$1" | tr -d '\r'; }
check() { if [ "$2" = "$3" ]; then echo "PASS  $1"; pass=$((pass+1)); else echo "FAIL  $1  (got: $2, expected: $3)"; fail=$((fail+1)); fi; }
login() { rm -f "$1"; curl -s -o /dev/null -c "$1" "$B/login" --data-urlencode "username=$2" --data-urlencode "password=$PW"; }
tok() { curl -s -b "$1" -c "$1" "$B/profile" | grep -o 'name="csrf" value="[^"]*"' | head -1 | sed 's/.*value="//; s/"$//'; }
uid() { sql "SELECT id FROM users WHERE username='$1'"; }
# N requests at the same moment: every request is started, then the script waits for all of them.
burst() { local jar=$1 path=$2 t; shift 2; t=$(tok "$jar"); for data in "$@"; do curl -s -o /dev/null -b "$jar" "$B$path" --data "csrf=$t&$data" & done; wait; }

# Own members (students, limit 3): registered once, reused by later runs.
for u in conc1 conc2; do
  curl -s -o /dev/null "$B/register" --data-urlencode "username=$u" --data-urlencode "fullName=Concurrency $u" \
       --data-urlencode "password=$PW" --data-urlencode "confirm=$PW"
done
C1=$(uid conc1); C2=$(uid conc2)
[ -n "$C1" ] && [ -n "$C2" ] || { echo "could not create the test members"; exit 1; }
login $D/c1 conc1; login $D/c2 conc2; login $D/lib librarian1; login $D/adm admin

reset() {   # no loans, fines or reservations for the test members; fresh test books
  sql "DELETE FROM fines WHERE user_id IN ($C1,$C2); DELETE FROM reservations WHERE user_id IN ($C1,$C2);
       DELETE FROM borrow_records WHERE user_id IN ($C1,$C2); DELETE FROM books WHERE isbn LIKE 'CONC-%';
       INSERT INTO books (title, author, isbn, category, total_copies, available_copies) VALUES
       ('Conc Three','T','CONC-3','Test',3,3), ('Conc One','T','CONC-1','Test',1,1),
       ('Conc Two','T','CONC-2','Test',2,2), ('Conc A','T','CONC-A','Test',1,1),
       ('Conc B','T','CONC-B','Test',1,1), ('Conc C','T','CONC-C','Test',1,1), ('Conc D','T','CONC-D','Test',1,1)"
}
bid() { sql "SELECT id FROM books WHERE isbn='$1'"; }
open() { sql "SELECT COUNT(*) FROM borrow_records WHERE user_id=$1 AND return_date IS NULL $2"; }
avail() { sql "SELECT available_copies FROM books WHERE isbn='$1'"; }

for r in $(seq 1 "$ROUNDS"); do
  echo "== round $r"
  reset
  b3=$(bid CONC-3)
  burst $D/c1 /loans/borrow "bookId=$b3" "bookId=$b3" "bookId=$b3" "bookId=$b3" "bookId=$b3" "bookId=$b3"
  check "six requests of one student for the same book -> 1 loan" "$(open $C1 "AND book_id=$b3")" "1"
  check "  and 2 of 3 copies left" "$(avail CONC-3)" "2"

  b1=$(bid CONC-1)
  t1=$(tok $D/c1); t2=$(tok $D/c2)
  curl -s -o /dev/null -b $D/c1 "$B/loans/borrow" --data "csrf=$t1&bookId=$b1" &
  curl -s -o /dev/null -b $D/c2 "$B/loans/borrow" --data "csrf=$t2&bookId=$b1" &
  wait
  check "two members take the last copy -> 1 loan" "$(sql "SELECT COUNT(*) FROM borrow_records WHERE book_id=$b1")" "1"
  check "  and 0 copies left" "$(avail CONC-1)" "0"

  b2=$(bid CONC-2)
  t2=$(tok $D/c2); curl -s -o /dev/null -b $D/c2 "$B/loans/borrow" --data "csrf=$t2&bookId=$b2"
  t1=$(tok $D/c1); curl -s -o /dev/null -b $D/c1 "$B/loans/borrow" --data "csrf=$t1&bookId=$b2"
  l1=$(sql "SELECT id FROM borrow_records WHERE book_id=$b2 AND user_id=$C1"); l2=$(sql "SELECT id FROM borrow_records WHERE book_id=$b2 AND user_id=$C2")
  tl=$(tok $D/lib); ta=$(tok $D/adm)
  curl -s -o /dev/null -b $D/lib "$B/admin/returns" --data "csrf=$tl&loanId=$l1" &
  curl -s -o /dev/null -b $D/adm "$B/admin/returns" --data "csrf=$ta&loanId=$l2" &
  wait
  check "two staff record two returns of the same book -> both copies back" "$(avail CONC-2)" "2"

  # Give conc2 exactly 2 open loans (it may hold the CONC-1 copy from case 2). Its rows are
  # removed and the books of this round are not checked again, except the NFR-09 rule at the end.
  sql "DELETE FROM borrow_records WHERE user_id=$C2"
  for i in A B; do t2=$(tok $D/c2); curl -s -o /dev/null -b $D/c2 "$B/loans/borrow" --data "csrf=$t2&bookId=$(bid CONC-$i)"; done
  check "  student starts with 2 open loans" "$(open $C2 "")" "2"
  burst $D/c2 /loans/borrow "bookId=$(bid CONC-C)" "bookId=$(bid CONC-D)"
  check "two requests at the limit (2 of 3) -> 3 open loans, not 4" "$(open $C2 "")" "3"
done

check "NFR-09 copies never negative or above total" "$(sql 'SELECT COUNT(*) FROM books WHERE available_copies < 0 OR available_copies > total_copies')" "0"
reset; sql "DELETE FROM books WHERE isbn LIKE 'CONC-%'"
echo "---- $pass passed, $fail failed"
[ "$fail" = 0 ]
