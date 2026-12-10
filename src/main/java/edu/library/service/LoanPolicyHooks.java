package edu.library.service;

import edu.library.model.BorrowRecord;
import jakarta.persistence.EntityManager;

/**
 * Connection point between Borrowing (Member 3) and Fines & Reservations (Member 4).
 *
 * BorrowService asks these questions and sends these events, without knowing how
 * fines and reservations are stored. {@link LibraryPolicyHooks} implements it with
 * FineService and ReservationService.
 *
 * Lock order (to avoid deadlocks): member row, then loan row, then book row.
 * Every write that can make a member or a book blocked (new fine, new or promoted reservation)
 * holds the same locks, so the checks made under these locks cannot miss it.
 */
public interface LoanPolicyHooks {

    /** BR-04 / RN-04: a member with an unpaid fine cannot borrow or renew. */
    boolean hasUnpaidFines(Integer userId);

    /** BR-09 / RN-04: the book is reserved (and notified) for a different member. */
    boolean isReservedForAnotherMember(Long bookId, Integer userId);

    /**
     * RT-03: a late return creates the fine. Called inside the return transaction, which holds
     * the member, loan and book locks: the fine is committed with the return, or not at all.
     */
    void onLateReturn(EntityManager em, BorrowRecord loan, long daysLate);

    /**
     * RT-04: a copy came back; the next reservation is set READY and the copy is kept for it.
     * Called inside the return transaction (book row locked), so no other member can take the
     * copy between the return and the promotion.
     */
    void onBookReturned(EntityManager em, Long bookId);

    /**
     * Same check, run with the caller's EntityManager inside its transaction, after the member
     * and book rows are locked. The default falls back to the check above (used by test hooks).
     */
    default boolean hasUnpaidFines(EntityManager em, Integer userId) { return hasUnpaidFines(userId); }

    /** Same check as above, inside the caller's transaction (see {@link #hasUnpaidFines(EntityManager, Integer)}). */
    default boolean isReservedForAnotherMember(EntityManager em, Long bookId, Integer userId) {
        return isReservedForAnotherMember(bookId, userId);
    }

    /** Inside the borrow transaction: the member's reservation of the book is fulfilled. */
    void onBorrowed(EntityManager em, Long bookId, Integer userId);
}
