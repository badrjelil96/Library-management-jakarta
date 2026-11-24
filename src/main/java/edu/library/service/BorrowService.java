package edu.library.service;

import edu.library.dao.BorrowRecordDAO;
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

    private final BorrowRecordDAO dao;
    private final LoanPolicyHooks hooks;
    private final Clock clock;

    public BorrowService() {
        this(new BorrowRecordDAO(), new NoOpLoanPolicyHooks(), Clock.systemDefaultZone());
    }

    public BorrowService(BorrowRecordDAO dao, LoanPolicyHooks hooks, Clock clock) {
        this.dao = dao;
        this.hooks = hooks;
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    // ------------------------------------------------------------------ roles

    public static boolean isTeacher(User u) {
        return u != null && "TEACHER".equalsIgnoreCase(u.getRole());
    }

    public static boolean isLibrarian(User u) {
        return u != null && ("LIBRARIAN".equalsIgnoreCase(u.getRole()) || "ADMIN".equalsIgnoreCase(u.getRole()));
    }

    /** Students and teachers borrow; librarians manage. */
    public static boolean canBorrow(User u) {
        return u != null && ("STUDENT".equalsIgnoreCase(u.getRole()) || isTeacher(u));
    }

    public int maxLoansFor(User u) {
        return isTeacher(u) ? TEACHER_MAX_LOANS : STUDENT_MAX_LOANS;
    }

    public int loanDaysFor(User u) {
        return isTeacher(u) ? TEACHER_LOAN_DAYS : STUDENT_LOAN_DAYS;
    }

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

        return inTransaction(em -> {
            List<String> errs = new ArrayList<>();
            // Lock the book row so two members cannot take the last copy at the same time.
            Book book = em.find(Book.class, bookId, LockModeType.PESSIMISTIC_WRITE);
            if (book == null) {
                errs.add("Book not found.");
                return errs;
            }
            if (book.getAvailableCopies() <= 0) {
                errs.add("No copy available – you can reserve it.");                              // BR-01
                return errs;
            }
            User managedUser = em.find(User.class, user.getId());
            if (managedUser == null) {
                errs.add("Member account not found.");
                return errs;
            }
            book.setAvailableCopies(book.getAvailableCopies() - 1);                               // BR-08
            em.persist(new BorrowRecord(managedUser, book, today(), dueDateFor(user)));
            return errs;
        });
    }

    // ------------------------------------------------------------------ return (M3.2)

    /** Records the return of an open loan (librarian). */
    public List<String> returnLoan(Long loanId) {
        BorrowRecord[] returned = new BorrowRecord[1];
        List<String> errors = inTransaction(em -> {
            List<String> errs = new ArrayList<>();
            BorrowRecord loan = loanId == null ? null : em.find(BorrowRecord.class, loanId, LockModeType.PESSIMISTIC_WRITE);
            if (loan == null) {
                errs.add("Loan not found.");
                return errs;
            }
            if (!loan.isOpen()) {
                errs.add("Loan already returned.");
                return errs;
            }
            Book book = em.find(Book.class, loan.getBook().getId(), LockModeType.PESSIMISTIC_WRITE);
            LocalDate today = today();
            loan.setReturnDate(today);                                                            // RT-02
            loan.setStatus(loan.daysLate(today) > 0 ? LoanStatus.RETURNED_LATE : LoanStatus.RETURNED);
            book.setAvailableCopies(Math.min(book.getTotalCopies(), book.getAvailableCopies() + 1));
            returned[0] = loan;
            return errs;
        });

        if (errors.isEmpty()) {
            BorrowRecord loan = returned[0];
            long late = loan.daysLate(loan.getReturnDate());
            if (late > 0) hooks.onLateReturn(loan, late);                                         // RT-03
            hooks.onBookReturned(loan.getBook().getId());                                        // RT-04
        }
        return errors;
    }

    /** Days late of a loan that was just returned, for the confirmation message. */
    public long daysLateOf(Long loanId) {
        BorrowRecord r = dao.findById(loanId);
        return r == null || r.getReturnDate() == null ? 0 : r.daysLate(r.getReturnDate());
    }

    // ------------------------------------------------------------------ renew (M3.3)

    /** Reason the loan cannot be renewed, or null if it can (RN-02, RN-04). */
    public String renewBlocker(User user, BorrowRecord loan) {
        if (user == null || loan == null || !loan.getUser().getId().equals(user.getId())) {
            return "Loan not found.";
        }
        if (!loan.isOpen()) return "This book was already returned.";
        if (loan.isOverdue(today())) return "Loan is overdue – it cannot be renewed.";
        if (loan.getRenewCount() >= MAX_RENEWALS) return "Already renewed.";
        if (hooks.hasUnpaidFines(user.getId())) return "You have unpaid fines.";
        if (hooks.isReservedForAnotherMember(loan.getBook().getId(), user.getId())) {
            return "Book reserved by another member.";
        }
        return null;
    }

    public boolean canRenew(User user, BorrowRecord loan) {
        return renewBlocker(user, loan) == null;
    }

    public List<String> renew(User user, Long loanId) {
        List<String> errors = new ArrayList<>();
        String blocker = renewBlocker(user, dao.findById(loanId));
        if (blocker != null) {
            errors.add(blocker);
            return errors;
        }
        return inTransaction(em -> {
            List<String> errs = new ArrayList<>();
            BorrowRecord loan = em.find(BorrowRecord.class, loanId, LockModeType.PESSIMISTIC_WRITE);
            if (loan.getRenewCount() >= MAX_RENEWALS) {      // re-check inside the lock
                errs.add("Already renewed.");
                return errs;
            }
            loan.setDueDate(loan.getDueDate().plusDays(loanDaysFor(user)));                       // RN-03
            loan.setRenewCount(loan.getRenewCount() + 1);
            return errs;
        });
    }

    // ------------------------------------------------------------------ lists (M3.4, M3.5)

    public List<BorrowRecord> myActiveLoans(User user) {
        markOverdueLoans();
        return dao.findOpenByUser(user.getId());
    }

    public List<BorrowRecord> myHistory(User user) {
        return dao.findClosedByUser(user.getId());
    }

    public List<BorrowRecord> openLoans(String memberSearch) {
        markOverdueLoans();
        return dao.findOpen(memberSearch);
    }

    public long openLoanCount(User user) {
        return dao.countOpenByUser(user.getId());
    }

    public BorrowRecord findLoan(Long id) {
        return dao.findById(id);
    }

    /** M3.5: ACTIVE loans past their due date become OVERDUE. */
    public int markOverdueLoans() {
        return dao.markOverdue(today());
    }

    // ------------------------------------------------------------------ helpers

    /** Runs the work in one transaction; rolls back when it returns errors or throws. */
    private List<String> inTransaction(Function<EntityManager, List<String>> work) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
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
