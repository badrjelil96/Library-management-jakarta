package edu.library.service;

import edu.library.dao.BorrowRecordDao;
import edu.library.model.Book;
import edu.library.model.BorrowRecord;
import edu.library.model.Fine;
import edu.library.model.LoanStatus;
import edu.library.model.Reservation;
import edu.library.model.ReservationStatus;
import edu.library.model.User;
import edu.library.util.JPAUtil;
import edu.library.util.Tx;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Regression tests for the checks repeated inside the borrow and renew transactions.
 *
 * <p><b>Re-check tests</b> (sequential): the hook lets the first (fast) check pass, then commits a
 * blocking change (fine, reservation, role change) before the transaction starts. They prove that
 * the check inside the transaction is made and sees committed data. They do not overlap requests.
 *
 * <p><b>Overlap tests</b> (two transactions at the same time): transaction A takes the lock the real
 * code takes (member row for a fine, book row for a reservation), writes the row and does not commit.
 * The borrow/renew request runs in a worker thread; a test seam of BorrowService records the MySQL
 * thread of the worker's transaction. The test waits until MySQL reports, in
 * {@code performance_schema.data_lock_waits}, that exactly this worker thread is blocked by A's
 * thread, and checks the table of that lock. Only then does A commit. The request must refuse.
 * No sleep or timing is used.
 *
 * <p>Needs the test database: DB_USER and DB_PASSWORD (both required by JPAUtil) must be set,
 * otherwise the class is skipped. The overlap tests also need read access to the lock tables:
 * {@code GRANT SELECT ON performance_schema.data_lock_waits TO <user>} and the same for
 * {@code performance_schema.data_locks}; without it they are skipped with that message.
 * The class creates its own users and book and deletes them afterwards.
 */
