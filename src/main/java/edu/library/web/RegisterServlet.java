
package edu.library.web;

import edu.library.util.UserRules;
import edu.library.dao.UserDao;
import edu.library.util.PasswordUtil;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    private final UserDao dao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/views/register.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {

        req.setCharacterEncoding("UTF-8");

        if (!t(req.getParameter("website")).isEmpty()) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        String u = t(req.getParameter("username"));
        String n = t(req.getParameter("fullName"));
        String e = t(req.getParameter("email"));
        String role = t(req.getParameter("role")).toUpperCase();
        String p = req.getParameter("password");
        String c = req.getParameter("confirm");

        String err = null;

        if (!UserRules.USERNAME.matcher(u).matches()) {
            err = "Username: 3–30 letters, digits, dot, dash or underscore.";
        } else if (UserRules.checkDetails(n, e) != null) {
            err = UserRules.checkDetails(n, e);
        } else if (!"STUDENT".equals(role) && !"TEACHER".equals(role)) {
            err = "Please select Student or Teacher.";
        } else if (p == null || p.length() < 8) {
            err = "Password must be at least 8 characters.";
        } else if (!p.equals(c)) {
            err = "Passwords do not match.";
        } else if (dao.usernameExists(u)) {
            err = "That username is already taken.";
        }

        if (err == null) {
            try {
                dao.create(u, PasswordUtil.hash(p), n, e, role);
                resp.sendRedirect(req.getContextPath() + "/login?registered=1");
                return;

            } catch (PersistenceException ex) {
                if (dao.usernameExists(u)) {
                    err = "That username is already taken.";
                } else {
                    err = "Could not create account. Please try again.";
                }

            } catch (RuntimeException ex) {
                err = "Could not create account. Please try again.";
            }
        }

        req.setAttribute("error", err);
        req.setAttribute("fu", u);
        req.setAttribute("fn", n);
        req.setAttribute("fe", e);
        req.setAttribute("fr", role);

        doGet(req, resp);
    }

    private static String t(String v) {
        return v == null ? "" : v.trim();
    }
}
