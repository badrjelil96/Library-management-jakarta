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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for the checks repeated inside the borrow and renew transactions.
 *
 * <p><b>Re-check tests</b> (sequential): the hook lets the first (fast) check pass, then commits a
 * blocking change (fine, reservation, role change) before the transaction starts. They prove that
 * the check inside the transaction is made and sees committed data. They do not overlap requests.
 *
 * <p><b>Overlap tests</b> (two threads): another transaction locks the member or the book and writes
 * a fine or a reservation without committing. The borrow/renew request runs its first check (it cannot
 * see the uncommitted row), then must wait on the row lock; the other transaction commits only after
 * that. The request must then refuse, and its measured wait proves it really was blocked on the lock.
 *
 * <p>Needs the test database: DB_USER and DB_PASSWORD (both required by JPAUtil) must be set,
 * otherwise the class is skipped. It creates its own users and book and deletes them afterwards.
 */
@EnabledIfEnvironmentVariable(named = "DB_USER", matches = ".+")
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class BorrowPolicyRaceTest {

    /** How long the other transaction keeps its lock after the request passed its first check. */
    private static final long HOLD_MS = 800;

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
        Overlap o = overlap(em -> {                               // as FineService.createForLateLoan
            User u = em.find(User.class, member.getId(), LockModeType.PESSIMISTIC_WRITE);
            persistUnpaidFine(em, u);
        }, hooks -> serviceWith(hooks).borrow(member, book.getId()));

        assertEquals(List.of("You have unpaid fines. Please pay them at the library desk first."), o.result);
        assertTrue(o.waitedMs >= HOLD_MS / 2, "request did not wait for the lock: " + o.waitedMs + " ms");
        assertEquals(0, openLoans());
        assertEquals(1, availableCopies());
    }

    @Test
    void overlappingReservationBlocksBorrow() throws Exception {
        Overlap o = overlap(em -> {                               // as ReservationService.onBookReturned
            Book b = em.find(Book.class, book.getId(), LockModeType.PESSIMISTIC_WRITE);
            persistReservation(em, em.find(User.class, other.getId()), b, ReservationStatus.READY, false);
        }, hooks -> serviceWith(hooks).borrow(member, book.getId()));

        assertEquals(List.of("This copy is reserved for another member."), o.result);
        assertTrue(o.waitedMs >= HOLD_MS / 2, "request did not wait for the lock: " + o.waitedMs + " ms");
        assertEquals(0, openLoans());
        assertEquals(1, availableCopies());
    }

    @Test
    void overlappingFineBlocksRenew() throws Exception {
        Long loanId = openLoan();
        Overlap o = overlap(em -> {
            User u = em.find(User.class, member.getId(), LockModeType.PESSIMISTIC_WRITE);
            persistUnpaidFine(em, u);
        }, hooks -> serviceWith(hooks).renew(member, loanId));

        assertEquals(List.of("You have unpaid fines."), o.result);
        assertTrue(o.waitedMs >= HOLD_MS / 2, "request did not wait for the lock: " + o.waitedMs + " ms");
        assertEquals(0, renewCount(loanId));
    }

    @Test
    void overlappingReservationBlocksRenew() throws Exception {
        Long loanId = openLoan();
        Overlap o = overlap(em -> {                               // as ReservationService.reserve
            User u = em.find(User.class, other.getId(), LockModeType.PESSIMISTIC_WRITE);
            Book b = em.find(Book.class, book.getId(), LockModeType.PESSIMISTIC_WRITE);
            persistReservation(em, u, b, ReservationStatus.WAITING, false);
        }, hooks -> serviceWith(hooks).renew(member, loanId));

        assertEquals(List.of("Book reserved by another member."), o.result);
        assertTrue(o.waitedMs >= HOLD_MS / 2, "request did not wait for the lock: " + o.waitedMs + " ms");
        assertEquals(0, renewCount(loanId));
    }

    /** Result of a request that overlapped another transaction, and how long it ran after its first check. */
    private record Overlap(List<String> result, long waitedMs) { }

    /**
     * Opens transaction A, runs {@code write} in it (takes its locks, writes, flushes, no commit), then
     * runs {@code request} in another thread. When the request has finished its first check (the last
     * hook it calls before its transaction), A keeps its locks for HOLD_MS more, then commits.
     */
    private Overlap overlap(Consumer<EntityManager> write, Function<LoanPolicyHooks, List<String>> request)
            throws Exception {
        CountDownLatch firstCheckDone = new CountDownLatch(1);
        long[] checkedAt = new long[1];
        LoanPolicyHooks hooks = new LibraryPolicyHooks() {
            @Override
            public boolean isReservedForAnotherMember(Long bookId, Integer userId) {
                boolean r = super.isReservedForAnotherMember(bookId, userId);
                checkedAt[0] = System.nanoTime();
                firstCheckDone.countDown();
                return r;
            }
        };

        ExecutorService pool = Executors.newSingleThreadExecutor();
        EntityManager a = JPAUtil.createEntityManager();
        try {
            a.getTransaction().begin();
            write.accept(a);
            a.flush();

            Future<List<String>> future = pool.submit(() -> request.apply(hooks));
            assertTrue(firstCheckDone.await(20, TimeUnit.SECONDS), "request never reached its first check");
            Thread.sleep(HOLD_MS);                 // the request is now waiting for A's lock
            a.getTransaction().commit();

            List<String> result = future.get(30, TimeUnit.SECONDS);
            long waitedMs = (System.nanoTime() - checkedAt[0]) / 1_000_000;
            return new Overlap(result, waitedMs);
        } finally {
            if (a.getTransaction().isActive()) a.getTransaction().rollback();
            a.close();
            pool.shutdownNow();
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
