package edu.library.service;

import edu.library.entity.BorrowRecord;

/**
 * Connection point between Borrowing (Member 3) and Fines & Reservations (Member 4).
 *
 * BorrowService asks these questions and sends these events, without knowing how
 * fines and reservations are stored. Member 4 implements this interface with
 * FineService and ReservationService and passes it to BorrowService.
 */
public interface LoanPolicyHooks {

    /** BR-04 / RN-04: a member with an unpaid fine cannot borrow or renew. */
    boolean hasUnpaidFines(Integer userId);

    /** BR-09 / RN-04: the book is reserved (and notified) for a different member. */
    boolean isReservedForAnotherMember(Long bookId, Integer userId);

    /** RT-03: called after a late return so a fine can be created. */
    void onLateReturn(BorrowRecord loan, long daysLate);

    /** RT-04: called after any return so the next reservation can be notified. */
    void onBookReturned(Long bookId);
}
