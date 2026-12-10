package edu.library.web;

import edu.library.util.UserRules;

import edu.library.dao.UserDao;
import edu.library.model.User;
import edu.library.util.CurrentUser;
import edu.library.util.PasswordUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.Set;
import java.util.regex.Pattern;

@WebServlet("/admin/users")
public class AdminUsersServlet extends HttpServlet {
    private static final Set<String> ROLES = Set.of("STUDENT", "TEACHER", "LIBRARIAN", "ADMIN");
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_.-]{3,30}$");
    private static final String ALPHA = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RND = new SecureRandom();
    private final UserDao dao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        HttpSession s = req.getSession();
        String csrf = (String) s.getAttribute("csrf");
        if (csrf == null) { csrf = new BigInteger(130, RND).toString(32); s.setAttribute("csrf", csrf); }
        for (String k : new String[]{"flashOk", "flashErr"}) {
            req.setAttribute(k, s.getAttribute(k));
            s.removeAttribute(k);
        }
        String q = req.getParameter("q"), role = req.getParameter("role");
        if (role != null && !ROLES.contains(role)) role = "";
        req.setAttribute("users", dao.search(q, role));
        req.setAttribute("q", q == null ? "" : q);
        req.setAttribute("roleFilter", role == null ? "" : role);
        req.setAttribute("csrf", csrf);
        req.getRequestDispatcher("/WEB-INF/views/users.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        HttpSession s = req.getSession();
        User me = (User) s.getAttribute(CurrentUser.SESSION_KEY);
        String csrf = (String) s.getAttribute("csrf");
        if (csrf == null || !csrf.equals(req.getParameter("csrf"))) {
            resp.sendError(403, "Invalid form token. Reload the page and try again.");
            return;
        }
        try {
            String action = String.valueOf(req.getParameter("action"));
            if ("create".equals(action)) {
                create(req, s);
            } else if ("edit".equals(action)) {
                // FR-06: the admin edits a member's name and email (also allowed on his own account).
                int id = Integer.parseInt(req.getParameter("id"));
                String n = t(req.getParameter("fullName")), e = t(req.getParameter("email"));
                String err = UserRules.checkDetails(n, e);
                if (err != null) s.setAttribute("flashErr", err);
                else if (dao.findById(id) == null) s.setAttribute("flashErr", "User not found.");
                else { dao.updateDetails(id, n, e); s.setAttribute("flashOk", "Details of " + n + " saved."); }
            } else {
                int id = Integer.parseInt(req.getParameter("id"));
                if (me.getId() != null && me.getId() == id) {
                    s.setAttribute("flashErr", "You cannot change your own account here. Use the Profile page.");
                } else {
                    switch (action) {
                        case "toggle" -> {
                            String to = "DISABLED".equals(req.getParameter("to")) ? "DISABLED" : "ACTIVE";
                            dao.setStatus(id, to);
                            s.setAttribute("flashOk", "Account " + ("DISABLED".equals(to) ? "disabled." : "enabled."));
                        }
                        case "role" -> {
                            String r = req.getParameter("role");
                            if (r == null || !ROLES.contains(r)) s.setAttribute("flashErr", "Choose a valid role.");
                            else { dao.setRole(id, r); s.setAttribute("flashOk", "Role updated to " + r + "."); }
                        }
                        case "reset" -> {
                            String temp = tempPassword();
                            dao.setPassword(id, PasswordUtil.hash(temp));
                            s.setAttribute("flashOk", "Temporary password for " + req.getParameter("uname")
                                    + ": " + temp + "  (shown once: give it to the user, who should change it in Profile)");
                        }
                        default -> s.setAttribute("flashErr", "Unknown action.");
                    }
                }
            }
        } catch (NumberFormatException e) {
            s.setAttribute("flashErr", "Invalid request.");
        } catch (RuntimeException e) {
            getServletContext().log("User admin action failed", e);
            s.setAttribute("flashErr", "The operation failed. A username that is already taken is the usual cause.");
        }
        resp.sendRedirect(req.getContextPath() + "/admin/users");
    }

    private void create(HttpServletRequest req, HttpSession s) {
        String u = t(req.getParameter("username")), n = t(req.getParameter("fullName")),
                e = t(req.getParameter("email")), r = req.getParameter("role"), p = req.getParameter("password");
        String err = null;
        if (!USERNAME.matcher(u).matches()) err = "Username: 3–30 letters, digits, dot, dash or underscore.";
        else if (UserRules.checkDetails(n, e) != null) err = UserRules.checkDetails(n, e);
        else if (r == null || !ROLES.contains(r)) err = "Choose a valid role.";
        else if (p == null || p.length() < 8) err = "Password must be at least 8 characters.";
        else if (dao.usernameExists(u)) err = "That username is already taken.";
        if (err != null) { s.setAttribute("flashErr", err); return; }
        dao.create(u, PasswordUtil.hash(p), n, e, r);
        s.setAttribute("flashOk", "User " + u + " created.");
    }

    private static String tempPassword() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 10; i++) b.append(ALPHA.charAt(RND.nextInt(ALPHA.length())));
        return b.toString();
    }

    private static String t(String v) { return v == null ? "" : v.trim(); }
}
