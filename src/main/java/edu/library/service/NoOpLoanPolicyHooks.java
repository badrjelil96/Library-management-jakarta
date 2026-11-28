package edu.library.service;

import edu.library.entity.BorrowRecord;

/** Default hooks used until the Fines & Reservations module (Member 4) is merged: no fines, no reservations. */
public class NoOpLoanPolicyHooks implements LoanPolicyHooks {

    @Override
    public boolean hasUnpaidFines(Integer userId) { return false; }

    @Override
    public boolean isReservedForAnotherMember(Long bookId, Integer userId) { return false; }

    @Override
    public void onLateReturn(BorrowRecord loan, long daysLate) { }

    @Override
    public void onBookReturned(Long bookId) { }
}
