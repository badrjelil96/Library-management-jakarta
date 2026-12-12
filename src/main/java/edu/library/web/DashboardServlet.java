
package edu.library.web;

import edu.library.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@WebServlet("/dashboard")
public class DashboardServlet extends HttpServlet {

    /** A loan due within this many days is shown as a reminder on the member's dashboard. */
    static final int REMINDER_DAYS = 2;

    @Override
    @SuppressWarnings("unchecked")
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {

        try (EntityManager em = JPAUtil.createEntityManager()) {
            long users = ((Number) em.createNativeQuery("select count(*) from users")
                    .getSingleResult()).longValue();

            Object[] b = (Object[]) em.createNativeQuery(
                            "select count(*), coalesce(sum(total_copies),0), " +
                                    "coalesce(sum(total_copies - available_copies),0) from books")
                    .getSingleResult();

            long titles = ((Number) b[0]).longValue();
            long copies = ((Number) b[1]).longValue();
            long borrowed = ((Number) b[2]).longValue();

            req.setAttribute("nUsers", users);
            req.setAttribute("nTitles", titles);
            req.setAttribute("nCopies", copies);
            req.setAttribute("nBorrowed", borrowed);
            req.setAttribute("pct", copies > 0 ? (int) (borrowed * 100 / copies) : 0);

            List<Object[]> cats = em.createNativeQuery(
                    "select category, count(*) from books group by category " +
                            "order by count(*) desc limit 6").getResultList();

            List<Object[]> fresh = em.createNativeQuery(
                    "select title, author from books order by id desc limit 5").getResultList();

            req.setAttribute("catRows", cats);
            req.setAttribute("fresh", fresh);
        }

        int h = LocalTime.now().getHour();
        req.setAttribute("greeting", h < 12 ? "Good morning" :
                h < 18 ? "Good afternoon" : "Good evening");

        req.setAttribute("today", LocalDate.now()
                .format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)));

        edu.library.model.User me = edu.library.util.CurrentUser.get(req);

        // Current logged-in user and role for the dashboard.
        req.setAttribute("currentUser", me);
        req.setAttribute("currentRole", me.getRole());

        if (edu.library.service.BorrowService.canBorrow(me)) {
            // FR-24: books kept for the member; FR-22: unpaid fines.
            req.setAttribute("readyReservations",
                    new edu.library.service.ReservationService().readyFor(me.getId()));

            req.setAttribute("unpaidFines",
                    new edu.library.service.FineService().unpaidTotal(me.getId()));

            // Due-date reminders.
            LocalDate today = LocalDate.now();
            java.util.List<String[]> reminders = new java.util.ArrayList<>();

            for (edu.library.model.BorrowRecord l :
                    new edu.library.dao.BorrowRecordDao().findOpenByUser(me.getId())) {

                long d = java.time.temporal.ChronoUnit.DAYS.between(today, l.getDueDate());
                String t = l.getBook().getTitle();

                if (d < 0) {
                    reminders.add(new String[]{"err",
                            "⏰ \"" + t + "\" is " + (-d) +
                                    " day(s) late: return it today (" +
                                    edu.library.service.FineService.FINE_PER_DAY
                                            .stripTrailingZeros().toPlainString() +
                                    " RMB per late day)."});
                } else if (d <= REMINDER_DAYS) {
                    reminders.add(new String[]{"warn",
                            "📅 \"" + t + "\" is due " +
                                    (d == 0 ? "today" : d == 1 ? "tomorrow" : "in " + d + " days") +
                                    " (" + l.getDueDateText() + ")."});
                }
            }

            req.setAttribute("reminders", reminders);
        }

        req.getRequestDispatcher("/WEB-INF/views/dashboard.jsp").forward(req, resp);
    }
}
