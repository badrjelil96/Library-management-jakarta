package edu.library.web;

import edu.library.model.User;
import edu.library.service.UserService;
import edu.library.util.CurrentUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * Member management for the admin (Module 1, FR-06). AuthFilter already limits /admin/users to ADMIN.
 *   GET  /admin/users?q=          -> list and search
 *   GET  /admin/users?action=new  -> add form
 *   GET  /admin/users?action=edit&id=1 -> edit form (role, status, password reset)
 *   POST action=add | update | reset
 */
@WebServlet("/admin/users")
public class UserAdminServlet extends HttpServlet {

    private static final String VIEWS = "/WEB-INF/views/admin/";
    private final UserService service = new UserService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!isAdmin(req, resp)) return;
        LoanServlet.moveFlash(req);
        String action = req.getParameter("action");
        req.setAttribute("roles", User.ROLES);
        if ("new".equals(action)) {
            req.getRequestDispatcher(VIEWS + "user-form.jsp").forward(req, resp);
            return;
        }
        if ("edit".equals(action)) {
            User u = service.find(parseInt(req.getParameter("id")));
            if (u == null) { resp.sendRedirect(req.getContextPath() + "/admin/users"); return; }
            req.setAttribute("member", u);
            req.getRequestDispatcher(VIEWS + "user-form.jsp").forward(req, resp);
            return;
        }
        String q = req.getParameter("q");
        req.setAttribute("q", q);
        req.setAttribute("users", service.search(q));
        req.getRequestDispatcher(VIEWS + "users.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        if (!isAdmin(req, resp)) return;
        String action = req.getParameter("action");
        Integer id = parseInt(req.getParameter("id"));
        List<String> errors;
        String ok;
        switch (action == null ? "" : action) {
            case "add" -> {
                errors = service.add(req.getParameter("username"), req.getParameter("fullName"),
                        req.getParameter("email"), req.getParameter("role"), req.getParameter("password"));
                ok = "Member added.";
            }
            case "update" -> {
                errors = service.update(CurrentUser.get(req).getId(), id, req.getParameter("fullName"),
                        req.getParameter("email"), req.getParameter("role"), req.getParameter("status"));
                ok = "Member updated.";
            }
            case "reset" -> {
                errors = service.resetPassword(id, req.getParameter("password"));
                ok = "Password changed.";
            }
            default -> { resp.sendRedirect(req.getContextPath() + "/admin/users"); return; }
        }
        if (errors.isEmpty()) {
            req.getSession().setAttribute("flash", ok);
            resp.sendRedirect(req.getContextPath() + "/admin/users");
            return;
        }
        // Show the form again with the errors and the typed values.
        req.setAttribute("errors", errors);
        req.setAttribute("roles", User.ROLES);
        if (!"add".equals(action)) req.setAttribute("member", service.find(id));
        req.getRequestDispatcher(VIEWS + "user-form.jsp").forward(req, resp);
    }

    private boolean isAdmin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User u = CurrentUser.get(req);
        if (u == null || !"ADMIN".equals(u.getRole())) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Admins only.");
            return false;
        }
        return true;
    }

    private static Integer parseInt(String s) {
        try { return s == null || s.isBlank() ? null : Integer.valueOf(s.trim()); }
        catch (NumberFormatException e) { return null; }
    }
}
