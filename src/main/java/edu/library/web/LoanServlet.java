package edu.library.web;

import edu.library.model.Book;
import edu.library.model.BorrowRecord;
import edu.library.model.User;
import edu.library.service.BookService;
import edu.library.service.BorrowService;
import edu.library.util.CurrentUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Member side of the Borrow & Return module (Member 3).
 *   GET  /loans/my              -> my current loans (with Renew buttons)
 *   GET  /loans/history         -> my returned loans
 *   GET  /loans/borrow?bookId=1 -> confirmation page
 *   POST /loans/borrow          -> borrow the book
 *   POST /loans/renew           -> renew a loan
 */
@WebServlet({"/loans/my", "/loans/history", "/loans/borrow", "/loans/renew"})
public class LoanServlet extends HttpServlet {

    private static final String VIEWS = "/WEB-INF/views/loans/";
    private final BorrowService service = new BorrowService();
    private final BookService bookService = new BookService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User user = requireMember(req, resp);
        if (user == null) return;
        moveFlash(req);

        switch (req.getServletPath()) {
            case "/loans/history" -> {
                req.setAttribute("loans", service.myHistory(user));
                req.getRequestDispatcher(VIEWS + "history.jsp").forward(req, resp);
            }
            case "/loans/borrow" -> showBorrowPage(req, resp, user, parseLong(req.getParameter("bookId")), null);
            default -> showMyLoans(req, resp, user);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        User user = requireMember(req, resp);
        if (user == null) return;
        HttpSession session = req.getSession();

        if ("/loans/borrow".equals(req.getServletPath())) {
            Long bookId = parseLong(req.getParameter("bookId"));
            List<String> errors = service.borrow(user, bookId);
            if (errors.isEmpty()) {
                session.setAttribute("flash", "Book borrowed. Due date: "
                        + service.dueDateFor(user).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
                resp.sendRedirect(req.getContextPath() + "/loans/my");
            } else {
                showBorrowPage(req, resp, user, bookId, errors);
            }
            return;
        }

        if ("/loans/renew".equals(req.getServletPath())) {
            Long loanId = parseLong(req.getParameter("loanId"));
            List<String> errors = service.renew(user, loanId);
            if (errors.isEmpty()) {
                BorrowRecord loan = service.findLoan(loanId);
                session.setAttribute("flash", "Loan renewed. New due date: " + loan.getDueDateText());
            } else {
                session.setAttribute("flashError", String.join(" ", errors));
            }
        }
        resp.sendRedirect(req.getContextPath() + "/loans/my");
    }

    private void showMyLoans(HttpServletRequest req, HttpServletResponse resp, User user)
            throws ServletException, IOException {
        List<BorrowRecord> loans = service.myActiveLoans(user);
        Map<Long, Boolean> renewable = new HashMap<>();
        for (BorrowRecord r : loans) renewable.put(r.getId(), service.canRenew(user, r));
        req.setAttribute("loans", loans);
        req.setAttribute("renewable", renewable);
        req.setAttribute("maxLoans", service.maxLoansFor(user));
        req.getRequestDispatcher(VIEWS + "my-loans.jsp").forward(req, resp);
    }

    private void showBorrowPage(HttpServletRequest req, HttpServletResponse resp, User user,
                                Long bookId, List<String> errors) throws ServletException, IOException {
        if (bookId == null) {
            req.getSession().setAttribute("flash", "Choose a book in the catalog, then click Borrow.");
            resp.sendRedirect(req.getContextPath() + "/books");
            return;
        }
        Book book = bookService.getBook(bookId);
        if (book == null) {
            req.getSession().setAttribute("flash", "Book not found.");
            resp.sendRedirect(req.getContextPath() + "/books");
            return;
        }
        if (errors == null) {
            errors = service.checkCanBorrow(user, bookId);
            if (book.getAvailableCopies() <= 0) errors.add("No copy available – you can reserve it.");
        }
        req.setAttribute("book", book);
        req.setAttribute("errors", errors);
        req.setAttribute("today", service.today().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        req.setAttribute("dueDate", service.dueDateFor(user).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        req.setAttribute("loanDays", service.loanDaysFor(user));
        req.setAttribute("openLoans", service.openLoanCount(user));
        req.setAttribute("maxLoans", service.maxLoansFor(user));
        req.getRequestDispatcher(VIEWS + "borrow.jsp").forward(req, resp);
    }

    /** Logged-in student or teacher, otherwise redirects (login) or sends 403 and returns null. */
    private User requireMember(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = CurrentUser.get(req);
        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return null;
        }
        if (!BorrowService.canBorrow(user)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Only students and teachers can borrow books.");
            return null;
        }
        return user;
    }

    static void moveFlash(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) return;
        for (String key : new String[]{"flash", "flashError"}) {
            Object v = session.getAttribute(key);
            if (v != null) {
                req.setAttribute(key, v);
                session.removeAttribute(key);
            }
        }
    }

    static Long parseLong(String s) {
        try { return (s == null || s.isBlank()) ? null : Long.valueOf(s.trim()); }
        catch (NumberFormatException e) { return null; }
    }
}
