package edu.library.service;

import edu.library.dao.BorrowRecordDao;
import edu.library.model.Book;
import edu.library.model.BorrowRecord;
import edu.library.model.LoanStatus;
import edu.library.model.User;
import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Business rules for borrowing, returning and renewing books.
 * Rule IDs refer to docs/detailed-design/01-business-rules.md.
 *
 * Like BookService, each operation returns a list of error messages:
 * an empty list means success.
 */
public class BorrowService {

    public static final int STUDENT_MAX_LOANS = 3;    // BR-02
    public static final int TEACHER_MAX_LOANS = 5;    // BR-02
    public static final int STUDENT_LOAN_DAYS = 14;   // BR-03
    public static final int TEACHER_LOAN_DAYS = 30;   // BR-03
    public static final int MAX_RENEWALS = 1;         // RN-02

    private final BorrowRecordDao dao;
    private final LoanPolicyHooks hooks;
    private final Clock clock;

    /**
     * Test seam: called right after each transaction of this service begins, before any lock or
     * query, with that transaction's EntityManager. No-op in the application. Tests use it to learn
     * which MySQL connection the transaction uses.
     */
    private Consumer<EntityManager> transactionStarted = em -> { };

    /** Service with the default DAO, the fines/reservations hooks and the system clock. */
    public BorrowService() {
        this(new BorrowRecordDao(), new LibraryPolicyHooks(), Clock.systemDefaultZone());
    }

    /** Service with custom collaborators (hooks of Member 4, or a fixed clock in tests). */
    public BorrowService(BorrowRecordDao dao, LoanPolicyHooks hooks, Clock clock) {
        this.dao = dao;
        this.hooks = hooks;
        this.clock = clock;
    }

    /** Test seam, see {@link #transactionStarted}. Package-private: only tests in this package use it. */
    void onTransactionStarted(Consumer<EntityManager> listener) {
        this.transactionStarted = listener;
    }

    /** Current date from the injected clock. */
    public LocalDate today() {
        return LocalDate.now(clock);
    }

    // ------------------------------------------------------------------ roles

    /** True for teachers, who have a higher limit and a longer loan period. */
    public static boolean isTeacher(User u) {
        return u != null && "TEACHER".equalsIgnoreCase(u.getRole());
    }

    /** True for librarians and admins. */
    public static boolean isLibrarian(User u) {
        return u != null && ("LIBRARIAN".equalsIgnoreCase(u.getRole()) || "ADMIN".equalsIgnoreCase(u.getRole()));
    }

    /** Students and teachers borrow; librarians manage. */
    public static boolean canBorrow(User u) {
        return u != null && ("STUDENT".equalsIgnoreCase(u.getRole()) || isTeacher(u));
    }

    /** Maximum number of open loans for this member (BR-02). */
    public int maxLoansFor(User u) {
        return isTeacher(u) ? TEACHER_MAX_LOANS : STUDENT_MAX_LOANS;
    }

    /** Loan period in days for this member (BR-03). */
    public int loanDaysFor(User u) {
        return isTeacher(u) ? TEACHER_LOAN_DAYS : STUDENT_LOAN_DAYS;
    }

    /** Due date of a loan starting today. */
    public LocalDate dueDateFor(User u) {
        return today().plusDays(loanDaysFor(u));
    }

    // ------------------------------------------------------------------ borrow (M3.1)

    /**
     * Checks every rule that does not depend on the number of copies.
     * Used by the confirmation page and again by {@link #borrow}.
     */
    public List<String> checkCanBorrow(User user, Long bookId) {
        List<String> errors = new ArrayList<>();
        if (user == null) {
            errors.add("Please log in first.");
            return errors;
        }
        if (!canBorrow(user)) {
            errors.add("Only students and teachers can borrow books.");
            return errors;
        }
        if (bookId == null) {
            errors.add("Book not found.");
            return errors;
        }
        if (!isActiveNow(user)) {
            errors.add("Your account is disabled. Please contact the library.");                   // BR-06
            return errors;
        }
        Integer uid = user.getId();
        if (hooks.hasUnpaidFines(uid)) {
            errors.add("You have unpaid fines. Please pay them at the library desk first.");        // BR-04
        }
        if (dao.hasOverdue(uid, today())) {
            errors.add("Return your overdue book first.");                                         // BR-05
        }
        int max = maxLoansFor(user);
        if (dao.countOpenByUser(uid) >= max) {
            errors.add("Borrowing limit reached (" + max + " books).");                            // BR-02
        }
        if (dao.hasOpenLoan(uid, bookId)) {
            errors.add("You already borrowed this book.");                                        // BR-07
        }
        if (hooks.isReservedForAnotherMember(bookId, uid)) {
            errors.add("This copy is reserved for another member.");                              // BR-09
        }
        return errors;
    }

