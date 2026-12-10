package edu.library.web;

import edu.library.dao.UserDao;
import edu.library.util.PasswordUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.regex.Pattern;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_.-]{3,30}$");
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
        if (!t(req.getParameter("website")).isEmpty()) {            // honeypot: bots fill it
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        String u = t(req.getParameter("username")), n = t(req.getParameter("fullName")),
                e = t(req.getParameter("email")), p = req.getParameter("password"),
                c = req.getParameter("confirm");
        String err = null;
        if (!USERNAME.matcher(u).matches()) err = "Username: 3–30 letters, digits, dot, dash or underscore.";
        else if (n.length() < 2 || n.length() > 100) err = "Full name must be 2–100 characters.";
        else if (!e.isEmpty() && (e.length() > 100 || !e.contains("@"))) err = "Email is not valid.";
        else if (p == null || p.length() < 8) err = "Password must be at least 8 characters.";
        else if (!p.equals(c)) err = "Passwords do not match.";
        else if (dao.usernameExists(u)) err = "That username is already taken.";

        if (err == null) {
            try {
                dao.create(u, PasswordUtil.hash(p), n, e, "STUDENT");
                resp.sendRedirect(req.getContextPath() + "/login?registered=1");
                return;
            } catch (RuntimeException ex) {
                err = "Username or email is already used.";
            }
        }
        req.setAttribute("error", err);
        req.setAttribute("fu", u); req.setAttribute("fn", n); req.setAttribute("fe", e);
        doGet(req, resp);
    }

    private static String t(String v) { return v == null ? "" : v.trim(); }
}