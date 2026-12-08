package edu.library.web;

import edu.library.model.Book;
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
import java.util.List;

/**
 * Book management controller.
 *   GET  /books                  -> list + search/filter
 *   GET  /books?action=new       -> empty form
 *   GET  /books?action=edit&id=1 -> edit form
 *   GET  /books?action=view&id=1 -> details
 *   POST /books?action=save      -> add or update
 *   POST /books?action=delete    -> delete
 *
 * Everybody logged in can list, search and view books (FR-10 to FR-13).
 * Only LIBRARIAN/ADMIN can add, edit or delete (FR-07 to FR-09, book rule 5);
 * the check is done here on the server, the hidden buttons are only for comfort.
 */
@WebServlet("/books")
public class BookServlet extends HttpServlet {

    private static final String VIEWS = "/WEB-INF/views/books/";
    private final BookService service = new BookService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String action = req.getParameter("action");
        if (action == null) action = "list";
        if (("new".equals(action) || "edit".equals(action)) && !isStaff(req, resp)) return;

        switch (action) {
            case "new" -> {
                req.setAttribute("book", new Book());
                req.getRequestDispatcher(VIEWS + "form.jsp").forward(req, resp);
            }
            case "edit" -> {
                Book b = service.getBook(parseLong(req.getParameter("id")));
                if (b == null) { resp.sendRedirect(req.getContextPath() + "/books"); return; }
                req.setAttribute("book", b);
                req.getRequestDispatcher(VIEWS + "form.jsp").forward(req, resp);
            }
            case "view" -> {
                Book b = service.getBook(parseLong(req.getParameter("id")));
                if (b == null) { resp.sendRedirect(req.getContextPath() + "/books"); return; }
                req.setAttribute("book", b);
                req.getRequestDispatcher(VIEWS + "details.jsp").forward(req, resp);
            }
            default -> listBooks(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        if (!isStaff(req, resp)) return;
        String action = req.getParameter("action");
        HttpSession session = req.getSession();

        if ("delete".equals(action)) {
            List<String> errors = service.deleteBook(parseLong(req.getParameter("id")));
            session.setAttribute("flash", errors.isEmpty() ? "Book deleted." : String.join(" ", errors));
            resp.sendRedirect(req.getContextPath() + "/books");
            return;
        }

        if ("save".equals(action)) {
            Long id = parseLong(req.getParameter("id"));
            String title = trim(req.getParameter("title"));
            String author = trim(req.getParameter("author"));
            String isbn = trim(req.getParameter("isbn"));
            String category = trim(req.getParameter("category"));
            int copies = parseInt(req.getParameter("totalCopies"));

            List<String> errors;
            Book formBook = new Book(title, author, isbn, category, copies);
            if (id == null) {
                errors = service.addBook(formBook);
            } else {
                errors = service.updateBook(id, title, author, isbn, category, copies);
                formBook.setId(id);
            }

            if (errors.isEmpty()) {
                session.setAttribute("flash", id == null ? "Book added." : "Book updated.");
                resp.sendRedirect(req.getContextPath() + "/books");
            } else {
                req.setAttribute("book", formBook);
                req.setAttribute("errors", errors);
                req.getRequestDispatcher(VIEWS + "form.jsp").forward(req, resp);
            }
            return;
        }
        resp.sendRedirect(req.getContextPath() + "/books");
    }

    private void listBooks(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String title = req.getParameter("title");
        String author = req.getParameter("author");
        String category = req.getParameter("category");

        req.setAttribute("books", service.search(title, author, category));
        req.setAttribute("categories", service.getCategories());
        req.setAttribute("title", title);
        req.setAttribute("author", author);
        req.setAttribute("category", category);

        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute("flash") != null) {
            req.setAttribute("flash", session.getAttribute("flash"));
            session.removeAttribute("flash");
        }
        req.getRequestDispatcher(VIEWS + "list.jsp").forward(req, resp);
    }

    /** True for LIBRARIAN/ADMIN; otherwise sends 403 and returns false. */
    private boolean isStaff(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (BorrowService.isLibrarian(CurrentUser.get(req))) return true;
        resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Only librarians can change the catalogue.");
        return false;
    }

    private Long parseLong(String s) {
        try { return (s == null || s.isBlank()) ? null : Long.valueOf(s); }
        catch (NumberFormatException e) { return null; }
    }

    private int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); }
        catch (Exception e) { return 0; }
    }

    private String trim(String s) { return s == null ? null : s.trim(); }
}
