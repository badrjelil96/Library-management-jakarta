package edu.library.web;

import edu.library.dao.ReportDao;
import edu.library.service.BorrowService;
import edu.library.util.CurrentUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;

/** Reports for librarians (Module 5): most borrowed books, most active members, overdue loans, monthly statistics. */
@WebServlet("/admin/reports")
public class ReportServlet extends HttpServlet {

    private final ReportDao dao = new ReportDao();
    private final BorrowService borrowService = new BorrowService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!BorrowService.isLibrarian(CurrentUser.get(req))) { resp.sendError(403, "Staff only."); return; }
        LocalDate today = LocalDate.now();
        borrowService.markOverdueLoans();
        Map<String, long[]> monthly = dao.monthly(today);
        long max = 1;
        for (long[] v : monthly.values()) max = Math.max(max, Math.max(v[0], v[1]));
        req.setAttribute("topBooks", dao.topBooks(5));
        req.setAttribute("topMembers", dao.topMembers(5));
        req.setAttribute("overdue", dao.overdueLoans(today));
        req.setAttribute("monthly", monthly);
        req.setAttribute("monthlyMax", max);
        req.setAttribute("totals", dao.totals());
        req.getRequestDispatcher("/WEB-INF/views/reports/reports.jsp").forward(req, resp);
    }
}
