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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for the borrow/renew race: a fine or a reservation created after the first
 * (fast) check but before the transaction must still block the operation.
 *
 * The hooks below run the real fine/reservation checks, then create the blocking row right away,
 * exactly as a concurrent request committing in between would. The check made inside the
 * transaction must see it.
 *
 * Needs the test database: run with DB_USER and DB_PASSWORD set (skipped otherwise).
 * It creates its own users and book and deletes them afterwards.
 */
@EnabledIfEnvironmentVariable(named = "DB_USER", matches = ".+")
class BorrowPolicyRaceTest {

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

    // ------------------------------------------------------------------ borrow

    @Test
    void borrowRechecksFinesInsideTransaction() {
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean hasUnpaidFines(Integer userId) {
                boolean before = super.hasUnpaidFines(userId);   // false: no fine yet
                addUnpaidFine(member);                           // a late return commits now
                return before;
            }
        });

        List<String> errors = service.borrow(member, book.getId());

        assertEquals(List.of("You have unpaid fines. Please pay them at the library desk first."), errors);
        assertEquals(0, openLoans(member));
        assertEquals(1, availableCopies());
    }

    @Test
    void borrowRechecksReservationsInsideTransaction() {
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean isReservedForAnotherMember(Long bookId, Integer userId) {
                boolean before = super.isReservedForAnotherMember(bookId, userId);  // false: copy is free
                addReservation(other, ReservationStatus.READY);                       // copy kept for other now
                return before;
            }
        });

        List<String> errors = service.borrow(member, book.getId());

        assertEquals(List.of("This copy is reserved for another member."), errors);
        assertEquals(0, openLoans(member));
        assertEquals(1, availableCopies());
    }

    @Test
    void borrowStillWorksWithoutRace() {
        List<String> errors = serviceWith(new LibraryPolicyHooks()).borrow(member, book.getId());

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(1, openLoans(member));
        assertEquals(0, availableCopies());
    }

    // ------------------------------------------------------------------ renew

    @Test
    void renewRechecksFinesInsideTransaction() {
        Long loanId = openLoan(member);
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean hasUnpaidFines(Integer userId) {
                boolean before = super.hasUnpaidFines(userId);
                addUnpaidFine(member);
                return before;
            }
        });

        List<String> errors = service.renew(member, loanId);

        assertEquals(List.of("You have unpaid fines."), errors);
        assertEquals(0, renewCount(loanId));
    }

    @Test
    void renewRechecksReservationsInsideTransaction() {
        Long loanId = openLoan(member);
        BorrowService service = serviceWith(new LibraryPolicyHooks() {
            @Override
            public boolean isReservedForAnotherMember(Long bookId, Integer userId) {
                boolean before = super.isReservedForAnotherMember(bookId, userId);  // false: nobody waits
                addReservation(other, ReservationStatus.WAITING);                     // other member reserves now
                return before;
            }
        });

        List<String> errors = service.renew(member, loanId);

        assertEquals(List.of("Book reserved by another member."), errors);
        assertEquals(0, renewCount(loanId));
    }

    @Test
    void renewStillWorksWithoutRace() {
        Long loanId = openLoan(member);

        List<String> errors = serviceWith(new LibraryPolicyHooks()).renew(member, loanId);

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(1, renewCount(loanId));
    }

    // ------------------------------------------------------------------ helpers

    private BorrowService serviceWith(LoanPolicyHooks hooks) {
        return new BorrowService(new BorrowRecordDao(), hooks, Clock.systemDefaultZone());
    }

    /** A returned late loan with its unpaid fine (the loan does not use a copy). */
    private void addUnpaidFine(User who) {
        Tx.run(em -> {
            User u = em.find(User.class, who.getId());
            Book b = em.find(Book.class, book.getId());
            LocalDate today = LocalDate.now();
            BorrowRecord old = new BorrowRecord(u, b, today.minusDays(20), today.minusDays(6));
            old.setReturnDate(today.minusDays(1));
            old.setStatus(LoanStatus.RETURNED_LATE);
            em.persist(old);
            em.persist(new Fine(u, old, 5, FineService.amountFor(5), today));
            return new ArrayList<>();
        });
    }

    private void addReservation(User who, ReservationStatus status) {
        Tx.run(em -> {
            Reservation r = new Reservation(em.find(User.class, who.getId()), em.find(Book.class, book.getId()),
                    LocalDateTime.now());
            r.setStatus(status);
            if (status == ReservationStatus.READY) {
                r.setNotifiedAt(LocalDate.now());
                r.setExpiresAt(LocalDate.now().plusDays(ReservationService.HOLD_DAYS));
            }
            em.persist(r);
            return new ArrayList<>();
        });
    }

    /** An open loan of the only copy, due in 10 days, never renewed. */
    private Long openLoan(User who) {
        Long[] id = new Long[1];
        Tx.run(em -> {
            Book b = em.find(Book.class, book.getId());
            b.setAvailableCopies(0);
            LocalDate today = LocalDate.now();
            BorrowRecord loan = new BorrowRecord(em.find(User.class, who.getId()), b, today.minusDays(4), today.plusDays(10));
            em.persist(loan);
            em.flush();
            id[0] = loan.getId();
            return new ArrayList<>();
        });
        return id[0];
    }

    private long openLoans(User who) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery("SELECT COUNT(r) FROM BorrowRecord r WHERE r.user.id = :u AND r.returnDate IS NULL",
                    Long.class).setParameter("u", who.getId()).getSingleResult();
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
