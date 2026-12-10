package edu.library.dao;

import edu.library.model.BorrowRecord;
import edu.library.model.LoanStatus;
import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Read-only statistics for the reports page (Module 5, FR-25 to FR-27). */
public class ReportDao {

    /** FR-25: books borrowed the most times, as [title, author, count]. */
    public List<Object[]> topBooks(int limit) {
        return rows("SELECT b.title, b.author, COUNT(*) AS n FROM borrow_records r JOIN books b ON b.id = r.book_id "
                + "GROUP BY b.id, b.title, b.author ORDER BY n DESC, b.title LIMIT " + limit);
    }

    /** FR-25: members with the most loans, as [full name, username, role, count]. */
    public List<Object[]> topMembers(int limit) {
        return rows("SELECT u.full_name, u.username, u.role, COUNT(*) AS n FROM borrow_records r JOIN users u ON u.id = r.user_id "
                + "GROUP BY u.id, u.full_name, u.username, u.role ORDER BY n DESC, u.full_name LIMIT " + limit);
    }

    /** FR-26: open loans past their due date, oldest due date first. */
    public List<BorrowRecord> overdueLoans(LocalDate today) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return em.createQuery("SELECT r FROM BorrowRecord r WHERE r.status IN :open AND r.dueDate < :t "
                            + "ORDER BY r.dueDate", BorrowRecord.class)
                    .setParameter("open", List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE))
                    .setParameter("t", today).getResultList();
        }
    }

    /** FR-27: loans and returns per month for the last 12 months (oldest first): month -> [loans, returns]. */
    public Map<String, long[]> monthly(LocalDate today) {
        Map<String, long[]> months = new LinkedHashMap<>();
        LocalDate first = today.withDayOfMonth(1).minusMonths(11);
        for (int i = 0; i < 12; i++) months.put(first.plusMonths(i).toString().substring(0, 7), new long[2]);
        String from = first.toString();
        for (Object[] row : rows("SELECT DATE_FORMAT(borrow_date, '%Y-%m'), COUNT(*) FROM borrow_records "
                + "WHERE borrow_date >= '" + from + "' GROUP BY 1")) {
            long[] v = months.get((String) row[0]);
            if (v != null) v[0] = ((Number) row[1]).longValue();
        }
        for (Object[] row : rows("SELECT DATE_FORMAT(return_date, '%Y-%m'), COUNT(*) FROM borrow_records "
                + "WHERE return_date >= '" + from + "' GROUP BY 1")) {
            long[] v = months.get((String) row[0]);
            if (v != null) v[1] = ((Number) row[1]).longValue();
        }
        return months;
    }

    /** Totals for the summary cards. */
    public Map<String, Object> totals() {
        Map<String, Object> t = new LinkedHashMap<>();
        Object[] loans = rows("SELECT COUNT(*), COALESCE(SUM(return_date IS NULL), 0) FROM borrow_records").get(0);
        t.put("loansTotal", ((Number) loans[0]).longValue());
        t.put("loansOpen", ((Number) loans[1]).longValue());
        Object[] fines = rows("SELECT COALESCE(SUM(CASE WHEN paid THEN 0 ELSE amount END), 0), "
                + "COALESCE(SUM(CASE WHEN paid THEN amount ELSE 0 END), 0) FROM fines").get(0);
        t.put("finesUnpaid", toDecimal(fines[0]));
        t.put("finesPaid", toDecimal(fines[1]));
        t.put("members", ((Number) rows("SELECT COUNT(*), 0 FROM users WHERE role IN ('STUDENT','TEACHER') "
                + "AND status = 'ACTIVE'").get(0)[0]).longValue());
        t.put("reservationsOpen", ((Number) rows("SELECT COUNT(*), 0 FROM reservations WHERE status IN ('WAITING','READY')")
                .get(0)[0]).longValue());
        return t;
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> rows(String sql) {
        try (EntityManager em = JPAUtil.createEntityManager()) {
            return new ArrayList<>(em.createNativeQuery(sql).getResultList());
        }
    }

    private static BigDecimal toDecimal(Object o) {
        return o instanceof BigDecimal b ? b : new BigDecimal(String.valueOf(o));
    }
}
