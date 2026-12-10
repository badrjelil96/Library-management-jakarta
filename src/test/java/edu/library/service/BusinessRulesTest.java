package edu.library.service;

import edu.library.model.Book;
import edu.library.model.BorrowRecord;
import edu.library.model.ReservationStatus;
import edu.library.model.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests of the business rules that do not need the database (Member 5 test plan, level 1).
 * They run with a plain {@code mvn test}, on any computer.
 */
class BusinessRulesTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);
    private static final Clock FIXED = Clock.fixed(DAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());

    private static User user(String role) { return new User("u", "x", "Name", null, role); }

    // ---------------------------------------------------------------- fines (FR-21, FN-01, FN-02)

    @Test
    void fineIsTenRmbPerLateDayWithoutMaximum() {
        assertEquals(new BigDecimal("10.00"), FineService.FINE_PER_DAY);
        assertEquals(0, FineService.amountFor(1).compareTo(new BigDecimal("10")));
        assertEquals(0, FineService.amountFor(5).compareTo(new BigDecimal("50")));
        assertEquals(0, FineService.amountFor(100).compareTo(new BigDecimal("1000")), "no maximum (FN-02)");
    }

    @Test
    void noFineWithoutLateDays() {
        assertEquals(0, FineService.amountFor(0).signum());
        assertEquals(0, FineService.amountFor(-3).signum());
    }

    // ---------------------------------------------------------------- borrowing rules (BR-02, BR-03, FR-04)

    @Test
    void limitsAndLoanPeriodsByRole() {
        BorrowService s = new BorrowService(null, null, FIXED);
        assertEquals(3, s.maxLoansFor(user("STUDENT")));
        assertEquals(5, s.maxLoansFor(user("TEACHER")));
        assertEquals(14, s.loanDaysFor(user("STUDENT")));
        assertEquals(30, s.loanDaysFor(user("TEACHER")));
        assertEquals(DAY.plusDays(14), s.dueDateFor(user("STUDENT")));
        assertEquals(DAY.plusDays(30), s.dueDateFor(user("TEACHER")));
        assertEquals(1, BorrowService.MAX_RENEWALS);
    }

    @Test
    void onlyMembersBorrowAndOnlyStaffManage() {
        assertTrue(BorrowService.canBorrow(user("STUDENT")));
        assertTrue(BorrowService.canBorrow(user("TEACHER")));
        assertFalse(BorrowService.canBorrow(user("LIBRARIAN")));
        assertFalse(BorrowService.canBorrow(user("ADMIN")));
        assertFalse(BorrowService.canBorrow(null));
        assertTrue(BorrowService.isLibrarian(user("LIBRARIAN")));
        assertTrue(BorrowService.isLibrarian(user("ADMIN")));
        assertFalse(BorrowService.isLibrarian(user("STUDENT")));
        assertEquals(List.of("STUDENT", "TEACHER", "LIBRARIAN", "ADMIN"), User.ROLES);
    }

    @Test
    void overdueAndDaysLate() {
        BorrowRecord loan = new BorrowRecord(user("STUDENT"), new Book("T", "A", "1", "C", 1),
                DAY.minusDays(14), DAY);
        assertFalse(loan.isOverdue(DAY), "due today is not late yet");
        assertTrue(loan.isOverdue(DAY.plusDays(1)));
        assertEquals(0, loan.daysLate(DAY));
        assertEquals(5, loan.daysLate(DAY.plusDays(5)));
        assertEquals(0, loan.daysLate(DAY.minusDays(3)), "never negative");
    }

    // ---------------------------------------------------------------- books (FR-07, FR-13, BR 2-3)

    @Test
    void validBookHasNoError() {
        Book b = new Book("Clean Code", "Robert C. Martin", "9780132350884", "Programming", 3);
        b.setAvailableCopies(3);
        assertEquals(List.of(), new BookService().validate(b));
        assertEquals(0, b.getBorrowedCopies());
    }

    @Test
    void bookFieldsAreChecked() {
        Book b = new Book(" ", "A", "1", "C", 1);
        assertEquals(List.of("Title is required."), new BookService().validate(b));

        b = new Book("x".repeat(BookService.MAX_TITLE + 1), "A", "1", "C", 1);
        assertEquals(List.of("Title is too long (max 200 characters)."), new BookService().validate(b));

        b = new Book("T", "A", "1", "C", -1);
        assertEquals(List.of("Number of copies must be a whole number, 0 or more."), new BookService().validate(b));

        b = new Book("T", "A", "1", "C", BookService.MAX_COPIES + 1);
        b.setAvailableCopies(b.getTotalCopies());
        assertEquals(List.of("Number of copies cannot be more than 1000."), new BookService().validate(b));
    }

    @Test
    void totalCannotGoBelowBorrowedCopies() {
        Book b = new Book("T", "A", "1", "C", 1);
        b.setAvailableCopies(-1);                      // 1 copy, 2 borrowed
        assertEquals(List.of("Total copies cannot be less than the copies currently borrowed."),
                new BookService().validate(b));
        assertEquals(2, b.getBorrowedCopies());
    }

    // ---------------------------------------------------------------- reservations (RS-02, RS-03)

    @Test
    void onlyWaitingAndReadyReservationsAreOpen() {
        assertTrue(ReservationStatus.WAITING.isOpen());
        assertTrue(ReservationStatus.READY.isOpen());
        assertFalse(ReservationStatus.FULFILLED.isOpen());
        assertFalse(ReservationStatus.CANCELLED.isOpen());
        assertFalse(ReservationStatus.EXPIRED.isOpen());
        assertEquals(3, ReservationService.HOLD_DAYS);
    }
}
