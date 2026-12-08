package edu.library.web;

import edu.library.model.User;
import edu.library.service.BorrowService;
import edu.library.service.FineService;
import edu.library.util.CurrentUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Fines (Module 4, FR-21 / FR-22).
 *   GET  /fines                    -> the member's fines and unpaid total
 *   GET  /admin/fines?all=1&q=name -> librarian: unpaid (or all) fines
 *   POST /admin/fines              -> librarian marks a fine as paid
 */
@WebServlet({"/fines", "/admin/fines"})
public class FineServlet extends HttpServlet {

    private static final String VIEWS = "/WEB-INF/views/fines/";
    private final FineService service = new FineService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User user = CurrentUser.get(req);
        LoanServlet.moveFlash(req);
        if ("/admin/fines".equals(req.getServletPath())) {
            if (!BorrowService.isLibrarian(user)) { resp.sendError(403, "Staff only."); return; }
            boolean all = "1".equals(req.getParameter("all"));
            String q = req.getParameter("q");
            req.setAttribute("all", all);
            req.setAttribute("q", q);
            req.setAttribute("fines", service.search(!all, q));
            req.getRequestDispatcher(VIEWS + "admin.jsp").forward(req, resp);
            return;
        }
        req.setAttribute("fines", service.finesOf(user.getId()));
        req.setAttribute("unpaidTotal", service.unpaidTotal(user.getId()));
        req.setAttribute("perDay", FineService.FINE_PER_DAY);
        req.getRequestDispatcher(VIEWS + "my-fines.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        User user = CurrentUser.get(req);
        if (!"/admin/fines".equals(req.getServletPath()) || !BorrowService.isLibrarian(user)) {
            resp.sendError(403, "Staff only.");
            return;
        }
        List<String> errors = service.markPaid(LoanServlet.parseLong(req.getParameter("fineId")));
        req.getSession().setAttribute(errors.isEmpty() ? "flash" : "flashError",
                errors.isEmpty() ? "Fine marked as paid." : String.join(" ", errors));
        String q = req.getParameter("q");
        resp.sendRedirect(req.getContextPath() + "/admin/fines?all=" + ("1".equals(req.getParameter("all")) ? "1" : "0")
                + (q == null || q.isBlank() ? "" : "&q=" + URLEncoder.encode(q, StandardCharsets.UTF_8)));
    }
}
