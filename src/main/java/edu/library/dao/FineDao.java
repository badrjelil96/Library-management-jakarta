package edu.library.dao;

import edu.library.model.Fine;
import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.math.BigDecimal;
import java.util.List;

/** Queries for the fines table (Module 4). */
public class FineDao {

    /** Fines of one member, unpaid first, newest first. */
    public List<Fine> findByUser(Integer userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery("SELECT f FROM Fine f WHERE f.user.id = :u "
                            + "ORDER BY f.paid ASC, f.createdAt DESC, f.id DESC", Fine.class)
                    .setParameter("u", userId).getResultList();
        }
    }

    /** All fines for the librarian, optionally only unpaid ones and/or filtered by member name. */
    public List<Fine> search(boolean unpaidOnly, String member) {
        String q = member == null ? "" : member.trim().toLowerCase();
        String jpql = "SELECT f FROM Fine f WHERE 1 = 1"
                + (unpaidOnly ? " AND f.paid = FALSE" : "")
                + (q.isEmpty() ? "" : " AND (LOWER(f.user.username) LIKE :like OR LOWER(f.user.fullName) LIKE :like)")
                + " ORDER BY f.paid ASC, f.createdAt DESC, f.id DESC";
        try (EntityManager em = JPAUtil.createEntityManager()) {
            var query = em.createQuery(jpql, Fine.class).setMaxResults(500);
            if (!q.isEmpty()) query.setParameter("like", "%" + q + "%");
            return query.getResultList();
        }
    }

    public boolean hasUnpaid(Integer userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery("SELECT COUNT(f) FROM Fine f WHERE f.user.id = :u AND f.paid = FALSE", Long.class)
                    .setParameter("u", userId).getSingleResult() > 0;
        }
    }

    /** Same check inside the caller's transaction. */
    public boolean hasUnpaid(EntityManager em, Integer userId) {
        return em.createQuery("SELECT COUNT(f) FROM Fine f WHERE f.user.id = :u AND f.paid = FALSE", Long.class)
                .setParameter("u", userId).getSingleResult() > 0;
    }

    public BigDecimal unpaidTotal(Integer userId) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            BigDecimal sum = em.createQuery("SELECT SUM(f.amount) FROM Fine f WHERE f.user.id = :u AND f.paid = FALSE",
                            BigDecimal.class)
                    .setParameter("u", userId).getSingleResult();
            return sum == null ? BigDecimal.ZERO : sum;
        }
    }

    /** True if this loan already has a fine (one fine per loan). */
    public boolean existsForLoan(EntityManager em, Long loanId) {
        return em.createQuery("SELECT COUNT(f) FROM Fine f WHERE f.loan.id = :l", Long.class)
                .setParameter("l", loanId).getSingleResult() > 0;
    }
}