@EnabledIfEnvironmentVariable(named = "DB_USER", matches = ".+")
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class BorrowPolicyRaceTest {

    /** Upper bound for waiting on MySQL to report the lock wait (only reached when the test fails). */
    private static final long LOCK_WAIT_DEADLINE_MS = 20_000;

    /** Set when a worker did not stop: its rows are then left in place instead of deleted under it. */
    private boolean workerStillRunning;

    private User member;
    private User other;
    private Book book;

    @BeforeEach
    void createData() {
        String tag = "race" + System.nanoTime();
        Tx.run(em -> {
            member = new User(tag + "m", "x", "Race Member", tag + "m@test.local", "STUDENT");
            other = new User(tag + "o", "x", "Race Other", tag + "o@test.local", "STUDENT");
            book = new Book("Race Book", "Tester", tag.substring(0, Math.min(20, tag.length())), "Test", 1);
            em.persist(member);
            em.persist(other);
            em.persist(book);
            return new ArrayList<>();
        });
    }

    @AfterEach
    void deleteData() {
        if (workerStillRunning) {
            System.err.println("BorrowPolicyRaceTest: a worker did not stop; test rows of users "
                    + member.getId() + ", " + other.getId() + " and book " + book.getId() + " were not deleted.");
            return;
        }
        Tx.run(em -> {
            for (String sql : List.of(
                    "DELETE FROM fines WHERE user_id IN (:u)",
                    "DELETE FROM reservations WHERE user_id IN (:u)",
                    "DELETE FROM borrow_records WHERE user_id IN (:u)",
                    "DELETE FROM users WHERE id IN (:u)")) {
                em.createNativeQuery(sql).setParameter("u", List.of(member.getId(), other.getId())).executeUpdate();
            }
            em.createNativeQuery("DELETE FROM books WHERE id = :b").setParameter("b", book.getId()).executeUpdate();
            return new ArrayList<>();
        });
    }

    // ================================================================== re-check tests (sequential)

    @Test
    void borrowRechecksFinesInsideTransaction() {
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean hasUnpaidFines(Integer userId) {
                boolean before = super.hasUnpaidFines(userId);   // false: no fine yet
                addUnpaidFine();                                 // a late return commits now
                return before;
            }
        });

        assertEquals(List.of("You have unpaid fines. Please pay them at the library desk first."),
                service.borrow(member, book.getId()));
        assertEquals(0, openLoans());
        assertEquals(1, availableCopies());
    }

    @Test
    void borrowRechecksReservationsInsideTransaction() {
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean isReservedForAnotherMember(Long bookId, Integer userId) {
                boolean before = super.isReservedForAnotherMember(bookId, userId);  // false: copy is free
                addReservation(other, ReservationStatus.READY, false);               // copy kept for other now
                return before;
            }
        });

        assertEquals(List.of("This copy is reserved for another member."), service.borrow(member, book.getId()));
        assertEquals(0, openLoans());
        assertEquals(1, availableCopies());
    }

    @Test
    void borrowRechecksRoleInsideTransaction() {
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean hasUnpaidFines(Integer userId) {
                setRole(member, "LIBRARIAN");                    // admin changes the role now
                return super.hasUnpaidFines(userId);
            }
        });

        assertEquals(List.of("Only students and teachers can borrow books."), service.borrow(member, book.getId()));
        assertEquals(0, openLoans());
        assertEquals(1, availableCopies());
    }

    @Test
    void renewRechecksFinesInsideTransaction() {
        Long loanId = openLoan();
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean hasUnpaidFines(Integer userId) {
                boolean before = super.hasUnpaidFines(userId);
                addUnpaidFine();
                return before;
            }
        });

        assertEquals(List.of("You have unpaid fines."), service.renew(member, loanId));
        assertEquals(0, renewCount(loanId));
    }

    @Test
    void renewRechecksReservationsInsideTransaction() {
        Long loanId = openLoan();
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean isReservedForAnotherMember(Long bookId, Integer userId) {
                boolean before = super.isReservedForAnotherMember(bookId, userId);  // false: nobody waits
                addReservation(other, ReservationStatus.WAITING, false);             // other member reserves now
                return before;
            }
        });

        assertEquals(List.of("Book reserved by another member."), service.renew(member, loanId));
        assertEquals(0, renewCount(loanId));
    }

    @Test
    void renewRechecksRoleInsideTransaction() {
        Long loanId = openLoan();
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean hasUnpaidFines(Integer userId) {
                setRole(member, "LIBRARIAN");
                return super.hasUnpaidFines(userId);
            }
        });

        assertEquals(List.of("Only students and teachers can renew books."), service.renew(member, loanId));
        assertEquals(0, renewCount(loanId));
    }

    @Test
    void borrowStillWorksWithoutRace() {
        List<String> errors = serviceWith(new LibraryPolicyHooks()).borrow(member, book.getId());

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(1, openLoans());
        assertEquals(0, availableCopies());
    }

    @Test
    void renewStillWorksWithoutRace() {
        Long loanId = openLoan();

        List<String> errors = serviceWith(new LibraryPolicyHooks()).renew(member, loanId);

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(1, renewCount(loanId));
    }

    // ================================================================== expired READY reservations

    @Test
    void expiredReadyReservationDoesNotBlockBorrow() {
        // The first check would expire it (expireOld); skip that so only the in-transaction check runs.
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean isReservedForAnotherMember(Long bookId, Integer userId) {
                addReservation(other, ReservationStatus.READY, true);   // READY, but its 3 days are over
                return false;
            }
        });

        List<String> errors = service.borrow(member, book.getId());

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(1, openLoans());
    }

    @Test
    void expiredReadyReservationDoesNotBlockRenew() {
        Long loanId = openLoan();
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean isReservedForAnotherMember(Long bookId, Integer userId) {
                addReservation(other, ReservationStatus.READY, true);
                return false;
            }
        });

        List<String> errors = service.renew(member, loanId);

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(1, renewCount(loanId));
    }

    // ================================================================== overlap tests (two threads)

    @Test
    void overlappingFineBlocksBorrow() throws Exception {
        List<String> result = overlap(em -> {                     // as FineService.createForLateLoan
            User u = em.find(User.class, member.getId(), LockModeType.PESSIMISTIC_WRITE);
            persistUnpaidFine(em, u);
        }, "users", service -> service.borrow(member, book.getId()));

        assertEquals(List.of("You have unpaid fines. Please pay them at the library desk first."), result);
        assertEquals(0, openLoans());
        assertEquals(1, availableCopies());
    }

    @Test
    void overlappingReservationBlocksBorrow() throws Exception {
        List<String> result = overlap(em -> {                     // as ReservationService.onBookReturned
            Book b = em.find(Book.class, book.getId(), LockModeType.PESSIMISTIC_WRITE);
            persistReservation(em, em.find(User.class, other.getId()), b, ReservationStatus.READY, false);
        }, "books", service -> service.borrow(member, book.getId()));

        assertEquals(List.of("This copy is reserved for another member."), result);
        assertEquals(0, openLoans());
        assertEquals(1, availableCopies());
    }

    @Test
    void overlappingFineBlocksRenew() throws Exception {
        Long loanId = openLoan();
        List<String> result = overlap(em -> {
            User u = em.find(User.class, member.getId(), LockModeType.PESSIMISTIC_WRITE);
            persistUnpaidFine(em, u);
        }, "users", service -> service.renew(member, loanId));

        assertEquals(List.of("You have unpaid fines."), result);
        assertEquals(0, renewCount(loanId));
    }

    @Test
    void overlappingReservationBlocksRenew() throws Exception {
        Long loanId = openLoan();
        List<String> result = overlap(em -> {                     // as ReservationService.reserve
            User u = em.find(User.class, other.getId(), LockModeType.PESSIMISTIC_WRITE);
            Book b = em.find(Book.class, book.getId(), LockModeType.PESSIMISTIC_WRITE);
            persistReservation(em, u, b, ReservationStatus.WAITING, false);
        }, "books", service -> service.renew(member, loanId));

        assertEquals(List.of("Book reserved by another member."), result);
        assertEquals(0, renewCount(loanId));
    }

    /**
     * Opens transaction A and runs {@code write} in it (locks, writes, flushes, no commit). Runs
     * {@code request} on a BorrowService in a worker thread; the service's test seam records the
     * MySQL thread of the worker's transaction. Waits until MySQL reports that this worker thread is
     * blocked by A's thread on {@code lockedTable}. Then commits A and returns the request's result.
     *
     * <p>Whatever happens (failed assertion, timeout, exception), A is rolled back if still open, so
     * the worker is released; the worker is awaited; both EntityManagers are closed. If the worker
     * still runs after that, {@link #workerStillRunning} keeps the test rows from being deleted.
     */
    private List<String> overlap(Consumer<EntityManager> write, String lockedTable,
                                 Function<BorrowService, List<String>> request) throws Exception {
        String problem = lockInstrumentationProblem();
        assumeTrue(problem == null, () -> "Overlap tests skipped: " + problem);

        AtomicLong workerThread = new AtomicLong(-1);
        BorrowService service = serviceWith(new LibraryPolicyHooks());
        service.onTransactionStarted(em -> workerThread.set(currentThreadId(em)));

        ExecutorService pool = Executors.newSingleThreadExecutor();
        EntityManager a = JPAUtil.createEntityManager();
        EntityManager monitor = JPAUtil.createEntityManager();
        try {
            a.getTransaction().begin();
            long writerThread = currentThreadId(a);
            write.accept(a);
            a.flush();

            Future<List<String>> worker = pool.submit(() -> request.apply(service));
            assertEquals(lockedTable, awaitLockWait(monitor, writerThread, workerThread, worker),
                    "the worker waited on a lock of the wrong table");
            a.getTransaction().commit();                         // release: the worker continues now

            return worker.get(30, TimeUnit.SECONDS);
        } finally {
            try {
                if (a.getTransaction().isActive()) a.getTransaction().rollback();
            } finally {
                a.close();
                pool.shutdown();
                // Released by the commit/rollback above; MySQL's lock wait timeout is the last resort.
                if (!pool.awaitTermination(70, TimeUnit.SECONDS)) {
                    workerStillRunning = true;
                    pool.shutdownNow();
                }
                monitor.close();
            }
        }
    }

    /**
     * Polls MySQL until it reports a lock wait whose requesting thread is the worker's transaction
     * and whose blocking thread is the writer, and returns the table of the requested lock.
     * Fails if the worker finishes first (it never waited) or after the deadline.
     */
    private String awaitLockWait(EntityManager monitor, long writerThread, AtomicLong workerThread,
                                 Future<?> worker) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(LOCK_WAIT_DEADLINE_MS);
        List<?> seen = List.of();
        while (true) {
            long workerId = workerThread.get();
            if (workerId >= 0) {
                assertNotEquals(writerThread, workerId, "worker and writer use the same MySQL thread");
                seen = monitor.createNativeQuery(
                        "SELECT w.REQUESTING_THREAD_ID, w.BLOCKING_THREAD_ID, l.OBJECT_NAME "
                                + "FROM performance_schema.data_lock_waits w "
                                + "JOIN performance_schema.data_locks l ON l.ENGINE_LOCK_ID = w.REQUESTING_ENGINE_LOCK_ID "
                                + "WHERE w.BLOCKING_THREAD_ID = :writer")
                        .setParameter("writer", writerThread).getResultList();
                for (Object row : seen) {
                    Object[] r = (Object[]) row;
                    if (((Number) r[0]).longValue() == workerId) return String.valueOf(r[2]);
                }
            }
            if (worker.isDone()) {
                fail("the worker finished without being blocked by the writer: " + worker.get());
            }
            if (System.nanoTime() > deadline) {
                fail("MySQL reported no wait of worker thread " + workerId + " on writer thread "
                        + writerThread + " within " + LOCK_WAIT_DEADLINE_MS + " ms; waits seen: " + describe(seen));
            }
            Thread.onSpinWait();
        }
    }

    private static String describe(List<?> rows) {
        StringBuilder sb = new StringBuilder("[");
        for (Object row : rows) sb.append(java.util.Arrays.toString((Object[]) row)).append(' ');
        return sb.append(']').toString();
    }

    /** performance_schema thread id of the connection used by this EntityManager's transaction. */
    private static long currentThreadId(EntityManager em) {
        return ((Number) em.createNativeQuery("SELECT PS_CURRENT_THREAD_ID()").getSingleResult()).longValue();
    }

    /** MySQL error codes meaning "no access to the lock tables" or "instrumentation not available". */
    private static final Set<Integer> INSTRUMENTATION_UNAVAILABLE = Set.of(
            1142,   // ER_TABLEACCESS_DENIED_ERROR: SELECT denied on a performance_schema table
            1227,   // ER_SPECIFIC_ACCESS_DENIED_ERROR
            1044,   // ER_DBACCESS_DENIED_ERROR: no access to performance_schema
            1146,   // ER_NO_SUCH_TABLE: data_lock_waits / data_locks missing (MySQL before 8.0)
            1305);  // ER_SP_DOES_NOT_EXIST: PS_CURRENT_THREAD_ID() missing (MySQL before 8.0.16)

    /**
     * Null when the lock tables can be used; otherwise why not. Only missing privileges, missing
     * tables/functions or performance_schema switched off give a reason (the tests are then
     * skipped). Any other error (connection, SQL, configuration) is thrown and fails the test.
     */
    private static String lockInstrumentationProblem() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            Number enabled = (Number) em.createNativeQuery("SELECT @@performance_schema").getSingleResult();
            if (enabled.intValue() != 1) return "performance_schema is OFF on the MySQL server.";
            currentThreadId(em);
            em.createNativeQuery("SELECT COUNT(*) FROM performance_schema.data_lock_waits").getSingleResult();
            em.createNativeQuery("SELECT COUNT(*) FROM performance_schema.data_locks WHERE 1 = 0").getSingleResult();
            return null;
        } catch (PersistenceException e) {
            for (Throwable t = e; t != null; t = t.getCause()) {
                if (t instanceof SQLException sql && INSTRUMENTATION_UNAVAILABLE.contains(sql.getErrorCode())) {
                    return "grant the DB user SELECT on performance_schema.data_lock_waits and "
                            + "performance_schema.data_locks (MySQL 8.0.16+). MySQL said: " + sql.getMessage();
                }
            }
            throw e;
        }
    }

    // ================================================================== helpers

    private BorrowService serviceWith(LoanPolicyHooks hooks) {
        return new BorrowService(new BorrowRecordDao(), hooks, Clock.systemDefaultZone());
    }

    private void addUnpaidFine() {
        Tx.run(em -> {
            persistUnpaidFine(em, em.find(User.class, member.getId()));
            return new ArrayList<>();
        });
    }

    /** A returned late loan with its unpaid fine (the loan does not use a copy). */
    private void persistUnpaidFine(EntityManager em, User u) {
        LocalDate today = LocalDate.now();
        BorrowRecord old = new BorrowRecord(u, em.find(Book.class, book.getId()), today.minusDays(20), today.minusDays(6));
        old.setReturnDate(today.minusDays(1));
        old.setStatus(LoanStatus.RETURNED_LATE);
        em.persist(old);
        em.persist(new Fine(u, old, 5, FineService.amountFor(5), today));
    }

    private void addReservation(User who, ReservationStatus status, boolean expired) {
        Tx.run(em -> {
            persistReservation(em, em.find(User.class, who.getId()), em.find(Book.class, book.getId()), status, expired);
            return new ArrayList<>();
        });
    }

    private void persistReservation(EntityManager em, User u, Book b, ReservationStatus status, boolean expired) {
        Reservation r = new Reservation(u, b, LocalDateTime.now().minusDays(expired ? 10 : 0));
        r.setStatus(status);
        if (status == ReservationStatus.READY) {
            LocalDate notified = expired ? LocalDate.now().minusDays(5) : LocalDate.now();
            r.setNotifiedAt(notified);
            r.setExpiresAt(notified.plusDays(ReservationService.HOLD_DAYS));
        }
        em.persist(r);
    }

    private void setRole(User who, String role) {
        Tx.run(em -> {
            em.find(User.class, who.getId()).setRole(role);
            return new ArrayList<>();
        });
    }

    /** An open loan of the only copy, due in 10 days, never renewed. */
    private Long openLoan() {
        Long[] id = new Long[1];
        Tx.run(em -> {
            Book b = em.find(Book.class, book.getId());
            b.setAvailableCopies(0);
            LocalDate today = LocalDate.now();
            BorrowRecord loan = new BorrowRecord(em.find(User.class, member.getId()), b, today.minusDays(4), today.plusDays(10));
            em.persist(loan);
            em.flush();
            id[0] = loan.getId();
            return new ArrayList<>();
        });
        return id[0];
    }

    private long openLoans() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery("SELECT COUNT(r) FROM BorrowRecord r WHERE r.user.id = :u AND r.returnDate IS NULL",
                    Long.class).setParameter("u", member.getId()).getSingleResult();
        }
    }

    private int availableCopies() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.find(Book.class, book.getId()).getAvailableCopies();
        }
    }

    private int renewCount(Long loanId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.find(BorrowRecord.class, loanId).getRenewCount();
        }
    }
}
