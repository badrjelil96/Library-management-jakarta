
package edu.library.web;

import edu.library.model.Book;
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
import java.util.List;

/**
 * Book management controller.
 * GET  /books                  -> list + search/filter
 * GET  /books?action=new       -> empty form (Librarian only)
 * GET  /books?action=edit&id=1 -> edit form (Librarian only)
 * GET  /books?action=view&id=1 -> details (every logged-in user; members borrow or reserve from here)
 * POST /books?action=save      -> add or update (Librarian only)
 * POST /books?action=delete    -> delete (Librarian only)
 */
@WebServlet("/books")
public class BookServlet extends HttpServlet {

    private static final String VIEWS = "/WEB-INF/views/books/";
    static final int PAGE_SIZE = 50;
    private final BookService service = new BookService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {

        User user = CurrentUser.get(req);

        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        boolean isLibrarian = BorrowService.isLibrarian(user);

        req.setAttribute("isLibrarian", isLibrarian);

        String action = req.getParameter("action");

        if (action == null) {
            action = "list";
        }

        switch (action) {
            case "new" -> {
                if (!isLibrarian) {
                    resp.sendError(HttpServletResponse.SC_FORBIDDEN);
                    return;
                }

                req.setAttribute("book", new Book());
                req.getRequestDispatcher(VIEWS + "form.jsp").forward(req, resp);
            }

            case "edit" -> {
                if (!isLibrarian) {
                    resp.sendError(HttpServletResponse.SC_FORBIDDEN);
                    return;
                }

                Book book = service.getBook(parseLong(req.getParameter("id")));

                if (book == null) {
                    resp.sendRedirect(req.getContextPath() + "/books");
                    return;
                }

                req.setAttribute("book", book);
                req.getRequestDispatcher(VIEWS + "form.jsp").forward(req, resp);
            }

            case "view" -> {
                // Open to members too: details.jsp holds their Borrow / Reserve buttons.
                Book book = service.getBook(parseLong(req.getParameter("id")));

                if (book == null) {
                    resp.sendRedirect(req.getContextPath() + "/books");
                    return;
                }

                req.setAttribute("book", book);
                req.getRequestDispatcher(VIEWS + "details.jsp").forward(req, resp);
            }

            default -> listBooks(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {

        req.setCharacterEncoding("UTF-8");

        User user = CurrentUser.get(req);

        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        String action = req.getParameter("action");

        if (("save".equals(action) || "delete".equals(action))
                && !BorrowService.isLibrarian(user)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        HttpSession session = req.getSession();

        if ("delete".equals(action)) {
            List<String> errors =
                    service.deleteBook(parseLong(req.getParameter("id")));

            session.setAttribute(
                    "flash",
                    errors.isEmpty() ? "Book deleted." : String.join(" ", errors)
            );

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
                errors = service.updateBook(
                        id, title, author, isbn, category, copies
                );
                formBook.setId(id);
            }

            if (errors.isEmpty()) {
                session.setAttribute(
                        "flash",
                        id == null ? "Book added." : "Book updated."
                );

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

        // 50 books per page: with 10 000 books the full list was 11 MB of HTML (NFR-01).
        int page = Math.max(1, parseInt(req.getParameter("page")));
        var result = service.searchPage(title, author, category, page - 1, PAGE_SIZE);
        int pages = (int) Math.max(1, (result.total() + PAGE_SIZE - 1) / PAGE_SIZE);
        if (page > pages) {
            page = pages;
            result = service.searchPage(title, author, category, page - 1, PAGE_SIZE);
        }
        req.setAttribute("books", result.books());
        req.setAttribute("total", result.total());
        req.setAttribute("page", page);
        req.setAttribute("pages", pages);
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

    private Long parseLong(String value) {
        try {
            return (value == null || value.isBlank())
                    ? null
                    : Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** -1 when the field is empty or not a whole number: the service then refuses it with a message. */
    private int parseInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception e) {
            return -1;
        }
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }
}
