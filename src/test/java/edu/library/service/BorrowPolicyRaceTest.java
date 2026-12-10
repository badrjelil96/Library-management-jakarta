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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * The borrow/renew request runs in a worker thread. The test then waits until MySQL itself reports,
 * in {@code performance_schema.data_lock_waits}, a lock request blocked by A, and checks the table
 * of that lock. Only then does A commit. The request must refuse. No sleep or timing is used.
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
        }, "users", () -> serviceWith(new LibraryPolicyHooks()).borrow(member, book.getId()));

        assertEquals(List.of("You have unpaid fines. Please pay them at the library desk first."), result);
        assertEquals(0, openLoans());
        assertEquals(1, availableCopies());
    }

    @Test
    void overlappingReservationBlocksBorrow() throws Exception {
        List<String> result = overlap(em -> {                     // as ReservationService.onBookReturned
            Book b = em.find(Book.class, book.getId(), LockModeType.PESSIMISTIC_WRITE);
            persistReservation(em, em.find(User.class, other.getId()), b, ReservationStatus.READY, false);
        }, "books", () -> serviceWith(new LibraryPolicyHooks()).borrow(member, book.getId()));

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
        }, "users", () -> serviceWith(new LibraryPolicyHooks()).renew(member, loanId));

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
        }, "books", () -> serviceWith(new LibraryPolicyHooks()).renew(member, loanId));

        assertEquals(List.of("Book reserved by another member."), result);
        assertEquals(0, renewCount(loanId));
    }

    /**
     * Opens transaction A and runs {@code write} in it (locks, writes, flushes, no commit). Starts
     * {@code request} in a worker thread and waits until MySQL reports a lock request blocked by A
     * on {@code lockedTable}. Then commits A and returns the request's result.
     *
     * <p>Whatever happens (failed assertion, timeout, exception), A is rolled back if still open, so
     * the worker is released; the worker is awaited; both EntityManagers are closed. If the worker
     * still runs after that, {@link #workerStillRunning} keeps the test rows from being deleted.
     */
    private List<String> overlap(Consumer<EntityManager> write, String lockedTable, Supplier<List<String>> request)
            throws Exception {
        assumeTrue(lockWaitsVisible(), "Overlap tests skipped: grant the DB user SELECT on "
                + "performance_schema.data_lock_waits and performance_schema.data_locks.");

        ExecutorService pool = Executors.newSingleThreadExecutor();
        EntityManager a = JPAUtil.createEntityManager();
        EntityManager monitor = JPAUtil.createEntityManager();
        try {
            a.getTransaction().begin();
            write.accept(a);
            a.flush();
            long blockerThread = ((Number) a.createNativeQuery("SELECT PS_CURRENT_THREAD_ID()")
                    .getSingleResult()).longValue();

            Future<List<String>> worker = pool.submit(request::get);
            assertEquals(lockedTable, awaitLockWait(monitor, blockerThread, worker),
                    "the request waited on a lock of the wrong table");
            a.getTransaction().commit();                         // release: the request continues now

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
     * Polls MySQL until a lock request is blocked by the given thread and returns the table of the
     * requested lock. Fails if the worker finishes first (it never waited) or after the deadline.
     */
    private String awaitLockWait(EntityManager monitor, long blockerThread, Future<?> worker) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(LOCK_WAIT_DEADLINE_MS);
        while (true) {
            List<?> tables = monitor.createNativeQuery(
                    "SELECT l.OBJECT_NAME FROM performance_schema.data_lock_waits w "
                            + "JOIN performance_schema.data_locks l ON l.ENGINE_LOCK_ID = w.REQUESTING_ENGINE_LOCK_ID "
                            + "WHERE w.BLOCKING_THREAD_ID = :t AND w.REQUESTING_THREAD_ID <> :t")
                    .setParameter("t", blockerThread).getResultList();
            if (!tables.isEmpty()) return String.valueOf(tables.get(0));
            if (worker.isDone()) {
                fail("the request finished without waiting for the lock: " + worker.get());
            }
            if (System.nanoTime() > deadline) fail("MySQL reported no lock wait within " + LOCK_WAIT_DEADLINE_MS + " ms");
            Thread.onSpinWait();
        }
    }

    /** True if the DB user may read the lock tables (see the class comment). */
    private boolean lockWaitsVisible() {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            em.createNativeQuery("SELECT COUNT(*) FROM performance_schema.data_lock_waits").getSingleResult();
            em.createNativeQuery("SELECT COUNT(*) FROM performance_schema.data_locks WHERE 1 = 0").getResultList();
            return true;
        } catch (RuntimeException e) {
            return false;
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
