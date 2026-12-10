package edu.library.dao;

import edu.library.model.BorrowRecord;
import edu.library.model.LoanStatus;
import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.time.LocalDate;
import java.util.List;

/** Read queries and the daily overdue update for borrow_records. */
public class BorrowRecordDao {

    private static final List<LoanStatus> OPEN = List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);
    private static final List<LoanStatus> CLOSED = List.of(LoanStatus.RETURNED, LoanStatus.RETURNED_LATE);

    /** The loan with this id, or null. */
    public BorrowRecord findById(Long id) {
        if (id == null) return null;
        EntityManager em = JPAUtil.createEntityManager();
        try {
            return em.find(BorrowRecord.class, id);
        } finally {
            em.close();
        }
    }

    /** Loans the member still has (ACTIVE or OVERDUE), oldest due date first. */
    public List<BorrowRecord> findOpenByUser(Integer userId) {
        return byUserAndStatus(userId, OPEN, "r.dueDate ASC");
    }

    /** Returned loans of the member, most recent first. */
    public List<BorrowRecord> findClosedByUser(Integer userId) {
        return byUserAndStatus(userId, CLOSED, "r.returnDate DESC, r.id DESC");
    }

    private List<BorrowRecord> byUserAndStatus(Integer userId, List<LoanStatus> statuses, String order) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            return em.createQuery(
                    "SELECT r FROM BorrowRecord r WHERE r.user.id = :uid AND r.status IN :st ORDER BY " + order,
                    BorrowRecord.class)
                    .setParameter("uid", userId)
                    .setParameter("st", statuses)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /** All open loans, optionally filtered by member username or full name (librarian return page). */
    public List<BorrowRecord> findOpen(String memberSearch) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            boolean filter = memberSearch != null && !memberSearch.isBlank();
            String jpql = "SELECT r FROM BorrowRecord r WHERE r.status IN :st"
                    + (filter ? " AND (LOWER(r.user.username) LIKE :q OR LOWER(r.user.fullName) LIKE :q)" : "")
                    + " ORDER BY r.dueDate ASC";
            var query = em.createQuery(jpql, BorrowRecord.class).setParameter("st", OPEN);
            if (filter) query.setParameter("q", "%" + memberSearch.trim().toLowerCase() + "%");
            return query.getResultList();
        } finally {
            em.close();
        }
    }

    /** Number of books the member has now (BR-02). */
    public long countOpenByUser(Integer userId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            return countOpenByUser(em, userId);
        } finally {
            em.close();
        }
    }

    /** Same count inside the caller's transaction, so it can run under a lock. */
    public long countOpenByUser(EntityManager em, Integer userId) {
        return em.createQuery(
                "SELECT COUNT(r) FROM BorrowRecord r WHERE r.user.id = :uid AND r.status IN :st", Long.class)
                .setParameter("uid", userId)
                .setParameter("st", OPEN)
                .getSingleResult();
    }

    /** True if the member keeps a book after its due date (BR-05). */
    public boolean hasOverdue(Integer userId, LocalDate today) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            return hasOverdue(em, userId, today);
        } finally {
            em.close();
        }
    }

    /** Same check inside the caller's transaction. */
    public boolean hasOverdue(EntityManager em, Integer userId, LocalDate today) {
        return em.createQuery(
                "SELECT COUNT(r) FROM BorrowRecord r WHERE r.user.id = :uid AND r.status IN :st"
                        + " AND r.dueDate < :today", Long.class)
                .setParameter("uid", userId)
                .setParameter("st", OPEN)
                .setParameter("today", today)
                .getSingleResult() > 0;
    }

    /** True if the member already has this book (BR-07). */
    public boolean hasOpenLoan(Integer userId, Long bookId) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            return hasOpenLoan(em, userId, bookId);
        } finally {
            em.close();
        }
    }

    /** Same check inside the caller's transaction, so it can run under a lock. */
    public boolean hasOpenLoan(EntityManager em, Integer userId, Long bookId) {
        return em.createQuery(
                "SELECT COUNT(r) FROM BorrowRecord r WHERE r.user.id = :uid AND r.book.id = :bid"
                        + " AND r.status IN :st", Long.class)
                .setParameter("uid", userId)
                .setParameter("bid", bookId)
                .setParameter("st", OPEN)
                .getSingleResult() > 0;
    }

    /** Sets status OVERDUE on every ACTIVE loan whose due date has passed. Returns the number updated. */
    public int markOverdue(LocalDate today) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            em.getTransaction().begin();
            int updated = em.createQuery(
                    "UPDATE BorrowRecord r SET r.status = :overdue WHERE r.status = :active AND r.dueDate < :today")
                    .setParameter("overdue", LoanStatus.OVERDUE)
                    .setParameter("active", LoanStatus.ACTIVE)
                    .setParameter("today", today)
                    .executeUpdate();
            em.getTransaction().commit();
            return updated;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
