package edu.library.web;

import edu.library.model.User;
import edu.library.service.BorrowService;
import edu.library.util.CurrentUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Librarian side of the Borrow & Return module (Member 3).
 *   GET  /admin/returns?q=name -> open loans, filtered by member
 *   POST /admin/returns        -> record the return of one loan
 */
@WebServlet("/admin/returns")
public class ReturnServlet extends HttpServlet {

    private final BorrowService service = new BorrowService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (requireLibrarian(req, resp) == null) return;
        LoanServlet.moveFlash(req);
        String q = req.getParameter("q");
        req.setAttribute("q", q);
        req.setAttribute("loans", service.openLoans(q));
        req.getRequestDispatcher("/WEB-INF/views/loans/returns.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        req.setCharacterEncoding("UTF-8");
        if (requireLibrarian(req, resp) == null) return;
        HttpSession session = req.getSession();

        Long loanId = LoanServlet.parseLong(req.getParameter("loanId"));
        List<String> errors = service.returnLoan(loanId);
        if (errors.isEmpty()) {
            long late = service.daysLateOf(loanId);
            session.setAttribute("flash", late > 0
                    ? "Book returned, late by " + late + " day(s). Fine: "
                            + edu.library.service.FineService.amountFor(late) + " RMB."
                    : "Book returned on time.");
        } else {
            session.setAttribute("flashError", String.join(" ", errors));
        }
        String q = req.getParameter("q");
        String back = req.getContextPath() + "/admin/returns"
                + (q == null || q.isBlank() ? "" : "?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8));
        resp.sendRedirect(back);
    }

    private User requireLibrarian(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = CurrentUser.get(req);
        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return null;
        }
        if (!BorrowService.isLibrarian(user)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Librarians only.");
            return null;
        }
        return user;
    }
}
