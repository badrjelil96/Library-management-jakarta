package edu.library.web;

import edu.library.model.Reservation;
import edu.library.model.ReservationStatus;
import edu.library.model.User;
import edu.library.service.BorrowService;
import edu.library.service.ReservationService;
import edu.library.util.CurrentUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reservations (Module 4, FR-23 / FR-24).
 *   GET  /reservations                  -> the member's reservations (READY = book kept for him)
 *   POST /reservations action=reserve   -> reserve a book with no free copy
 *   POST /reservations action=cancel    -> cancel an open reservation
 *   GET  /admin/reservations            -> librarian: all open reservations
 */
@WebServlet({"/reservations", "/admin/reservations"})
public class ReservationServlet extends HttpServlet {

    private static final String VIEWS = "/WEB-INF/views/reservations/";
    private final ReservationService service = new ReservationService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User user = CurrentUser.get(req);
        LoanServlet.moveFlash(req);
        if ("/admin/reservations".equals(req.getServletPath())) {
            if (!BorrowService.isLibrarian(user)) { resp.sendError(403, "Staff only."); return; }
            req.setAttribute("reservations", service.openReservations());
            req.getRequestDispatcher(VIEWS + "admin.jsp").forward(req, resp);
            return;
        }
        if (!BorrowService.canBorrow(user)) { resp.sendError(403, "Only students and teachers have reservations."); return; }
        service.expireOld();
        List<Reservation> list = service.reservationsOf(user.getId());
        Map<Long, Long> positions = new HashMap<>();
        for (Reservation r : list) {
            if (r.getStatus() == ReservationStatus.WAITING) positions.put(r.getId(), service.queuePosition(r));
        }
        req.setAttribute("reservations", list);
        req.setAttribute("positions", positions);
        req.setAttribute("holdDays", ReservationService.HOLD_DAYS);
        req.getRequestDispatcher(VIEWS + "my-reservations.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        User user = CurrentUser.get(req);
        if (!"/reservations".equals(req.getServletPath()) || !BorrowService.canBorrow(user)) {
            resp.sendError(403, "Only students and teachers can reserve books.");
            return;
        }
        String action = req.getParameter("action");
        List<String> errors;
        String ok;
        if ("cancel".equals(action)) {
            errors = service.cancel(user, LoanServlet.parseLong(req.getParameter("id")));
            ok = "Reservation cancelled.";
        } else {
            errors = service.reserve(user, LoanServlet.parseLong(req.getParameter("bookId")));
            ok = "Book reserved. You will see a message here when a copy is kept for you.";
        }
        req.getSession().setAttribute(errors.isEmpty() ? "flash" : "flashError",
                errors.isEmpty() ? ok : String.join(" ", errors));
        resp.sendRedirect(req.getContextPath() + "/reservations");
    }
}