    /** Borrows one copy: creates the loan and decreases the available copies in one transaction. */
    public List<String> borrow(User user, Long bookId) {
        List<String> errors = checkCanBorrow(user, bookId);
        if (!errors.isEmpty()) return errors;

        List<String> result = inTransaction(em -> {
            List<String> errs = new ArrayList<>();
            // Take both locks before reading anything else, in the shared order: member, then book.
            // A new fine locks the member and a reservation change locks the book, so once we hold
            // these locks the checks below see every committed change and nothing can change them
            // until we commit. (The check above was only a fast answer for the page.)
            User managedUser = em.find(User.class, user.getId(), LockModeType.PESSIMISTIC_WRITE);
            if (managedUser == null) {
                errs.add("Member account not found.");
                return errs;
            }
            Book book = em.find(Book.class, bookId, LockModeType.PESSIMISTIC_WRITE);
            if (book == null) {
                errs.add("Book not found.");
                return errs;
            }
            // The session copy of the user may be old: an admin can change the role or disable
            // the account after login.
            if (!canBorrow(managedUser)) {
                errs.add("Only students and teachers can borrow books.");
                return errs;
            }
            if (!managedUser.isActive()) {
                errs.add("Your account is disabled. Please contact the library.");                // BR-06
                return errs;
            }
            Integer uid = managedUser.getId();
            if (hooks.hasUnpaidFines(em, uid)) {
                errs.add("You have unpaid fines. Please pay them at the library desk first.");    // BR-04
                return errs;
            }
            if (dao.hasOverdue(em, uid, today())) {
                errs.add("Return your overdue book first.");                                     // BR-05
                return errs;
            }
            int max = maxLoansFor(managedUser);
            if (dao.countOpenByUser(em, uid) >= max) {
                errs.add("Borrowing limit reached (" + max + " books).");                         // BR-02
                return errs;
            }
            if (dao.hasOpenLoan(em, uid, bookId)) {
                errs.add("You already borrowed this book.");                                      // BR-07
                return errs;
            }
            if (hooks.isReservedForAnotherMember(em, bookId, uid)) {
                errs.add("This copy is reserved for another member.");                            // BR-09
                return errs;
            }
            if (book.getAvailableCopies() <= 0) {
                errs.add("No copy available – you can reserve it.");                              // BR-01
                return errs;
            }
            book.setAvailableCopies(book.getAvailableCopies() - 1);                               // BR-08
            em.persist(new BorrowRecord(managedUser, book, today(), dueDateFor(managedUser)));
            hooks.onBorrowed(em, bookId, uid);                                    // reservation FULFILLED
            return errs;
        });
        return result;
    }

    // ------------------------------------------------------------------ return (M3.2)

    /**
     * Records the return of an open loan (librarian). One transaction: the loan is closed, the
     * copy comes back, the fine of a late return is created and the next reservation is set READY
     * (the copy is kept for it). If any of these fails, nothing is written (NFR-06).
     */
    public List<String> returnLoan(Long loanId) {
        return inTransaction(em -> {
            List<String> errs = new ArrayList<>();
            BorrowRecord loan = loanId == null ? null : em.find(BorrowRecord.class, loanId);
            if (loan == null) {
                errs.add("Loan not found.");
                return errs;
            }
            // Shared lock order: member, then loan, then book. The member lock makes a borrow
            // that is checking this member's fines wait for the new fine.
            em.find(User.class, loan.getUser().getId(), LockModeType.PESSIMISTIC_WRITE);
            em.refresh(loan, LockModeType.PESSIMISTIC_WRITE);
            if (!loan.isOpen()) {
                errs.add("Loan already returned.");
                return errs;
            }
            // Re-read the book under a lock, otherwise two returns at the same moment could
            // overwrite each other's copy count.
            Book book = loan.getBook();
            em.refresh(book, LockModeType.PESSIMISTIC_WRITE);
            LocalDate today = today();
            loan.setReturnDate(today);                                                            // RT-02
            long late = loan.daysLate(today);
            loan.setStatus(late > 0 ? LoanStatus.RETURNED_LATE : LoanStatus.RETURNED);
            book.setAvailableCopies(Math.min(book.getTotalCopies(), book.getAvailableCopies() + 1));
            em.flush();
            if (late > 0) hooks.onLateReturn(em, loan, late);                                    // RT-03
            hooks.onBookReturned(em, book.getId());                                              // RT-04
            return errs;
        });
    }

    /** Days late of a loan that was just returned, for the confirmation message. */
    public long daysLateOf(Long loanId) {
        BorrowRecord r = dao.findById(loanId);
        return r == null || r.getReturnDate() == null ? 0 : r.daysLate(r.getReturnDate());
    }

