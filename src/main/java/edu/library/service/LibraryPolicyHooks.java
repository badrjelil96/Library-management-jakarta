package edu.library.service;

import edu.library.model.BorrowRecord;
import jakarta.persistence.EntityManager;

/** Real hooks between Borrowing (Module 3) and Fines & Reservations (Module 4). */
public class LibraryPolicyHooks implements LoanPolicyHooks {

    private final FineService fines = new FineService();
    private final ReservationService reservations = new ReservationService();

    @Override
    public boolean hasUnpaidFines(Integer userId) { return fines.hasUnpaidFines(userId); }

    @Override
    public boolean isReservedForAnotherMember(Long bookId, Integer userId) {
        return reservations.isReservedForAnotherMember(bookId, userId);
    }

    @Override
    public boolean hasUnpaidFines(EntityManager em, Integer userId) { return fines.hasUnpaidFines(em, userId); }

    @Override
    public boolean isReservedForAnotherMember(EntityManager em, Long bookId, Integer userId) {
        return reservations.isReservedForAnotherMember(em, bookId, userId);
    }

    @Override
    public void onLateReturn(BorrowRecord loan, long daysLate) { fines.createForLateLoan(loan, daysLate); }

    @Override
    public void onBookReturned(Long bookId) { reservations.onBookReturned(bookId); }

    @Override
    public void onBorrowed(Long bookId, Integer userId) { reservations.onBorrowed(bookId, userId); }
}
