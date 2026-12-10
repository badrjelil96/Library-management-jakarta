package edu.library.service;

import edu.library.dao.ReservationDao;
import edu.library.model.Book;
import edu.library.model.Reservation;
import edu.library.model.ReservationStatus;
import edu.library.model.User;
import edu.library.util.Tx;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Reservations (Module 4, FR-23 / FR-24).
 * A returned copy is kept for the oldest WAITING reservation (READY, 3 days to borrow it).
 * While a copy is kept, other members cannot borrow it.
 */
public class ReservationService {

    /** RS-03: days the member has to borrow a book kept for him. */
    public static final int HOLD_DAYS = 3;

    private final ReservationDao dao = new ReservationDao();

    /** FR-23: reserve a book that has no copy free for this member. */
    public List<String> reserve(User user, Long bookId) {
        expireOld();
        return Tx.run(em -> {
            List<String> errors = new ArrayList<>();
            // Lock order: member, then book (same as borrow and renew).
            User member = user == null ? null : em.find(User.class, user.getId(), LockModeType.PESSIMISTIC_WRITE);
            if (member == null || !BorrowService.canBorrow(member)) {
                errors.add("Only students and teachers can reserve books.");
                return errors;
            }
            if (!member.isActive()) {
                errors.add("Your account is disabled. Please contact the library.");
                return errors;
            }
            Book book = bookId == null ? null : em.find(Book.class, bookId, LockModeType.PESSIMISTIC_WRITE);
            if (book == null) {
                errors.add("Book not found.");
                return errors;
            }
            if (dao.findOpenByUserAndBook(em, member.getId(), bookId) != null) {
                errors.add("You already reserved this book.");
                return errors;
            }
            long hasLoan = em.createQuery("SELECT COUNT(r) FROM BorrowRecord r WHERE r.user.id = :u AND r.book.id = :b "
                            + "AND r.returnDate IS NULL", Long.class)
                    .setParameter("u", member.getId()).setParameter("b", bookId).getSingleResult();
            if (hasLoan > 0) {
                errors.add("You already borrowed this book.");
                return errors;
            }
            if (freeCopies(em, book) > 0) {
                errors.add("A copy is available – you can borrow it now.");                           // RS-01
                return errors;
            }
            em.persist(new Reservation(member, book, LocalDateTime.now()));
            return errors;
        });
    }

    /** The member cancels one of his open reservations; a kept copy goes to the next member. */
    public List<String> cancel(User user, Long reservationId) {
        Long[] bookToRelease = new Long[1];
        List<String> errors = Tx.run(em -> {
            List<String> errs = new ArrayList<>();
            Reservation r = reservationId == null ? null
                    : em.find(Reservation.class, reservationId, LockModeType.PESSIMISTIC_WRITE);
            if (r == null || user == null || !r.getUser().getId().equals(user.getId())) {
                errs.add("Reservation not found.");
                return errs;
            }
            if (!r.getStatus().isOpen()) {
                errs.add("This reservation is already closed.");
                return errs;
            }
            if (r.getStatus() == ReservationStatus.READY) bookToRelease[0] = r.getBook().getId();
            r.setStatus(ReservationStatus.CANCELLED);
            return errs;
        });
        if (errors.isEmpty() && bookToRelease[0] != null) onBookReturned(bookToRelease[0]);
        return errors;
    }

    /** RT-04 / FR-24: gives free copies of the book to the oldest waiting members (status READY). */
    public void onBookReturned(Long bookId) {
        if (bookId == null) return;
        Tx.run(em -> {
            onBookReturned(em, bookId);
            return new ArrayList<>();
        });
    }

    /** Same, inside the caller's transaction (the return), which may already hold the book lock. */
    public void onBookReturned(EntityManager em, Long bookId) {
        if (bookId == null) return;
        Book book = em.find(Book.class, bookId, LockModeType.PESSIMISTIC_WRITE);
        if (book != null) promoteWaiting(em, book);
    }

    /** BR-09 / RN-04: a free copy is kept for another member. */
    public boolean isReservedForAnotherMember(Long bookId, Integer userId) {
        if (bookId == null) return false;
        expireOld();
        try (EntityManager em = edu.library.util.JPAUtil.createEntityManager()) {
            return isReservedForAnotherMember(em, bookId, userId);
        }
    }

    /**
     * Same check inside the caller's transaction. The caller must hold the lock on the book row:
     * reserve, promote and expire lock it too, so they cannot change the answer meanwhile.
     */
    public boolean isReservedForAnotherMember(EntityManager em, Long bookId, Integer userId) {
        if (bookId == null) return false;
        Book book = em.find(Book.class, bookId);
        if (book == null) return false;
        List<Reservation> ready = activeReady(em, bookId);
        boolean mine = ready.stream().anyMatch(r -> r.getUser().getId().equals(userId));
        if (mine) return false;
        if (book.getAvailableCopies() - ready.size() > 0) return false;
        // No free copy left for this member: the copies are kept for others (borrow),
        // or somebody waits for the book (renew).
        return !ready.isEmpty() || dao.findNextWaiting(em, bookId) != null;
    }

    /** Inside the borrow transaction: the member's reservation of this book is fulfilled. */
    public void onBorrowed(EntityManager em, Long bookId, Integer userId) {
        Reservation r = dao.findOpenByUserAndBook(em, userId, bookId);
        if (r != null) r.setStatus(ReservationStatus.FULFILLED);
    }

    /** RS-03: READY reservations not used in time expire; their copy goes to the next member. */
    public void expireOld() {
        LocalDate today = LocalDate.now();
        Tx.run(em -> {
            List<Long> books = new ArrayList<>(dao.findBooksWithExpired(em, today));
            books.sort(null);                       // always lock books in the same order
            if (books.isEmpty()) return new ArrayList<>();
            for (Long id : books) em.find(Book.class, id, LockModeType.PESSIMISTIC_WRITE);
            dao.expire(em, today);
            for (Long id : books) promoteWaiting(em, em.find(Book.class, id));
            return new ArrayList<>();
        });
    }

    public List<Reservation> reservationsOf(Integer userId) { return dao.findByUser(userId); }

    public List<Reservation> readyFor(Integer userId) {
        expireOld();
        return dao.findReadyByUser(userId);
    }

    public List<Reservation> openReservations() {
        expireOld();
        return dao.findOpen();
    }

    public long queuePosition(Reservation r) { return dao.queuePosition(r); }

    /** Free copies = available copies that are not kept for a READY reservation. */
    private long freeCopies(EntityManager em, Book book) {
        return book.getAvailableCopies() - activeReady(em, book.getId()).size();
    }

    /**
     * READY reservations of the book that still keep a copy. One past its date no longer does,
     * even if expireOld() has not marked it EXPIRED yet (it runs in its own transaction).
     */
    private List<Reservation> activeReady(EntityManager em, Long bookId) {
        LocalDate today = LocalDate.now();
        return dao.findReadyForBook(em, bookId).stream()
                .filter(r -> r.getExpiresAt() == null || !r.getExpiresAt().isBefore(today))
                .toList();
    }

    private void promoteWaiting(EntityManager em, Book book) {
        LocalDate today = LocalDate.now();
        while (freeCopies(em, book) > 0) {
            Reservation next = dao.findNextWaiting(em, book.getId());
            if (next == null) return;
            next.setStatus(ReservationStatus.READY);
            next.setNotifiedAt(today);
            next.setExpiresAt(today.plusDays(HOLD_DAYS));
            em.flush();
        }
    }
}
