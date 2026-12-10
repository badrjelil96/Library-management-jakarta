package edu.library.service;

import edu.library.dao.FineDao;
import edu.library.model.BorrowRecord;
import edu.library.model.Fine;
import edu.library.model.User;
import jakarta.persistence.EntityManager;
import edu.library.util.Tx;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Fines (Module 4): created on late return, paid at the library desk. */
public class FineService {

    /** FR-21: 10 RMB per overdue day, no maximum. */
    public static final BigDecimal FINE_PER_DAY = new BigDecimal("10.00");

    private final FineDao dao = new FineDao();

    public static BigDecimal amountFor(long daysLate) {
        return FINE_PER_DAY.multiply(BigDecimal.valueOf(Math.max(0, daysLate)));
    }

    /** RT-03 / FR-21: creates the fine of a late loan (only once per loan). */
    public void createForLateLoan(BorrowRecord loan, long daysLate) {
        if (loan == null || daysLate <= 0) return;
        Tx.run(em -> {
            // Lock the member first (same order as borrow/renew): a borrow that is checking this
            // member's fines waits for this fine, then sees it.
            em.find(User.class, loan.getUser().getId(), LockModeType.PESSIMISTIC_WRITE);
            BorrowRecord managed = em.find(BorrowRecord.class, loan.getId());
            if (managed != null && !dao.existsForLoan(em, managed.getId())) {
                em.persist(new Fine(managed.getUser(), managed, (int) daysLate, amountFor(daysLate), LocalDate.now()));
            }
            return new ArrayList<>();
        });
    }

    public boolean hasUnpaidFines(Integer userId) { return userId != null && dao.hasUnpaid(userId); }

    /** Same check inside the caller's transaction (after it locked the member). */
    public boolean hasUnpaidFines(EntityManager em, Integer userId) { return userId != null && dao.hasUnpaid(em, userId); }

    public BigDecimal unpaidTotal(Integer userId) { return dao.unpaidTotal(userId); }

    public List<Fine> finesOf(Integer userId) { return dao.findByUser(userId); }

    public List<Fine> search(boolean unpaidOnly, String member) { return dao.search(unpaidOnly, member); }

    /** FN-03 / FR-22: the librarian marks a fine as paid. */
    public List<String> markPaid(Long fineId) {
        return Tx.run(em -> {
            List<String> errors = new ArrayList<>();
            Fine fine = fineId == null ? null : em.find(Fine.class, fineId, LockModeType.PESSIMISTIC_WRITE);
            if (fine == null) errors.add("Fine not found.");
            else if (fine.isPaid()) errors.add("This fine is already paid.");
            else {
                fine.setPaid(true);
                fine.setPaidAt(LocalDate.now());
            }
            return errors;
        });
    }
}