    // ------------------------------------------------------------------ renew (M3.3)

    /** Reason the loan cannot be renewed, or null if it can (RN-02, RN-04). */
    public String renewBlocker(User user, BorrowRecord loan) {
        return renewBlocker(null, user, loan);
    }

    /**
     * Same rules; with an EntityManager the fine and reservation checks run inside that
     * transaction (renew calls it after locking the member, the loan and the book).
     */
    private String renewBlocker(EntityManager em, User user, BorrowRecord loan) {
        if (user == null || loan == null || !loan.getUser().getId().equals(user.getId())) {
            return "Loan not found.";
        }
        if (!canBorrow(loan.getUser())) return "Only students and teachers can renew books.";
        if (!loan.getUser().isActive()) return "Your account is disabled. Please contact the library."; // BR-06
        if (!loan.isOpen()) return "This book was already returned.";
        if (loan.isOverdue(today())) return "Loan is overdue – it cannot be renewed.";
        if (loan.getRenewCount() >= MAX_RENEWALS) return "Already renewed.";
        Integer uid = user.getId();
        Long bookId = loan.getBook().getId();
        boolean fined = em == null ? hooks.hasUnpaidFines(uid) : hooks.hasUnpaidFines(em, uid);
        if (fined) return "You have unpaid fines.";
        boolean reserved = em == null ? hooks.isReservedForAnotherMember(bookId, uid)
                                      : hooks.isReservedForAnotherMember(em, bookId, uid);
        if (reserved) return "Book reserved by another member.";
        return null;
    }

    /** True if the member can renew this loan now. */
    public boolean canRenew(User user, BorrowRecord loan) {
        return renewBlocker(user, loan) == null;
    }

    /** Extends the due date by one loan period; returns the errors, empty on success. */
    public List<String> renew(User user, Long loanId) {
        List<String> errors = new ArrayList<>();
        String blocker = renewBlocker(user, dao.findById(loanId));
        if (blocker != null) {
            errors.add(blocker);
            return errors;
        }
        return inTransaction(em -> {
            List<String> errs = new ArrayList<>();
            // Same lock order as borrow (member, then loan, then book), then check every rule again:
            // a fine or a reservation may have been created after the check above.
            User member = em.find(User.class, user.getId(), LockModeType.PESSIMISTIC_WRITE);
            BorrowRecord loan = em.find(BorrowRecord.class, loanId, LockModeType.PESSIMISTIC_WRITE);
            if (member == null || loan == null) {
                errs.add("Loan not found.");
                return errs;
            }
            em.find(Book.class, loan.getBook().getId(), LockModeType.PESSIMISTIC_WRITE);
            String reason = renewBlocker(em, member, loan);
            if (reason != null) {
                errs.add(reason);
                return errs;
            }
            loan.setDueDate(loan.getDueDate().plusDays(loanDaysFor(member)));                     // RN-03
            loan.setRenewCount(loan.getRenewCount() + 1);
            return errs;
        });
    }

    // ------------------------------------------------------------------ lists (M3.4, M3.5)

    /** Open loans of the member, after updating overdue statuses. */
    public List<BorrowRecord> myActiveLoans(User user) {
        markOverdueLoans();
        return dao.findOpenByUser(user.getId());
    }

    /** Returned loans of the member, most recent first. */
    public List<BorrowRecord> myHistory(User user) {
        return dao.findClosedByUser(user.getId());
    }

    /** All open loans, optionally filtered by member name. */
    public List<BorrowRecord> openLoans(String memberSearch) {
        markOverdueLoans();
        return dao.findOpen(memberSearch);
    }

    /** Number of books the member has now. */
    public long openLoanCount(User user) {
        return dao.countOpenByUser(user.getId());
    }

    /** The loan with this id, or null. */
    public BorrowRecord findLoan(Long id) {
        return dao.findById(id);
    }

    /** M3.5: ACTIVE loans past their due date become OVERDUE. */
    public int markOverdueLoans() {
        return dao.markOverdue(today());
    }

    // ------------------------------------------------------------------ helpers

    /** Reads the account status from the database: the session copy may be older (BR-06). */
    private boolean isActiveNow(User user) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            User current = em.find(User.class, user.getId());
            return current != null && current.isActive();
        } finally {
            em.close();
        }
    }

    /** Runs the work in one transaction; rolls back when it returns errors or throws. */
    private List<String> inTransaction(Function<EntityManager, List<String>> work) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            transactionStarted.accept(em);
            List<String> errors = work.apply(em);
            if (errors.isEmpty()) {
                em.getTransaction().commit();
            } else {
                em.getTransaction().rollback();
            }
            return errors;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
